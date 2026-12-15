import { authHeaders, handleUnauthorized, readJsonSafe, requestJson } from './http'

/**
 * 生成旅行规划
 * POST /api/travel/recommend
 */
export async function requestRecommend({ city, days, budget }) {
  const data = await requestJson('/api/travel/recommend', {
    method: 'POST',
    body: { city, days, budget },
  })
  if (!data) {
    throw new Error('后端未返回行程数据')
  }
  return data
}

/**
 * AI 流式对话
 * POST /api/travel/chat （text/event-stream）
 * 请求体：{ message, conversationId? }，不传 conversationId 由服务端新建会话
 * 服务端事件格式：
 *   {"type":"session","conversationId":1}
 *   {"type":"chunk","content":"..."}
 *   {"type":"done","done":true,"conversationId":1}
 *   {"type":"error","error":"...","traceId":"..."}
 */
export async function streamChat(message, { conversationId, onChunk, onSession, signal } = {}) {
  let response
  const body = conversationId != null ? { message, conversationId } : { message }
  try {
    response = await fetch('/api/travel/chat', {
      method: 'POST',
      headers: authHeaders({
        'Content-Type': 'application/json',
        Accept: 'text/event-stream',
      }),
      body: JSON.stringify(body),
      signal,
    })
  } catch (error) {
    if (error?.name === 'AbortError') throw error
    throw new Error('无法连接后端服务，请确认 travel-server 已在 8080 端口启动')
  }

  if (response.status === 401) {
    handleUnauthorized()
    throw new Error('登录已过期，请重新登录')
  }

  if (!response.ok) {
    const payload = await readJsonSafe(response)
    throw new Error(payload?.message || `对话服务异常（HTTP ${response.status}）`)
  }

  const contentType = response.headers.get('content-type') || ''
  if (!contentType.includes('text/event-stream')) {
    // 参数校验失败等场景下后端返回的是 JSON 而不是 SSE
    const payload = await readJsonSafe(response)
    throw new Error(payload?.message || payload?.error || '对话服务返回了非流式响应')
  }

  if (!response.body) {
    throw new Error('当前浏览器不支持流式响应')
  }

  const reader = response.body.getReader()
  const decoder = new TextDecoder('utf-8')
  let buffer = ''
  let finished = false

  const handleEvent = (rawEvent) => {
    const dataLines = []
    for (const line of rawEvent.split(/\r?\n/)) {
      if (line.startsWith('data:')) {
        dataLines.push(line.slice(5).trimStart())
      }
    }
    if (!dataLines.length) return

    const data = dataLines.join('\n').trim()
    if (!data) return

    let payload
    try {
      payload = JSON.parse(data)
    } catch {
      return
    }

    if (payload.error) {
      throw new Error(payload.error)
    }
    if (payload.type === 'session' && payload.conversationId != null) {
      onSession?.(payload.conversationId)
      return
    }
    if (payload.done) {
      if (payload.conversationId != null) onSession?.(payload.conversationId)
      finished = true
      return
    }
    if (typeof payload.content === 'string' && payload.content) {
      onChunk?.(payload.content)
    }
  }

  try {
    while (!finished) {
      const { value, done } = await reader.read()
      if (done) break

      buffer += decoder.decode(value, { stream: true })

      let boundary
      while ((boundary = buffer.indexOf('\n\n')) !== -1) {
        const rawEvent = buffer.slice(0, boundary)
        buffer = buffer.slice(boundary + 2)
        handleEvent(rawEvent)
        if (finished) break
      }
    }
  } catch (error) {
    if (error?.name === 'AbortError') return
    throw error
  } finally {
    try {
      await reader.cancel()
    } catch {
      // ignore
    }
  }
}

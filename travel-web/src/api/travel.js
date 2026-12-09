const JSON_HEADERS = { 'Content-Type': 'application/json' }

function networkError(error) {
  if (error?.name === 'AbortError') return error
  return new Error('无法连接后端服务，请确认 travel-server 已在 8080 端口启动')
}

async function readJsonSafe(response) {
  try {
    return await response.json()
  } catch {
    return null
  }
}

/**
 * 生成旅行规划
 * POST /api/travel/recommend
 */
export async function requestRecommend({ city, days, budget }) {
  let response
  try {
    response = await fetch('/api/travel/recommend', {
      method: 'POST',
      headers: JSON_HEADERS,
      body: JSON.stringify({ city, days, budget }),
    })
  } catch (error) {
    throw networkError(error)
  }

  const payload = await readJsonSafe(response)
  if (!payload) {
    throw new Error(`后端返回异常（HTTP ${response.status}）`)
  }
  if (payload.success === false) {
    throw new Error(payload.message || payload.error || '生成行程失败，请稍后重试')
  }

  const data = payload.data
  if (!data) {
    throw new Error('后端未返回行程数据')
  }
  if (data.success === false) {
    throw new Error(data.error || 'AI 未能生成有效行程，请重试')
  }
  return data
}

/**
 * AI 流式对话
 * POST /api/travel/chat （text/event-stream）
 * 服务端事件格式：{"type":"chunk","content":"..."} / {"done":true} / {"error":"..."}
 */
export async function streamChat(message, { onChunk, signal } = {}) {
  let response
  try {
    response = await fetch('/api/travel/chat', {
      method: 'POST',
      headers: { ...JSON_HEADERS, Accept: 'text/event-stream' },
      body: JSON.stringify({ message }),
      signal,
    })
  } catch (error) {
    throw networkError(error)
  }

  if (!response.ok) {
    let detail = ''
    try {
      detail = await response.text()
    } catch {
      // ignore
    }
    throw new Error(
      `对话服务异常（HTTP ${response.status}）${detail ? `：${detail.slice(0, 120)}` : ''}`,
    )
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
    if (payload.done) {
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

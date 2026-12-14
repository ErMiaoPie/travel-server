const TOKEN_KEY = 'travel_token'
const NETWORK_ERROR = '无法连接后端服务，请确认 travel-server 已在 8080 端口启动'

export function getToken() {
  try {
    return localStorage.getItem(TOKEN_KEY) || ''
  } catch {
    return ''
  }
}

export function setToken(token) {
  try {
    localStorage.setItem(TOKEN_KEY, token)
  } catch {
    // 隐私模式或存储空间不足时忽略
  }
}

export function clearToken() {
  try {
    localStorage.removeItem(TOKEN_KEY)
  } catch {
    // ignore
  }
}

export function authHeaders(headers = {}) {
  const token = getToken()
  return token ? { ...headers, Authorization: `Bearer ${token}` } : { ...headers }
}

/**
 * 401 时清除本地 token 并跳转登录页，保留当前地址供登录后返回。
 */
export function handleUnauthorized() {
  clearToken()
  const { pathname, search } = window.location
  if (pathname.startsWith('/login') || pathname.startsWith('/register')) return
  window.location.assign(`/login?redirect=${encodeURIComponent(pathname + search)}`)
}

export async function readJsonSafe(response) {
  try {
    return await response.json()
  } catch {
    return null
  }
}

/**
 * 统一 JSON 请求：自动附加 Authorization、解析 Result 包装、抛出可展示的错误文案。
 * 登录/注册传 handle401: false，避免把“用户名或密码错误”误判为登录过期。
 */
export async function requestJson(url, { method = 'GET', body, headers = {}, handle401 = true } = {}) {
  const finalHeaders = body === undefined
    ? { ...headers }
    : { 'Content-Type': 'application/json', ...headers }

  let response
  try {
    response = await fetch(url, {
      method,
      headers: handle401 ? authHeaders(finalHeaders) : finalHeaders,
      body: body === undefined ? undefined : JSON.stringify(body),
    })
  } catch {
    throw new Error(NETWORK_ERROR)
  }

  if (handle401 && response.status === 401) {
    handleUnauthorized()
    throw new Error('登录已过期，请重新登录')
  }

  const payload = await readJsonSafe(response)
  if (!response.ok) {
    throw new Error(payload?.message || `后端返回异常（HTTP ${response.status}）`)
  }
  return payload?.data
}

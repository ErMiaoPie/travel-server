import { requestJson } from './http'

/**
 * 登录
 * POST /api/auth/login
 */
export function login({ username, password }) {
  return requestJson('/api/auth/login', {
    method: 'POST',
    body: { username, password },
    handle401: false,
  })
}

/**
 * 注册（成功后直接返回 JWT，前端可免登录进入）
 * POST /api/auth/register
 */
export function register({ username, password, nickname }) {
  return requestJson('/api/auth/register', {
    method: 'POST',
    body: { username, password, nickname },
    handle401: false,
  })
}

/**
 * 当前登录用户
 * GET /api/users/me
 */
export function fetchCurrentUser() {
  return requestJson('/api/users/me')
}

/**
 * 当前用户统计（足迹数、行程数、等级）
 * GET /api/users/me/stats
 */
export function fetchUserStats() {
  return requestJson('/api/users/me/stats')
}

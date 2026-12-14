import { requestJson } from './http'

/**
 * 我的行程（分页）
 * GET /api/travel/plans?page=&size=
 */
export function fetchPlans({ page = 1, size = 10 } = {}) {
  const query = new URLSearchParams({ page: String(page), size: String(size) })
  return requestJson(`/api/travel/plans?${query.toString()}`)
}

/**
 * 行程详情
 * GET /api/travel/plans/{id}
 */
export function fetchPlan(id) {
  return requestJson(`/api/travel/plans/${encodeURIComponent(id)}`)
}

/**
 * 删除行程（逻辑删除）
 * DELETE /api/travel/plans/{id}
 */
export function deletePlan(id) {
  return requestJson(`/api/travel/plans/${encodeURIComponent(id)}`, { method: 'DELETE' })
}

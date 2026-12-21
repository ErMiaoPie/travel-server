import { requestJson } from './http'

function buildQuery(params) {
  const query = new URLSearchParams()
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') {
      query.set(key, String(value))
    }
  })
  return query.toString()
}

/* ---------------- 用户管理 ---------------- */

/**
 * 管理端用户分页
 * GET /api/admin/users?page=&size=&keyword=&role=&status=
 */
export function fetchAdminUsers({ page = 1, size = 10, keyword, role, status } = {}) {
  const query = buildQuery({ page, size, keyword, role, status })
  return requestJson(`/api/admin/users?${query}`)
}

/**
 * 启用 / 禁用用户
 * PUT /api/admin/users/{id}/status
 */
export function updateAdminUserStatus(id, status) {
  return requestJson(`/api/admin/users/${encodeURIComponent(id)}/status`, {
    method: 'PUT',
    body: { status },
  })
}

/**
 * 调整用户角色
 * PUT /api/admin/users/{id}/role
 */
export function updateAdminUserRole(id, role) {
  return requestJson(`/api/admin/users/${encodeURIComponent(id)}/role`, {
    method: 'PUT',
    body: { role },
  })
}

/* ---------------- 行程管理 ---------------- */

/**
 * 管理端全部行程分页
 * GET /api/admin/plans?page=&size=&keyword=&userId=
 */
export function fetchAdminPlans({ page = 1, size = 10, keyword, userId } = {}) {
  const query = buildQuery({ page, size, keyword, userId })
  return requestJson(`/api/admin/plans?${query}`)
}

/**
 * 管理端行程详情
 * GET /api/admin/plans/{id}
 */
export function fetchAdminPlan(id) {
  return requestJson(`/api/admin/plans/${encodeURIComponent(id)}`)
}

/**
 * 管理端删除行程（逻辑删除）
 * DELETE /api/admin/plans/{id}
 */
export function deleteAdminPlan(id) {
  return requestJson(`/api/admin/plans/${encodeURIComponent(id)}`, { method: 'DELETE' })
}

/* ---------------- 城市管理 ---------------- */

/**
 * 管理端城市分页（包含停用城市）
 * GET /api/admin/cities?page=&size=&keyword=&status=
 */
export function fetchAdminCities({ page = 1, size = 10, keyword, status } = {}) {
  const query = buildQuery({ page, size, keyword, status })
  return requestJson(`/api/admin/cities?${query}`)
}

/**
 * 新增城市
 * POST /api/admin/cities
 */
export function createAdminCity(payload) {
  return requestJson('/api/admin/cities', { method: 'POST', body: payload })
}

/**
 * 修改城市
 * PUT /api/admin/cities/{id}
 */
export function updateAdminCity(id, payload) {
  return requestJson(`/api/admin/cities/${encodeURIComponent(id)}`, {
    method: 'PUT',
    body: payload,
  })
}

/**
 * 删除城市（逻辑删除，后端会清理城市缓存）
 * DELETE /api/admin/cities/{id}
 */
export function deleteAdminCity(id) {
  return requestJson(`/api/admin/cities/${encodeURIComponent(id)}`, { method: 'DELETE' })
}

/* ---------------- 数据看板 ---------------- */

/**
 * 数据看板
 * GET /api/admin/dashboard
 */
export function fetchAdminDashboard() {
  return requestJson('/api/admin/dashboard')
}

import { requestJson } from './http'

/**
 * 我的足迹列表
 * GET /api/users/me/footprints
 */
export function fetchFootprints() {
  return requestJson('/api/users/me/footprints')
}

/**
 * 城市足迹打卡
 * POST /api/users/me/footprints
 */
export function checkInFootprint(cityId) {
  return requestJson('/api/users/me/footprints', {
    method: 'POST',
    body: { cityId },
  })
}

/**
 * 取消城市足迹
 * DELETE /api/users/me/footprints/{cityId}
 */
export function removeFootprint(cityId) {
  return requestJson(`/api/users/me/footprints/${encodeURIComponent(cityId)}`, {
    method: 'DELETE',
  })
}

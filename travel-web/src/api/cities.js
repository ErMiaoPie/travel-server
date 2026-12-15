import { requestJson } from './http'

/**
 * 城市列表
 * GET /api/cities
 */
export function fetchCities() {
  return requestJson('/api/cities')
}

/**
 * 热门城市
 * GET /api/cities/hot
 */
export function fetchHotCities() {
  return requestJson('/api/cities/hot')
}

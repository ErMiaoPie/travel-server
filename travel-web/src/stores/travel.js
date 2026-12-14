import { reactive } from 'vue'

const STORAGE_KEY = 'travel-plan-state-v1'

// 只缓存最近一次填写的城市/预算/天数，用于首页预填；
// 行程内容改为按 planId 从后端读取，不再依赖 sessionStorage。
export const travelState = reactive({
  request: null,
})

try {
  const cached = sessionStorage.getItem(STORAGE_KEY)
  if (cached) {
    const parsed = JSON.parse(cached)
    if (parsed?.request) {
      travelState.request = parsed.request
    }
  }
} catch {
  // 缓存损坏时忽略
}

export function saveTravelRequest(request) {
  travelState.request = request
  try {
    sessionStorage.setItem(STORAGE_KEY, JSON.stringify({ request }))
  } catch {
    // 存储空间不足等场景下忽略
  }
}

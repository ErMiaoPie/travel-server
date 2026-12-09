import { reactive } from 'vue'

const STORAGE_KEY = 'travel-plan-state-v1'

export const travelState = reactive({
  request: null,
  result: null,
})

// 从 sessionStorage 恢复最近一次生成的行程（详情页刷新后仍可查看）
try {
  const cached = sessionStorage.getItem(STORAGE_KEY)
  if (cached) {
    const parsed = JSON.parse(cached)
    if (parsed?.request && parsed?.result) {
      travelState.request = parsed.request
      travelState.result = parsed.result
    }
  }
} catch {
  // 缓存损坏时忽略
}

export function saveTravelPlan(request, result) {
  travelState.request = request
  travelState.result = result
  try {
    sessionStorage.setItem(STORAGE_KEY, JSON.stringify({ request, result }))
  } catch {
    // 存储空间不足等场景下忽略
  }
}

export function hasResult() {
  return Boolean(travelState.result)
}

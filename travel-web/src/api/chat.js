import { requestJson } from './http'

/**
 * 我的对话会话（分页，按最近活跃时间倒序）
 * GET /api/chat/sessions?page=&size=
 */
export function fetchChatSessions({ page = 1, size = 20 } = {}) {
  const query = new URLSearchParams({ page: String(page), size: String(size) })
  return requestJson(`/api/chat/sessions?${query.toString()}`)
}

/**
 * 会话历史消息（时间正序）
 * GET /api/chat/sessions/{id}/messages
 */
export function fetchChatMessages(conversationId) {
  return requestJson(`/api/chat/sessions/${encodeURIComponent(conversationId)}/messages`)
}

/**
 * 删除会话（逻辑删除）
 * DELETE /api/chat/sessions/{id}
 */
export function deleteChatSession(conversationId) {
  return requestJson(`/api/chat/sessions/${encodeURIComponent(conversationId)}`, {
    method: 'DELETE',
  })
}

import { reactive } from 'vue'
import { streamChat } from '../api/travel'

let sequence = 0
let controller = null

const GREETING =
  '嗨，我是你的 AI 旅行助手 ✈️\n\n想去哪座城市、玩几天、预算多少？或者直接问我——路线、美食、住宿、避坑都可以。'

export const chatState = reactive({
  conversationId: null,
  messages: [
    {
      id: ++sequence,
      role: 'assistant',
      content: GREETING,
      streaming: false,
      error: '',
      stopped: false,
    },
  ],
  streaming: false,
})

function addMessage(role, content = '') {
  chatState.messages.push({
    id: ++sequence,
    role,
    content,
    streaming: role === 'assistant',
    error: '',
    stopped: false,
  })
  // 返回数组中的响应式代理对象，后续修改才能触发视图更新
  return chatState.messages[chatState.messages.length - 1]
}

function normalizeRole(role) {
  return String(role || '').toUpperCase() === 'USER' ? 'user' : 'assistant'
}

export async function sendChatMessage(text) {
  if (chatState.streaming) return

  addMessage('user', text)
  const assistant = addMessage('assistant')
  chatState.streaming = true

  const localController = new AbortController()
  controller = localController

  try {
    await streamChat(text, {
      conversationId: chatState.conversationId,
      signal: localController.signal,
      onSession: (conversationId) => {
        if (controller === localController && conversationId != null) {
          chatState.conversationId = conversationId
        }
      },
      onChunk: (chunk) => {
        assistant.content += chunk
      },
    })
    assistant.streaming = false

    if (localController.signal.aborted) {
      assistant.stopped = true
    } else if (!assistant.content) {
      assistant.error = '没有收到回复，请稍后重试'
    }
  } catch (error) {
    assistant.streaming = false
    if (error?.name === 'AbortError' || localController.signal.aborted) {
      assistant.stopped = true
    } else {
      assistant.error = error?.message || '对话失败，请稍后重试'
    }
  } finally {
    if (controller === localController) controller = null
    chatState.streaming = false
  }
}

export function stopChat() {
  controller?.abort()
  controller = null
}

/**
 * 开启新对话：只重置本地状态，旧会话仍保留在服务端历史记录中。
 */
export function clearChat() {
  stopChat()
  chatState.conversationId = null
  chatState.messages.splice(1)
  chatState.streaming = false
}

/**
 * 打开历史会话：用服务端返回的消息替换当前视图，首条保留欢迎语作为界面占位。
 */
export function openConversation(conversationId, historyMessages = []) {
  stopChat()
  chatState.conversationId = conversationId
  chatState.messages.splice(1)
  for (const item of historyMessages) {
    chatState.messages.push({
      id: ++sequence,
      role: normalizeRole(item.role),
      content: item.content || '',
      streaming: false,
      error: '',
      stopped: false,
    })
  }
  chatState.streaming = false
}

export function resetChat() {
  clearChat()
  chatState.messages[0].content = GREETING
}

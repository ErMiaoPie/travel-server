import { reactive } from 'vue'
import { streamChat } from '../api/travel'

let sequence = 0
let controller = null

const GREETING =
  '嗨，我是你的 AI 旅行助手 ✈️\n\n想去哪座城市、玩几天、预算多少？或者直接问我——路线、美食、住宿、避坑都可以。'

export const chatState = reactive({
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

export async function sendChatMessage(text) {
  if (chatState.streaming) return

  addMessage('user', text)
  const assistant = addMessage('assistant')
  chatState.streaming = true

  const localController = new AbortController()
  controller = localController

  try {
    await streamChat(text, {
      signal: localController.signal,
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
}

export function clearChat() {
  stopChat()
  chatState.messages.splice(1)
}

export function resetChat() {
  clearChat()
  chatState.messages[0].content = GREETING
}

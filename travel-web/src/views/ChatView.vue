<script setup>
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { marked } from 'marked'
import DOMPurify from 'dompurify'
import AppIcon from '../components/AppIcon.vue'
import { chatState, clearChat, sendChatMessage, stopChat } from '../stores/chat'

marked.setOptions({ gfm: true, breaks: true })

DOMPurify.addHook('afterSanitizeAttributes', (node) => {
  if (node.tagName === 'A') {
    node.setAttribute('target', '_blank')
    node.setAttribute('rel', 'noopener noreferrer')
  }
})

const QUICK_PROMPTS = [
  '成都三天怎么玩？',
  '预算 5000 元适合去哪儿？',
  '三亚有哪些必吃美食？',
  '一个人旅行要注意什么？',
]

const draft = ref('')
const scrollEl = ref(null)
const inputEl = ref(null)

const sendDisabled = computed(() => !chatState.streaming && !draft.value.trim())

function renderMarkdown(content) {
  if (!content) return ''
  try {
    return DOMPurify.sanitize(marked.parse(content))
  } catch {
    return ''
  }
}

function scrollToBottom() {
  nextTick(() => {
    const element = scrollEl.value
    if (element) element.scrollTop = element.scrollHeight
  })
}

watch(
  () =>
    chatState.messages
      .map(
        (message) =>
          `${(message.content || '').length}:${message.streaming}:${message.error}:${message.stopped}`,
      )
      .join('|'),
  scrollToBottom,
)

onMounted(scrollToBottom)

function autoGrow() {
  const element = inputEl.value
  if (!element) return
  element.style.height = 'auto'
  element.style.height = `${Math.min(element.scrollHeight, 110)}px`
}

function resetInputHeight() {
  nextTick(() => {
    if (inputEl.value) inputEl.value.style.height = 'auto'
  })
}

function handleSend() {
  if (chatState.streaming) return
  const text = draft.value.trim()
  if (!text) return
  draft.value = ''
  sendChatMessage(text)
  resetInputHeight()
  scrollToBottom()
}

function handleAction() {
  if (chatState.streaming) {
    stopChat()
    return
  }
  handleSend()
}

function usePrompt(prompt) {
  if (chatState.streaming) return
  sendChatMessage(prompt)
  scrollToBottom()
}

function onKeydown(event) {
  if (event.key !== 'Enter' || event.shiftKey) return
  // 中文输入法选词时回车不发送
  if (event.isComposing || event.keyCode === 229) return
  event.preventDefault()
  handleSend()
}

function handleClear() {
  clearChat()
}
</script>

<template>
  <div class="page chat-page">
    <header class="chat-head">
      <div class="ai-avatar"><AppIcon name="sparkles" :size="19" /></div>
      <div class="chat-head-text">
        <h1>AI 旅行助手</h1>
        <p><span class="online-dot"></span>在线 · 有问必答</p>
      </div>
      <button
        v-if="chatState.messages.length > 1"
        class="icon-btn"
        aria-label="清空对话"
        @click="handleClear"
      >
        <AppIcon name="trash" :size="18" />
      </button>
      <span v-else class="head-spacer"></span>
    </header>

    <div ref="scrollEl" class="chat-scroll page-scroll">
      <div class="chat-date">今天</div>

      <div
        v-for="(message, index) in chatState.messages"
        :key="message.id"
        class="msg"
        :class="message.role"
      >
        <div v-if="message.role === 'assistant'" class="msg-avatar">
          <AppIcon name="sparkles" :size="15" />
        </div>

        <div class="bubble-wrap">
          <div class="bubble" :class="{ 'bubble-error': message.error }">
            <template v-if="message.role === 'user'">
              <p class="plain">{{ message.content }}</p>
            </template>

            <template v-else>
              <div v-if="message.content" class="md" v-html="renderMarkdown(message.content)"></div>
              <div v-if="message.streaming && !message.content" class="typing">
                <span></span><span></span><span></span>
              </div>
              <p v-if="message.error" class="bubble-error-text">
                <AppIcon name="alert" :size="14" />
                <span>{{ message.error }}</span>
              </p>
              <p v-if="message.stopped" class="bubble-stopped">已停止生成</p>
              <span v-if="message.streaming && message.content" class="caret"></span>
            </template>
          </div>

          <div
            v-if="message.role === 'assistant' && index === 0 && chatState.messages.length === 1"
            class="prompt-block"
          >
            <p class="prompt-title">试试这样问</p>
            <button
              v-for="prompt in QUICK_PROMPTS"
              :key="prompt"
              type="button"
              class="prompt-chip"
              @click="usePrompt(prompt)"
            >
              {{ prompt }}
            </button>
          </div>
        </div>
      </div>
    </div>

    <div class="composer">
      <div class="composer-box">
        <textarea
          ref="inputEl"
          v-model="draft"
          rows="1"
          placeholder="问问路线、美食、住宿、避坑…"
          @input="autoGrow"
          @keydown="onKeydown"
        ></textarea>
        <button
          class="send-btn"
          :class="{
            stop: chatState.streaming,
            disabled: !chatState.streaming && !draft.trim(),
          }"
          :disabled="sendDisabled"
          :aria-label="chatState.streaming ? '停止生成' : '发送'"
          @click="handleAction"
        >
          <AppIcon :name="chatState.streaming ? 'stop' : 'send'" :size="18" />
        </button>
      </div>
      <p class="composer-hint">内容由 AI 生成，仅供参考 · Enter 发送</p>
    </div>
  </div>
</template>

<style scoped>
.chat-page {
  background: linear-gradient(180deg, #edf6f5 0%, var(--bg) 36%);
}

.chat-head {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 18px 18px 12px;
}

.ai-avatar {
  width: 40px;
  height: 40px;
  flex-shrink: 0;
  border-radius: 14px;
  display: grid;
  place-items: center;
  color: #fff;
  background: linear-gradient(145deg, #13a096, #0b7280);
  box-shadow: 0 8px 18px rgba(12, 126, 126, 0.28);
}

.chat-head-text {
  flex: 1;
  min-width: 0;
}

.chat-head-text h1 {
  font-size: 16px;
  font-weight: 700;
}

.chat-head-text p {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 3px;
  font-size: 11px;
  color: var(--ink-3);
}

.online-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #22c55e;
  box-shadow: 0 0 0 3px rgba(34, 197, 94, 0.16);
}

.chat-head .icon-btn {
  background: rgba(255, 255, 255, 0.75);
}

.head-spacer {
  width: 38px;
}

.chat-scroll {
  flex: 1;
  min-height: 0;
  padding: 8px 16px 22px;
}

.chat-date {
  margin: 4px 0 16px;
  text-align: center;
  font-size: 10.5px;
  color: var(--ink-3);
}

.msg {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  margin-bottom: 16px;
}

.msg.user {
  flex-direction: row-reverse;
}

.msg-avatar {
  width: 30px;
  height: 30px;
  flex-shrink: 0;
  margin-top: 2px;
  border-radius: 10px;
  display: grid;
  place-items: center;
  color: #fff;
  background: linear-gradient(145deg, #13a096, #0b7280);
}

.bubble-wrap {
  display: flex;
  flex-direction: column;
  min-width: 0;
  max-width: 82%;
}

.msg.user .bubble-wrap {
  align-items: flex-end;
}

.bubble {
  padding: 11px 14px;
  border-radius: 18px 18px 18px 5px;
  background: var(--surface);
  color: var(--ink);
  font-size: 13.5px;
  line-height: 1.7;
  word-break: break-word;
  box-shadow: 0 4px 14px rgba(16, 43, 52, 0.05);
}

.msg.user .bubble {
  border-radius: 18px 18px 5px 18px;
  color: #fff;
  background: linear-gradient(140deg, #11958d, #0c737f);
  box-shadow: 0 8px 18px rgba(10, 115, 124, 0.22);
}

.plain {
  white-space: pre-wrap;
}

.bubble-error {
  border: 1px solid #f3d2cf;
}

.bubble-error-text {
  display: flex;
  align-items: flex-start;
  gap: 6px;
  margin-top: 8px;
  font-size: 12px;
  line-height: 1.5;
  color: var(--danger);
}

.bubble-error-text :deep(svg) {
  flex-shrink: 0;
  margin-top: 1px;
}

.bubble-stopped {
  margin-top: 8px;
  font-size: 11px;
  color: var(--ink-3);
}

.typing {
  display: inline-flex;
  gap: 4px;
  padding: 4px 2px;
}

.typing span {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #b6c8cc;
  animation: blink 1.2s infinite ease-in-out;
}

.typing span:nth-child(2) {
  animation-delay: 0.18s;
}

.typing span:nth-child(3) {
  animation-delay: 0.36s;
}

@keyframes blink {
  0%,
  80%,
  100% {
    opacity: 0.25;
    transform: translateY(0);
  }
  40% {
    opacity: 1;
    transform: translateY(-2px);
  }
}

.caret {
  display: inline-block;
  width: 6px;
  height: 14px;
  margin-left: 3px;
  vertical-align: -2px;
  border-radius: 2px;
  background: var(--brand);
  animation: caret 1s step-end infinite;
}

@keyframes caret {
  50% {
    opacity: 0;
  }
}

/* Markdown 内容样式 */
.md :deep(p) {
  margin: 0 0 8px;
}

.md :deep(p:last-child) {
  margin-bottom: 0;
}

.md :deep(h1),
.md :deep(h2),
.md :deep(h3),
.md :deep(h4) {
  margin: 12px 0 6px;
  font-size: 14.5px;
  line-height: 1.5;
}

.md :deep(h1:first-child),
.md :deep(h2:first-child),
.md :deep(h3:first-child) {
  margin-top: 0;
}

.md :deep(ul),
.md :deep(ol) {
  margin: 4px 0 8px;
  padding-left: 18px;
}

.md :deep(ul) {
  list-style: disc;
}

.md :deep(ol) {
  list-style: decimal;
}

.md :deep(li) {
  margin: 2px 0;
}

.md :deep(strong) {
  font-weight: 700;
}

.md :deep(code) {
  padding: 1px 5px;
  border-radius: 5px;
  background: #f1f5f6;
  font-size: 12px;
}

.md :deep(pre) {
  margin: 8px 0;
  padding: 10px 12px;
  border-radius: 10px;
  background: #0f2329;
  color: #d8e6e8;
  overflow-x: auto;
  font-size: 12px;
}

.md :deep(pre code) {
  padding: 0;
  background: transparent;
  color: inherit;
}

.md :deep(a) {
  color: var(--brand);
  text-decoration: underline;
}

.md :deep(blockquote) {
  margin: 8px 0;
  padding: 6px 10px;
  border-left: 3px solid var(--brand);
  border-radius: 0 8px 8px 0;
  background: var(--surface-soft);
  color: var(--ink-2);
  font-size: 12.5px;
}

.md :deep(table) {
  width: 100%;
  margin: 8px 0;
  border-collapse: collapse;
  font-size: 12px;
}

.md :deep(th),
.md :deep(td) {
  padding: 4px 6px;
  border: 1px solid var(--line);
  text-align: left;
}

.prompt-block {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 8px;
  margin-top: 10px;
  padding-left: 2px;
}

.prompt-title {
  font-size: 11px;
  color: var(--ink-3);
}

.prompt-chip {
  padding: 7px 12px;
  border-radius: 999px;
  border: 1px solid rgba(15, 143, 138, 0.18);
  background: rgba(255, 255, 255, 0.92);
  color: var(--brand-deep);
  font-size: 12px;
  box-shadow: 0 2px 8px rgba(16, 43, 52, 0.04);
  transition: transform 0.12s ease;
}

.prompt-chip:active {
  transform: scale(0.97);
}

.composer {
  flex-shrink: 0;
  padding: 6px 14px 10px;
  background: linear-gradient(180deg, rgba(243, 246, 247, 0), var(--bg) 30%);
}

.composer-box {
  display: flex;
  align-items: flex-end;
  gap: 8px;
  padding: 7px 7px 7px 15px;
  border-radius: 20px;
  border: 1px solid rgba(226, 235, 238, 0.9);
  background: #fff;
  box-shadow: 0 10px 26px rgba(16, 43, 52, 0.08);
}

.composer-box textarea {
  flex: 1;
  min-width: 0;
  min-height: 24px;
  max-height: 110px;
  padding: 7px 0;
  border: 0;
  outline: none;
  resize: none;
  background: transparent;
  font-size: 14px;
  line-height: 1.5;
}

.composer-box textarea::placeholder {
  color: #a9bac0;
}

.send-btn {
  width: 40px;
  height: 40px;
  flex-shrink: 0;
  border-radius: 14px;
  display: grid;
  place-items: center;
  color: #fff;
  background: linear-gradient(145deg, #12a094, #0b7480);
  box-shadow: 0 6px 14px rgba(12, 126, 126, 0.28);
  transition:
    transform 0.12s ease,
    opacity 0.15s ease,
    background 0.15s ease;
}

.send-btn:active {
  transform: scale(0.93);
}

.send-btn.disabled {
  opacity: 0.4;
  box-shadow: none;
  cursor: default;
}

.send-btn.stop {
  background: #33484f;
  box-shadow: none;
}

.composer-hint {
  margin-top: 7px;
  text-align: center;
  font-size: 10px;
  color: var(--ink-3);
}
</style>

<script setup>
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { marked } from 'marked'
import DOMPurify from 'dompurify'
import AppIcon from '../components/AppIcon.vue'
import { deleteChatSession, fetchChatMessages, fetchChatSessions } from '../api/chat'
import {
  chatState,
  clearChat,
  openConversation,
  sendChatMessage,
  stopChat,
} from '../stores/chat'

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

const SESSION_PAGE_SIZE = 20

const draft = ref('')
const scrollEl = ref(null)
const inputEl = ref(null)

const historyOpen = ref(false)
const sessions = ref([])
const sessionsLoading = ref(false)
const sessionsError = ref('')
const sessionPage = ref(1)
const sessionPages = ref(0)
const sessionTotal = ref(0)
const loadingSessionId = ref(null)
const deletingSessionId = ref(null)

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

function handleNewChat() {
  clearChat()
  scrollToBottom()
}

function formatSessionTime(value) {
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return String(value).slice(0, 16).replace('T', ' ')
  const now = new Date()
  const time = `${String(date.getHours()).padStart(2, '0')}:${String(date.getMinutes()).padStart(2, '0')}`
  const sameDay = (a, b) =>
    a.getFullYear() === b.getFullYear() &&
    a.getMonth() === b.getMonth() &&
    a.getDate() === b.getDate()
  if (sameDay(date, now)) return `今天 ${time}`
  const yesterday = new Date(now)
  yesterday.setDate(now.getDate() - 1)
  if (sameDay(date, yesterday)) return `昨天 ${time}`
  const mm = String(date.getMonth() + 1).padStart(2, '0')
  const dd = String(date.getDate()).padStart(2, '0')
  if (date.getFullYear() === now.getFullYear()) return `${mm}-${dd} ${time}`
  return `${date.getFullYear()}.${mm}.${dd}`
}

async function loadSessions(targetPage = 1, append = false) {
  if (sessionsLoading.value) return
  sessionsLoading.value = true
  sessionsError.value = ''
  try {
    const result = await fetchChatSessions({ page: targetPage, size: SESSION_PAGE_SIZE })
    const records = result?.records || []
    sessions.value = append ? [...sessions.value, ...records] : records
    sessionPage.value = Number(result?.page) || targetPage
    sessionPages.value = Number(result?.pages) || 0
    sessionTotal.value = Number(result?.total) || 0
  } catch (error) {
    sessionsError.value = error?.message || '加载历史会话失败，请稍后重试'
  } finally {
    sessionsLoading.value = false
  }
}

function openHistory() {
  historyOpen.value = true
  loadSessions(1, false)
}

function closeHistory() {
  historyOpen.value = false
}

async function selectSession(session) {
  if (loadingSessionId.value) return
  if (chatState.streaming) stopChat()
  loadingSessionId.value = session.id
  sessionsError.value = ''
  try {
    const messages = await fetchChatMessages(session.id)
    openConversation(session.id, messages || [])
    historyOpen.value = false
    scrollToBottom()
  } catch (error) {
    sessionsError.value = error?.message || '加载历史消息失败，请稍后重试'
  } finally {
    loadingSessionId.value = null
  }
}

async function handleDeleteSession(session) {
  if (deletingSessionId.value) return
  const name = session.title || '未命名对话'
  if (!window.confirm(`确定删除「${name}」吗？删除后不可恢复。`)) return

  if (chatState.streaming && chatState.conversationId === session.id) stopChat()
  deletingSessionId.value = session.id
  sessionsError.value = ''
  try {
    await deleteChatSession(session.id)
    if (chatState.conversationId === session.id) clearChat()
    await loadSessions(1, false)
  } catch (error) {
    sessionsError.value = error?.message || '删除失败，请稍后重试'
  } finally {
    deletingSessionId.value = null
  }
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
      <div class="head-actions">
        <button class="icon-btn" aria-label="历史会话" @click="openHistory">
          <AppIcon name="history" :size="18" />
        </button>
        <button
          v-if="chatState.messages.length > 1 || chatState.conversationId"
          class="icon-btn"
          aria-label="开启新对话"
          @click="handleNewChat"
        >
          <AppIcon name="plus" :size="18" />
        </button>
      </div>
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

    <Transition name="fade">
      <div v-if="historyOpen" class="history-mask" @click.self="closeHistory">
        <aside class="history-panel">
          <header class="history-head">
            <div>
              <h2>历史会话</h2>
              <p>{{ sessionTotal ? `共 ${sessionTotal} 个会话` : '和 AI 的对话记录' }}</p>
            </div>
            <button class="icon-btn history-close" aria-label="关闭" @click="closeHistory">
              <AppIcon name="close" :size="18" />
            </button>
          </header>

          <p v-if="sessionsError" class="history-error">
            <AppIcon name="alert" :size="14" />
            <span>{{ sessionsError }}</span>
          </p>

          <div class="history-list page-scroll">
            <div v-if="sessionsLoading && !sessions.length" class="history-state">
              正在加载会话…
            </div>
            <div v-else-if="!sessions.length" class="history-state history-empty">
              <span class="history-empty-icon"><AppIcon name="chat" :size="22" /></span>
              <p>还没有历史会话，发一条消息试试吧</p>
            </div>
            <template v-else>
              <article
                v-for="session in sessions"
                :key="session.id"
                class="history-item"
                :class="{ active: session.id === chatState.conversationId }"
                role="button"
                tabindex="0"
                @click="selectSession(session)"
                @keydown.enter.self="selectSession(session)"
              >
                <div class="history-item-main">
                  <h3>{{ session.title || '未命名对话' }}</h3>
                  <p>{{ formatSessionTime(session.updatedAt) }}</p>
                </div>
                <span v-if="loadingSessionId === session.id" class="history-loading">
                  加载中…
                </span>
                <button
                  class="history-delete"
                  type="button"
                  aria-label="删除会话"
                  :disabled="deletingSessionId === session.id"
                  @click.stop="handleDeleteSession(session)"
                >
                  <AppIcon name="trash" :size="15" />
                </button>
              </article>
              <button
                v-if="sessionPage < sessionPages"
                class="history-more"
                type="button"
                :disabled="sessionsLoading"
                @click="loadSessions(sessionPage + 1, true)"
              >
                {{ sessionsLoading ? '加载中…' : '加载更多' }}
              </button>
            </template>
          </div>
        </aside>
      </div>
    </Transition>
  </div>
</template>

<style scoped>
.chat-page {
  position: relative;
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

.head-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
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

/* 历史会话抽屉 */
.history-mask {
  position: absolute;
  inset: 0;
  z-index: 30;
  display: flex;
  justify-content: flex-end;
  background: rgba(16, 32, 39, 0.32);
  backdrop-filter: blur(2px);
}

.history-panel {
  width: 84%;
  max-width: 340px;
  height: 100%;
  display: flex;
  flex-direction: column;
  background: var(--bg);
  box-shadow: -16px 0 40px rgba(13, 42, 50, 0.18);
  animation: history-slide-in 0.2s ease;
}

@keyframes history-slide-in {
  from {
    transform: translateX(24px);
    opacity: 0.6;
  }
  to {
    transform: translateX(0);
    opacity: 1;
  }
}

.history-head {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 20px 16px 14px 18px;
}

.history-head h2 {
  font-size: 17px;
  font-weight: 800;
}

.history-head p {
  margin-top: 4px;
  font-size: 11px;
  color: var(--ink-3);
}

.history-close {
  background: var(--surface);
  box-shadow: var(--shadow-card);
}

.history-error {
  display: flex;
  align-items: flex-start;
  gap: 6px;
  margin: 0 14px 10px;
  padding: 9px 11px;
  border-radius: 12px;
  background: var(--danger-soft);
  color: var(--danger);
  font-size: 12px;
  line-height: 1.5;
}

.history-error :deep(svg) {
  flex-shrink: 0;
  margin-top: 1px;
}

.history-list {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 4px 14px 18px;
}

.history-state {
  margin-top: 28px;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  text-align: center;
  font-size: 12px;
  color: var(--ink-3);
}

.history-empty-icon {
  width: 50px;
  height: 50px;
  border-radius: 17px;
  display: grid;
  place-items: center;
  background: var(--brand-soft);
  color: var(--brand-deep);
}

.history-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 12px 10px 12px 14px;
  border-radius: 16px;
  border: 1px solid transparent;
  background: var(--surface);
  box-shadow: var(--shadow-card);
  cursor: pointer;
  outline: none;
  transition: border-color 0.15s ease;
}

.history-item.active {
  border-color: rgba(15, 143, 138, 0.35);
  background: #f7fcfb;
}

.history-item:focus-visible {
  box-shadow:
    0 0 0 2px rgba(15, 143, 138, 0.45),
    var(--shadow-card);
}

.history-item-main {
  flex: 1;
  min-width: 0;
}

.history-item-main h3 {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13.5px;
  font-weight: 600;
  color: var(--ink);
}

.history-item-main p {
  margin-top: 4px;
  font-size: 10.5px;
  color: var(--ink-3);
}

.history-loading {
  flex-shrink: 0;
  font-size: 10.5px;
  color: var(--brand-deep);
}

.history-delete {
  width: 30px;
  height: 30px;
  flex-shrink: 0;
  border-radius: 10px;
  display: grid;
  place-items: center;
  color: var(--ink-3);
  background: var(--surface-soft);
  transition:
    background 0.15s ease,
    color 0.15s ease;
}

.history-delete:active {
  background: var(--danger-soft);
  color: var(--danger);
}

.history-delete:disabled {
  opacity: 0.5;
}

.history-more {
  margin: 4px auto 0;
  padding: 8px 16px;
  border-radius: 999px;
  background: var(--surface);
  color: var(--brand-deep);
  font-size: 12px;
  box-shadow: var(--shadow-card);
}

.history-more:disabled {
  opacity: 0.5;
}
</style>

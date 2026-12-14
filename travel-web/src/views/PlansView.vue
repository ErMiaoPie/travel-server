<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import { deletePlan, fetchPlans } from '../api/plans'

const router = useRouter()
const PAGE_SIZE = 10

const page = ref(1)
const loading = ref(true)
const deletingId = ref(null)
const errorMessage = ref('')
const data = ref({ page: 1, size: PAGE_SIZE, total: 0, pages: 0, records: [] })

const records = computed(() => data.value.records || [])
const total = computed(() => Number(data.value.total) || 0)
const pages = computed(() => Number(data.value.pages) || 0)

const moneyFormatter = new Intl.NumberFormat('zh-CN', { maximumFractionDigits: 0 })

function formatMoney(value) {
  const number = Number(value)
  return Number.isFinite(number) ? moneyFormatter.format(Math.round(number)) : '0'
}

function formatDate(value) {
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return String(value).slice(0, 10)
  const mm = String(date.getMonth() + 1).padStart(2, '0')
  const dd = String(date.getDate()).padStart(2, '0')
  return `${date.getFullYear()}.${mm}.${dd}`
}

async function loadPlans(targetPage = page.value) {
  loading.value = true
  errorMessage.value = ''
  try {
    const result = await fetchPlans({ page: targetPage, size: PAGE_SIZE })
    if (result) {
      data.value = result
      page.value = Number(result.page) || targetPage
    }
  } catch (error) {
    errorMessage.value = error?.message || '加载行程列表失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

function openPlan(plan) {
  router.push({ name: 'detail', query: { id: plan.id } })
}

async function handleDelete(plan) {
  if (deletingId.value) return
  const name = plan.title || `${plan.city}${plan.days}日游`
  if (!window.confirm(`确定删除「${name}」吗？删除后不可恢复。`)) return

  deletingId.value = plan.id
  errorMessage.value = ''
  try {
    await deletePlan(plan.id)
    // 删除的是当前页最后一条时回退一页，避免出现空页
    const nextPage = records.value.length === 1 && page.value > 1 ? page.value - 1 : page.value
    await loadPlans(nextPage)
  } catch (error) {
    errorMessage.value = error?.message || '删除失败，请稍后重试'
  } finally {
    deletingId.value = null
  }
}

onMounted(() => loadPlans(1))
</script>

<template>
  <div class="page page-scroll plans-page">
    <header class="plans-head">
      <div class="plans-head-text">
        <p class="plans-eyebrow">MY JOURNEYS</p>
        <h1>我的行程</h1>
        <p class="plans-sub">
          {{ total ? `共保存 ${total} 份行程` : 'AI 生成的旅程会自动保存在这里' }}
        </p>
      </div>
      <RouterLink class="plans-new" to="/" aria-label="生成新行程">
        <AppIcon name="plus" :size="18" />
      </RouterLink>
    </header>

    <p v-if="errorMessage" class="plans-error">
      <AppIcon name="alert" :size="16" />
      <span>{{ errorMessage }}</span>
    </p>

    <div v-if="loading && !records.length" class="plans-state">
      <AppIcon name="compass" :size="34" />
      <p>正在加载你的行程…</p>
    </div>

    <div v-else-if="!records.length" class="plans-state plans-empty">
      <span class="empty-icon"><AppIcon name="map-pin" :size="30" /></span>
      <h2>还没有保存的行程</h2>
      <p>去首页选择目的地，让 AI 为你规划第一段旅程。</p>
      <RouterLink class="btn-primary" to="/">去生成行程</RouterLink>
    </div>

    <section v-else class="plans-list">
      <article
        v-for="plan in records"
        :key="plan.id"
        class="plan-item"
        role="button"
        tabindex="0"
        @click="openPlan(plan)"
        @keydown.enter.self="openPlan(plan)"
      >
        <div class="plan-item-main">
          <div class="plan-item-head">
            <h2 class="plan-item-title">{{ plan.title || `${plan.city}${plan.days}日游` }}</h2>
            <span class="plan-status" :class="{ archived: plan.status !== 'ACTIVE' }">
              {{ plan.status === 'ACTIVE' ? '正常' : '已归档' }}
            </span>
          </div>
          <div class="plan-item-meta">
            <span><AppIcon name="map-pin" :size="13" />{{ plan.city }}</span>
            <span><AppIcon name="calendar" :size="13" />{{ plan.days }} 天</span>
            <span><AppIcon name="wallet" :size="13" />¥{{ formatMoney(plan.budget) }}</span>
          </div>
          <p class="plan-item-date">保存于 {{ formatDate(plan.createdAt) }}</p>
        </div>
        <button
          class="plan-delete"
          type="button"
          aria-label="删除行程"
          :disabled="deletingId === plan.id"
          @click.stop="handleDelete(plan)"
        >
          <AppIcon name="trash" :size="17" />
        </button>
        <AppIcon name="chevron-right" :size="16" class="plan-arrow" />
      </article>
    </section>

    <div v-if="pages > 1" class="plans-pager">
      <button type="button" :disabled="page <= 1 || loading" @click="loadPlans(page - 1)">
        上一页
      </button>
      <span>{{ page }} / {{ pages }}</span>
      <button type="button" :disabled="page >= pages || loading" @click="loadPlans(page + 1)">
        下一页
      </button>
    </div>

    <p v-if="loading && records.length" class="plans-loading-tip">加载中…</p>
  </div>
</template>

<style scoped>
.plans-page {
  padding-bottom: 24px;
  background: linear-gradient(180deg, #eaf5f3 0%, var(--bg) 30%);
}

.plans-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding: 26px 22px 18px;
}

.plans-eyebrow {
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 2.2px;
  color: var(--brand);
}

.plans-head h1 {
  margin-top: 6px;
  font-size: 26px;
  font-weight: 800;
  letter-spacing: 0.5px;
}

.plans-sub {
  margin-top: 7px;
  font-size: 12px;
  color: var(--ink-3);
}

.plans-new {
  width: 42px;
  height: 42px;
  flex-shrink: 0;
  border-radius: 15px;
  display: grid;
  place-items: center;
  background: var(--surface);
  color: var(--brand-deep);
  box-shadow: var(--shadow-card);
}

.plans-new:active {
  background: var(--brand-soft);
}

.plans-error {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  margin: 0 18px 12px;
  padding: 11px 13px;
  border-radius: 14px;
  background: var(--danger-soft);
  color: var(--danger);
  font-size: 12.5px;
  line-height: 1.5;
}

.plans-error :deep(svg) {
  flex-shrink: 0;
  margin-top: 1px;
}

.plans-state {
  margin: 16px 18px;
  padding: 42px 24px;
  border-radius: var(--radius-lg);
  background: var(--surface);
  box-shadow: var(--shadow-card);
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  text-align: center;
  color: var(--ink-3);
}

.plans-state p {
  font-size: 12.5px;
  line-height: 1.6;
}

.plans-empty h2 {
  font-size: 16px;
  color: var(--ink);
}

.empty-icon {
  width: 58px;
  height: 58px;
  border-radius: 20px;
  display: grid;
  place-items: center;
  background: var(--brand-soft);
  color: var(--brand-deep);
}

.plans-empty .btn-primary {
  max-width: 220px;
  margin-top: 8px;
}

.plans-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 0 18px;
}

.plan-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 16px 13px 14px 16px;
  border-radius: 20px;
  background: var(--surface);
  box-shadow: var(--shadow-card);
  cursor: pointer;
  outline: none;
  transition: transform 0.15s ease;
}

.plan-item:active {
  transform: scale(0.99);
}

.plan-item:focus-visible {
  box-shadow:
    0 0 0 2px rgba(15, 143, 138, 0.45),
    var(--shadow-card);
}

.plan-item-main {
  flex: 1;
  min-width: 0;
}

.plan-item-head {
  display: flex;
  align-items: center;
  gap: 8px;
}

.plan-item-title {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 15.5px;
  font-weight: 700;
}

.plan-status {
  flex-shrink: 0;
  padding: 2px 8px;
  border-radius: 999px;
  background: var(--brand-soft);
  color: var(--brand-deep);
  font-size: 10px;
  font-weight: 600;
}

.plan-status.archived {
  background: var(--surface-soft);
  color: var(--ink-3);
}

.plan-item-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 12px;
  margin-top: 9px;
  font-size: 11.5px;
  color: var(--ink-2);
}

.plan-item-meta span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.plan-item-meta :deep(svg) {
  color: var(--ink-3);
}

.plan-item-date {
  margin-top: 8px;
  font-size: 10.5px;
  color: var(--ink-3);
}

.plan-delete {
  width: 34px;
  height: 34px;
  flex-shrink: 0;
  border-radius: 11px;
  display: grid;
  place-items: center;
  color: var(--ink-3);
  background: var(--surface-soft);
  transition:
    background 0.15s ease,
    color 0.15s ease;
}

.plan-delete:active {
  background: var(--danger-soft);
  color: var(--danger);
}

.plan-delete:disabled {
  opacity: 0.5;
}

.plan-arrow {
  flex-shrink: 0;
  color: #c3d0d5;
}

.plans-pager {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 16px;
  padding: 20px 18px 6px;
  font-size: 12px;
  color: var(--ink-3);
}

.plans-pager button {
  padding: 8px 14px;
  border-radius: 999px;
  background: var(--surface);
  color: var(--ink-2);
  font-size: 12px;
  box-shadow: var(--shadow-card);
}

.plans-pager button:disabled {
  opacity: 0.45;
  box-shadow: none;
}

.plans-loading-tip {
  padding: 12px;
  text-align: center;
  font-size: 11px;
  color: var(--ink-3);
}
</style>

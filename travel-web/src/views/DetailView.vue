<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import { deletePlan, fetchPlan } from '../api/plans'

const route = useRoute()
const router = useRouter()

const detail = ref(null)
const loading = ref(true)
const deleting = ref(false)
const loadError = ref('')

const plan = computed(() => detail.value?.content || {})
const request = computed(() => ({
  city: detail.value?.city,
  days: detail.value?.days,
  budget: detail.value?.budget,
}))

async function loadPlan() {
  const rawId = Array.isArray(route.query.id) ? route.query.id[0] : route.query.id
  const id = Number(rawId)
  if (!Number.isFinite(id) || id <= 0) {
    loading.value = false
    loadError.value = '行程不存在'
    return
  }

  loading.value = true
  loadError.value = ''
  detail.value = null
  try {
    detail.value = await fetchPlan(id)
    activeDayIndex.value = 0
  } catch (error) {
    loadError.value = error?.message || '加载行程失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

async function handleDelete() {
  if (!detail.value?.id || deleting.value) return
  if (!window.confirm('确定删除这份行程吗？删除后不可恢复。')) return

  deleting.value = true
  loadError.value = ''
  try {
    await deletePlan(detail.value.id)
    router.replace({ name: 'plans' })
  } catch (error) {
    loadError.value = error?.message || '删除失败，请稍后重试'
  } finally {
    deleting.value = false
  }
}

function goBack() {
  if (window.history.length > 1) {
    router.back()
  } else {
    router.push({ name: 'plans' })
  }
}

const itineraryDays = computed(() => {
  const list = plan.value.dailyItinerary
  return Array.isArray(list) ? list.filter(Boolean) : []
})

const activeDayIndex = ref(0)
const activeDay = computed(() => itineraryDays.value[activeDayIndex.value] || null)

const TIMESLOTS = [
  { key: 'morning', label: '上午', emoji: '🌅', tone: 'morning' },
  { key: 'afternoon', label: '下午', emoji: '☀️', tone: 'afternoon' },
  { key: 'evening', label: '晚上', emoji: '🌙', tone: 'evening' },
]

const moneyFormatter = new Intl.NumberFormat('zh-CN', { maximumFractionDigits: 0 })

function formatMoney(value) {
  const number = Number(value)
  return Number.isFinite(number) ? moneyFormatter.format(Math.round(number)) : '0'
}

function formatDateShort(value, full = false) {
  if (!value) return ''
  const text = String(value).trim()
  const match = text.match(/(\d{4})[-/.年](\d{1,2})[-/.月](\d{1,2})/)
  if (!match) return text.slice(0, 10)
  const [, year, month, day] = match
  const mm = month.padStart(2, '0')
  const dd = day.padStart(2, '0')
  return full ? `${year}.${mm}.${dd}` : `${mm}.${dd}`
}

const totalBudget = computed(() => {
  const value = Number(request.value.budget ?? plan.value.totalBudget)
  return Number.isFinite(value) ? value : 0
})

const dayCount = computed(() => {
  const value = Number(request.value.days ?? plan.value.days ?? itineraryDays.value.length)
  return Number.isFinite(value) ? value : 0
})

const perDayBudget = computed(() => (dayCount.value > 0 ? totalBudget.value / dayCount.value : 0))

const dateRange = computed(() => {
  const dates = itineraryDays.value
    .map((day) => day?.date)
    .filter((date) => typeof date === 'string' && date.trim())
  if (!dates.length) return ''
  const first = formatDateShort(dates[0], true)
  const last = formatDateShort(dates[dates.length - 1], true)
  return first === last ? first : `${first} — ${last}`
})

const TONES = {
  accommodation: '#0ea5a4',
  food: '#f97316',
  transportation: '#3b82f6',
  tickets: '#8b5cf6',
  other: '#94a3b8',
}

const categories = computed(() => {
  const breakdown = plan.value.budgetBreakdown || {}
  const labels = [
    { key: 'accommodation', label: '住宿', emoji: '🛏️' },
    { key: 'food', label: '餐饮', emoji: '🍜' },
    { key: 'transportation', label: '交通', emoji: '🚇' },
    { key: 'tickets', label: '门票', emoji: '🎫' },
    { key: 'other', label: '其他', emoji: '🧳' },
  ]
  return labels.map((item) => {
    const value = Number(breakdown[item.key]) || 0
    return {
      ...item,
      value,
      color: TONES[item.key],
      percent: totalBudget.value > 0 ? Math.round((value / totalBudget.value) * 100) : 0,
      width: totalBudget.value > 0 ? Math.min(100, (value / totalBudget.value) * 100) : 0,
    }
  })
})

const breakdownSum = computed(() => categories.value.reduce((sum, item) => sum + item.value, 0))

const budgetDiff = computed(() => totalBudget.value - breakdownSum.value)

const budgetFootnote = computed(() => {
  if (breakdownSum.value <= 0) return ''
  const sum = `分项合计 ¥${formatMoney(breakdownSum.value)}`
  if (budgetDiff.value > 1) {
    return `${sum}，剩余 ¥${formatMoney(budgetDiff.value)} 可作为机动预算`
  }
  if (budgetDiff.value < -1) {
    return `${sum}，超出总预算 ¥${formatMoney(Math.abs(budgetDiff.value))}`
  }
  return `${sum}，与总预算基本一致`
})

const tips = computed(() =>
  Array.isArray(plan.value.tips) ? plan.value.tips.filter((item) => item && String(item).trim()) : [],
)

const warnings = computed(() =>
  Array.isArray(plan.value.warnings)
    ? plan.value.warnings.filter((item) => item && String(item).trim())
    : [],
)

const cityName = computed(() => request.value.city || plan.value.city || '目的地')

watch(() => route.query.id, loadPlan, { immediate: true })
</script>

<template>
  <div class="page page-scroll detail-page">
    <header class="detail-head">
      <button class="icon-btn" aria-label="返回" @click="goBack">
        <AppIcon name="arrow-left" :size="19" />
      </button>
      <span class="detail-head-title">{{ detail?.title || '行程详情' }}</span>
      <span class="head-spacer"></span>
    </header>

    <div v-if="loading" class="detail-state">
      <AppIcon name="compass" :size="34" />
      <p>正在加载行程…</p>
    </div>

    <div v-else-if="loadError && !detail" class="detail-state detail-error">
      <AppIcon name="alert" :size="34" />
      <h2>行程加载失败</h2>
      <p>{{ loadError }}</p>
      <div class="detail-state-actions">
        <button class="btn-outline" type="button" @click="loadPlan">重新加载</button>
        <button class="btn-outline" type="button" @click="router.push('/plans')">返回我的行程</button>
      </div>
    </div>

    <div v-else class="detail-content">
      <p v-if="loadError" class="detail-inline-error">{{ loadError }}</p>
      <section class="trip-hero">
        <div class="trip-top">
          <span class="trip-badge">
            <AppIcon name="sparkles" :size="13" />
            AI 定制行程
          </span>
          <span v-if="dateRange" class="trip-date">{{ dateRange }}</span>
        </div>
        <h1 class="trip-city">{{ cityName }}</h1>
        <p class="trip-sub">{{ dayCount }} 天 · 为你量身定制的旅行方案</p>
        <div class="trip-stats">
          <div class="trip-stat">
            <strong>{{ dayCount }} 天</strong>
            <span>行程天数</span>
          </div>
          <span class="trip-stat-divider"></span>
          <div class="trip-stat">
            <strong>¥{{ formatMoney(totalBudget) }}</strong>
            <span>总预算</span>
          </div>
          <span class="trip-stat-divider"></span>
          <div class="trip-stat">
            <strong>¥{{ formatMoney(perDayBudget) }}</strong>
            <span>日均预算</span>
          </div>
        </div>
      </section>

      <section class="section-card">
        <div class="section-head">
          <h2 class="section-title">
            <span class="icon-tint"><AppIcon name="wallet" :size="16" /></span>
            预算构成
          </h2>
          <span class="section-sub">共 {{ categories.filter((item) => item.value > 0).length }} 类</span>
        </div>

        <div class="budget-total">
          <span class="currency">¥</span>
          <span class="amount">{{ formatMoney(totalBudget) }}</span>
          <span class="unit">总预算</span>
        </div>

        <div class="budget-bar" aria-hidden="true">
          <span
            v-for="item in categories"
            v-show="item.value > 0"
            :key="item.key"
            class="budget-seg"
            :style="{ width: `${item.width}%`, background: item.color }"
          ></span>
        </div>

        <div class="budget-list">
          <div v-for="item in categories" :key="item.key" class="budget-row">
            <span class="budget-dot" :style="{ background: item.color }"></span>
            <span class="budget-name">{{ item.emoji }} {{ item.label }}</span>
            <span class="budget-track">
              <span
                class="budget-fill"
                :style="{ width: `${item.width}%`, background: item.color }"
              ></span>
            </span>
            <span class="budget-amount">
              ¥{{ formatMoney(item.value) }}<small>{{ item.percent }}%</small>
            </span>
          </div>
        </div>

        <p v-if="budgetFootnote" class="budget-footnote">{{ budgetFootnote }}</p>
      </section>

      <section v-if="itineraryDays.length" class="section-card">
        <div class="section-head">
          <h2 class="section-title">
            <span class="icon-tint"><AppIcon name="calendar" :size="16" /></span>
            每日行程
          </h2>
          <span class="section-sub">{{ activeDayIndex + 1 }} / {{ itineraryDays.length }} 天</span>
        </div>

        <div class="day-tabs">
          <button
            v-for="(day, index) in itineraryDays"
            :key="index"
            type="button"
            class="day-tab"
            :class="{ active: activeDayIndex === index }"
            @click="activeDayIndex = index"
          >
            <span class="day-tab-main">第 {{ day.day || index + 1 }} 天</span>
            <span v-if="day.date" class="day-tab-date">{{ formatDateShort(day.date) }}</span>
          </button>
        </div>

        <div v-if="activeDay" class="timeline">
          <div v-for="(slot, index) in TIMESLOTS" :key="slot.key" class="slot">
            <div class="slot-rail">
              <span class="slot-symbol" :class="slot.tone">{{ slot.emoji }}</span>
              <span v-if="index < TIMESLOTS.length - 1" class="slot-line"></span>
            </div>

            <div class="slot-body">
              <div class="slot-head">
                <span class="slot-label">{{ slot.label }}</span>
                <span v-if="activeDay[slot.key]?.duration" class="slot-duration">
                  {{ activeDay[slot.key].duration }}
                </span>
              </div>

              <template v-if="activeDay[slot.key]?.spot">
                <h3 class="slot-spot">{{ activeDay[slot.key].spot }}</h3>
                <p v-if="activeDay[slot.key].description" class="slot-desc">
                  {{ activeDay[slot.key].description }}
                </p>
                <div
                  v-if="activeDay[slot.key].transportation || activeDay[slot.key].ticket"
                  class="slot-tags"
                >
                  <span v-if="activeDay[slot.key].transportation" class="slot-tag transit">
                    <AppIcon name="transit" :size="13" />
                    {{ activeDay[slot.key].transportation }}
                  </span>
                  <span v-if="activeDay[slot.key].ticket" class="slot-tag ticket">
                    <AppIcon name="ticket" :size="13" />
                    {{ activeDay[slot.key].ticket }}
                  </span>
                </div>
              </template>
              <template v-else>
                <h3 class="slot-spot muted">自由活动</h3>
                <p class="slot-desc">这个时段没有固定安排，可以自由探索或好好休息。</p>
              </template>
            </div>
          </div>
        </div>
      </section>

      <section v-else class="section-card empty-card">
        <AppIcon name="compass" :size="34" />
        <h3>暂时没有生成每日行程</h3>
        <p>AI 给出的结果不完整，可以回到主页重新规划一次。</p>
      </section>

      <section v-if="tips.length" class="section-card">
        <div class="section-head">
          <h2 class="section-title">
            <span class="icon-tint"><AppIcon name="bulb" :size="16" /></span>
            旅行小贴士
          </h2>
        </div>
        <div class="tips-list">
          <div v-for="(tip, index) in tips" :key="index" class="tip-item">
            <span class="tip-bullet">{{ index + 1 }}</span>
            <span>{{ tip }}</span>
          </div>
        </div>
      </section>

      <section v-if="warnings.length" class="section-card">
        <div class="section-head">
          <h2 class="section-title">
            <span class="icon-tint warn"><AppIcon name="alert" :size="16" /></span>
            注意事项
          </h2>
        </div>
        <div class="tips-list warn-list">
          <div v-for="(warning, index) in warnings" :key="index" class="tip-item">
            <span class="tip-bullet">!</span>
            <span>{{ warning }}</span>
          </div>
        </div>
      </section>

      <div class="detail-actions">
        <button class="btn-outline" @click="router.push('/')">重新规划一段旅程</button>
        <button class="btn-outline danger" type="button" :disabled="deleting" @click="handleDelete">
          {{ deleting ? '删除中…' : '删除这份行程' }}
        </button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.detail-page {
  position: relative;
  background: var(--bg);
}

.detail-head {
  position: sticky;
  top: 0;
  z-index: 20;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px 18px 12px;
  background: linear-gradient(180deg, rgba(243, 246, 247, 0.97), rgba(243, 246, 247, 0.82));
  backdrop-filter: blur(12px);
  -webkit-backdrop-filter: blur(12px);
}

.detail-head-title {
  max-width: 240px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 15px;
  font-weight: 700;
}

.head-spacer {
  width: 38px;
}

.detail-state {
  margin: 24px 18px;
  padding: 48px 24px;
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

.detail-state h2 {
  font-size: 16px;
  color: var(--ink);
}

.detail-state p {
  font-size: 12.5px;
  line-height: 1.6;
}

.detail-state-actions {
  display: flex;
  flex-direction: column;
  gap: 10px;
  width: 100%;
  margin-top: 8px;
}

.detail-state-actions .btn-outline {
  max-width: 240px;
  margin: 0 auto;
}

.detail-inline-error {
  margin: 12px 18px 0;
  padding: 10px 13px;
  border-radius: 13px;
  background: var(--danger-soft);
  color: var(--danger);
  font-size: 12.5px;
  line-height: 1.5;
}

.detail-content {
  padding: 4px 0 34px;
}

.trip-hero {
  position: relative;
  margin: 4px 18px 16px;
  padding: 22px 20px 18px;
  border-radius: 26px;
  color: #fff;
  background: linear-gradient(150deg, #149d93 0%, #0d7f87 52%, #0b6277 100%);
  overflow: hidden;
  box-shadow: 0 18px 36px rgba(11, 110, 116, 0.26);
}

.trip-hero::before {
  content: "";
  position: absolute;
  right: -46px;
  top: -60px;
  width: 190px;
  height: 190px;
  border-radius: 50%;
  background: radial-gradient(
    circle at 40% 40%,
    rgba(255, 255, 255, 0.32),
    rgba(255, 255, 255, 0) 70%
  );
}

.trip-hero::after {
  content: "";
  position: absolute;
  left: -30px;
  bottom: -70px;
  width: 150px;
  height: 150px;
  border-radius: 50%;
  background: radial-gradient(
    circle at 50% 50%,
    rgba(255, 203, 147, 0.3),
    rgba(255, 203, 147, 0) 70%
  );
}

.trip-top {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 16px;
}

.trip-badge {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 5px 10px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.16);
  border: 1px solid rgba(255, 255, 255, 0.18);
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.4px;
}

.trip-date {
  font-size: 11.5px;
  color: rgba(255, 255, 255, 0.72);
}

.trip-city {
  position: relative;
  font-size: 30px;
  font-weight: 800;
  letter-spacing: 1px;
}

.trip-sub {
  position: relative;
  margin-top: 6px;
  font-size: 13px;
  color: rgba(255, 255, 255, 0.78);
}

.trip-stats {
  position: relative;
  display: flex;
  align-items: center;
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px solid rgba(255, 255, 255, 0.16);
}

.trip-stat {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 3px;
  padding-left: 14px;
  min-width: 0;
}

.trip-stat:first-child {
  padding-left: 0;
}

.trip-stat strong {
  font-size: 15px;
  font-weight: 700;
  white-space: nowrap;
}

.trip-stat span {
  font-size: 10.5px;
  color: rgba(255, 255, 255, 0.62);
}

.trip-stat-divider {
  width: 1px;
  height: 26px;
  background: rgba(255, 255, 255, 0.16);
}

.budget-total {
  display: flex;
  align-items: baseline;
  gap: 6px;
  margin-bottom: 14px;
}

.budget-total .currency {
  font-size: 15px;
  font-weight: 600;
  color: var(--ink-2);
}

.budget-total .amount {
  font-size: 30px;
  font-weight: 800;
  letter-spacing: 0.5px;
  font-variant-numeric: tabular-nums;
}

.budget-total .unit {
  font-size: 12px;
  color: var(--ink-3);
}

.budget-bar {
  display: flex;
  height: 10px;
  margin-bottom: 14px;
  border-radius: 999px;
  overflow: hidden;
  background: var(--surface-soft);
}

.budget-seg {
  height: 100%;
  transition: width 0.5s ease;
}

.budget-seg + .budget-seg {
  box-shadow: -2px 0 0 #fff;
}

.budget-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 0;
}

.budget-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  flex-shrink: 0;
}

.budget-name {
  width: 72px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  color: var(--ink-2);
}

.budget-track {
  flex: 1;
  height: 6px;
  border-radius: 999px;
  background: var(--surface-soft);
  overflow: hidden;
}

.budget-fill {
  display: block;
  height: 100%;
  border-radius: 999px;
  transition: width 0.5s ease;
}

.budget-amount {
  width: 78px;
  flex-shrink: 0;
  text-align: right;
  font-size: 13px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

.budget-amount small {
  margin-left: 3px;
  font-size: 10px;
  font-weight: 400;
  color: var(--ink-3);
}

.budget-footnote {
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px dashed var(--line);
  font-size: 11.5px;
  color: var(--ink-3);
  line-height: 1.6;
}

.day-tabs {
  display: flex;
  gap: 8px;
  margin-bottom: 6px;
  padding-bottom: 4px;
  overflow-x: auto;
  scrollbar-width: none;
}

.day-tabs::-webkit-scrollbar {
  display: none;
}

.day-tab {
  flex: 0 0 auto;
  min-width: 64px;
  padding: 8px 10px 7px;
  border-radius: 13px;
  border: 1.5px solid transparent;
  background: var(--surface-soft);
  color: var(--ink-2);
  text-align: center;
  transition: all 0.15s ease;
}

.day-tab.active {
  background: var(--brand-soft);
  border-color: rgba(15, 143, 138, 0.5);
  color: var(--brand-deep);
}

.day-tab-main {
  display: block;
  font-size: 12.5px;
  font-weight: 600;
}

.day-tab-date {
  display: block;
  margin-top: 2px;
  font-size: 10px;
  color: var(--ink-3);
}

.day-tab.active .day-tab-date {
  color: rgba(10, 109, 116, 0.7);
}

.timeline {
  margin-top: 14px;
}

.slot {
  display: flex;
  gap: 12px;
}

.slot-rail {
  width: 34px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
}

.slot-symbol {
  width: 34px;
  height: 34px;
  flex-shrink: 0;
  border-radius: 12px;
  display: grid;
  place-items: center;
  font-size: 16px;
}

.slot-symbol.morning {
  background: #fdf1e0;
}

.slot-symbol.afternoon {
  background: #e8f4fb;
}

.slot-symbol.evening {
  background: #ecebfb;
}

.slot-line {
  flex: 1;
  width: 2px;
  min-height: 24px;
  margin: 4px 0;
  border-radius: 2px;
  background: repeating-linear-gradient(180deg, var(--line) 0 4px, transparent 4px 8px);
}

.slot-body {
  flex: 1;
  min-width: 0;
  padding-bottom: 18px;
}

.slot-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 5px 0 6px;
}

.slot-label {
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 1px;
  color: var(--ink-3);
}

.slot-duration {
  padding: 2px 7px;
  border-radius: 999px;
  background: var(--surface-soft);
  font-size: 10.5px;
  color: var(--ink-2);
}

.slot-spot {
  font-size: 16px;
  font-weight: 700;
  line-height: 1.4;
}

.slot-spot.muted {
  color: var(--ink-3);
  font-weight: 500;
}

.slot-desc {
  margin-top: 6px;
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--ink-2);
}

.slot-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 9px;
}

.slot-tag {
  display: inline-flex;
  align-items: flex-start;
  gap: 4px;
  max-width: 100%;
  padding: 4px 8px;
  border-radius: 8px;
  background: var(--surface-soft);
  font-size: 11px;
  line-height: 1.5;
  color: var(--ink-2);
}

.slot-tag :deep(svg) {
  flex-shrink: 0;
  margin-top: 2px;
}

.slot-tag.ticket {
  background: #f4f0fd;
  color: #6d4bb8;
}

.slot-tag.transit {
  background: #ecf4fd;
  color: #2f6fac;
}

.tips-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.tip-item {
  display: flex;
  gap: 9px;
  font-size: 12.5px;
  line-height: 1.65;
  color: var(--ink-2);
}

.tip-bullet {
  flex-shrink: 0;
  width: 20px;
  height: 20px;
  margin-top: 1px;
  border-radius: 7px;
  display: grid;
  place-items: center;
  background: var(--brand-soft);
  color: var(--brand-deep);
  font-size: 11px;
  font-weight: 600;
}

.warn-list .tip-item {
  color: #7a5518;
}

.warn-list .tip-bullet {
  background: var(--warn-soft);
  color: var(--warn);
}

.empty-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 30px 24px;
  text-align: center;
  color: var(--ink-3);
}

.empty-card h3 {
  font-size: 15px;
  color: var(--ink);
}

.empty-card p {
  font-size: 12.5px;
  line-height: 1.6;
}

.detail-actions {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 4px 18px 10px;
}

.detail-actions .danger {
  color: var(--danger);
  border-color: rgba(212, 87, 78, 0.3);
  background: var(--danger-soft);
}

.detail-actions .danger:disabled {
  opacity: 0.6;
}
</style>

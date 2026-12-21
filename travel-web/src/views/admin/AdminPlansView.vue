<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import AppIcon from '../../components/AppIcon.vue'
import { deleteAdminPlan, fetchAdminPlan, fetchAdminPlans } from '../../api/admin'
import { formatDate, formatDateTime, formatMoney } from '../../utils/format'

const PAGE_SIZE = 10

const keyword = ref('')
const userIdFilter = ref('')

const page = ref(1)
const loading = ref(true)
const errorMessage = ref('')
const deletingId = ref(null)
const data = ref({ page: 1, size: PAGE_SIZE, total: 0, pages: 0, records: [] })

const detailOpen = ref(false)
const detailLoading = ref(false)
const detailError = ref('')
const detail = ref(null)

const SLOTS = [
  { key: 'morning', label: '上午' },
  { key: 'afternoon', label: '下午' },
  { key: 'evening', label: '晚上' },
]

const records = computed(() => data.value.records || [])
const total = computed(() => Number(data.value.total) || 0)
const pages = computed(() => Number(data.value.pages) || 0)
const detailContent = computed(() => detail.value?.content || {})
const itineraryDays = computed(() => {
  const list = detailContent.value.dailyItinerary
  return Array.isArray(list) ? list.filter(Boolean) : []
})
const detailTips = computed(() =>
  Array.isArray(detailContent.value.tips)
    ? detailContent.value.tips.filter((item) => item && String(item).trim())
    : [],
)

const toastText = ref('')
let toastTimer = null

function showToast(message) {
  toastText.value = message
  if (toastTimer) clearTimeout(toastTimer)
  toastTimer = window.setTimeout(() => {
    toastText.value = ''
  }, 1800)
}

function planName(plan) {
  return plan.title || `${plan.city}${plan.days}日游`
}

async function load(targetPage = page.value) {
  loading.value = true
  errorMessage.value = ''
  try {
    const result = await fetchAdminPlans({
      page: targetPage,
      size: PAGE_SIZE,
      keyword: keyword.value.trim(),
      userId: userIdFilter.value.trim(),
    })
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

function handleSearch() {
  const rawUserId = userIdFilter.value.trim()
  if (rawUserId && !/^\d+$/.test(rawUserId)) {
    errorMessage.value = '用户 ID 需为数字'
    return
  }
  load(1)
}

async function openDetail(plan) {
  detailOpen.value = true
  detailLoading.value = true
  detailError.value = ''
  detail.value = null
  try {
    detail.value = await fetchAdminPlan(plan.id)
  } catch (error) {
    detailError.value = error?.message || '加载行程详情失败，请稍后重试'
  } finally {
    detailLoading.value = false
  }
}

function closeDetail() {
  detailOpen.value = false
}

async function handleDelete(plan) {
  if (deletingId.value) return
  if (!window.confirm(`确定删除「${planName(plan)}」吗？删除后不可恢复。`)) return

  deletingId.value = plan.id
  errorMessage.value = ''
  try {
    await deleteAdminPlan(plan.id)
    showToast('行程已删除')
    const nextPage = records.value.length === 1 && page.value > 1 ? page.value - 1 : page.value
    await load(nextPage)
  } catch (error) {
    errorMessage.value = error?.message || '删除失败，请稍后重试'
  } finally {
    deletingId.value = null
  }
}

onMounted(() => load(1))

onBeforeUnmount(() => {
  if (toastTimer) clearTimeout(toastTimer)
})
</script>

<template>
  <div class="admin-view">
    <div class="admin-view-head">
      <div>
        <h2 class="admin-view-title">行程管理</h2>
        <p class="admin-view-sub">
          {{ total ? `共 ${total} 份行程` : '查看并管理所有用户的行程' }}
        </p>
      </div>
      <button class="admin-btn sm ghost" type="button" :disabled="loading" @click="load(page)">
        <AppIcon name="refresh" :size="13" />
        <span>刷新</span>
      </button>
    </div>

    <form class="admin-toolbar" @submit.prevent="handleSearch">
      <label class="admin-search">
        <AppIcon name="search" :size="15" />
        <input v-model="keyword" type="text" placeholder="城市 / 标题" maxlength="50" />
      </label>
      <input
        v-model="userIdFilter"
        class="admin-select admin-id-input"
        type="text"
        inputmode="numeric"
        placeholder="用户 ID"
        aria-label="用户 ID"
        maxlength="12"
      />
      <button class="admin-btn" type="submit" :disabled="loading">搜索</button>
    </form>

    <p v-if="errorMessage" class="admin-error">
      <AppIcon name="alert" :size="15" />
      <span>{{ errorMessage }}</span>
    </p>

    <div v-if="loading && !records.length" class="admin-state">
      <AppIcon name="compass" :size="30" />
      <p>正在加载行程…</p>
    </div>

    <div v-else-if="!records.length" class="admin-state">
      <AppIcon name="calendar" :size="28" />
      <p>没有符合条件的行程</p>
    </div>

    <section v-else class="admin-list">
      <article v-for="plan in records" :key="plan.id" class="admin-card">
        <div class="admin-card-head">
          <h3 class="admin-card-title">{{ planName(plan) }}</h3>
          <span class="admin-badge" :class="{ muted: plan.status !== 'ACTIVE' }">
            {{ plan.status === 'ACTIVE' ? '正常' : '已归档' }}
          </span>
        </div>
        <div class="admin-meta">
          <span><AppIcon name="user" :size="12" />{{ plan.username || '未知用户' }} (#{{ plan.userId }})</span>
          <span><AppIcon name="map-pin" :size="12" />{{ plan.city }}</span>
          <span><AppIcon name="calendar" :size="12" />{{ plan.days }} 天</span>
          <span><AppIcon name="wallet" :size="12" />¥{{ formatMoney(plan.budget) }}</span>
        </div>
        <p class="admin-sub">创建于 {{ formatDateTime(plan.createdAt) }}</p>
        <div class="admin-actions">
          <button class="admin-btn sm ok" type="button" @click="openDetail(plan)">
            <AppIcon name="search" :size="13" />
            <span>详情</span>
          </button>
          <button
            class="admin-btn sm danger"
            type="button"
            :disabled="deletingId === plan.id"
            @click="handleDelete(plan)"
          >
            <AppIcon name="trash" :size="13" />
            <span>删除</span>
          </button>
        </div>
      </article>
    </section>

    <div v-if="pages > 1" class="admin-pager">
      <button type="button" :disabled="page <= 1 || loading" @click="load(page - 1)">
        上一页
      </button>
      <span>{{ page }} / {{ pages }}</span>
      <button type="button" :disabled="page >= pages || loading" @click="load(page + 1)">
        下一页
      </button>
    </div>

    <Transition name="fade">
      <div v-if="detailOpen" class="admin-sheet-mask" @click.self="closeDetail">
        <section class="admin-sheet">
          <div class="admin-sheet-head">
            <h3 class="admin-sheet-title">行程详情</h3>
            <button class="admin-sheet-close" type="button" aria-label="关闭" @click="closeDetail">
              <AppIcon name="close" :size="16" />
            </button>
          </div>

          <div v-if="detailLoading" class="admin-state">
            <AppIcon name="compass" :size="28" />
            <p>正在加载行程详情…</p>
          </div>

          <p v-else-if="detailError" class="admin-error">
            <AppIcon name="alert" :size="15" />
            <span>{{ detailError }}</span>
          </p>

          <template v-else-if="detail">
            <div class="admin-card-head">
              <h4 class="admin-card-title">{{ planName(detail) }}</h4>
              <span class="admin-badge" :class="{ muted: detail.status !== 'ACTIVE' }">
                {{ detail.status === 'ACTIVE' ? '正常' : '已归档' }}
              </span>
            </div>
            <div class="plan-detail-meta">
              <span><AppIcon name="user" :size="12" />{{ detail.username || '未知用户' }} (#{{ detail.userId }})</span>
              <span><AppIcon name="map-pin" :size="12" />{{ detail.city }}</span>
              <span><AppIcon name="calendar" :size="12" />{{ detail.days }} 天</span>
              <span><AppIcon name="wallet" :size="12" />¥{{ formatMoney(detail.budget) }}</span>
              <span>创建于 {{ formatDateTime(detail.createdAt) }}</span>
            </div>

            <div v-if="itineraryDays.length">
              <article v-for="(day, index) in itineraryDays" :key="index" class="plan-day">
                <div class="plan-day-head">
                  <span>第 {{ day.day ?? index + 1 }} 天</span>
                  <span>{{ day.date || '' }}</span>
                </div>
                <template v-for="slot in SLOTS" :key="slot.key">
                  <div v-if="day[slot.key] && day[slot.key].spot" class="plan-slot">
                    <span class="plan-slot-label">{{ slot.label }}</span>
                    <b>{{ day[slot.key].spot }}</b>
                    <span v-if="day[slot.key].duration"> · {{ day[slot.key].duration }}</span>
                    <p v-if="day[slot.key].description">{{ day[slot.key].description }}</p>
                  </div>
                </template>
              </article>
            </div>
            <p v-else class="dash-empty">该行程暂无每日安排数据</p>

            <ul v-if="detailTips.length" class="plan-tips">
              <li v-for="(tip, index) in detailTips" :key="index">· {{ tip }}</li>
            </ul>
          </template>
        </section>
      </div>
    </Transition>

    <Transition name="fade">
      <div v-if="toastText" class="admin-toast">{{ toastText }}</div>
    </Transition>
  </div>
</template>

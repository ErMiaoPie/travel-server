<script setup>
import { computed, onMounted, ref } from 'vue'
import AppIcon from '../../components/AppIcon.vue'
import { fetchAdminDashboard } from '../../api/admin'
import { formatNumber } from '../../utils/format'

const loading = ref(true)
const errorMessage = ref('')
const data = ref(null)

const hotCities = computed(() => {
  const list = data.value?.hotCities
  return Array.isArray(list) ? list : []
})

const maxPlanCount = computed(() =>
  hotCities.value.reduce((max, item) => Math.max(max, Number(item.planCount) || 0), 0),
)

function barWidth(item) {
  const count = Number(item.planCount) || 0
  if (!maxPlanCount.value) return '0%'
  return `${Math.max(6, Math.round((count / maxPlanCount.value) * 100))}%`
}

function successRateText(value) {
  const number = Number(value)
  return Number.isFinite(number) ? `${number.toFixed(2)}%` : '0.00%'
}

async function load() {
  loading.value = true
  errorMessage.value = ''
  try {
    data.value = await fetchAdminDashboard()
  } catch (error) {
    errorMessage.value = error?.message || '加载数据看板失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="admin-view">
    <div class="admin-view-head">
      <div>
        <h2 class="admin-view-title">数据看板</h2>
        <p class="admin-view-sub">平台用户、行程与 AI 调用实时汇总</p>
      </div>
      <button class="admin-btn sm ghost" type="button" :disabled="loading" @click="load">
        <AppIcon name="refresh" :size="13" />
        <span>刷新</span>
      </button>
    </div>

    <p v-if="errorMessage" class="admin-error">
      <AppIcon name="alert" :size="15" />
      <span>{{ errorMessage }}</span>
    </p>

    <div v-if="loading && !data" class="admin-state">
      <AppIcon name="compass" :size="30" />
      <p>正在加载看板数据…</p>
    </div>

    <template v-else-if="data">
      <section class="dash-grid">
        <div class="dash-stat">
          <p class="dash-stat-label">用户总数</p>
          <p class="dash-stat-value">{{ formatNumber(data.totalUsers) }}</p>
          <p class="dash-stat-foot">今日新增 {{ formatNumber(data.todayNewUsers) }} 人</p>
        </div>
        <div class="dash-stat">
          <p class="dash-stat-label">行程总数</p>
          <p class="dash-stat-value">{{ formatNumber(data.totalPlans) }}</p>
          <p class="dash-stat-foot">今日生成 {{ formatNumber(data.todayPlanCount) }} 份</p>
        </div>
        <div class="dash-stat">
          <p class="dash-stat-label">今日 LLM 调用</p>
          <p class="dash-stat-value">{{ formatNumber(data.todayLlmCallCount) }}</p>
          <p class="dash-stat-foot">
            成功 {{ formatNumber(data.todayLlmSuccessCount) }} 次 · 成功率
            {{ successRateText(data.todayLlmSuccessRate) }}
          </p>
        </div>
        <div class="dash-stat">
          <p class="dash-stat-label">今日 Token 消耗</p>
          <p class="dash-stat-value">{{ formatNumber(data.todayTotalTokens) }}</p>
          <p class="dash-stat-foot">
            输入 {{ formatNumber(data.todayPromptTokens) }} / 输出
            {{ formatNumber(data.todayCompletionTokens) }}
          </p>
        </div>
        <div class="dash-stat wide">
          <p class="dash-stat-label">累计 LLM 调用</p>
          <p class="dash-stat-value">{{ formatNumber(data.totalLlmCallCount) }}</p>
          <p class="dash-stat-foot">
            累计 Token {{ formatNumber(data.totalTokens) }}（输入
            {{ formatNumber(data.totalPromptTokens) }} / 输出
            {{ formatNumber(data.totalCompletionTokens) }}）
          </p>
        </div>
      </section>

      <section class="dash-panel">
        <h3 class="dash-panel-title">
          <span class="icon-tint"><AppIcon name="map-pin" :size="15" /></span>
          热门城市 TOP5
        </h3>
        <div v-if="hotCities.length" class="hot-list">
          <div v-for="(item, index) in hotCities" :key="item.city" class="hot-row">
            <div class="hot-row-top">
              <span class="hot-rank" :class="{ top: index < 3 }">{{ index + 1 }}</span>
              <span class="hot-name">{{ item.city }}</span>
              <span class="hot-count">{{ formatNumber(item.planCount) }} 次</span>
            </div>
            <div class="hot-bar"><i :style="{ width: barWidth(item) }" /></div>
          </div>
        </div>
        <p v-else class="dash-empty">暂无行程数据</p>
      </section>
    </template>
  </div>
</template>

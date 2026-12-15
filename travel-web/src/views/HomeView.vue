<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import { fetchCities } from '../api/cities'
import { requestRecommend } from '../api/travel'
import { saveTravelRequest, travelState } from '../stores/travel'

const router = useRouter()

const BUDGET_PRESETS = [3000, 5000, 8000, 12000, 20000]
const LOADING_TEXTS = [
  '正在分析目的地特色…',
  '正在安排每天的行程…',
  '正在精打细算分配预算…',
  '正在整理避坑小贴士…',
  '马上就好，再等一下…',
]

const city = ref(travelState.request?.city || '')
const budget = ref(travelState.request?.budget ? String(travelState.request.budget) : '5000')
const days = ref(travelState.request?.days || 3)

const cities = ref([])
const citiesLoading = ref(true)
const citiesError = ref('')

const loading = ref(false)
const errorMessage = ref('')
const loadingText = ref(LOADING_TEXTS[0])
let loadingTimer = null

async function loadCities() {
  citiesLoading.value = true
  citiesError.value = ''
  try {
    const data = await fetchCities()
    cities.value = Array.isArray(data) ? data : []
  } catch (error) {
    citiesError.value = error?.message || '加载城市列表失败，请稍后重试'
  } finally {
    citiesLoading.value = false
  }
}

onMounted(loadCities)

const budgetNumber = computed(() => Number(budget.value))
const activePreset = computed(
  () => BUDGET_PRESETS.find((preset) => preset === budgetNumber.value) || null,
)

function selectCity(value) {
  city.value = value
  errorMessage.value = ''
}

function selectPreset(value) {
  budget.value = String(value)
  errorMessage.value = ''
}

function changeDays(delta) {
  const next = days.value + delta
  if (next >= 1 && next <= 30) {
    days.value = next
  }
}

function validate() {
  if (!city.value) return '请先选择目的地城市'
  if (!budget.value || Number.isNaN(Number(budget.value))) return '请输入旅行预算'
  if (Number(budget.value) < 100) return '预算不能低于 100 元'
  if (days.value < 1 || days.value > 30) return '旅行天数需在 1~30 天之间'
  return ''
}

function startLoading() {
  loading.value = true
  errorMessage.value = ''
  let index = 0
  loadingText.value = LOADING_TEXTS[0]
  loadingTimer = window.setInterval(() => {
    index = Math.min(index + 1, LOADING_TEXTS.length - 1)
    loadingText.value = LOADING_TEXTS[index]
  }, 5000)
}

function stopLoading() {
  loading.value = false
  if (loadingTimer) {
    clearInterval(loadingTimer)
    loadingTimer = null
  }
}

onBeforeUnmount(() => {
  if (loadingTimer) clearInterval(loadingTimer)
})

async function handleSubmit() {
  if (loading.value) return

  const message = validate()
  if (message) {
    errorMessage.value = message
    return
  }

  const request = {
    city: city.value,
    days: days.value,
    budget: Number(budget.value),
  }

  startLoading()
  try {
    const result = await requestRecommend(request)
    if (!result?.id) {
      throw new Error('行程保存失败，请稍后重试')
    }
    saveTravelRequest(request)
    router.push({ name: 'detail', query: { id: result.id } })
  } catch (error) {
    errorMessage.value = error?.message || '生成行程失败，请稍后重试'
  } finally {
    stopLoading()
  }
}
</script>

<template>
  <div class="page page-scroll home" :class="{ loading }">
    <header class="home-hero">
      <svg class="hero-route" viewBox="0 0 180 90" fill="none" aria-hidden="true">
        <path
          d="M6 74C38 12 104 84 170 22"
          stroke="rgba(255,255,255,.32)"
          stroke-width="1.6"
          stroke-dasharray="5 7"
          stroke-linecap="round"
        />
        <circle cx="170" cy="22" r="4.5" fill="rgba(255,224,177,.9)" />
      </svg>
      <span class="hero-plane" aria-hidden="true">✈️</span>
      <p class="hero-eyebrow">ROAM PLAN · AI 旅行规划</p>
      <h1 class="hero-title">下一站，<br />去往<em>心之所向</em></h1>
      <p class="hero-sub">选择城市、预算与天数，AI 为你生成一份能落地的行程</p>
    </header>

    <div class="home-body">
      <form class="plan-card" @submit.prevent="handleSubmit">
        <div class="field">
          <div class="field-label">
            <span class="label-main"><span class="label-dot"></span>目的地</span>
            <span class="field-hint">选择想去的城市</span>
          </div>
          <div v-if="citiesLoading" class="city-state">正在加载城市列表…</div>
          <div v-else-if="citiesError" class="city-state city-state-error">
            <span>{{ citiesError }}</span>
            <button type="button" class="city-retry" @click="loadCities">重试</button>
          </div>
          <div v-else-if="!cities.length" class="city-state">暂无可选城市</div>
          <div v-else class="city-grid">
            <button
              v-for="item in cities"
              :key="item.id"
              type="button"
              class="city-chip"
              :class="{ selected: city === item.name }"
              @click="selectCity(item.name)"
            >
              {{ item.name }}
            </button>
          </div>
        </div>

        <div class="field">
          <div class="field-label">
            <span class="label-main"><span class="label-dot"></span>旅行预算</span>
            <span class="field-hint">含食宿交通等全部花费</span>
          </div>
          <label class="money-box">
            <span class="money-symbol">¥</span>
            <input
              v-model="budget"
              type="number"
              inputmode="decimal"
              min="100"
              placeholder="输入预算"
              @input="errorMessage = ''"
            />
            <span class="money-unit">元</span>
          </label>
          <div class="preset-row">
            <button
              v-for="preset in BUDGET_PRESETS"
              :key="preset"
              type="button"
              class="preset-chip"
              :class="{ active: activePreset === preset }"
              @click="selectPreset(preset)"
            >
              ¥{{ preset.toLocaleString('zh-CN') }}
            </button>
          </div>
        </div>

        <div class="field">
          <div class="field-label">
            <span class="label-main"><span class="label-dot"></span>旅行天数</span>
            <span class="field-hint">1 ~ 30 天</span>
          </div>
          <div class="days-box">
            <div class="stepper">
              <button
                type="button"
                class="step-btn"
                :disabled="days <= 1"
                aria-label="减少天数"
                @click="changeDays(-1)"
              >
                <AppIcon name="minus" :size="16" />
              </button>
              <div class="days-value"><strong>{{ days }}</strong><span>天</span></div>
              <button
                type="button"
                class="step-btn"
                :disabled="days >= 30"
                aria-label="增加天数"
                @click="changeDays(1)"
              >
                <AppIcon name="plus" :size="16" />
              </button>
            </div>
            <div class="days-quick">
              <button
                v-for="quick in [3, 5, 7]"
                :key="quick"
                type="button"
                :class="{ active: days === quick }"
                @click="days = quick"
              >
                {{ quick }}天
              </button>
            </div>
          </div>
        </div>

        <div v-if="errorMessage" class="form-error">
          <AppIcon name="alert" :size="16" />
          <span>{{ errorMessage }}</span>
        </div>

        <div class="submit-area">
          <button class="btn-primary" type="submit" :disabled="loading">
            <AppIcon name="sparkles" :size="19" />
            <span>{{ loading ? '正在规划中…' : '生成我的专属行程' }}</span>
          </button>
          <p class="submit-hint">AI 规划通常需要 10~30 秒，请耐心等待</p>
        </div>
      </form>
    </div>

    <Transition name="fade">
      <div v-if="loading" class="loading-veil">
        <div class="loading-card">
          <div class="orbit-wrap">
            <div class="orbit-ring"></div>
            <span class="orbit-plane">✈️</span>
            <div class="orbit-core"><AppIcon name="compass" :size="30" /></div>
          </div>
          <h3>正在生成你的行程</h3>
          <p class="loading-text">{{ loadingText }}</p>
          <div class="loading-meta">
            {{ city }} · {{ days }} 天 · ¥{{ Number(budget || 0).toLocaleString('zh-CN') }}
          </div>
        </div>
      </div>
    </Transition>
  </div>
</template>

<style scoped>
.home {
  position: relative;
  background: var(--bg);
}

.home.loading {
  overflow: hidden;
}

.home-hero {
  position: relative;
  flex-shrink: 0;
  padding: 30px 24px 76px;
  color: #fff;
  background: linear-gradient(152deg, #12968d 0%, #0d7b83 48%, #0b5f75 100%);
  border-radius: 0 0 34px 34px;
  overflow: hidden;
}

.home-hero::before,
.home-hero::after {
  content: "";
  position: absolute;
  border-radius: 50%;
  pointer-events: none;
}

.home-hero::before {
  width: 230px;
  height: 230px;
  right: -72px;
  top: -96px;
  background: radial-gradient(
    circle at 35% 35%,
    rgba(255, 255, 255, 0.34),
    rgba(255, 255, 255, 0) 70%
  );
}

.home-hero::after {
  width: 170px;
  height: 170px;
  left: -64px;
  bottom: -86px;
  background: radial-gradient(
    circle at 50% 50%,
    rgba(255, 209, 164, 0.36),
    rgba(255, 209, 164, 0) 70%
  );
}

.hero-route {
  position: absolute;
  right: 10px;
  top: 18px;
  width: 170px;
  opacity: 0.85;
}

.hero-plane {
  position: absolute;
  right: 27px;
  top: 30px;
  font-size: 20px;
  transform: rotate(16deg);
  filter: drop-shadow(0 4px 8px rgba(0, 0, 0, 0.18));
}

.hero-eyebrow {
  position: relative;
  margin-bottom: 14px;
  font-size: 10.5px;
  font-weight: 600;
  letter-spacing: 2.4px;
  opacity: 0.78;
}

.hero-title {
  position: relative;
  font-size: 30px;
  line-height: 1.28;
  font-weight: 700;
  letter-spacing: 0.5px;
}

.hero-title em {
  font-style: normal;
  color: #ffe0b1;
}

.hero-sub {
  position: relative;
  max-width: 255px;
  margin-top: 12px;
  font-size: 13px;
  line-height: 1.65;
  color: rgba(255, 255, 255, 0.76);
}

.home-body {
  position: relative;
  z-index: 2;
  margin-top: -46px;
  padding: 0 18px 30px;
}

.plan-card {
  background: var(--surface);
  border-radius: 26px;
  padding: 22px 18px 20px;
  box-shadow: 0 18px 40px rgba(13, 55, 63, 0.12);
}

.field {
  margin-bottom: 22px;
}

.field:last-of-type {
  margin-bottom: 0;
}

.field-label {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 12px;
  font-size: 14px;
  font-weight: 700;
  color: var(--ink);
}

.label-main {
  display: inline-flex;
  align-items: center;
}

.label-dot {
  width: 6px;
  height: 6px;
  margin-right: 8px;
  border-radius: 50%;
  background: var(--brand);
}

.field-hint {
  font-size: 11.5px;
  font-weight: 400;
  color: var(--ink-3);
}

.city-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
}

.city-state {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  min-height: 92px;
  padding: 14px;
  border-radius: 13px;
  background: var(--surface-soft);
  color: var(--ink-3);
  font-size: 12.5px;
  text-align: center;
}

.city-state-error {
  color: var(--danger);
  background: var(--danger-soft);
}

.city-retry {
  flex-shrink: 0;
  padding: 5px 12px;
  border-radius: 999px;
  background: #fff;
  color: var(--brand-deep);
  font-size: 12px;
  font-weight: 600;
  box-shadow: 0 2px 8px rgba(16, 43, 52, 0.06);
}

.city-chip {
  position: relative;
  padding: 12px 6px;
  border-radius: 13px;
  background: var(--surface-soft);
  color: var(--ink-2);
  font-size: 14px;
  border: 1.5px solid transparent;
  transition: all 0.16s ease;
}

.city-chip:active {
  transform: scale(0.96);
}

.city-chip.selected {
  background: var(--brand-soft);
  border-color: rgba(15, 143, 138, 0.55);
  color: var(--brand-deep);
  font-weight: 700;
}

.city-chip.selected::after {
  content: "✓";
  position: absolute;
  top: 3px;
  right: 7px;
  font-size: 9px;
  color: var(--brand);
}

.money-box {
  display: flex;
  align-items: baseline;
  gap: 8px;
  padding: 12px 14px;
  border-radius: 14px;
  background: var(--surface-soft);
  border: 1.5px solid transparent;
  transition:
    border-color 0.15s ease,
    background 0.15s ease;
}

.money-box:focus-within {
  border-color: rgba(15, 143, 138, 0.55);
  background: #fff;
}

.money-symbol {
  font-size: 18px;
  font-weight: 700;
  color: var(--ink-3);
}

.money-box input {
  flex: 1;
  width: 100%;
  min-width: 0;
  border: 0;
  outline: none;
  background: transparent;
  font-size: 25px;
  font-weight: 700;
  letter-spacing: 0.5px;
}

.money-box input::placeholder {
  color: #c2ced3;
  font-weight: 600;
}

.money-box input::-webkit-outer-spin-button,
.money-box input::-webkit-inner-spin-button {
  -webkit-appearance: none;
  margin: 0;
}

.money-box input[type="number"] {
  -moz-appearance: textfield;
  appearance: textfield;
}

.money-unit {
  font-size: 13px;
  color: var(--ink-3);
}

.preset-row {
  display: flex;
  gap: 8px;
  margin-top: 10px;
  overflow-x: auto;
  scrollbar-width: none;
}

.preset-row::-webkit-scrollbar {
  display: none;
}

.preset-chip {
  flex: 0 0 auto;
  padding: 6px 12px;
  border-radius: 999px;
  background: var(--surface-soft);
  color: var(--ink-2);
  font-size: 12px;
}

.preset-chip.active {
  background: var(--accent-soft);
  color: var(--accent);
  font-weight: 600;
}

.days-box {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 8px 10px;
  border-radius: 14px;
  background: var(--surface-soft);
}

.stepper {
  display: flex;
  align-items: center;
  gap: 4px;
}

.step-btn {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  display: grid;
  place-items: center;
  background: #fff;
  color: var(--ink-2);
  box-shadow: 0 1px 3px rgba(16, 43, 52, 0.08);
  transition:
    opacity 0.15s ease,
    transform 0.1s ease;
}

.step-btn:active {
  transform: scale(0.94);
}

.step-btn:disabled {
  opacity: 0.32;
  cursor: default;
}

.days-value {
  min-width: 58px;
  text-align: center;
}

.days-value strong {
  font-size: 17px;
  font-weight: 800;
}

.days-value span {
  margin-left: 3px;
  font-size: 12px;
  color: var(--ink-3);
}

.days-quick {
  display: flex;
  gap: 4px;
}

.days-quick button {
  font-size: 12px;
  padding: 5px 8px;
  border-radius: 8px;
  color: var(--ink-3);
}

.days-quick button.active {
  background: #fff;
  color: var(--brand-deep);
  font-weight: 600;
  box-shadow: 0 1px 3px rgba(16, 43, 52, 0.08);
}

.form-error {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  margin-top: 18px;
  padding: 11px 13px;
  border-radius: 13px;
  background: var(--danger-soft);
  color: var(--danger);
  font-size: 13px;
  line-height: 1.5;
}

.submit-area {
  margin-top: 22px;
}

.submit-hint {
  margin-top: 12px;
  text-align: center;
  font-size: 11.5px;
  color: var(--ink-3);
}

.loading-veil {
  position: fixed;
  top: 0;
  left: 50%;
  transform: translateX(-50%);
  width: 100%;
  max-width: 448px;
  height: 100dvh;
  z-index: 40;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 28px;
  background: rgba(7, 40, 45, 0.42);
  backdrop-filter: blur(5px);
  -webkit-backdrop-filter: blur(5px);
}

@media (min-width: 560px) and (min-height: 720px) {
  .loading-veil {
    top: 50%;
    transform: translate(-50%, -50%);
    height: calc(100dvh - 44px);
    max-height: 920px;
    border-radius: 38px;
  }
}

.loading-card {
  width: 100%;
  max-width: 300px;
  padding: 30px 24px 26px;
  border-radius: 26px;
  background: #fff;
  text-align: center;
  box-shadow: 0 30px 70px rgba(0, 0, 0, 0.28);
  animation: pop 0.28s ease both;
}

@keyframes pop {
  from {
    opacity: 0;
    transform: scale(0.94) translateY(8px);
  }
  to {
    opacity: 1;
    transform: none;
  }
}

.orbit-wrap {
  position: relative;
  width: 92px;
  height: 92px;
  margin: 0 auto 20px;
}

.orbit-ring {
  position: absolute;
  inset: 0;
  border-radius: 50%;
  border: 2px dashed #cde9e5;
  animation: spin 7s linear infinite;
}

.orbit-plane {
  position: absolute;
  top: -11px;
  left: 50%;
  font-size: 23px;
  transform: translateX(-50%);
}

.orbit-core {
  position: absolute;
  inset: 21px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  color: var(--brand-deep);
  background: linear-gradient(145deg, #e9f7f4, #d5efe9);
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

.loading-card h3 {
  font-size: 17px;
  font-weight: 700;
  margin-bottom: 8px;
}

.loading-text {
  font-size: 13px;
  color: var(--ink-2);
  min-height: 20px;
}

.loading-meta {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  margin-top: 16px;
  padding: 6px 12px;
  border-radius: 999px;
  background: var(--surface-soft);
  font-size: 12px;
  color: var(--ink-2);
}
</style>

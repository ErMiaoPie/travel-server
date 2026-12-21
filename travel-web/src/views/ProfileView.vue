<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import { fetchUserStats } from '../api/auth'
import { fetchCities } from '../api/cities'
import { checkInFootprint, fetchFootprints, removeFootprint } from '../api/footprints'
import { authState, loadCurrentUser, logout } from '../stores/auth'

const router = useRouter()

const quickActions = [
  { label: '我的订单', icon: 'receipt', background: '#e9f6f4', color: '#0f8f8a' },
  { label: '我的收藏', icon: 'heart', background: '#fdeceb', color: '#e05252' },
  { label: '优惠券', icon: 'ticket', background: '#fdf3e3', color: '#d98324' },
  { label: '设置', icon: 'settings', background: '#eef1f8', color: '#5b6b9e' },
]

const menuItems = [
  { label: '常用旅客', icon: 'users', extra: '2 人' },
  { label: '消息通知', icon: 'bell', extra: '已开启' },
  { label: '帮助与反馈', icon: 'help', extra: '' },
  { label: '关于漫游计划', icon: 'info', extra: 'v1.0.0' },
]

const stats = ref({
  footprintCount: 0,
  planCount: 0,
  level: 1,
  levelTitle: '旅行新星',
})
const cities = ref([])
const footprints = ref([])
const profileLoading = ref(true)
const profileError = ref('')
const footprintSavingId = ref(null)

const displayName = computed(
  () => authState.user?.nickname || authState.user?.username || '旅行者',
)
const isAdmin = computed(() => authState.user?.role === 'ADMIN')
const avatarText = computed(() => Array.from(displayName.value.trim())[0] || '旅')
const profileId = computed(() => {
  const id = authState.user?.id
  return id ? `ROAM-${String(id).padStart(8, '0')}` : '—'
})
const statItems = computed(() => [
  { key: 'footprint', label: '足迹城市', value: stats.value.footprintCount },
  { key: 'plan', label: '生成行程', value: stats.value.planCount },
])
const footprintCityIds = computed(() => new Set(footprints.value.map((item) => item.cityId)))

const toastText = ref('')
let toastTimer = null

function showToast(message) {
  toastText.value = message
  if (toastTimer) clearTimeout(toastTimer)
  toastTimer = window.setTimeout(() => {
    toastText.value = ''
  }, 1800)
}

async function refreshStats() {
  try {
    const data = await fetchUserStats()
    if (data) {
      stats.value = {
        footprintCount: Number(data.footprintCount) || 0,
        planCount: Number(data.planCount) || 0,
        level: Number(data.level) || 1,
        levelTitle: data.levelTitle || '旅行新星',
      }
    }
  } catch (error) {
    showToast(error?.message || '刷新统计数据失败')
  }
}

async function loadProfile() {
  profileLoading.value = true
  profileError.value = ''
  try {
    const [, cityList, footprintList] = await Promise.all([
      loadCurrentUser(),
      fetchCities(),
      fetchFootprints(),
      refreshStats(),
    ])
    cities.value = Array.isArray(cityList) ? cityList : []
    footprints.value = Array.isArray(footprintList) ? footprintList : []
  } catch (error) {
    profileError.value = error?.message || '加载个人数据失败，请稍后重试'
  } finally {
    profileLoading.value = false
  }
}

async function toggleFootprint(city) {
  if (footprintSavingId.value) return
  footprintSavingId.value = city.id
  try {
    if (footprintCityIds.value.has(city.id)) {
      await removeFootprint(city.id)
      footprints.value = footprints.value.filter((item) => item.cityId !== city.id)
    } else {
      const created = await checkInFootprint(city.id)
      footprints.value = [
        created,
        ...footprints.value.filter((item) => item.cityId !== city.id),
      ]
    }
    await refreshStats()
  } catch (error) {
    showToast(error?.message || '足迹打卡失败，请稍后重试')
  } finally {
    footprintSavingId.value = null
  }
}

function handleStatClick(key) {
  if (key === 'plan') {
    router.push({ name: 'plans' })
    return
  }
  const target = document.getElementById('footprint-card')
  if (target) target.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

function formatVisitedAt(value) {
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return String(value).slice(0, 10)
  const mm = String(date.getMonth() + 1).padStart(2, '0')
  const dd = String(date.getDate()).padStart(2, '0')
  return `${date.getFullYear()}.${mm}.${dd}`
}

function handleLogout() {
  logout()
  router.replace({ name: 'login' })
}

onMounted(loadProfile)

onBeforeUnmount(() => {
  if (toastTimer) clearTimeout(toastTimer)
})
</script>

<template>
  <div class="page page-scroll profile-page">
    <section class="profile-hero">
      <div class="profile-top">
        <div class="profile-avatar">
          <img
            v-if="authState.user?.avatarUrl"
            :src="authState.user.avatarUrl"
            :alt="displayName"
          />
          <template v-else>{{ avatarText }}</template>
        </div>
        <div class="profile-info">
          <h1 :title="displayName">{{ displayName }}</h1>
          <p class="profile-id" :title="`ID: ${profileId}`">ID: {{ profileId }}</p>
          <span class="level-pill">
            LV.{{ stats.level }} · {{ stats.levelTitle }}
          </span>
        </div>
        <button class="icon-btn" aria-label="设置" @click="showToast('设置功能暂未开放')">
          <AppIcon name="settings" :size="18" />
        </button>
      </div>

      <div class="profile-stats">
        <button
          v-for="item in statItems"
          :key="item.key"
          class="profile-stat"
          type="button"
          @click="handleStatClick(item.key)"
        >
          <strong>{{ item.value }}</strong>
          <span>{{ item.label }}</span>
        </button>
      </div>
    </section>

    <p v-if="profileError" class="profile-error">
      <AppIcon name="alert" :size="15" />
      <span>{{ profileError }}</span>
      <button type="button" class="profile-retry" @click="loadProfile">重试</button>
    </p>

    <section id="footprint-card" class="profile-card footprint-card">
      <div class="footprint-head">
        <div>
          <h2>足迹打卡</h2>
          <p>点亮你去过的城市，记录旅行足迹</p>
        </div>
        <span class="footprint-count">已点亮 {{ footprints.length }} 座</span>
      </div>

      <div v-if="profileLoading && !cities.length" class="footprint-state">
        正在加载城市…
      </div>
      <div v-else-if="!cities.length" class="footprint-state">暂无可打卡城市</div>
      <div v-else class="footprint-grid">
        <button
          v-for="cityItem in cities"
          :key="cityItem.id"
          type="button"
          class="footprint-chip"
          :class="{ visited: footprintCityIds.has(cityItem.id) }"
          :disabled="footprintSavingId === cityItem.id"
          @click="toggleFootprint(cityItem)"
        >
          <span>{{ cityItem.name }}</span>
          <span
            v-if="footprintCityIds.has(cityItem.id)"
            class="footprint-check"
            aria-hidden="true"
          >
            ✓
          </span>
        </button>
      </div>
      <p v-if="footprints.length" class="footprint-recent">
        最近打卡：{{ footprints[0].cityName }} · {{ formatVisitedAt(footprints[0].visitedAt) }}
      </p>
    </section>

    <section class="profile-card">
      <div class="quick-grid">
        <button
          v-for="action in quickActions"
          :key="action.label"
          class="quick-item"
          type="button"
          @click="showToast('功能开发中，敬请期待')"
        >
          <span
            class="quick-icon"
            :style="{ background: action.background, color: action.color }"
          >
            <AppIcon :name="action.icon" :size="20" />
          </span>
          <span>{{ action.label }}</span>
        </button>
      </div>
    </section>

    <section class="profile-card menu-card">
      <button
        v-for="item in menuItems"
        :key="item.label"
        class="menu-row"
        type="button"
        @click="showToast('功能开发中，敬请期待')"
      >
        <span class="menu-icon"><AppIcon :name="item.icon" :size="17" /></span>
        <span class="menu-label">{{ item.label }}</span>
        <span v-if="item.extra" class="menu-extra">{{ item.extra }}</span>
        <AppIcon name="chevron-right" :size="16" class="menu-arrow" />
      </button>
    </section>

    <section v-if="isAdmin" class="profile-card menu-card">
      <button
        class="menu-row"
        type="button"
        @click="router.push({ name: 'admin-dashboard' })"
      >
        <span class="menu-icon admin-menu-icon"><AppIcon name="shield" :size="17" /></span>
        <span class="menu-label">管理后台</span>
        <span class="menu-extra">ADMIN</span>
        <AppIcon name="chevron-right" :size="16" class="menu-arrow" />
      </button>
    </section>

    <section class="profile-card menu-card logout-card">
      <button class="menu-row logout-row" type="button" @click="handleLogout">
        <span class="menu-icon"><AppIcon name="arrow-left" :size="17" /></span>
        <span class="menu-label">退出登录</span>
        <AppIcon name="chevron-right" :size="16" class="menu-arrow" />
      </button>
    </section>

    <p class="version">漫游计划 v1.0.0 · 让每一段旅程都有计划</p>

    <Transition name="toast">
      <div v-if="toastText" class="toast">{{ toastText }}</div>
    </Transition>
  </div>
</template>

<style scoped>
.profile-page {
  position: relative;
  background: linear-gradient(180deg, #eaf5f3 0%, var(--bg) 32%);
  scroll-behavior: smooth;
}

/*
 * .page 是 flex 纵向容器；.profile-hero 设置了 overflow: hidden 后自动最小高度为 0，
 * 内容超出视口时会被压缩而不是触发滚动，导致头像被下边界裁切。
 * 禁止所有直接子项收缩，内容超出时由 .page-scroll 纵向滚动。
 */
.profile-page > * {
  flex-shrink: 0;
}

.profile-hero {
  position: relative;
  margin: 16px 18px;
  padding: 22px 20px 18px;
  border-radius: 26px;
  color: #fff;
  background: linear-gradient(150deg, #12968d 0%, #0c7881 55%, #0b5f75 100%);
  overflow: hidden;
  box-shadow: 0 18px 36px rgba(11, 110, 116, 0.22);
}

.profile-hero::before {
  content: "";
  position: absolute;
  right: -70px;
  top: -80px;
  width: 190px;
  height: 190px;
  border-radius: 50%;
  background: radial-gradient(
    circle at 40% 40%,
    rgba(255, 255, 255, 0.28),
    rgba(255, 255, 255, 0) 70%
  );
}

.profile-top {
  position: relative;
  display: flex;
  align-items: center;
  gap: 14px;
  min-width: 0;
}

.profile-avatar {
  width: 62px;
  height: 62px;
  flex: 0 0 62px;
  border-radius: 22px;
  display: grid;
  place-items: center;
  overflow: hidden;
  font-size: 24px;
  font-weight: 800;
  color: #8a4d14;
  background: linear-gradient(145deg, #ffe6c2, #ffcf9b);
  box-shadow: 0 8px 20px rgba(0, 0, 0, 0.16);
}

.profile-avatar img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.profile-info {
  flex: 1;
  min-width: 0;
  overflow: hidden;
}

.profile-info h1 {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 20px;
  line-height: 1.35;
  font-weight: 800;
  letter-spacing: 0.5px;
}

.profile-id {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  margin-top: 3px;
  font-size: 10.5px;
  line-height: 1.4;
  color: rgba(255, 255, 255, 0.6);
}

.level-pill {
  display: inline-block;
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  vertical-align: top;
  margin-top: 7px;
  padding: 3px 9px;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.2);
  background: rgba(255, 255, 255, 0.16);
  font-size: 10.5px;
  line-height: 1.4;
  color: #ffe4bd;
}

.profile-hero .icon-btn {
  flex-shrink: 0;
  background: rgba(255, 255, 255, 0.14);
  color: #fff;
}

.profile-stats {
  position: relative;
  display: flex;
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px solid rgba(255, 255, 255, 0.16);
}

.profile-stat {
  position: relative;
  flex: 1;
  text-align: center;
  color: #fff;
}

.profile-stat + .profile-stat::before {
  content: "";
  position: absolute;
  left: 0;
  top: 50%;
  transform: translateY(-50%);
  width: 1px;
  height: 24px;
  background: rgba(255, 255, 255, 0.14);
}

.profile-stat strong {
  display: block;
  font-size: 18px;
  font-weight: 800;
}

.profile-stat span {
  display: block;
  margin-top: 3px;
  font-size: 10.5px;
  color: rgba(255, 255, 255, 0.62);
}

.profile-card {
  margin: 0 18px 14px;
  padding: 18px 14px;
  border-radius: 22px;
  background: var(--surface);
  box-shadow: var(--shadow-card);
}

.profile-error {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 0 18px 14px;
  padding: 10px 12px;
  border-radius: 14px;
  background: var(--danger-soft);
  color: var(--danger);
  font-size: 12px;
  line-height: 1.5;
}

.profile-error :deep(svg) {
  flex-shrink: 0;
}

.profile-error span {
  flex: 1;
  min-width: 0;
}

.profile-retry {
  flex-shrink: 0;
  padding: 4px 10px;
  border-radius: 999px;
  background: #fff;
  color: var(--brand-deep);
  font-size: 11.5px;
  font-weight: 600;
}

.footprint-card {
  padding: 16px 14px 14px;
}

.footprint-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 12px;
}

.footprint-head h2 {
  font-size: 14.5px;
  font-weight: 700;
}

.footprint-head p {
  margin-top: 4px;
  font-size: 10.5px;
  color: var(--ink-3);
}

.footprint-count {
  flex-shrink: 0;
  padding: 3px 9px;
  border-radius: 999px;
  background: var(--brand-soft);
  color: var(--brand-deep);
  font-size: 10.5px;
  font-weight: 600;
}

.footprint-state {
  padding: 18px 10px;
  border-radius: 13px;
  background: var(--surface-soft);
  color: var(--ink-3);
  font-size: 12px;
  text-align: center;
}

.footprint-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 8px;
}

.footprint-chip {
  position: relative;
  padding: 10px 4px;
  border-radius: 12px;
  border: 1.5px solid transparent;
  background: var(--surface-soft);
  color: var(--ink-2);
  font-size: 12.5px;
  transition: all 0.15s ease;
}

.footprint-chip:active {
  transform: scale(0.96);
}

.footprint-chip:disabled {
  opacity: 0.6;
}

.footprint-chip.visited {
  background: var(--brand-soft);
  border-color: rgba(15, 143, 138, 0.45);
  color: var(--brand-deep);
  font-weight: 700;
}

.footprint-check {
  position: absolute;
  top: 2px;
  right: 5px;
  font-size: 9px;
  color: var(--brand);
}

.footprint-recent {
  margin-top: 12px;
  font-size: 10.5px;
  color: var(--ink-3);
}

.quick-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 6px;
}

.quick-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 8px 2px;
  border-radius: 14px;
  font-size: 11.5px;
  color: var(--ink-2);
  transition: background 0.15s ease;
}

.quick-item:active {
  background: var(--surface-soft);
}

.quick-icon {
  width: 42px;
  height: 42px;
  border-radius: 14px;
  display: grid;
  place-items: center;
}

.menu-card {
  padding: 6px 16px;
}

.menu-row {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 14px 0;
  border-bottom: 1px solid #f1f5f6;
  font-size: 13.5px;
  color: var(--ink);
  text-align: left;
}

.menu-row:last-child {
  border-bottom: 0;
}

.menu-row:active {
  opacity: 0.7;
}

.menu-icon {
  width: 30px;
  height: 30px;
  flex-shrink: 0;
  border-radius: 9px;
  display: grid;
  place-items: center;
  background: var(--surface-soft);
  color: var(--ink-2);
}

.admin-menu-icon {
  background: var(--brand-soft);
  color: var(--brand-deep);
}

.menu-label {
  flex: 1;
}

.menu-extra {
  font-size: 11.5px;
  color: var(--ink-3);
}

.menu-arrow {
  color: #c3d0d5;
}

.logout-card {
  padding-top: 0;
  padding-bottom: 0;
}

.logout-row {
  color: var(--danger);
}

.logout-row .menu-icon {
  background: var(--danger-soft);
  color: var(--danger);
}

.version {
  padding: 10px 0 26px;
  text-align: center;
  font-size: 10.5px;
  color: #aabcc2;
}

.toast {
  position: fixed;
  left: 50%;
  bottom: 96px;
  z-index: 50;
  transform: translateX(-50%);
  padding: 9px 16px;
  border-radius: 999px;
  background: rgba(16, 32, 39, 0.86);
  color: #fff;
  font-size: 12px;
  white-space: nowrap;
  box-shadow: 0 10px 30px rgba(0, 0, 0, 0.2);
}

.toast-enter-active,
.toast-leave-active {
  transition:
    opacity 0.2s ease,
    transform 0.2s ease;
}

.toast-enter-from,
.toast-leave-to {
  opacity: 0;
  transform: translate(-50%, 6px);
}
</style>

<script setup>
import { onBeforeUnmount, ref } from 'vue'
import { useRouter } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import { logout } from '../stores/auth'

const router = useRouter()

const stats = [
  { label: '收藏', value: 12 },
  { label: '足迹城市', value: 8 },
  { label: '生成行程', value: 5 },
]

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

const toastText = ref('')
let toastTimer = null

function showToast(message) {
  toastText.value = message
  if (toastTimer) clearTimeout(toastTimer)
  toastTimer = window.setTimeout(() => {
    toastText.value = ''
  }, 1800)
}

function handleLogout() {
  logout()
  router.replace({ name: 'login' })
}

onBeforeUnmount(() => {
  if (toastTimer) clearTimeout(toastTimer)
})
</script>

<template>
  <div class="page page-scroll profile-page">
    <section class="profile-hero">
      <div class="profile-top">
        <div class="profile-avatar">旅</div>
        <div class="profile-info">
          <h1>旅行家小野</h1>
          <p class="profile-id">ID: ROAM-20251201</p>
          <span class="level-pill">LV.4 · 环游探索者</span>
        </div>
        <button class="icon-btn" aria-label="设置" @click="showToast('设置功能暂未开放')">
          <AppIcon name="settings" :size="18" />
        </button>
      </div>

      <div class="profile-stats">
        <button
          v-for="item in stats"
          :key="item.label"
          class="profile-stat"
          type="button"
          @click="showToast('个人数据功能暂未开放')"
        >
          <strong>{{ item.value }}</strong>
          <span>{{ item.label }}</span>
        </button>
      </div>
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
}

.profile-avatar {
  width: 62px;
  height: 62px;
  flex-shrink: 0;
  border-radius: 22px;
  display: grid;
  place-items: center;
  font-size: 24px;
  font-weight: 800;
  color: #8a4d14;
  background: linear-gradient(145deg, #ffe6c2, #ffcf9b);
  box-shadow: 0 8px 20px rgba(0, 0, 0, 0.16);
}

.profile-info {
  flex: 1;
  min-width: 0;
}

.profile-info h1 {
  font-size: 20px;
  font-weight: 800;
  letter-spacing: 0.5px;
}

.profile-id {
  margin-top: 3px;
  font-size: 10.5px;
  color: rgba(255, 255, 255, 0.6);
}

.level-pill {
  display: inline-block;
  margin-top: 7px;
  padding: 3px 9px;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.2);
  background: rgba(255, 255, 255, 0.16);
  font-size: 10.5px;
  color: #ffe4bd;
}

.profile-hero .icon-btn {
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

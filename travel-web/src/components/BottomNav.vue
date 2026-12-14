<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import AppIcon from './AppIcon.vue'

const route = useRoute()

const tabs = [
  { path: '/', label: '主页', icon: 'home' },
  { path: '/plans', label: '行程', icon: 'calendar' },
  { path: '/chat', label: '对话', icon: 'chat' },
  { path: '/profile', label: '我的', icon: 'user' },
]

const activePath = computed(() => route.path)
</script>

<template>
  <nav class="tabbar">
    <RouterLink
      v-for="tab in tabs"
      :key="tab.path"
      :to="tab.path"
      class="tab"
      :class="{ active: activePath === tab.path }"
    >
      <span class="tab-icon"><AppIcon :name="tab.icon" :size="21" /></span>
      <span class="tab-label">{{ tab.label }}</span>
    </RouterLink>
  </nav>
</template>

<style scoped>
.tabbar {
  flex-shrink: 0;
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  padding: 8px 18px calc(8px + var(--safe-bottom));
  background: rgba(255, 255, 255, 0.92);
  backdrop-filter: blur(18px);
  -webkit-backdrop-filter: blur(18px);
  border-top: 1px solid rgba(226, 235, 238, 0.9);
  z-index: 20;
}

.tab {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 3px;
  padding: 5px 0;
  color: var(--ink-3);
  font-size: 10.5px;
  font-weight: 500;
  transition: color 0.15s ease;
}

.tab-icon {
  width: 44px;
  height: 28px;
  display: grid;
  place-items: center;
  border-radius: 999px;
  transition:
    background 0.2s ease,
    color 0.2s ease,
    transform 0.2s ease;
}

.tab.active {
  color: var(--brand-deep);
  font-weight: 700;
}

.tab.active .tab-icon {
  background: var(--brand-soft);
  color: var(--brand-deep);
}

.tab:active .tab-icon {
  transform: scale(0.92);
}
</style>

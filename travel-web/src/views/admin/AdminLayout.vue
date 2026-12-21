<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppIcon from '../../components/AppIcon.vue'
import { authState } from '../../stores/auth'
import '../../styles/admin.css'

const route = useRoute()
const router = useRouter()

const tabs = [
  { name: 'admin-dashboard', label: '看板', icon: 'chart' },
  { name: 'admin-users', label: '用户', icon: 'users' },
  { name: 'admin-cities', label: '城市', icon: 'map-pin' },
  { name: 'admin-plans', label: '行程', icon: 'calendar' },
]

const activeName = computed(() => route.name)
const operatorName = computed(
  () => authState.user?.nickname || authState.user?.username || '管理员',
)

// 直接退出管理后台回到功能页；用 replace 避免浏览器后退再次进入管理后台
function goBack() {
  router.replace({ name: 'profile' })
}

// 页签切换用 replace，不产生历史记录，避免返回键在管理后台页签之间来回跳
function switchTab(name) {
  if (name === activeName.value) return
  router.replace({ name })
}
</script>

<template>
  <div class="page admin-layout">
    <header class="admin-head">
      <button class="icon-btn" type="button" aria-label="退出管理后台" @click="goBack">
        <AppIcon name="arrow-left" :size="18" />
      </button>
      <div class="admin-head-main">
        <p class="admin-eyebrow">ADMIN CONSOLE</p>
        <h1>管理后台</h1>
        <p class="admin-head-sub">{{ operatorName }} · ADMIN</p>
      </div>
    </header>

    <nav class="admin-tabs">
      <button
        v-for="tab in tabs"
        :key="tab.name"
        class="admin-tab"
        type="button"
        :class="{ active: activeName === tab.name }"
        @click="switchTab(tab.name)"
      >
        <AppIcon :name="tab.icon" :size="14" />
        <span>{{ tab.label }}</span>
      </button>
    </nav>

    <div class="admin-content">
      <RouterView />
    </div>
  </div>
</template>

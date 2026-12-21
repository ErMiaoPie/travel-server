<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import AppIcon from '../../components/AppIcon.vue'
import {
  fetchAdminUsers,
  updateAdminUserRole,
  updateAdminUserStatus,
} from '../../api/admin'
import { authState } from '../../stores/auth'
import { formatDate } from '../../utils/format'

const PAGE_SIZE = 10

const keyword = ref('')
const roleFilter = ref('')
const statusFilter = ref('')

const page = ref(1)
const loading = ref(true)
const errorMessage = ref('')
const pendingKey = ref('')
const data = ref({ page: 1, size: PAGE_SIZE, total: 0, pages: 0, records: [] })

const records = computed(() => data.value.records || [])
const total = computed(() => Number(data.value.total) || 0)
const pages = computed(() => Number(data.value.pages) || 0)

const toastText = ref('')
let toastTimer = null

function showToast(message) {
  toastText.value = message
  if (toastTimer) clearTimeout(toastTimer)
  toastTimer = window.setTimeout(() => {
    toastText.value = ''
  }, 1800)
}

async function load(targetPage = page.value) {
  loading.value = true
  errorMessage.value = ''
  try {
    const result = await fetchAdminUsers({
      page: targetPage,
      size: PAGE_SIZE,
      keyword: keyword.value.trim(),
      role: roleFilter.value,
      status: statusFilter.value,
    })
    if (result) {
      data.value = result
      page.value = Number(result.page) || targetPage
    }
  } catch (error) {
    errorMessage.value = error?.message || '加载用户列表失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  load(1)
}

async function toggleStatus(user) {
  const key = `${user.id}-status`
  if (pendingKey.value) return
  const disabling = user.status === 'ACTIVE'
  const actionText = disabling ? '禁用' : '启用'
  if (!window.confirm(`确定${actionText}用户「${user.username}」吗？`)) return

  pendingKey.value = key
  try {
    await updateAdminUserStatus(user.id, disabling ? 'DISABLED' : 'ACTIVE')
    showToast(`已${actionText} ${user.username}`)
    await load(page.value)
  } catch (error) {
    showToast(error?.message || `${actionText}失败，请稍后重试`)
  } finally {
    pendingKey.value = ''
  }
}

async function toggleRole(user) {
  if (pendingKey.value) return
  const promoting = user.role !== 'ADMIN'
  const actionText = promoting ? '提升为管理员' : '降为普通用户'
  if (!window.confirm(`确定将用户「${user.username}」${actionText}吗？`)) return

  pendingKey.value = `${user.id}-role`
  try {
    await updateAdminUserRole(user.id, promoting ? 'ADMIN' : 'USER')
    showToast(`${user.username} 已${actionText}`)
    await load(page.value)
  } catch (error) {
    showToast(error?.message || '调整角色失败，请稍后重试')
  } finally {
    pendingKey.value = ''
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
        <h2 class="admin-view-title">用户管理</h2>
        <p class="admin-view-sub">
          {{ total ? `共 ${total} 位用户` : '管理注册用户的角色与启用状态' }}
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
        <input
          v-model="keyword"
          type="text"
          placeholder="用户名 / 昵称"
          maxlength="50"
        />
      </label>
      <select v-model="roleFilter" class="admin-select" aria-label="角色筛选" @change="handleSearch">
        <option value="">全部角色</option>
        <option value="USER">USER</option>
        <option value="ADMIN">ADMIN</option>
      </select>
      <select v-model="statusFilter" class="admin-select" aria-label="状态筛选" @change="handleSearch">
        <option value="">全部状态</option>
        <option value="ACTIVE">启用</option>
        <option value="DISABLED">禁用</option>
      </select>
      <button class="admin-btn" type="submit" :disabled="loading">搜索</button>
    </form>

    <p v-if="errorMessage" class="admin-error">
      <AppIcon name="alert" :size="15" />
      <span>{{ errorMessage }}</span>
    </p>

    <div v-if="loading && !records.length" class="admin-state">
      <AppIcon name="compass" :size="30" />
      <p>正在加载用户…</p>
    </div>

    <div v-else-if="!records.length" class="admin-state">
      <AppIcon name="users" :size="28" />
      <p>没有符合条件的用户</p>
    </div>

    <section v-else class="admin-list">
      <article v-for="user in records" :key="user.id" class="admin-card">
        <div class="admin-card-head">
          <h3 class="admin-card-title">{{ user.username }}</h3>
          <span class="admin-badge" :class="user.role === 'ADMIN' ? 'accent' : 'muted'">
            {{ user.role === 'ADMIN' ? '管理员' : '普通用户' }}
          </span>
          <span class="admin-badge" :class="{ danger: user.status !== 'ACTIVE' }">
            {{ user.status === 'ACTIVE' ? '启用' : '已禁用' }}
          </span>
        </div>
        <div class="admin-meta">
          <span><AppIcon name="user" :size="12" />{{ user.nickname || '未设置昵称' }}</span>
          <span>ID: #{{ user.id }}</span>
          <span><AppIcon name="calendar" :size="12" />{{ formatDate(user.createdAt) }}</span>
        </div>
        <div class="admin-actions">
          <button
            class="admin-btn sm"
            :class="user.status === 'ACTIVE' ? 'danger' : 'ok'"
            type="button"
            :disabled="Boolean(pendingKey) || user.id === authState.user?.id"
            :title="user.id === authState.user?.id ? '不能操作当前登录管理员' : ''"
            @click="toggleStatus(user)"
          >
            <AppIcon :name="user.status === 'ACTIVE' ? 'ban' : 'check'" :size="13" />
            <span>{{ user.status === 'ACTIVE' ? '禁用' : '启用' }}</span>
          </button>
          <button
            class="admin-btn sm ghost"
            type="button"
            :disabled="Boolean(pendingKey) || (user.role === 'ADMIN' && user.id === authState.user?.id)"
            :title="user.role === 'ADMIN' && user.id === authState.user?.id ? '不能降级当前登录管理员' : ''"
            @click="toggleRole(user)"
          >
            <AppIcon name="shield" :size="13" />
            <span>{{ user.role === 'ADMIN' ? '降为普通用户' : '设为管理员' }}</span>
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
      <div v-if="toastText" class="admin-toast">{{ toastText }}</div>
    </Transition>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import AppIcon from '../../components/AppIcon.vue'
import {
  createAdminCity,
  deleteAdminCity,
  fetchAdminCities,
  updateAdminCity,
} from '../../api/admin'
import { formatDateTime } from '../../utils/format'

const PAGE_SIZE = 10

const keyword = ref('')
const statusFilter = ref('')

const page = ref(1)
const loading = ref(true)
const errorMessage = ref('')
const data = ref({ page: 1, size: PAGE_SIZE, total: 0, pages: 0, records: [] })

const sheetOpen = ref(false)
const editingId = ref(null)
const saving = ref(false)
const deletingId = ref(null)
const formError = ref('')
const form = reactive({
  name: '',
  province: '',
  coverUrl: '',
  hot: false,
  description: '',
  status: 'ACTIVE',
})

const records = computed(() => data.value.records || [])
const total = computed(() => Number(data.value.total) || 0)
const pages = computed(() => Number(data.value.pages) || 0)
const sheetTitle = computed(() => (editingId.value ? '编辑城市' : '新增城市'))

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
    const result = await fetchAdminCities({
      page: targetPage,
      size: PAGE_SIZE,
      keyword: keyword.value.trim(),
      status: statusFilter.value,
    })
    if (result) {
      data.value = result
      page.value = Number(result.page) || targetPage
    }
  } catch (error) {
    errorMessage.value = error?.message || '加载城市列表失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  load(1)
}

function openCreate() {
  editingId.value = null
  formError.value = ''
  Object.assign(form, {
    name: '',
    province: '',
    coverUrl: '',
    hot: false,
    description: '',
    status: 'ACTIVE',
  })
  sheetOpen.value = true
}

function openEdit(city) {
  editingId.value = city.id
  formError.value = ''
  Object.assign(form, {
    name: city.name || '',
    province: city.province || '',
    coverUrl: city.coverUrl || '',
    hot: Boolean(city.hot),
    description: city.description || '',
    status: city.status || 'ACTIVE',
  })
  sheetOpen.value = true
}

function closeSheet() {
  if (saving.value) return
  sheetOpen.value = false
}

async function handleSubmit() {
  if (saving.value) return
  formError.value = ''

  const name = form.name.trim()
  if (!name) {
    formError.value = '请输入城市名称'
    return
  }

  const payload = {
    name,
    province: form.province.trim(),
    coverUrl: form.coverUrl.trim() || null,
    hot: Boolean(form.hot),
    description: form.description.trim(),
    status: form.status,
  }

  saving.value = true
  try {
    if (editingId.value) {
      await updateAdminCity(editingId.value, payload)
      showToast('城市已更新')
      await load(page.value)
    } else {
      await createAdminCity(payload)
      showToast('城市已新增')
      await load(1)
    }
    sheetOpen.value = false
  } catch (error) {
    formError.value = error?.message || '保存失败，请稍后重试'
  } finally {
    saving.value = false
  }
}

async function handleDelete(city) {
  if (deletingId.value) return
  if (!window.confirm(`确定删除城市「${city.name}」吗？删除后不可恢复。`)) return

  deletingId.value = city.id
  errorMessage.value = ''
  try {
    await deleteAdminCity(city.id)
    showToast(`已删除 ${city.name}`)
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
        <h2 class="admin-view-title">城市管理</h2>
        <p class="admin-view-sub">
          {{ total ? `共 ${total} 座城市` : '维护首页城市列表与热门城市' }}
        </p>
      </div>
      <button class="admin-btn sm" type="button" @click="openCreate">
        <AppIcon name="plus" :size="13" />
        <span>新增</span>
      </button>
    </div>

    <form class="admin-toolbar" @submit.prevent="handleSearch">
      <label class="admin-search">
        <AppIcon name="search" :size="15" />
        <input v-model="keyword" type="text" placeholder="城市名称 / 省份" maxlength="50" />
      </label>
      <select
        v-model="statusFilter"
        class="admin-select"
        aria-label="状态筛选"
        @change="handleSearch"
      >
        <option value="">全部状态</option>
        <option value="ACTIVE">启用</option>
        <option value="DISABLED">停用</option>
      </select>
      <button class="admin-btn" type="submit" :disabled="loading">搜索</button>
    </form>

    <p v-if="errorMessage" class="admin-error">
      <AppIcon name="alert" :size="15" />
      <span>{{ errorMessage }}</span>
    </p>

    <div v-if="loading && !records.length" class="admin-state">
      <AppIcon name="compass" :size="30" />
      <p>正在加载城市…</p>
    </div>

    <div v-else-if="!records.length" class="admin-state">
      <AppIcon name="map-pin" :size="28" />
      <p>没有符合条件的城市</p>
    </div>

    <section v-else class="admin-list">
      <article v-for="city in records" :key="city.id" class="admin-card">
        <div class="admin-card-head">
          <h3 class="admin-card-title">{{ city.name }}</h3>
          <span v-if="city.hot" class="admin-badge accent">热门</span>
          <span class="admin-badge" :class="{ danger: city.status !== 'ACTIVE' }">
            {{ city.status === 'ACTIVE' ? '启用' : '停用' }}
          </span>
        </div>
        <div class="admin-meta">
          <span><AppIcon name="map-pin" :size="12" />{{ city.province || '未填写省份' }}</span>
          <span>ID: #{{ city.id }}</span>
          <span>{{ formatDateTime(city.updatedAt) }}</span>
        </div>
        <p v-if="city.description" class="admin-sub">{{ city.description }}</p>
        <div class="admin-actions">
          <button class="admin-btn sm ok" type="button" @click="openEdit(city)">
            <AppIcon name="edit" :size="13" />
            <span>编辑</span>
          </button>
          <button
            class="admin-btn sm danger"
            type="button"
            :disabled="deletingId === city.id"
            @click="handleDelete(city)"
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
      <div v-if="sheetOpen" class="admin-sheet-mask" @click.self="closeSheet">
        <section class="admin-sheet">
          <div class="admin-sheet-head">
            <h3 class="admin-sheet-title">{{ sheetTitle }}</h3>
            <button class="admin-sheet-close" type="button" aria-label="关闭" @click="closeSheet">
              <AppIcon name="close" :size="16" />
            </button>
          </div>

          <form class="admin-form" @submit.prevent="handleSubmit">
            <label class="admin-field">
              <span>城市名称 *</span>
              <input
                v-model="form.name"
                type="text"
                placeholder="例如：苏州"
                maxlength="50"
              />
            </label>
            <div class="admin-form-row">
              <label class="admin-field">
                <span>所属省份</span>
                <input v-model="form.province" type="text" placeholder="例如：江苏省" maxlength="50" />
              </label>
              <label class="admin-field">
                <span>状态</span>
                <select v-model="form.status">
                  <option value="ACTIVE">启用</option>
                  <option value="DISABLED">停用</option>
                </select>
              </label>
            </div>
            <label class="admin-field">
              <span>封面图 URL</span>
              <input
                v-model="form.coverUrl"
                type="url"
                placeholder="https://..."
                maxlength="500"
              />
            </label>
            <label class="admin-field">
              <span>城市简介</span>
              <textarea
                v-model="form.description"
                placeholder="一句话介绍这座城市"
                maxlength="500"
              />
            </label>
            <label class="admin-check">
              <input v-model="form.hot" type="checkbox" />
              <span>设为热门城市（首页热门推荐展示）</span>
            </label>

            <p v-if="formError" class="admin-error">
              <AppIcon name="alert" :size="15" />
              <span>{{ formError }}</span>
            </p>

            <div class="admin-form-actions">
              <button class="admin-btn ghost" type="button" :disabled="saving" @click="closeSheet">
                取消
              </button>
              <button class="admin-btn" type="submit" :disabled="saving">
                {{ saving ? '保存中…' : '保存' }}
              </button>
            </div>
          </form>
        </section>
      </div>
    </Transition>

    <Transition name="fade">
      <div v-if="toastText" class="admin-toast">{{ toastText }}</div>
    </Transition>
  </div>
</template>

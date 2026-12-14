<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import { register } from '../stores/auth'
import '../styles/auth.css'

const route = useRoute()
const router = useRouter()

const form = reactive({
  username: '',
  password: '',
  confirmPassword: '',
  nickname: '',
})
const loading = ref(false)
const errorMessage = ref('')

function resolveRedirect() {
  const target = route.query.redirect
  return typeof target === 'string' && target.startsWith('/') && !target.startsWith('//')
    ? target
    : '/'
}

function validate() {
  const username = form.username.trim()
  if (!/^[A-Za-z0-9_]{4,20}$/.test(username)) {
    return '用户名需为 4-20 位字母、数字或下划线'
  }
  if (form.password.length < 6 || form.password.length > 32) {
    return '密码长度需为 6-32 个字符'
  }
  if (form.password !== form.confirmPassword) {
    return '两次输入的密码不一致'
  }
  if (form.nickname.trim().length > 50) {
    return '昵称长度不能超过 50 个字符'
  }
  return ''
}

async function handleSubmit() {
  if (loading.value) return
  errorMessage.value = ''

  const message = validate()
  if (message) {
    errorMessage.value = message
    return
  }

  loading.value = true
  try {
    await register({
      username: form.username.trim(),
      password: form.password,
      nickname: form.nickname.trim() || undefined,
    })
    await router.replace(resolveRedirect())
  } catch (error) {
    errorMessage.value = error?.message || '注册失败，请稍后重试'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="page page-scroll auth-page">
    <section class="auth-hero">
      <div class="auth-logo"><AppIcon name="compass" :size="26" /></div>
      <h1>创建账号</h1>
      <p>注册后即可使用 AI 行程规划与对话</p>
    </section>

    <section class="auth-card">
      <form class="auth-form" @submit.prevent="handleSubmit">
        <label class="auth-field">
          <span>用户名</span>
          <input
            v-model="form.username"
            type="text"
            autocomplete="username"
            placeholder="4-20 位字母、数字或下划线"
            maxlength="20"
          />
        </label>
        <label class="auth-field">
          <span>昵称（选填）</span>
          <input
            v-model="form.nickname"
            type="text"
            autocomplete="nickname"
            placeholder="不填默认与用户名相同"
            maxlength="50"
          />
        </label>
        <label class="auth-field">
          <span>密码</span>
          <input
            v-model="form.password"
            type="password"
            autocomplete="new-password"
            placeholder="6-32 个字符"
            maxlength="32"
          />
        </label>
        <label class="auth-field">
          <span>确认密码</span>
          <input
            v-model="form.confirmPassword"
            type="password"
            autocomplete="new-password"
            placeholder="请再次输入密码"
            maxlength="32"
          />
        </label>
        <p v-if="errorMessage" class="auth-error">{{ errorMessage }}</p>
        <button class="btn-primary" type="submit" :disabled="loading">
          {{ loading ? '注册中…' : '注册并登录' }}
        </button>
      </form>

      <p class="auth-switch">
        已有账号？
        <RouterLink :to="{ name: 'login', query: route.query }">去登录</RouterLink>
      </p>
    </section>
  </div>
</template>

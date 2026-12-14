<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import { login } from '../stores/auth'
import '../styles/auth.css'

const route = useRoute()
const router = useRouter()

const form = reactive({ username: '', password: '' })
const loading = ref(false)
const errorMessage = ref('')

function resolveRedirect() {
  const target = route.query.redirect
  // 只允许站内路径，避免 redirect 被利用做外跳
  return typeof target === 'string' && target.startsWith('/') && !target.startsWith('//')
    ? target
    : '/'
}

async function handleSubmit() {
  if (loading.value) return
  errorMessage.value = ''

  if (!form.username.trim() || !form.password) {
    errorMessage.value = '请输入用户名和密码'
    return
  }

  loading.value = true
  try {
    await login({ username: form.username.trim(), password: form.password })
    await router.replace(resolveRedirect())
  } catch (error) {
    errorMessage.value = error?.message || '登录失败，请稍后重试'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="page page-scroll auth-page">
    <section class="auth-hero">
      <div class="auth-logo"><AppIcon name="compass" :size="26" /></div>
      <h1>欢迎回来</h1>
      <p>登录后继续规划你的下一段旅程</p>
    </section>

    <section class="auth-card">
      <form class="auth-form" @submit.prevent="handleSubmit">
        <label class="auth-field">
          <span>用户名</span>
          <input
            v-model="form.username"
            type="text"
            autocomplete="username"
            placeholder="请输入用户名"
            maxlength="50"
          />
        </label>
        <label class="auth-field">
          <span>密码</span>
          <input
            v-model="form.password"
            type="password"
            autocomplete="current-password"
            placeholder="请输入密码"
            maxlength="72"
          />
        </label>
        <p v-if="errorMessage" class="auth-error">{{ errorMessage }}</p>
        <button class="btn-primary" type="submit" :disabled="loading">
          {{ loading ? '登录中…' : '登录' }}
        </button>
      </form>

      <p class="auth-switch">
        还没有账号？
        <RouterLink :to="{ name: 'register', query: route.query }">立即注册</RouterLink>
      </p>
    </section>
  </div>
</template>

import { createRouter, createWebHistory } from 'vue-router'
import HomeView from '../views/HomeView.vue'
import { getToken } from '../api/http'
import { hasResult } from '../stores/travel'

const routes = [
  {
    path: '/',
    name: 'home',
    component: HomeView,
    meta: { tab: true, title: '主页', requiresAuth: true },
  },
  {
    path: '/chat',
    name: 'chat',
    component: () => import('../views/ChatView.vue'),
    meta: { tab: true, title: '对话', requiresAuth: true },
  },
  {
    path: '/profile',
    name: 'profile',
    component: () => import('../views/ProfileView.vue'),
    meta: { tab: true, title: '我的', requiresAuth: true },
  },
  {
    path: '/detail',
    name: 'detail',
    component: () => import('../views/DetailView.vue'),
    meta: { title: '行程详情', requiresAuth: true },
  },
  {
    path: '/login',
    name: 'login',
    component: () => import('../views/LoginView.vue'),
    meta: { title: '登录', guestOnly: true },
  },
  {
    path: '/register',
    name: 'register',
    component: () => import('../views/RegisterView.vue'),
    meta: { title: '注册', guestOnly: true },
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: '/',
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

router.beforeEach((to) => {
  const token = getToken()

  // 未登录访问业务页面时跳转登录，并记录来源地址
  if (to.meta.requiresAuth && !token) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  // 已登录时不再展示登录/注册页
  if (to.meta.guestOnly && token) {
    return { name: 'home' }
  }
  // 没有生成过行程时，直接访问详情页回退到主页
  if (to.name === 'detail' && !hasResult()) {
    return { name: 'home' }
  }
  return true
})

router.afterEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} · 漫游计划` : '漫游计划'
})

export default router

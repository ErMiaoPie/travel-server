import { createRouter, createWebHistory } from 'vue-router'
import HomeView from '../views/HomeView.vue'
import { getToken } from '../api/http'
import { authState, loadCurrentUser } from '../stores/auth'

const routes = [
  {
    path: '/',
    name: 'home',
    component: HomeView,
    meta: { tab: true, title: '主页', requiresAuth: true },
  },
  {
    path: '/plans',
    name: 'plans',
    component: () => import('../views/PlansView.vue'),
    meta: { tab: true, title: '我的行程', requiresAuth: true },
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
    path: '/admin',
    component: () => import('../views/admin/AdminLayout.vue'),
    redirect: { name: 'admin-dashboard' },
    meta: { requiresAuth: true, requiresAdmin: true, title: '管理后台' },
    children: [
      {
        path: 'dashboard',
        name: 'admin-dashboard',
        component: () => import('../views/admin/AdminDashboardView.vue'),
        meta: { requiresAuth: true, requiresAdmin: true, title: '数据看板' },
      },
      {
        path: 'users',
        name: 'admin-users',
        component: () => import('../views/admin/AdminUsersView.vue'),
        meta: { requiresAuth: true, requiresAdmin: true, title: '用户管理' },
      },
      {
        path: 'cities',
        name: 'admin-cities',
        component: () => import('../views/admin/AdminCitiesView.vue'),
        meta: { requiresAuth: true, requiresAdmin: true, title: '城市管理' },
      },
      {
        path: 'plans',
        name: 'admin-plans',
        component: () => import('../views/admin/AdminPlansView.vue'),
        meta: { requiresAuth: true, requiresAdmin: true, title: '行程管理' },
      },
    ],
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

router.beforeEach(async (to) => {
  const token = getToken()

  // 未登录访问业务页面时跳转登录，并记录来源地址
  if (to.meta.requiresAuth && !token) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  // 已登录时不再展示登录/注册页
  if (to.meta.guestOnly && token) {
    return { name: 'home' }
  }
  // 管理端页面需要 ADMIN 角色，角色以服务端返回的当前用户信息为准
  if (to.meta.requiresAdmin) {
    if (!authState.user) {
      try {
        await loadCurrentUser()
      } catch {
        return { name: 'login', query: { redirect: to.fullPath } }
      }
    }
    if (authState.user?.role !== 'ADMIN') {
      return { name: 'home' }
    }
  }
  // 详情页必须带行程 ID
  if (to.name === 'detail' && !to.query.id) {
    return { name: 'home' }
  }
  return true
})

router.afterEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} · 漫游计划` : '漫游计划'
})

export default router

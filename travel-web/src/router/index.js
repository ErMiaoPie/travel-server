import { createRouter, createWebHistory } from 'vue-router'
import HomeView from '../views/HomeView.vue'
import { hasResult } from '../stores/travel'

const routes = [
  {
    path: '/',
    name: 'home',
    component: HomeView,
    meta: { tab: true, title: '主页' },
  },
  {
    path: '/chat',
    name: 'chat',
    component: () => import('../views/ChatView.vue'),
    meta: { tab: true, title: '对话' },
  },
  {
    path: '/profile',
    name: 'profile',
    component: () => import('../views/ProfileView.vue'),
    meta: { tab: true, title: '我的' },
  },
  {
    path: '/detail',
    name: 'detail',
    component: () => import('../views/DetailView.vue'),
    meta: { title: '行程详情' },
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

// 没有生成过行程时，直接访问详情页回退到主页
router.beforeEach((to) => {
  if (to.name === 'detail' && !hasResult()) {
    return { name: 'home' }
  }
  return true
})

router.afterEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} · 漫游计划` : '漫游计划'
})

export default router

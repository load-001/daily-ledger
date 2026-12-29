import { createRouter, createWebHistory } from 'vue-router'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', name: 'login', component: () => import('../views/LoginView.vue') },
    { path: '/', name: 'home', component: () => import('../views/HomeView.vue') },
    { path: '/expenses', name: 'expenses', component: () => import('../views/ExpensesView.vue') },
    { path: '/reports', name: 'reports', component: () => import('../views/ReportsView.vue') },
    { path: '/feedback', name: 'feedback', component: () => import('../views/FeedbackView.vue') },
    { path: '/admin', name: 'admin', component: () => import('../views/AdminView.vue'), meta: { requiresAdmin: true } },
  ],
})

// 进需要登录的页面前先确认登录态；不这样的话页面组件会先发出一连串 401 请求
router.beforeEach(async (to) => {
  if (to.path === '/login') return true
  try {
    const res = await fetch('/api/auth/me', { credentials: 'include' })
    if (!res.ok) return '/login'
    const me = await res.json()
    if (to.meta.requiresAdmin && me.role !== 'ADMIN') return '/'
    if (me.role === 'ADMIN' && !to.path.startsWith('/admin')) return '/admin'
    return true
  } catch {
    return '/login'
  }
})

export default router
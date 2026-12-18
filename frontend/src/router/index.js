import { createRouter, createWebHistory } from 'vue-router'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', name: 'login', component: () => import('../views/LoginView.vue') },
    { path: '/', name: 'home', component: () => import('../views/HomeView.vue') },
    { path: '/expenses', name: 'expenses', component: () => import('../views/ExpensesView.vue') },
    { path: '/reports', name: 'reports', component: () => import('../views/ReportsView.vue') },
  ],
})

export default router

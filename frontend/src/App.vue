<script setup>
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api, resetCsrf } from './api/client.js'
import { todayStr } from './utils/format.js'

const route = useRoute()
const router = useRouter()
const me = ref(null)

const d = todayStr().split('-')
const issueDate = d[0] + ' 年 ' + Number(d[1]) + ' 月 ' + Number(d[2]) + ' 日'

watch(() => route.path, async (path) => {
  if (path === '/login') {
    me.value = null
    return
  }
  try {
    me.value = await api('/api/auth/me')
  } catch {
    me.value = null
  }
}, { immediate: true })

async function logout() {
  try { await api('/api/auth/logout', { method: 'POST' }) } catch {}
  resetCsrf()
  await router.push('/login')
}
</script>

<template>
  <header v-if="route.path !== '/login'" class="masthead">
    <div class="container">
      <div class="masthead-top">
        <span>DAILY LEDGER</span>
        <span class="d-none d-sm-inline">{{ issueDate }}</span>
        <span>个人财务小报 · 创刊号</span>
      </div>

      <div class="masthead-title-row">
        <RouterLink class="masthead-name" to="/">日账</RouterLink>
        <span class="masthead-sub d-none d-xl-inline">一日一记，量入为出</span>
      </div>

      <nav class="masthead-nav" aria-label="主导航">
        <RouterLink to="/" class="masthead-link" :class="{ active: route.path === '/' }">今日要闻</RouterLink>
        <RouterLink to="/expenses" class="masthead-link" :class="{ active: route.path === '/expenses' }">账本流水</RouterLink>
        <RouterLink to="/reports" class="masthead-link" :class="{ active: route.path === '/reports' }">月末月报</RouterLink>
        <RouterLink v-if="me?.role === 'ADMIN'" to="/admin" class="masthead-link" :class="{ active: route.path === '/admin' }">管理</RouterLink>

        <span class="masthead-account ms-auto">
          <span class="d-none d-md-inline me-2">{{ me?.email }}</span>
          <button class="btn btn-sm btn-outline-secondary" @click="logout">退出</button>
        </span>
      </nav>
    </div>
  </header>
  <RouterView />
</template>
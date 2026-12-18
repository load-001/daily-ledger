<script setup>
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from './api/client.js'

const route = useRoute()
const router = useRouter()
const me = ref(null)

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
  await router.push('/login')
}
</script>

<template>
  <nav v-if="route.path !== '/login'" class="navbar bg-white border-bottom mb-3">
    <div class="container align-items-center gap-2 flex-nowrap">
      <RouterLink class="navbar-brand me-2 fw-semibold" to="/">日账</RouterLink>
      <div class="d-flex align-items-center gap-1 gap-md-3">
        <RouterLink class="nav-link px-1" to="/" :class="{ 'fw-bold': route.path === '/' }">首页</RouterLink>
        <RouterLink class="nav-link px-1" to="/expenses" :class="{ 'fw-bold': route.path === '/expenses' }">流水</RouterLink>
        <RouterLink class="nav-link px-1" to="/reports" :class="{ 'fw-bold': route.path === '/reports' }">月报</RouterLink>
      </div>
      <span class="ms-auto small text-muted d-none d-md-inline me-2">{{ me?.email }}</span>
      <button class="btn btn-sm btn-outline-secondary" @click="logout">退出</button>
    </div>
  </nav>
  <RouterView />
</template>

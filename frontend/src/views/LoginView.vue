<script setup>
import { ref, computed } from 'vue'
import { useRouter } from 'vue-router'
import { api, resetCsrf } from '../api/client.js'

const router = useRouter()
const mode = ref('login')
const email = ref('')
const password = ref('')
const displayName = ref('')
const error = ref('')
const loading = ref(false)

const isRegister = computed(() => mode.value === 'register')

function switchMode() {
  mode.value = isRegister.value ? 'login' : 'register'
  error.value = ''
}

async function submit() {
  error.value = ''
  loading.value = true
  try {
    if (isRegister.value) {
      await api('/api/auth/register', {
        method: 'POST',
        body: { email: email.value, password: password.value, displayName: displayName.value },
      })
    }
    await api('/api/auth/login', {
      method: 'POST',
      body: { email: email.value, password: password.value },
    })
    resetCsrf()
    await router.push('/')
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="d-flex justify-content-center align-items-center vh-100">
    <div class="card shadow-sm" style="width: 380px">
      <div class="card-body p-4">
        <h1 class="h4 mb-4">Daily Ledger / 日账</h1>

        <form @submit.prevent="submit">
          <div class="mb-3" v-if="isRegister">
            <label class="form-label">显示名（可选）</label>
            <input v-model="displayName" class="form-control" maxlength="50" />
          </div>
          <div class="mb-3">
            <label class="form-label">邮箱</label>
            <input v-model="email" type="email" class="form-control" required />
          </div>
          <div class="mb-3">
            <label class="form-label">密码</label>
            <input v-model="password" type="password" class="form-control" minlength="8" required />
          </div>

          <div v-if="error" class="alert alert-danger py-2">{{ error }}</div>

          <button class="btn btn-primary w-100" :disabled="loading">
            {{ loading ? '请稍候…' : (isRegister ? '注册并登录' : '登录') }}
          </button>
        </form>

        <button class="btn btn-link w-100 mt-2" type="button" @click="switchMode">
          {{ isRegister ? '已有账号？去登录' : '没有账号？去注册' }}
        </button>
      </div>
    </div>
  </div>
</template>

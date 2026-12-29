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
    const logged = await api('/api/auth/login', {
      method: 'POST',
      body: { email: email.value, password: password.value },
    })
    resetCsrf()
    await router.push(logged.role === 'ADMIN' ? '/admin' : '/')
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <div class="login-paper">
      <div class="login-flag">DAILY LEDGER · 个人财务小报</div>
      <h1 class="login-logo">日账</h1>
      <div class="login-ornament">VOL. 01 · 创刊号 · 一日一记</div>
      <p class="login-lead">一日一记，才知道钱花去了哪里。</p>
      <div class="login-rule"></div>

      <div class="row g-4 align-items-center">
        <div class="col-lg-6 d-none d-lg-block">
          <div class="login-editorial">
            <div class="page-kicker">本期要目</div>
            <h2 class="login-headline">今天，钱花哪了？</h2>
            <p>把每一笔支出写成一条小新闻：金额、分类、日期、备注。</p>
            <div class="login-toc">
              <div><strong>今日要闻</strong><span>今日总额与分类小计</span></div>
              <div><strong>账本流水</strong><span>按月翻账，分类筛选</span></div>
              <div><strong>月末月报</strong><span>预算、占比、每日趋势</span></div>
            </div>
          </div>
        </div>

        <div class="col-12 col-lg-6">
          <div class="login-box">
            <div class="login-edition">{{ isRegister ? '新读者登记' : '读者登录' }}</div>
            <h2 class="h5 text-center mb-4">{{ isRegister ? '订阅一份日账' : '欢迎回来' }}</h2>

            <form @submit.prevent="submit">
              <div class="mb-3" v-if="isRegister">
                <label class="form-label" for="displayName">显示名（可选）</label>
                <input id="displayName" v-model="displayName" class="form-control" maxlength="50" autocomplete="nickname" />
              </div>
              <div class="mb-3">
                <label class="form-label" for="email">邮箱</label>
                <input id="email" v-model="email" type="email" class="form-control" required autocomplete="username" />
              </div>
              <div class="mb-3">
                <label class="form-label" for="password">密码</label>
                <input id="password" v-model="password" type="password" class="form-control" minlength="8" required
                       :autocomplete="isRegister ? 'new-password' : 'current-password'" />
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
    </div>
  </div>
</template>

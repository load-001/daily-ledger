<script setup>
import { onMounted, ref } from 'vue'
import { api } from '../api/client.js'
import { fmtMoney } from '../utils/format.js'

const loading = ref(true)
const error = ref('')
const actionError = ref('')
const actionMessage = ref('')
const overview = ref(null)
const users = ref([])
const keyword = ref('')
const page = ref(1)
const size = 20
const total = ref(0)
const pages = ref(0)
const busyId = ref(null)

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [o, list] = await Promise.all([
      api('/api/admin/overview'),
      api('/api/admin/users?keyword=' + encodeURIComponent(keyword.value) + '&page=' + page.value + '&size=' + size),
    ])
    overview.value = o
    users.value = list.records
    total.value = list.total
    pages.value = list.pages
    page.value = list.page
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}

async function search() {
  page.value = 1
  await load()
}

async function go(p) {
  if (p < 1 || (pages.value && p > pages.value)) return
  page.value = p
  await load()
}

async function toggle(user) {
  actionError.value = ''
  actionMessage.value = ''
  busyId.value = user.id
  try {
    const next = !user.enabled
    await api('/api/admin/users/' + user.id + '/status', {
      method: 'PATCH',
      body: { enabled: next },
    })
    actionMessage.value = (next ? '已启用：' : '已禁用：') + user.email
    await load()
  } catch (e) {
    actionError.value = e.message
  } finally {
    busyId.value = null
  }
}

onMounted(load)
</script>

<template>
  <div class="container pb-5">
    <div class="page-head d-flex flex-wrap justify-content-between align-items-end gap-2">
      <div>
        <div class="page-kicker">ADMIN DESK</div>
        <h1 class="page-title">管理台</h1>
      </div>
      <div class="small text-muted pb-1">平台概览 · 用户管理 · 操作留痕</div>
    </div>

    <div v-if="error" class="alert alert-danger">{{ error }}</div>
    <div v-if="loading && !overview" class="text-center text-muted py-5">加载中…</div>

    <template v-if="overview">
      <div class="row g-3 mb-3">
        <div class="col-6 col-lg-3">
          <div class="card border-0 shadow-sm h-100">
            <div class="card-body">
              <div class="text-muted small">注册用户</div>
              <div class="display-6">{{ overview.userCount }}</div>
            </div>
          </div>
        </div>
        <div class="col-6 col-lg-3">
          <div class="card border-0 shadow-sm h-100">
            <div class="card-body">
              <div class="text-muted small">启用中</div>
              <div class="display-6">{{ overview.enabledUserCount }}</div>
            </div>
          </div>
        </div>
        <div class="col-6 col-lg-3">
          <div class="card border-0 shadow-sm h-100">
            <div class="card-body">
              <div class="text-muted small">流水笔数</div>
              <div class="display-6">{{ overview.expenseCount }}</div>
            </div>
          </div>
        </div>
        <div class="col-6 col-lg-3">
          <div class="card border-0 shadow-sm h-100">
            <div class="card-body">
              <div class="text-muted small">累计支出</div>
              <div class="display-6">¥{{ fmtMoney(overview.totalExpense) }}</div>
            </div>
          </div>
        </div>
      </div>

      <div class="card border-0 shadow-sm">
        <div class="card-body">
          <form class="d-flex flex-wrap gap-2 mb-3" @submit.prevent="search">
            <input v-model.trim="keyword" class="form-control form-control-sm w-auto flex-grow-1"
                   maxlength="120" placeholder="邮箱 / 显示名" aria-label="搜索用户" />
            <button class="btn btn-sm btn-primary" :disabled="loading">检索</button>
          </form>

          <div v-if="actionError" class="alert alert-danger py-2">{{ actionError }}</div>
          <div v-if="actionMessage" class="alert alert-success py-2">{{ actionMessage }}</div>

          <div v-if="loading" class="text-center text-muted py-4">加载中…</div>
          <div v-else-if="users.length === 0" class="text-center text-muted py-4">没有找到用户</div>
          <div v-else class="table-responsive">
            <table class="table align-middle mb-0">
              <thead>
                <tr>
                  <th>用户</th>
                  <th>角色</th>
                  <th>状态</th>
                  <th>注册日期</th>
                  <th class="text-end">操作</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="u in users" :key="u.id">
                  <td>
                    <div class="fw-semibold">{{ u.displayName || '（无显示名）' }}</div>
                    <div class="small text-muted">{{ u.email }}</div>
                  </td>
                  <td>{{ u.role }}</td>
                  <td>
                    <span :class="u.enabled ? 'text-success' : 'text-danger'">
                      {{ u.enabled ? '已启用' : '已禁用' }}
                    </span>
                  </td>
                  <td class="small text-muted">{{ (u.createdAt || '').slice(0, 10) }}</td>
                  <td class="text-end">
                    <button class="btn btn-sm"
                            :class="u.enabled ? 'btn-outline-danger' : 'btn-outline-secondary'"
                            :disabled="busyId === u.id"
                            @click="toggle(u)">
                      {{ busyId === u.id ? '处理中…' : (u.enabled ? '禁用' : '启用') }}
                    </button>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>

          <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mt-3">
            <span class="small text-muted">共 {{ total }} 人 · 第 {{ pages ? page : 0 }} / {{ pages || 1 }} 页</span>
            <div class="d-flex gap-2">
              <button class="btn btn-sm btn-outline-secondary" :disabled="page <= 1 || loading" @click="go(page - 1)">上一页</button>
              <button class="btn btn-sm btn-outline-secondary" :disabled="page >= pages || loading" @click="go(page + 1)">下一页</button>
            </div>
          </div>
        </div>
      </div>
    </template>
  </div>
</template>

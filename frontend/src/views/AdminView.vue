<script setup>
import { computed, onMounted, ref } from 'vue'
import { api } from '../api/client.js'

const tab = ref('overview')

const overview = ref(null)
const overviewLoading = ref(true)
const overviewError = ref('')

const users = ref([])
const keyword = ref('')
const userPage = ref(1)
const userSize = 20
const userTotal = ref(0)
const userPages = ref(0)
const usersLoading = ref(true)
const usersError = ref('')
const userMessage = ref('')
const userBusyId = ref(null)

const feedbacks = ref([])
const feedbackStatus = ref('')
const feedbackPage = ref(1)
const feedbackSize = 20
const feedbackTotal = ref(0)
const feedbackPages = ref(0)
const feedbackLoading = ref(true)
const feedbackError = ref('')
const feedbackMessage = ref('')
const feedbackBusyId = ref(null)

const auditLogs = ref([])
const auditPage = ref(1)
const auditSize = 20
const auditTotal = ref(0)
const auditPages = ref(0)
const auditLoading = ref(true)
const auditError = ref('')

const typeLabel = { BUG: '问题', SUGGESTION: '建议', OTHER: '其他' }
const statusLabel = { NEW: '新反馈', READ: '已读', RESOLVED: '已处理' }
const actionLabel = { USER_ENABLE: '启用用户', USER_DISABLE: '禁用用户', FEEDBACK_HANDLE: '处理反馈' }

function when(value) {
  return value ? String(value).slice(0, 16) : '—'
}

const activityMax = computed(() => Math.max(1, ...(overview.value?.activityByHour || []).map((h) => h.count)))
const activityTotal = computed(() => (overview.value?.activityByHour || []).reduce((sum, h) => sum + h.count, 0))
const activityPeak = computed(() => {
  let best = null
  for (const h of overview.value?.activityByHour || []) {
    if (!best || h.count > best.count) best = h
  }
  return best && best.count > 0 ? best : null
})

async function loadOverview() {
  overviewLoading.value = true
  overviewError.value = ''
  try {
    overview.value = await api('/api/admin/overview')
  } catch (e) {
    overviewError.value = e.message
  } finally {
    overviewLoading.value = false
  }
}

async function loadUsers() {
  usersLoading.value = true
  usersError.value = ''
  try {
    const data = await api('/api/admin/users?keyword=' + encodeURIComponent(keyword.value) + '&page=' + userPage.value + '&size=' + userSize)
    users.value = data.records
    userTotal.value = data.total
    userPages.value = data.pages
    userPage.value = data.page
  } catch (e) {
    usersError.value = e.message
  } finally {
    usersLoading.value = false
  }
}

async function searchUsers() {
  userPage.value = 1
  await loadUsers()
}

async function goUsers(page) {
  if (page < 1 || (userPages.value && page > userPages.value)) return
  userPage.value = page
  await loadUsers()
}

async function toggleUser(user) {
  userMessage.value = ''
  userBusyId.value = user.id
  try {
    const next = !user.enabled
    await api('/api/admin/users/' + user.id + '/status', { method: 'PATCH', body: { enabled: next } })
    userMessage.value = (next ? '已启用：' : '已禁用：') + user.email
    await Promise.all([loadUsers(), loadOverview(), loadAuditLogs()])
  } catch (e) {
    usersError.value = e.message
  } finally {
    userBusyId.value = null
  }
}

async function loadFeedbacks() {
  feedbackLoading.value = true
  feedbackError.value = ''
  try {
    const data = await api('/api/admin/feedback?status=' + encodeURIComponent(feedbackStatus.value) + '&page=' + feedbackPage.value + '&size=' + feedbackSize)
    feedbacks.value = data.records
    feedbackTotal.value = data.total
    feedbackPages.value = data.pages
    feedbackPage.value = data.page
  } catch (e) {
    feedbackError.value = e.message
  } finally {
    feedbackLoading.value = false
  }
}

async function searchFeedbacks() {
  feedbackPage.value = 1
  await loadFeedbacks()
}

async function goFeedbacks(page) {
  if (page < 1 || (feedbackPages.value && page > feedbackPages.value)) return
  feedbackPage.value = page
  await loadFeedbacks()
}

async function setFeedbackStatus(feedback, status) {
  feedbackMessage.value = ''
  feedbackBusyId.value = feedback.id
  try {
    await api('/api/admin/feedback/' + feedback.id, { method: 'PATCH', body: { status } })
    feedbackMessage.value = (status === 'RESOLVED' ? '已处理：' : '已读：') + (feedback.email || ('反馈 #' + feedback.id))
    await Promise.all([loadFeedbacks(), loadAuditLogs()])
  } catch (e) {
    feedbackError.value = e.message
  } finally {
    feedbackBusyId.value = null
  }
}

async function loadAuditLogs() {
  auditLoading.value = true
  auditError.value = ''
  try {
    const data = await api('/api/admin/audit-logs?page=' + auditPage.value + '&size=' + auditSize)
    auditLogs.value = data.records
    auditTotal.value = data.total
    auditPages.value = data.pages
    auditPage.value = data.page
  } catch (e) {
    auditError.value = e.message
  } finally {
    auditLoading.value = false
  }
}

async function goAudit(page) {
  if (page < 1 || (auditPages.value && page > auditPages.value)) return
  auditPage.value = page
  await loadAuditLogs()
}

onMounted(() => {
  loadOverview()
  loadUsers()
  loadFeedbacks()
  loadAuditLogs()
})
</script>

<template>
  <div class="container pb-5">
    <div class="page-head d-flex flex-wrap justify-content-between align-items-end gap-2">
      <div>
        <div class="page-kicker">ADMIN DESK</div>
        <h1 class="page-title">管理台</h1>
      </div>
      <div class="small text-muted pb-1">只读概览 · 用户管理 · 用户反馈 · 审计记录</div>
    </div>

    <div class="admin-tabs" role="tablist" aria-label="管理台栏目">
      <button type="button" class="admin-tab" :class="{ active: tab === 'overview' }" @click="tab = 'overview'">概览</button>
      <button type="button" class="admin-tab" :class="{ active: tab === 'users' }" @click="tab = 'users'">用户管理</button>
      <button type="button" class="admin-tab" :class="{ active: tab === 'feedback' }" @click="tab = 'feedback'">用户反馈</button>
      <button type="button" class="admin-tab" :class="{ active: tab === 'audit' }" @click="tab = 'audit'">审计日志</button>
    </div>

    <section v-if="tab === 'overview'">
      <div v-if="overviewError" class="alert alert-danger">{{ overviewError }}</div>
      <div v-if="overviewLoading" class="text-center text-muted py-5">加载中…</div>
      <template v-else-if="overview">
        <div class="row g-3">
          <div class="col-6 col-lg-3">
            <div class="card border-0 shadow-sm h-100">
              <div class="card-body">
                <div class="text-muted small">注册用户</div>
                <div class="display-6 admin-stat-number">{{ overview.userCount }}</div>
              </div>
            </div>
          </div>
          <div class="col-6 col-lg-3">
            <div class="card border-0 shadow-sm h-100">
              <div class="card-body">
                <div class="text-muted small">启用中</div>
                <div class="display-6 admin-stat-number">{{ overview.enabledUserCount }}</div>
              </div>
            </div>
          </div>
          <div class="col-6 col-lg-3">
            <div class="card border-0 shadow-sm h-100">
              <div class="card-body">
                <div class="text-muted small">用户反馈</div>
                <div class="display-6 admin-stat-number">{{ overview.feedbackCount }}</div>
              </div>
            </div>
          </div>
          <div class="col-6 col-lg-3">
            <div class="card border-0 shadow-sm h-100">
              <div class="card-body">
                <div class="text-muted small">待处理反馈</div>
                <div class="display-6 admin-stat-number">{{ overview.pendingFeedbackCount }}</div>
              </div>
            </div>
          </div>
        </div>

        <div class="card border-0 shadow-sm mt-3">
          <div class="card-body">
            <div class="d-flex flex-wrap justify-content-between align-items-baseline gap-2 mb-3">
              <h2 class="h5 mb-0">每日使用时段</h2>
              <span class="small text-muted">按支出记录的创建时间 · 0–23 时</span>
            </div>
            <div v-if="activityTotal === 0" class="text-muted small py-3">暂无使用时段数据</div>
            <template v-else>
              <div class="hour-chart" role="img" aria-label="每日使用时段柱状图">
                <div v-for="h in overview.activityByHour" :key="h.hour" class="hour-col"
                     :title="h.hour + ' 时：' + h.count + ' 条记录'">
                  <div class="hour-bar" :style="{ height: h.count ? Math.max(4, h.count / activityMax * 100) + '%' : '0%' }"></div>
                  <div class="hour-label">{{ h.hour % 3 === 0 ? String(h.hour).padStart(2, '0') : '' }}</div>
                </div>
              </div>
              <div class="d-flex flex-wrap gap-2 justify-content-between align-items-baseline mt-2 small text-muted">
                <span>共 {{ activityTotal }} 条记账记录</span>
                <span v-if="activityPeak">高峰：{{ String(activityPeak.hour).padStart(2, '0') }}:00–{{ String(activityPeak.hour).padStart(2, '0') }}:59（{{ activityPeak.count }} 条）</span>
              </div>
              <p class="small text-muted mb-0 mt-2">时段分布来自支出记录的创建时间，只做整体统计，不显示任何金额。</p>
            </template>
          </div>
        </div>

        <div class="card border-0 shadow-sm mt-3">
          <div class="card-body">
            <h2 class="h5">编辑部说明</h2>
            <p class="text-muted mb-0">管理员只能看到用户元数据、反馈和非金额的时段统计，不能查看普通用户的流水明细或金额。用户反馈可在「用户反馈」栏目处理，所有管理操作都会记录到审计日志。</p>
          </div>
        </div>
      </template>
    </section>

    <section v-else-if="tab === 'users'">
      <div v-if="usersError" class="alert alert-danger">{{ usersError }}</div>
      <div v-if="userMessage" class="alert alert-success py-2">{{ userMessage }}</div>
      <div class="card border-0 shadow-sm">
        <div class="card-body">
          <form class="d-flex flex-wrap gap-2 mb-3" @submit.prevent="searchUsers">
            <input v-model.trim="keyword" class="form-control form-control-sm w-auto flex-grow-1"
                   maxlength="120" placeholder="邮箱 / 显示名" aria-label="搜索用户" />
            <button class="btn btn-sm btn-primary" :disabled="usersLoading">检索</button>
          </form>

          <div v-if="usersLoading" class="text-center text-muted py-4">加载中…</div>
          <div v-else-if="users.length === 0" class="text-center text-muted py-4">没有找到用户</div>
          <div v-else class="table-responsive">
            <table class="table align-middle mb-0">
              <thead>
                <tr><th>用户</th><th>角色</th><th>状态</th><th>注册日期</th><th class="text-end">操作</th></tr>
              </thead>
              <tbody>
                <tr v-for="u in users" :key="u.id">
                  <td>
                    <div class="fw-semibold">{{ u.displayName || '（无显示名）' }}</div>
                    <div class="small text-muted">{{ u.email }}</div>
                  </td>
                  <td>{{ u.role }}</td>
                  <td><span :class="u.enabled ? 'text-success' : 'text-danger'">{{ u.enabled ? '已启用' : '已禁用' }}</span></td>
                  <td class="small text-muted">{{ when(u.createdAt) }}</td>
                  <td class="text-end">
                    <button class="btn btn-sm" :class="u.enabled ? 'btn-outline-danger' : 'btn-outline-secondary'"
                            :disabled="userBusyId === u.id" @click="toggleUser(u)">
                      {{ userBusyId === u.id ? '处理中…' : (u.enabled ? '禁用' : '启用') }}
                    </button>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>

          <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mt-3">
            <span class="small text-muted">共 {{ userTotal }} 人 · 第 {{ userPages ? userPage : 0 }} / {{ userPages || 1 }} 页</span>
            <div class="d-flex gap-2">
              <button class="btn btn-sm btn-outline-secondary" :disabled="userPage <= 1 || usersLoading" @click="goUsers(userPage - 1)">上一页</button>
              <button class="btn btn-sm btn-outline-secondary" :disabled="userPage >= userPages || usersLoading" @click="goUsers(userPage + 1)">下一页</button>
            </div>
          </div>
        </div>
      </div>
    </section>

    <section v-else-if="tab === 'feedback'">
      <div v-if="feedbackError" class="alert alert-danger">{{ feedbackError }}</div>
      <div v-if="feedbackMessage" class="alert alert-success py-2">{{ feedbackMessage }}</div>
      <div class="card border-0 shadow-sm">
        <div class="card-body">
          <div class="d-flex flex-wrap align-items-center gap-2 mb-3">
            <select class="form-select form-select-sm w-auto" v-model="feedbackStatus" aria-label="筛选反馈状态" @change="searchFeedbacks">
              <option value="">全部状态</option>
              <option value="NEW">新反馈</option>
              <option value="READ">已读</option>
              <option value="RESOLVED">已处理</option>
            </select>
            <span class="small text-muted">共 {{ feedbackTotal }} 条</span>
          </div>

          <div v-if="feedbackLoading" class="text-center text-muted py-4">加载中…</div>
          <div v-else-if="feedbacks.length === 0" class="text-center text-muted py-4">还没有反馈</div>
          <div v-else class="table-responsive">
            <table class="table align-middle mb-0">
              <thead>
                <tr><th>提交人</th><th>类型</th><th>内容</th><th>联系方式</th><th>提交时间</th><th>状态</th><th class="text-end">操作</th></tr>
              </thead>
              <tbody>
                <tr v-for="f in feedbacks" :key="f.id">
                  <td>
                    <div class="fw-semibold">{{ f.displayName || '（无显示名）' }}</div>
                    <div class="small text-muted">{{ f.email }}</div>
                  </td>
                  <td class="text-nowrap">{{ typeLabel[f.type] || f.type }}</td>
                  <td><span style="white-space: pre-wrap; word-break: break-word">{{ f.content }}</span></td>
                  <td class="small text-muted">{{ f.contact || '—' }}</td>
                  <td class="small text-muted text-nowrap">{{ when(f.createdAt) }}</td>
                  <td class="text-nowrap">{{ statusLabel[f.status] || f.status }}</td>
                  <td class="text-end text-nowrap">
                    <button v-if="f.status !== 'RESOLVED'" class="btn btn-sm btn-outline-secondary me-1"
                            :disabled="feedbackBusyId === f.id" @click="setFeedbackStatus(f, 'READ')">标为已读</button>
                    <button v-if="f.status !== 'RESOLVED'" class="btn btn-sm btn-primary"
                            :disabled="feedbackBusyId === f.id" @click="setFeedbackStatus(f, 'RESOLVED')">标记已处理</button>
                    <span v-else class="small text-muted">已处理</span>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>

          <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mt-3">
            <span class="small text-muted">第 {{ feedbackPages ? feedbackPage : 0 }} / {{ feedbackPages || 1 }} 页</span>
            <div class="d-flex gap-2">
              <button class="btn btn-sm btn-outline-secondary" :disabled="feedbackPage <= 1 || feedbackLoading" @click="goFeedbacks(feedbackPage - 1)">上一页</button>
              <button class="btn btn-sm btn-outline-secondary" :disabled="feedbackPage >= feedbackPages || feedbackLoading" @click="goFeedbacks(feedbackPage + 1)">下一页</button>
            </div>
          </div>
        </div>
      </div>
    </section>

    <section v-else-if="tab === 'audit'">
      <div v-if="auditError" class="alert alert-danger">{{ auditError }}</div>
      <div class="card border-0 shadow-sm">
        <div class="card-body">
          <div v-if="auditLoading" class="text-center text-muted py-4">加载中…</div>
          <div v-else-if="auditLogs.length === 0" class="text-center text-muted py-4">暂无操作记录</div>
          <div v-else class="table-responsive">
            <table class="table align-middle mb-0">
              <thead>
                <tr><th>时间</th><th>操作</th><th>管理员 ID</th><th>目标用户 ID</th><th>详情</th></tr>
              </thead>
              <tbody>
                <tr v-for="a in auditLogs" :key="a.id">
                  <td class="small text-muted text-nowrap">{{ when(a.createdAt) }}</td>
                  <td class="text-nowrap">{{ actionLabel[a.action] || a.action }}</td>
                  <td>{{ a.adminUserId }}</td>
                  <td>{{ a.targetUserId }}</td>
                  <td class="small">{{ a.detail }}</td>
                </tr>
              </tbody>
            </table>
          </div>
          <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mt-3">
            <span class="small text-muted">共 {{ auditTotal }} 条 · 第 {{ auditPages ? auditPage : 0 }} / {{ auditPages || 1 }} 页</span>
            <div class="d-flex gap-2">
              <button class="btn btn-sm btn-outline-secondary" :disabled="auditPage <= 1 || auditLoading" @click="goAudit(auditPage - 1)">上一页</button>
              <button class="btn btn-sm btn-outline-secondary" :disabled="auditPage >= auditPages || auditLoading" @click="goAudit(auditPage + 1)">下一页</button>
            </div>
          </div>
        </div>
      </div>
    </section>
  </div>
</template>
<script setup>
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { api } from '../api/client.js'
import ExpenseForm from '../components/ExpenseForm.vue'
import { currentMonth, fmtMoney, iconClass, shortDate, todayStr } from '../utils/format.js'

const today = todayStr()
const month = currentMonth()

const loading = ref(true)
const error = ref('')
const saving = ref(false)
const saveError = ref('')
const categories = ref([])
const summary = ref({ date: today, total: 0, count: 0, byCategory: [] })
const recent = ref([])
const report = ref(null)
const formRef = ref(null)

const remaining = computed(() => {
  if (report.value?.budgetAmount == null) return null
  return Number(report.value.budgetAmount) - Number(report.value.total)
})

const budgetBarClass = computed(() => {
  const p = Number(report.value?.budgetUsedPercent ?? 0)
  if (p >= 100) return 'bg-danger'
  if (p >= 80) return 'bg-warning'
  return 'bg-success'
})

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [cats, sum, pageRes, rep] = await Promise.all([
      api('/api/categories'),
      api('/api/expenses/today'),
      api('/api/expenses?page=1&size=5'),
      api('/api/reports/monthly?month=' + month),
    ])
    categories.value = cats
    summary.value = sum
    recent.value = pageRes.records
    report.value = rep
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}

async function create(payload) {
  saving.value = true
  saveError.value = ''
  try {
    await api('/api/expenses', { method: 'POST', body: payload })
    formRef.value?.reset()
    await load()
  } catch (e) {
    saveError.value = e.message
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="container pb-5">
    <div v-if="error" class="alert alert-danger">{{ error }}</div>
    <div v-if="loading" class="text-center text-muted py-5">加载中…</div>

    <template v-else>
      <div class="page-head d-flex flex-wrap justify-content-between align-items-end gap-2">
        <div>
          <div class="page-kicker">THE DAILY LEDGER</div>
          <h1 class="page-title">今日账目</h1>
        </div>
        <div class="small text-muted pb-1">{{ summary.date }}</div>
      </div>

      <div class="row g-3">
        <div class="col-12 col-lg-7">
          <div class="card border-0 shadow-sm h-100">
            <div class="card-body">
              <div class="text-muted small">今日支出 · {{ summary.date }}</div>
              <div class="d-flex align-items-baseline gap-2">
                <div class="display-6 fw-semibold">¥{{ fmtMoney(summary.total) }}</div>
                <div class="text-muted">{{ summary.count }} 笔</div>
              </div>

              <div v-if="summary.count === 0" class="text-muted mt-3">今天还没有记账，记一笔吧。</div>
              <div v-else class="mt-3">
                <div v-for="c in summary.byCategory" :key="c.categoryId" class="d-flex align-items-center gap-2 mb-2">
                  <i :class="'bi ' + iconClass(c.icon)"></i>
                  <span class="small" style="min-width: 3rem">{{ c.name }}</span>
                  <div class="progress flex-grow-1" style="height: 6px">
                    <div class="progress-bar"
                         :style="{ width: (summary.total ? Number(c.totalAmount) / Number(summary.total) * 100 : 0) + '%' }"></div>
                  </div>
                  <span class="text-nowrap small">¥{{ fmtMoney(c.totalAmount) }}（{{ c.expenseCount }} 笔）</span>
                </div>
              </div>
            </div>
          </div>
        </div>

        <div class="col-12 col-lg-5">
          <div class="card border-0 shadow-sm h-100">
            <div class="card-body">
              <div class="text-muted small">
                本月预算 · {{ month }}
                <span v-if="report">
                  （已花 ¥{{ fmtMoney(report.total) }}）
                </span>
              </div>

              <template v-if="report && report.budgetAmount != null">
                <div class="fs-4 fw-semibold">¥{{ fmtMoney(report.budgetAmount) }}</div>
                <div :class="['small', remaining < 0 ? 'text-danger' : 'text-success']">
                  {{ remaining < 0 ? '已超支 ¥' + fmtMoney(-remaining) : '剩余 ¥' + fmtMoney(remaining) }}
                </div>
                <div class="progress mt-2" style="height: 8px">
                  <div class="progress-bar" :class="budgetBarClass"
                       :style="{ width: Math.min(100, Number(report.budgetUsedPercent || 0)) + '%' }"></div>
                </div>
                <div class="small text-muted mt-1">
                  已用 {{ report.budgetUsedPercent == null ? '—' : fmtMoney(report.budgetUsedPercent) + '%' }}
                </div>
              </template>
              <template v-else>
                <div class="text-muted my-2">未设置预算</div>
                <RouterLink to="/reports">去设置预算</RouterLink>
              </template>
            </div>
          </div>
        </div>
      </div>

      <div class="row g-3 mt-0">
        <div class="col-12 col-lg-7">
          <div class="card border-0 shadow-sm">
            <div class="card-body">
              <h2 class="h5 mb-3">记一笔</h2>
              <ExpenseForm ref="formRef" :categories="categories" :saving="saving"
                           :error="saveError" @submit="create" />
            </div>
          </div>
        </div>

        <div class="col-12 col-lg-5">
          <div class="card border-0 shadow-sm">
            <div class="card-body">
              <div class="d-flex justify-content-between align-items-center mb-2">
                <h2 class="h6 mb-0">最近 5 笔</h2>
                <RouterLink to="/expenses" class="small">查看全部</RouterLink>
              </div>
              <div v-if="recent.length === 0" class="text-muted small">本月还没有支出记录。</div>
              <div v-for="r in recent" :key="r.id"
                   class="d-flex justify-content-between align-items-center py-2 border-bottom">
                <div class="text-truncate me-2">
                  <i :class="'bi ' + iconClass(r.icon)"></i>
                  {{ r.categoryName }}
                  <span class="text-muted small">{{ shortDate(r.expenseDate) }} {{ r.note }}</span>
                </div>
                <span class="text-nowrap">¥{{ fmtMoney(r.amount) }}</span>
              </div>
            </div>
          </div>
        </div>
      </div>
    </template>
  </div>
</template>
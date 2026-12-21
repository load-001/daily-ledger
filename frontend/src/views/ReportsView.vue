<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import Chart from 'chart.js/auto'
import { api } from '../api/client.js'
import { currentMonth, fmtMoney, iconClass, monthLabel } from '../utils/format.js'

const month = ref(currentMonth())
const maxMonth = currentMonth()
const report = ref(null)
const loading = ref(true)
const error = ref('')

const budgetInput = ref('')
const budgetError = ref('')
const budgetMessage = ref('')
const savingBudget = ref(false)

const categoryCanvas = ref(null)
const trendCanvas = ref(null)
let categoryChart = null
let trendChart = null

const COLORS = ['#7a2b20', '#9a742b', '#5e6b48', '#8a5d3b', '#3e5a60', '#a97953', '#544737', '#9a4435']
Chart.defaults.font.family = '"' + 'Georgia' + '", "Times New Roman", "Songti SC", "STSong", "SimSun", serif'
Chart.defaults.color = '#46372b'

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

const momText = computed(() => {
  const m = report.value?.momPercent
  if (m == null) return '—'
  const n = Number(m)
  return (n > 0 ? '+' : '') + fmtMoney(n) + '%'
})

const momClass = computed(() => {
  const m = report.value?.momPercent
  if (m == null) return 'text-muted'
  return Number(m) > 0 ? 'text-danger' : Number(m) < 0 ? 'text-success' : 'text-muted'
})

function destroyCharts() {
  if (categoryChart) { categoryChart.destroy(); categoryChart = null }
  if (trendChart) { trendChart.destroy(); trendChart = null }
}

function renderCharts() {
  destroyCharts()
  const r = report.value
  if (!r || Number(r.total) === 0) return

  if (categoryCanvas.value && r.byCategory?.length) {
    categoryChart = new Chart(categoryCanvas.value, {
      type: 'doughnut',
      data: {
        labels: r.byCategory.map((c) => c.name),
        datasets: [{
          data: r.byCategory.map((c) => Number(c.amount)),
          backgroundColor: r.byCategory.map((_, i) => COLORS[i % COLORS.length]),
          borderWidth: 2,
        }],
      },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        cutout: '60%',
        plugins: { legend: { position: 'bottom', labels: { boxWidth: 12 } } },
      },
    })
  }

  if (trendCanvas.value && r.dailyTrend?.length) {
    trendChart = new Chart(trendCanvas.value, {
      type: 'bar',
      data: {
        labels: r.dailyTrend.map((d) => Number(d.date.slice(8))),
        datasets: [{
          label: '每日支出',
          data: r.dailyTrend.map((d) => Number(d.amount)),
          backgroundColor: 'rgba(122, 43, 32, 0.55)',
          borderRadius: 4,
        }],
      },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        plugins: { legend: { display: false } },
        scales: {
          y: { beginAtZero: true, ticks: { callback: (v) => '¥' + v } },
          x: { ticks: { maxTicksLimit: 10 } },
        },
      },
    })
  }
}

async function load() {
  loading.value = true
  error.value = ''
  budgetError.value = ''
  budgetMessage.value = ''
  report.value = null
  try {
    report.value = await api('/api/reports/monthly?month=' + month.value)
    budgetInput.value = report.value.budgetAmount == null ? '' : String(report.value.budgetAmount)
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
  await nextTick()
  renderCharts()
}

async function saveBudget() {
  budgetError.value = ''
  budgetMessage.value = ''
  const n = Number(budgetInput.value)
  if (!budgetInput.value || Number.isNaN(n) || n <= 0) {
    budgetError.value = '请输入大于 0 的预算金额'
    return
  }

  savingBudget.value = true
  try {
    await api('/api/budgets/' + month.value, { method: 'PUT', body: { amount: budgetInput.value } })
    await load()
    budgetMessage.value = '预算已保存'
  } catch (e) {
    budgetError.value = e.message
  } finally {
    savingBudget.value = false
  }
}

onMounted(load)
onBeforeUnmount(destroyCharts)
</script>

<template>
  <div class="container pb-5">
    <div class="page-head d-flex flex-wrap justify-content-between align-items-end gap-2">
      <div>
        <div class="page-kicker">MONTHLY REPORT</div>
        <h1 class="page-title">月末月报</h1>
      </div>
      <input class="form-control form-control-sm w-auto" type="month" v-model="month"
             :max="maxMonth" aria-label="月份" @change="load" />
    </div>

    <div v-if="error" class="alert alert-danger">{{ error }}</div>
    <div v-if="loading" class="text-center text-muted py-5">加载中…</div>

    <template v-else-if="report">
      <div class="row g-3">
        <div class="col-12 col-md-4">
          <div class="card border-0 shadow-sm h-100">
            <div class="card-body">
              <div class="text-muted small">总支出 · {{ monthLabel(report.month) }}</div>
              <div class="display-6 fw-semibold">¥{{ fmtMoney(report.total) }}</div>
              <div class="text-muted small">{{ report.count }} 笔 · 日均 ¥{{ fmtMoney(report.dailyAverage) }}</div>
            </div>
          </div>
        </div>

        <div class="col-12 col-md-4">
          <div class="card border-0 shadow-sm h-100">
            <div class="card-body">
              <div class="text-muted small">预算</div>
              <template v-if="report.budgetAmount == null">
                <div class="text-muted my-2">未设置预算</div>
                <div class="small text-muted">在页面底部设置本月预算</div>
              </template>
              <template v-else>
                <div class="fs-4 fw-semibold">¥{{ fmtMoney(report.budgetAmount) }}</div>
                <div class="small text-muted">已花 ¥{{ fmtMoney(report.total) }}</div>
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
            </div>
          </div>
        </div>

        <div class="col-12 col-md-4">
          <div class="card border-0 shadow-sm h-100">
            <div class="card-body">
              <div class="text-muted small">环比上月</div>
              <div class="fs-3 fw-semibold" :class="momClass">{{ momText }}</div>
              <div class="small text-muted">上月 ¥{{ fmtMoney(report.lastMonthTotal) }}</div>
            </div>
          </div>
        </div>
      </div>

      <div v-if="Number(report.total) === 0" class="card border-0 shadow-sm mt-3">
        <div class="card-body text-center text-muted py-4">
          本月还没有支出，记一笔就能看到月报了。
          <RouterLink to="/">去记一笔</RouterLink>
        </div>
      </div>

      <template v-else>
        <div class="row g-3 mt-0">
          <div class="col-12 col-lg-6">
            <div class="card border-0 shadow-sm h-100">
              <div class="card-body">
                <h2 class="h6">分类占比</h2>
                <div class="chart-box"><canvas ref="categoryCanvas"></canvas></div>

                <div v-for="c in report.byCategory" :key="c.categoryId" class="mt-2">
                  <div class="d-flex justify-content-between align-items-center small">
                    <span><i :class="'bi ' + iconClass(c.icon)"></i> {{ c.name }}
                      <span class="text-muted">（{{ c.count }} 笔）</span></span>
                    <span>¥{{ fmtMoney(c.amount) }} · {{ c.percent == null ? '—' : fmtMoney(c.percent) + '%' }}</span>
                  </div>
                  <div class="progress mt-1" style="height: 4px">
                    <div class="progress-bar" :style="{ width: (c.percent || 0) + '%' }"></div>
                  </div>
                </div>
              </div>
            </div>
          </div>

          <div class="col-12 col-lg-6">
            <div class="card border-0 shadow-sm h-100">
              <div class="card-body">
                <div class="d-flex justify-content-between align-items-baseline flex-wrap gap-2">
                  <h2 class="h6 mb-0">每日趋势</h2>
                  <span class="small text-muted">
                    最大支出日：
                    {{ report.maxDay ? report.maxDay.date.slice(5) + ' · ¥' + fmtMoney(report.maxDay.amount) : '—' }}
                  </span>
                </div>
                <div class="chart-box"><canvas ref="trendCanvas"></canvas></div>
              </div>
            </div>
          </div>
        </div>
      </template>

      <div class="card border-0 shadow-sm mt-3">
        <div class="card-body">
          <h2 class="h6">设置 {{ monthLabel(report.month) }} 预算</h2>
          <div class="d-flex flex-wrap gap-2 align-items-center">
            <div class="input-group" style="max-width: 340px">
              <span class="input-group-text">¥</span>
              <input class="form-control" type="number" min="0.01" step="0.01"
                     v-model="budgetInput" placeholder="例如 3000" aria-label="预算金额" />
              <button class="btn btn-primary" :disabled="savingBudget" @click="saveBudget">
                {{ savingBudget ? '保存中…' : '保存' }}
              </button>
            </div>
            <span v-if="budgetMessage" class="text-success small">{{ budgetMessage }}</span>
            <span v-if="budgetError" class="text-danger small">{{ budgetError }}</span>
          </div>
          <div class="small text-muted mt-1">每月一条，重复保存会覆盖；不设置也不影响记账。</div>
        </div>
      </div>
    </template>
  </div>
</template>

<style scoped>
.chart-box {
  position: relative;
  height: 240px;
}
@media (max-width: 575.98px) {
  .chart-box {
    height: 180px;
  }
}
</style>
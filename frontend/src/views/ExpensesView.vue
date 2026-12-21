<script setup>
import { onMounted, ref } from 'vue'
import { api } from '../api/client.js'
import ExpenseForm from '../components/ExpenseForm.vue'
import { currentMonth, fmtMoney, iconClass, monthLabel } from '../utils/format.js'

const month = ref(currentMonth())
const maxMonth = currentMonth()
const categoryId = ref('')
const categories = ref([])

const records = ref([])
const total = ref(0)
const pages = ref(0)
const page = ref(1)
const report = ref(null)
const loading = ref(true)
const error = ref('')

const editing = ref(null)
const editError = ref('')
const editSaving = ref(false)

async function load() {
  loading.value = true
  error.value = ''
  try {
    const query = new URLSearchParams({ month: month.value, page: String(page.value), size: '20' })
    if (categoryId.value !== '') query.set('categoryId', String(categoryId.value))

    const [pageRes, rep] = await Promise.all([
      api('/api/expenses?' + query.toString()),
      api('/api/reports/monthly?month=' + month.value),
    ])

    records.value = pageRes.records
    total.value = pageRes.total
    pages.value = pageRes.pages
    report.value = rep

    if (page.value > 1 && page.value > pages.value) {
      page.value = pages.value || 1
      await load()
      return
    }
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}

function onFilterChange() {
  page.value = 1
  load()
}

function goPage(p) {
  if (p < 1 || (pages.value && p > pages.value)) return
  page.value = p
  load()
}

function startEdit(row) {
  editError.value = ''
  editing.value = { ...row }
}

async function saveEdit(payload) {
  editSaving.value = true
  editError.value = ''
  try {
    await api('/api/expenses/' + editing.value.id, { method: 'PUT', body: payload })
    editing.value = null
    await load()
  } catch (e) {
    editError.value = e.message
  } finally {
    editSaving.value = false
  }
}

async function remove(row) {
  if (!window.confirm('确定删除这笔支出吗？')) return
  try {
    await api('/api/expenses/' + row.id, { method: 'DELETE' })
    await load()
  } catch (e) {
    error.value = e.message
  }
}

onMounted(async () => {
  try {
    categories.value = await api('/api/categories')
  } catch (e) {
    error.value = e.message
  }
  await load()
})
</script>

<template>
  <div class="container pb-5">
    <div class="page-head d-flex flex-wrap justify-content-between align-items-end gap-2">
      <div>
        <div class="page-kicker">LEDGER</div>
        <h1 class="page-title">账本流水</h1>
      </div>
      <div class="d-flex flex-wrap gap-2">
        <input class="form-control form-control-sm w-auto" type="month" v-model="month"
               :max="maxMonth" aria-label="月份" @change="onFilterChange" />
        <select class="form-select form-select-sm w-auto" v-model="categoryId"
                aria-label="分类" @change="onFilterChange">
          <option value="">全部分类</option>
          <option v-for="c in categories" :key="c.id" :value="c.id">{{ c.name }}</option>
        </select>
      </div>
    </div>

    <div v-if="error" class="alert alert-danger">{{ error }}</div>

    <div class="card border-0 shadow-sm mb-3">
      <div class="card-body d-flex flex-wrap gap-2 justify-content-between align-items-center">
        <div>
          <span class="text-muted small">{{ monthLabel(month) }} 合计</span>
          <span class="fs-4 fw-semibold ms-2">¥{{ report ? fmtMoney(report.total) : '…' }}</span>
        </div>
        <div class="text-muted small">共 {{ report?.count ?? 0 }} 笔 · 当前筛选 {{ total }} 条</div>
      </div>
    </div>

    <div class="card border-0 shadow-sm">
      <div class="card-body p-0">
        <div v-if="loading" class="text-center text-muted py-5">加载中…</div>

        <template v-else-if="records.length > 0">
          <table class="table align-middle mb-0 d-none d-md-table">
            <thead>
              <tr>
                <th>日期</th>
                <th>分类</th>
                <th>备注</th>
                <th class="text-end">金额</th>
                <th class="text-end">操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="r in records" :key="r.id">
                <td class="text-nowrap">{{ r.expenseDate }}</td>
                <td class="text-nowrap"><i :class="'bi ' + iconClass(r.icon)"></i> {{ r.categoryName }}</td>
                <td class="text-truncate" style="max-width: 220px">{{ r.note || '—' }}</td>
                <td class="text-end text-nowrap">¥{{ fmtMoney(r.amount) }}</td>
                <td class="text-end text-nowrap">
                  <button class="btn btn-sm btn-outline-secondary me-1" @click="startEdit(r)">编辑</button>
                  <button class="btn btn-sm btn-outline-danger" @click="remove(r)">删除</button>
                </td>
              </tr>
            </tbody>
          </table>

          <div class="d-md-none">
            <div v-for="r in records" :key="r.id" class="border-bottom p-3">
              <div class="d-flex justify-content-between align-items-start">
                <div>
                  <div><i :class="'bi ' + iconClass(r.icon)"></i> {{ r.categoryName }}</div>
                  <div class="text-muted small">{{ r.expenseDate }}</div>
                </div>
                <strong>¥{{ fmtMoney(r.amount) }}</strong>
              </div>
              <div v-if="r.note" class="small text-muted mt-1">{{ r.note }}</div>
              <div class="d-flex gap-2 mt-2">
                <button class="btn btn-sm btn-outline-secondary" @click="startEdit(r)">编辑</button>
                <button class="btn btn-sm btn-outline-danger" @click="remove(r)">删除</button>
              </div>
            </div>
          </div>
        </template>

        <div v-else class="text-center text-muted py-5">这个月还没有符合条件的支出</div>
      </div>
    </div>

    <div v-if="pages > 0" class="d-flex justify-content-between align-items-center gap-2 mt-3">
      <button class="btn btn-outline-secondary btn-sm" :disabled="page <= 1" @click="goPage(page - 1)">上一页</button>
      <span class="small text-muted">第 {{ page }} / {{ pages }} 页</span>
      <button class="btn btn-outline-secondary btn-sm" :disabled="page >= pages" @click="goPage(page + 1)">下一页</button>
    </div>

    <div v-if="editing" class="modal d-block" tabindex="-1"
         style="background: rgba(0,0,0,.5)" @click.self="editing = null">
      <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content">
          <div class="modal-header">
            <h5 class="modal-title">编辑支出</h5>
            <button type="button" class="btn-close" aria-label="关闭" @click="editing = null"></button>
          </div>
          <div class="modal-body">
            <ExpenseForm :categories="categories" :initial="editing" submit-label="保存修改"
                         :saving="editSaving" :error="editError" show-cancel
                         @submit="saveEdit" @cancel="editing = null" />
          </div>
        </div>
      </div>
    </div>
  </div>
</template>
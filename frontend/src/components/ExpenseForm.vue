<script setup>
import { reactive, watch } from 'vue'
import { todayStr } from '../utils/format.js'

const props = defineProps({
  categories: { type: Array, default: () => [] },
  initial: { type: Object, default: null },
  submitLabel: { type: String, default: '记一笔' },
  error: { type: String, default: '' },
  saving: { type: Boolean, default: false },
  showCancel: { type: Boolean, default: false },
})
const emit = defineEmits(['submit', 'cancel'])

const maxDate = todayStr()
const form = reactive({ amount: '', categoryId: '', expenseDate: maxDate, note: '' })

function reset() {
  form.amount = ''
  form.expenseDate = maxDate
  form.note = ''
  form.categoryId = props.categories[0]?.id ?? ''
}

watch(() => props.initial, (v) => {
  if (v) {
    form.amount = v.amount
    form.categoryId = v.categoryId
    form.expenseDate = v.expenseDate
    form.note = v.note || ''
  } else {
    reset()
  }
}, { immediate: true })

watch(() => props.categories, () => {
  if (!form.categoryId && props.categories.length) form.categoryId = props.categories[0].id
}, { immediate: true })

function submit() {
  emit('submit', {
    amount: form.amount,
    categoryId: form.categoryId,
    expenseDate: form.expenseDate,
    note: form.note || '',
  })
}

defineExpose({ reset })
</script>

<template>
  <form @submit.prevent="submit">
    <div class="row g-3">
      <div class="col-6 col-lg-4">
        <label class="form-label">金额（元）</label>
        <input v-model="form.amount" class="form-control" type="number"
               min="0.01" step="0.01" required placeholder="0.00" />
      </div>
      <div class="col-6 col-lg-4">
        <label class="form-label">分类</label>
        <select v-model="form.categoryId" class="form-select" required>
          <option v-for="c in categories" :key="c.id" :value="c.id">{{ c.name }}</option>
        </select>
      </div>
      <div class="col-12 col-lg-4">
        <label class="form-label">日期</label>
        <input v-model="form.expenseDate" class="form-control" type="date" :max="maxDate" required />
      </div>
      <div class="col-12">
        <label class="form-label">备注（可选）</label>
        <input v-model="form.note" class="form-control" maxlength="200" placeholder="比如：午饭" />
      </div>
    </div>

    <div v-if="error" class="alert alert-danger py-2 mt-3 mb-0">{{ error }}</div>

    <div class="d-flex gap-2 mt-3">
      <button class="btn btn-primary" :disabled="saving">
        {{ saving ? '保存中…' : submitLabel }}
      </button>
      <button v-if="showCancel" type="button" class="btn btn-outline-secondary" @click="emit('cancel')">取消</button>
    </div>
  </form>
</template>

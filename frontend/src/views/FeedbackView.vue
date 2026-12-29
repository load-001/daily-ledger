<script setup>
import { ref } from 'vue'
import { api } from '../api/client.js'

const type = ref('SUGGESTION')
const content = ref('')
const contact = ref('')
const saving = ref(false)
const error = ref('')
const success = ref('')

async function submit() {
  error.value = ''
  success.value = ''
  if (!content.value.trim()) {
    error.value = '请先写下你的反馈内容'
    return
  }
  saving.value = true
  try {
    await api('/api/feedback', {
      method: 'POST',
      body: { type: type.value, content: content.value, contact: contact.value },
    })
    success.value = '已收到你的来信，谢谢！管理员会在后台看到这条反馈。'
    content.value = ''
    contact.value = ''
  } catch (e) {
    error.value = e.message
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div class="container pb-5">
    <div class="page-head d-flex flex-wrap justify-content-between align-items-end gap-2">
      <div>
        <div class="page-kicker">LETTERS TO THE EDITOR</div>
        <h1 class="page-title">读者来信</h1>
      </div>
      <div class="small text-muted pb-1">问题 · 建议 · 其他</div>
    </div>

    <div class="row g-4">
      <div class="col-12 col-lg-7">
        <div class="card border-0 shadow-sm">
          <div class="card-body">
            <h2 class="h5 mb-3">给编辑部写封信</h2>

            <form @submit.prevent="submit">
              <div class="mb-3">
                <label class="form-label" for="feedbackType">类型</label>
                <select id="feedbackType" v-model="type" class="form-select">
                  <option value="SUGGESTION">建议 / 希望增加的功能</option>
                  <option value="BUG">问题 / 遇到了 bug</option>
                  <option value="OTHER">其他</option>
                </select>
              </div>

              <div class="mb-3">
                <label class="form-label" for="feedbackContent">反馈内容</label>
                <textarea id="feedbackContent" v-model="content" class="form-control" rows="7"
                          maxlength="1000" placeholder="写下你遇到的问题或想要的功能…" required></textarea>
                <div class="form-text text-end">{{ content.length }} / 1000</div>
              </div>

              <div class="mb-3">
                <label class="form-label" for="feedbackContact">联系方式（可选）</label>
                <input id="feedbackContact" v-model="contact" class="form-control" maxlength="100"
                       placeholder="邮箱 / 微信，方便编辑部回复你" />
              </div>

              <div v-if="error" class="alert alert-danger py-2">{{ error }}</div>
              <div v-if="success" class="alert alert-success py-2">{{ success }}</div>

              <button class="btn btn-primary" :disabled="saving || !content.trim()">
                {{ saving ? '寄出中…' : '寄出这封信' }}
              </button>
            </form>
          </div>
        </div>
      </div>

      <div class="col-12 col-lg-5">
        <div class="card border-0 shadow-sm h-100">
          <div class="card-body">
            <h2 class="h5">编辑部怎么处理</h2>
            <ol class="text-muted small ps-3 mb-3">
              <li class="mb-2">管理员在「管理台 → 用户反馈」里看到来信</li>
              <li class="mb-2">先标为「已读」，需要时再标为「已处理」</li>
              <li>每次处理都会留下审计记录</li>
            </ol>
            <p class="small text-muted mb-0">请不要在反馈内容里填写密码、银行卡等敏感信息。</p>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

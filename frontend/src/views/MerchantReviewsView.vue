<template>
  <div class="merchant-reviews-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">评价回复</h1>
      </div>
      <button class="btn btn-ghost" @click="load">刷新</button>
    </div>

    <div v-if="loading && !reviews.length" class="card empty">正在加载评价…</div>
    <div v-else-if="!reviews.length" class="card empty">还没有学生评价。</div>
    <div v-else class="review-list">
      <div v-for="r in reviews" :key="r.id" class="review-card card">
        <div class="review-head">
          <div class="review-user">
            <span class="avatar">👤</span>
            <div>
              <b>{{ r.reviewerName || r.fromNickname || r.studentName || '同学' }}</b>
              <div class="review-sub">{{ r.serviceName || r.serviceId }} · {{ r.createdAt || '' }}</div>
            </div>
          </div>
          <div class="stars">{{ starText(r.score) }} <span class="score-num">{{ r.score }} 分</span></div>
        </div>
        <p class="review-content">{{ r.content || '该学生未填写评价内容。' }}</p>
        <div v-if="r.images && r.images.length" class="review-images">
          <img v-for="(img, i) in r.images" :key="i" :src="img" alt="评价图片" />
        </div>
        <div v-if="r.reply" class="reply-box">
          <span>我的回复：</span>{{ r.reply }}
        </div>
        <div v-if="!r.reply" class="review-actions">
          <button class="btn btn-sm btn-plain" @click="openReply(r)">回复评价</button>
        </div>
      </div>
    </div>

    <div v-if="target" class="modal-mask" @click.self="target = null">
      <div class="modal">
        <h3 class="modal-title">回复评价</h3>
        <div class="hint">{{ target.reviewerName || target.fromNickname || target.studentName || '同学' }} · {{ target.serviceName }}</div>
        <div class="form-item">
          <label>回复内容<span class="req">*</span></label>
          <textarea v-model.trim="replyText" rows="4" placeholder="感谢反馈，说明改进措施或解释服务情况" />
        </div>
        <p v-if="error" class="form-error">{{ error }}</p>
        <div class="form-actions">
          <button class="btn btn-plain" @click="target = null">取消</button>
          <button class="btn" :disabled="submitting" @click="submitReply">提交回复</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { getServiceReviews, replyServiceReview } from '@/api'
import { notify, notifyError } from '@/utils/ui'

const reviews = ref([])
const loading = ref(false)
const target = ref(null)
const replyText = ref('')
const error = ref('')
const submitting = ref(false)

function starText(score) {
  const n = Math.max(0, Math.min(5, Math.round(Number(score) || 0)))
  return '★'.repeat(n) + '☆'.repeat(5 - n)
}

async function load() {
  loading.value = true
  try {
    reviews.value = (await getServiceReviews()) || []
  } catch (e) {
    notifyError(e, '评价加载失败')
  } finally {
    loading.value = false
  }
}

function openReply(r) {
  target.value = r
  replyText.value = r.reply || ''
  error.value = ''
}

async function submitReply() {
  error.value = ''
  if (!replyText.value) { error.value = '请填写回复内容'; return }
  submitting.value = true
  try {
    await replyServiceReview(target.value.id, replyText.value)
    notify('回复成功', 'success')
    target.value = null
    await load()
  } catch (e) {
    error.value = e.message || '回复失败'
  } finally {
    submitting.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.review-list { display: flex; flex-direction: column; gap: 12px; }
.review-card { padding: 16px; }
.review-head { display: flex; justify-content: space-between; align-items: center; gap: 10px; flex-wrap: wrap; margin-bottom: 10px; }
.review-user { display: flex; align-items: center; gap: 10px; }
.avatar { width: 38px; height: 38px; border-radius: 50%; background: #fff6d9; display: flex; align-items: center; justify-content: center; }
.review-sub { font-size: 12px; color: #888; margin-top: 2px; }
.stars { color: #f5a623; font-size: 15px; letter-spacing: 1px; }
.score-num { font-size: 12px; color: #888; margin-left: 4px; }
.review-content { font-size: 14px; color: #444; line-height: 1.7; margin: 0 0 10px; white-space: pre-wrap; }
.review-images { display: flex; gap: 8px; flex-wrap: wrap; margin-bottom: 10px; }
.review-images img { width: 72px; height: 72px; object-fit: cover; border-radius: 6px; }
.reply-box { background: #fffdf5; border-radius: 8px; padding: 10px 12px; font-size: 13px; color: #555; line-height: 1.6; margin-bottom: 10px; }
.reply-box span { color: #888; }
.review-actions { display: flex; justify-content: flex-end; }
.form-error { color: var(--danger); font-size: 13px; margin: 8px 0 6px; }
.hint { font-size: 13px; color: #666; margin-bottom: 12px; }
</style>

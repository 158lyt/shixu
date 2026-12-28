<template>
  <div class="evaluate-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">评价{{ detail.kind === 'service' ? '服务' : '交易' }}</h1>
      </div>
    </div>

    <div v-if="loading" class="card empty">正在加载预约信息…</div>
    <div v-else-if="!detail.id" class="card empty">
      未找到该预约。<router-link to="/orders">返回我的预约</router-link>
    </div>
    <template v-else>
      <div class="card order-summary">
        <div class="summary-title">{{ detail.kind === 'service' ? detail.serviceName : detail.goodsTitle }}</div>
        <div class="summary-meta">
          <span v-if="detail.kind === 'service'">服务商：{{ detail.merchantName }}</span>
          <span v-else>对方：{{ detail.other }}</span>
          <span>时间：{{ detail.appointTime || detail.time || '—' }}</span>
          <span>地点：{{ detail.pickupPlace || detail.place || '—' }}</span>
          <span class="tag" :class="`s-${detail.status}`">{{ APPOINT_STATUS[detail.status] || detail.status }}</span>
        </div>
      </div>

      <div v-if="detail.status !== 'COMPLETED'" class="card warn-card">
        预约尚未完成，完成交付后才能评价。<router-link to="/orders">查看我的预约</router-link>
      </div>

      <div v-else-if="evaluated" class="card done-card">
        <b>你已完成评价</b>
        <p>感谢你的反馈，同一预约只能评价一次。</p>
        <p v-if="evalDeadline" class="deadline">评价截止时间：{{ evalDeadline }}</p>
        <router-link to="/orders" class="btn btn-sm btn-ghost">返回我的预约</router-link>
      </div>

      <div v-else-if="!canEvaluate" class="card warn-card">
        已超过评价期限（{{ evalDeadline || '—' }}），本次评价入口已关闭。<router-link to="/orders">返回我的预约</router-link>
      </div>

      <form v-else class="card evaluate-form" @submit.prevent="onSubmit">
        <p class="deadline-hint">请在 {{ evalDeadline || '评价截止时间前' }} 完成评价，逾期将无法评价。</p>
        <div class="form-item">
          <label>评分<span class="req">*</span></label>
          <div class="stars">
            <button
              v-for="n in 5"
              :key="n"
              type="button"
              class="star"
              :class="{ active: n <= score }"
              :aria-label="`${n} 星`"
              @click="score = n"
            >★</button>
            <span class="score-text">{{ scoreLabels[score - 1] }}</span>
          </div>
        </div>
        <div class="form-item">
          <label>评价内容<span class="req">*</span></label>
          <textarea v-model.trim="content" rows="4" maxlength="300" placeholder="说说物品/服务如何，交付是否顺利，给其他同学一些参考"></textarea>
          <div class="counter">{{ content.length }} / 300</div>
        </div>
        <div class="form-item">
          <label>评价图片（选填）</label>
          <div class="upload-list">
            <div v-for="(img, i) in images" :key="i" class="upload-item">
              <img :src="img" alt="评价图片" />
              <button type="button" class="rm" @click="images.splice(i, 1)">×</button>
            </div>
            <label v-if="images.length < 3" class="upload-trigger" title="上传评价图片">
              +<input type="file" accept="image/jpeg,image/png" hidden @change="onPickImages" />
            </label>
          </div>
          <p class="hint">最多 3 张，单张不超过 5MB。</p>
        </div>
        <p v-if="error" class="form-error">{{ error }}</p>
        <div class="form-actions">
          <button type="button" class="btn btn-plain" @click="content = ''">清空内容</button>
          <button class="btn" :disabled="submitting">{{ submitting ? '提交中…' : '提交评价' }}</button>
        </div>
      </form>
    </template>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  getAppointDetail,
  getEvaluateCheck,
  submitEvaluate,
  submitServiceEvaluate,
  uploadImage
} from '@/api'
import { APPOINT_STATUS } from '@/utils/constants'
import { notify, notifyError } from '@/utils/ui'

const route = useRoute()
const router = useRouter()

const scoreLabels = ['非常差', '较差', '一般', '满意', '非常满意']

const detail = ref({ kind: 'goods' })
const loading = ref(true)
const check = ref({ evaluated: false, deadline: '', canEvaluate: true })
const score = ref(5)
const content = ref('')
const images = ref([])
const error = ref('')
const submitting = ref(false)

function appointId() {
  return String(route.params.id || '')
}

function todayStr() {
  const d = new Date()
  const p = n => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`
}

const evaluated = computed(() => !!check.value.evaluated)
const evalDeadline = computed(() => check.value.deadline || detail.value.evaluateDeadline || '')
const expired = computed(() => {
  const dl = String(evalDeadline.value || '').slice(0, 10)
  return !!dl && todayStr() > dl
})
const canEvaluate = computed(() =>
  detail.value.status === 'COMPLETED'
  && !evaluated.value
  && !expired.value
  && check.value.canEvaluate !== false
)

async function loadCheck() {
  try {
    const res = await getEvaluateCheck(appointId())
    if (res && typeof res === 'object') {
      check.value = {
        evaluated: !!res.evaluated,
        deadline: res.deadline || '',
        canEvaluate: res.canEvaluate !== false
      }
    }
  } catch (e) {
    check.value = { evaluated: false, deadline: '', canEvaluate: true }
    notifyError(e, '评价状态加载失败')
  }
}

async function onPickImages(e) {
  const files = Array.from(e.target.files || [])
  e.target.value = ''
  const room = 3 - images.value.length
  for (const file of files.slice(0, room)) {
    try {
      const res = await uploadImage(file)
      images.value.push(res.url)
    } catch (err) {
      notifyError(err, '图片上传失败')
    }
  }
}

async function onSubmit() {
  error.value = ''
  if (!canEvaluate.value) { error.value = '当前不可评价'; return }
  if (content.value.length < 5) { error.value = '请至少填写 5 个字的评价内容'; return }
  if (score.value < 1 || score.value > 5) { error.value = '请选择评分'; return }
  submitting.value = true
  try {
    const payload = { appointId: appointId(), score: score.value, content: content.value, images: [...images.value] }
    if (detail.value.kind === 'service') {
      await submitServiceEvaluate(payload)
    } else {
      await submitEvaluate(payload)
    }
    check.value = { ...check.value, evaluated: true, canEvaluate: false }
    notify('评价已提交，感谢反馈', 'success')
    router.push('/orders')
  } catch (e) {
    error.value = e.message || '评价提交失败'
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  try {
    const d = await getAppointDetail(appointId())
    detail.value = d || { kind: 'goods' }
  } catch (e) {
    notifyError(e, '预约信息加载失败')
  } finally {
    loading.value = false
  }
  if (detail.value && detail.value.id) await loadCheck()
})
</script>

<style scoped>
.order-summary { margin-bottom: 16px; }
.summary-title { font-weight: 700; font-size: 16px; margin-bottom: 8px; }
.summary-meta { display: flex; gap: 14px; flex-wrap: wrap; font-size: 13px; color: #666; align-items: center; }
.warn-card { border-left: 4px solid var(--warn); background: var(--warn-light); color: #7a5a10; }
.warn-card a, .done-card a { margin-left: 6px; color: var(--primary-text); }
.done-card { border-left: 4px solid var(--success); background: var(--success-light); }
.done-card p { margin: 6px 0 12px; color: #555; font-size: 13px; }
.done-card .deadline { margin: 0 0 12px; color: #888; font-size: 12px; }
.deadline-hint {
  margin: 0 0 14px; padding: 8px 12px;
  background: #fff7d6; color: #8a6a00;
  border-radius: 10px; font-size: 13px;
}
.stars { display: flex; align-items: center; gap: 4px; }
.star { font-size: 28px; line-height: 1; background: none; border: none; cursor: pointer; color: #ddd; padding: 0 2px; }
.star.active { color: #f5a623; }
.score-text { margin-left: 10px; font-size: 13px; color: #666; }
.counter { text-align: right; font-size: 12px; color: #999; margin-top: 4px; }
.form-error { color: var(--danger); font-size: 13px; margin: 10px 0 6px; }
</style>

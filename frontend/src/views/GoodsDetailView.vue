<template>
  <div v-if="loading" class="card empty">正在加载物品详情…</div>
  <div v-else-if="!goods" class="card empty">
    物品不存在或已删除。<router-link to="/goods">返回闲置广场</router-link>
  </div>
  <div v-else class="detail-page">
    <div class="detail-main">
      <div class="card gallery">
        <div class="main-img">
          <img :src="currentImage" :alt="goods.title" />
          <span v-if="goods.status !== 'ON_SALE'" class="status-float">{{ GOODS_STATUS[goods.status] || goods.status }}</span>
        </div>
        <div v-if="images.length > 1" class="thumbs">
          <img v-for="(img, i) in images" :key="i" :src="img" :class="{ active: i === imgIndex }" alt="物品图片" @click="imgIndex = i" />
        </div>
      </div>

      <div class="card">
        <h1 class="detail-title">{{ goods.title }}</h1>
        <div class="detail-price-row">
          <span class="price-big">{{ priceText }}</span>
          <span v-if="goods.tradeMode === 'RENT'" class="deposit-tag">押金 ¥{{ goods.deposit || 0 }}</span>
          <span class="tag">{{ TRADE_MODE_MAP[goods.tradeMode] || '交易' }}</span>
          <span class="tag">{{ CATEGORY_MAP[goods.category] || '其他' }}</span>
          <span class="tag">{{ CONDITION_MAP[goods.condition] || goods.condition }}</span>
        </div>
        <div class="detail-meta">
          <span>📍 {{ CAMPUS_MAP[goods.campus] || goods.campus || '校区' }} · {{ goods.building || '校内' }}</span>
          <span>📦 自提地点：{{ goods.pickupPlace || '联系卖家确认' }}</span>
          <span>👁 {{ goods.viewCount || 0 }} 次浏览</span>
          <span>🕒 发布于 {{ goods.createdAt || '—' }}</span>
        </div>
        <p v-if="goods.tradeMode === 'RENT'" class="deposit-tip">{{ DEPOSIT_TIP }}</p>
        <p class="detail-desc">{{ goods.description || '卖家暂未填写详细描述。' }}</p>
        <div v-if="goods.tags && goods.tags.length" class="goods-tags">
          <span v-for="t in goods.tags" :key="t" class="tag"># {{ t }}</span>
        </div>
      </div>

      <div class="card">
        <h2 class="card-title">卖家信息</h2>
        <div class="seller-row">
          <div class="seller-avatar">{{ (goods.sellerName || '卖').slice(0, 1) }}</div>
          <div class="seller-info">
            <b>{{ goods.sellerName || '匿名同学' }}</b>
            <div class="seller-tags">
              <span class="tag s-approved">已实名</span>
              <span class="tag">信用分 {{ goods.sellerCredit || 100 }}</span>
              <span class="tag">历史评价 {{ reviews.length }} 条</span>
            </div>
          </div>
          <button v-if="userStore.role !== 'ADMIN'" class="btn btn-ghost btn-sm" @click="contactSeller">联系卖家</button>
        </div>
      </div>

      <div class="card">
        <div class="head-row">
          <h2 class="card-title">卖家评价</h2>
          <span class="hint">来自完成交易的买家</span>
        </div>
        <div v-if="!reviews.length" class="empty-inline">还没有评价，交易完成后可以在此留下真实体验。</div>
        <div v-for="r in reviews" :key="r.id" class="review-item">
          <div class="review-head">
            <b>{{ r.reviewerName || r.reviewer || '同学' }}</b>
            <span class="stars">{{ starText(r.score) }}</span>
            <span class="hint">{{ r.createdAt }}</span>
          </div>
          <p class="review-content">{{ r.content }}</p>
          <p v-if="r.reply" class="review-reply">卖家回复：{{ r.reply }}</p>
        </div>
      </div>

      <div v-if="similar.length" class="card">
        <h2 class="card-title">同类闲置</h2>
        <div class="similar-row">
          <div v-for="g in similar" :key="g.id" class="similar-card" @click="goDetail(g.id)">
            <img :src="g.cover || (g.images && g.images[0]) || '/images/goods-1.svg'" :alt="g.title" />
            <div class="similar-title">{{ g.title }}</div>
            <div class="price">{{ g.tradeMode === 'RENT' ? `¥${g.rent || 0}/${RENT_UNIT_MAP[g.rentUnit] || '天'}` : g.tradeMode === 'DONATE' ? '赠送' : g.tradeMode === 'EXCHANGE' ? '置换' : `¥${g.price || 0}` }}</div>
          </div>
        </div>
      </div>
    </div>

    <aside class="detail-side">
      <div class="card action-card">
        <div class="side-price">{{ priceText }}</div>
        <p class="side-hint">
          {{ goods.tradeMode === 'RENT' ? '按租期计费，交付时确认起止时间' : goods.tradeMode === 'EXCHANGE' ? '可协商以物换物，双方确认后完成' : goods.tradeMode === 'DONATE' ? '免费赠送给需要的同学' : '线下验货后确认交付' }}
        </p>
        <div v-if="userStore.role !== 'ADMIN'" class="side-actions">
          <button v-if="userStore.role !== 'ADMIN'" class="btn btn-block" :disabled="!canAppoint" @click="openAppoint">{{ appointText }}</button>
          <button class="btn btn-ghost btn-block" :class="{ active: collected }" @click="toggleCollect">
            {{ collected ? '★ 已收藏' : '☆ 收藏' }}
          </button>
          <button class="btn btn-plain btn-block" @click="contactSeller">💬 联系卖家</button>
          <button class="btn btn-plain btn-block" @click="openReport">举报该物品</button>
        </div>
        <p v-if="userStore.role === 'ADMIN'" class="hint side-tip">
          管理员仅可浏览广场，不参与发布、预约、收藏与评价。
        </p>
        <p v-else-if="!userStore.token" class="hint side-tip">
          登录后才能发起预约与收藏，<router-link to="/login">去登录</router-link>
        </p>
        <p v-else-if="isOwn" class="hint side-tip">这是你发布的物品，可前往「我的发布」管理。</p>
        <p v-else-if="goods.status !== 'ON_SALE'" class="hint side-tip">该物品当前状态为「{{ GOODS_STATUS[goods.status] || goods.status }}」，暂不可预约。</p>
        <p v-else-if="!verified" class="hint side-tip">完成实名认证后才能发起预约，<router-link to="/verify">去认证</router-link>。</p>
      </div>

      <div class="card">
        <h2 class="card-title">安全提示</h2>
        <ul class="tips">
          <li>优先选择校内公共场所线下验货。</li>
          <li>确认物品无误后再点击完成交付。</li>
          <li>遇到违规物品或可疑行为，请及时举报。</li>
        </ul>
      </div>
    </aside>

    <div v-if="appointModal" class="modal-mask" @click.self="appointModal = false">
      <div class="modal">
        <h3 class="modal-title">发起预约</h3>
        <p class="hint">预约确认后，会长租或成交状态以双方确认和履约记录为准。</p>
        <div class="form-item">
          <label>期望时间<span class="req">*</span></label>
          <input v-model="appointForm.time" type="datetime-local" />
        </div>
        <div class="form-item">
          <label>交付地点<span class="req">*</span></label>
          <input v-model.trim="appointForm.place" placeholder="例如：3号楼楼下 / 图书馆门口" />
        </div>
        <template v-if="goods.tradeMode === 'RENT'">
          <div class="form-item">
            <label>租期结束时间<span class="req">*</span></label>
            <input v-model="appointForm.rentEndAt" type="datetime-local" />
          </div>
          <div class="form-item">
            <label>押金</label>
            <input :value="`¥${Number(goods.deposit) || 0}（由卖家设定，不可修改）`" disabled />
            <p class="hint">{{ DEPOSIT_TIP }}</p>
          </div>
        </template>
        <template v-if="goods.tradeMode === 'EXCHANGE'">
          <div class="form-item">
            <label>用于交换的物品</label>
            <input v-model.trim="appointForm.exchangeItemDesc" maxlength="100" placeholder="描述你用于交换的物品，或填写物品 ID" />
          </div>
          <div class="form-item">
            <label>补差价（元，可为负）</label>
            <input v-model.number="appointForm.priceDiff" type="number" step="1" placeholder="不补差价填 0" />
          </div>
        </template>
        <div v-if="goods.tradeMode === 'DONATE'" class="form-item">
          <label>领取对象 / 捐赠去向<span class="req">*</span></label>
          <input v-model.trim="appointForm.donateTo" maxlength="50" placeholder="例如：送给需要的新生、社团义卖" />
        </div>
        <div class="form-item">
          <label>备注</label>
          <textarea v-model.trim="appointForm.note" rows="3" placeholder="例如：想周末下午看货，可小刀"></textarea>
        </div>
        <p v-if="appointError" class="form-error">{{ appointError }}</p>
        <div class="form-actions">
          <button class="btn btn-plain" @click="appointModal = false">取消</button>
          <button class="btn" :disabled="submitting" @click="submitAppoint">{{ submitting ? '提交中…' : '提交预约' }}</button>
        </div>
      </div>
    </div>

    <div v-if="reportModal" class="modal-mask" @click.self="reportModal = false">
      <div class="modal">
        <h3 class="modal-title">举报物品</h3>
        <div class="form-item">
          <label>举报原因<span class="req">*</span></label>
          <select v-model="reportForm.reason">
            <option value="" disabled>请选择原因</option>
            <option v-for="r in REPORT_REASONS" :key="r.value" :value="r.value">{{ r.label }}</option>
          </select>
        </div>
        <div class="form-item">
          <label>补充说明</label>
          <textarea v-model.trim="reportForm.description" rows="3" maxlength="300" placeholder="请描述具体问题，便于管理员核实（2-300字）"></textarea>
          <div class="counter">{{ reportForm.description.length }} / 300</div>
        </div>
        <div class="form-item">
          <label>证据图片（选填，最多 3 张）</label>
          <div class="upload-list">
            <div v-for="(img, i) in reportForm.images" :key="i" class="upload-item">
              <img :src="img" alt="证据图片" />
              <button type="button" class="rm" @click="reportForm.images.splice(i, 1)">×</button>
            </div>
            <label v-if="reportForm.images.length < 3" class="upload-trigger" title="上传证据图片">
              +<input type="file" accept="image/jpeg,image/png" hidden @change="onPickReportImages" />
            </label>
          </div>
          <p class="hint">支持 JPG / PNG，单张不超过 5MB，最多 3 张。</p>
        </div>
        <div class="form-actions">
          <button class="btn btn-plain" @click="reportModal = false">取消</button>
          <button class="btn btn-danger" :disabled="reporting" @click="submitReportAction">{{ reporting ? '提交中…' : '提交举报' }}</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getGoodsDetail } from '@/api/goods'
import {
  addCollect,
  createAppoint,
  getSellerReviews,
  getSimilarGoods,
  isCollected,
  removeCollect,
  startChatWithSeller,
  uploadImage,
  submitReport
} from '@/api'
import { useUserStore } from '@/stores/user'
import {
  CAMPUS_MAP,
  CATEGORY_MAP,
  CONDITION_MAP,
  DEPOSIT_TIP,
  RENT_UNIT_MAP,
  GOODS_STATUS,
  REPORT_REASONS,
  TRADE_MODE_MAP
} from '@/utils/constants'
import { notify, notifyError } from '@/utils/ui'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const goods = ref(null)
const loading = ref(true)
const imgIndex = ref(0)
const collected = ref(false)
const reviews = ref([])
const similar = ref([])

const appointModal = ref(false)
const appointError = ref('')
const submitting = ref(false)
const appointForm = reactive({ time: '', place: '', note: '', rentEndAt: '', exchangeGoodsId: '', exchangeItemDesc: '', priceDiff: 0, donateTo: '' })

const reportModal = ref(false)
const reportForm = reactive({ reason: '', description: '', images: [] })
const reporting = ref(false)

const images = computed(() => {
  if (!goods.value) return []
  const list = goods.value.images && goods.value.images.length ? goods.value.images : ['/images/goods-1.svg']
  return list
})
const currentImage = computed(() => images.value[imgIndex.value] || images.value[0])
const priceText = computed(() => {
  const g = goods.value
  if (!g) return ''
  if (g.tradeMode === 'DONATE') return '免费赠送'
  if (g.tradeMode === 'EXCHANGE') return '以物换物'
  if (g.tradeMode === 'RENT') return `¥${g.rent || 0}/${RENT_UNIT_MAP[g.rentUnit] || '天'}`
  return `¥${g.price || 0}`
})
const isOwn = computed(() => !!(goods.value && userStore.userInfo && (goods.value.userId === userStore.userInfo.id || goods.value.sellerName === userStore.userInfo.nickname)))
const verified = computed(() => !!(userStore.userInfo && userStore.userInfo.realNameStatus === 'APPROVED'))
const canAppoint = computed(() => {
  if (!goods.value || !userStore.token) return false
  if (isOwn.value) return false
  if (goods.value.status !== 'ON_SALE') return false
  if (!verified.value) return false
  return true
})
const appointText = computed(() => {
  if (!userStore.token) return '登录后预约'
  if (isOwn.value) return '我发布的物品'
  if (goods.value && goods.value.status !== 'ON_SALE') return GOODS_STATUS[goods.value.status] || '暂不可预约'
  if (!verified.value) return '认证后预约'
  return '发起预约'
})

function starText(score) {
  const n = Math.max(1, Math.min(5, Number(score) || 5))
  return '★'.repeat(n) + '☆'.repeat(5 - n)
}

async function load() {
  loading.value = true
  try {
    const g = await getGoodsDetail(route.params.id)
    goods.value = g || null
    if (goods.value) {
      await loadSide()
    }
  } catch (e) {
    notifyError(e, '物品详情加载失败')
    goods.value = null
  } finally {
    loading.value = false
  }
}

async function loadSide() {
  const g = goods.value
  try {
    // 收藏状态接口需要登录，游客不请求，避免 401 跳登录页
    if (userStore.token) {
      collected.value = await isCollected(g.id)
    } else {
      collected.value = false
    }
  } catch (e) { /* 忽略 */ }
  try {
    reviews.value = (await getSellerReviews(g.userId)) || []
  } catch (e) { /* 忽略 */ }
  try {
    similar.value = (await getSimilarGoods(g.id, 4)) || []
  } catch (e) { /* 忽略 */ }
}

function goDetail(id) {
  router.push(`/goods/${id}`)
  imgIndex.value = 0
  load()
}

async function toggleCollect() {
  if (!userStore.token) { notify('请先登录', 'warn'); router.push('/login'); return }
  try {
    if (collected.value) {
      await removeCollect(goods.value.id)
      collected.value = false
      notify('已取消收藏')
    } else {
      await addCollect(goods.value)
      collected.value = true
      notify('已收藏', 'success')
    }
  } catch (e) {
    notifyError(e, '收藏操作失败')
  }
}

async function contactSeller() {
  if (!userStore.token) { notify('请先登录', 'warn'); router.push('/login'); return }
  if (isOwn.value) { notify('这是你自己发布的物品', 'warn'); return }
  try {
    const sessionId = await startChatWithSeller(goods.value)
    router.push(`/chat/${sessionId}?goodsId=${goods.value.id}&goodsTitle=${encodeURIComponent(goods.value.title)}&seller=${encodeURIComponent(goods.value.sellerName)}`)
  } catch (e) {
    notifyError(e, '发起聊天失败')
  }
}

function openAppoint() {
  if (!userStore.token) { notify('请先登录', 'warn'); router.push('/login'); return }
  if (isOwn.value) { notify('这是你自己发布的物品', 'warn'); return }
  if (!verified.value) { notify('请先完成实名认证', 'warn'); router.push('/verify'); return }
  if (goods.value.status !== 'ON_SALE') { notify('该物品当前不可预约', 'warn'); return }
  appointError.value = ''
  appointForm.time = ''
  appointForm.place = goods.value.pickupPlace || ''
  appointForm.note = ''
  appointForm.rentEndAt = ''
  appointForm.exchangeGoodsId = ''
  appointForm.exchangeItemDesc = ''
  appointForm.priceDiff = 0
  appointForm.donateTo = ''
  appointModal.value = true
}

async function submitAppoint() {
  appointError.value = ''
  if (!appointForm.time) { appointError.value = '请选择期望时间'; return }
  if (!appointForm.place) { appointError.value = '请填写交付地点'; return }
  const timeStr = appointForm.time.replace('T', ' ')
  if (goods.value.tradeMode === 'RENT') {
    if (!appointForm.rentEndAt) { appointError.value = '请选择租期结束时间'; return }
    if (appointForm.rentEndAt.replace('T', ' ') <= timeStr) { appointError.value = '租期结束时间必须晚于开始时间'; return }
  }
  if (goods.value.tradeMode === 'EXCHANGE' && !appointForm.exchangeGoodsId && !appointForm.exchangeItemDesc) {
    appointError.value = '请填写用于交换的物品'; return
  }
  if (goods.value.tradeMode === 'DONATE' && !appointForm.donateTo) { appointError.value = '请填写领取对象或捐赠去向'; return }
  submitting.value = true
  try {
    const g = goods.value
    const res = await createAppoint({
      goodsId: g.id,
      appointTime: timeStr,
      pickupPlace: appointForm.place,
      remark: appointForm.note,
      rentEndAt: g.tradeMode === 'RENT' ? appointForm.rentEndAt.replace('T', ' ') : null,
      exchangeGoodsId: appointForm.exchangeGoodsId || null,
      exchangeItemDesc: g.tradeMode === 'EXCHANGE' ? appointForm.exchangeItemDesc : '',
      priceDiff: g.tradeMode === 'EXCHANGE' ? (Number(appointForm.priceDiff) || 0) : 0,
      donateTo: g.tradeMode === 'DONATE' ? appointForm.donateTo : ''
    })
    appointModal.value = false
    notify(res.message || '预约已提交，等待卖家确认', 'success')
    router.push('/orders')
  } catch (e) {
    appointError.value = e.message || '预约提交失败'
  } finally {
    submitting.value = false
  }
}

function openReport() {
  if (!userStore.token) { notify('请先登录', 'warn'); router.push('/login'); return }
  reportForm.reason = ''
  reportForm.description = ''
  reportForm.images = []
  reportModal.value = true
}

async function onPickReportImages(e) {
  const files = Array.from(e.target.files || [])
  e.target.value = ''
  for (const file of files) {
    if (reportForm.images.length >= 3) { notify('证据图片最多 3 张', 'warn'); break }
    if (!['image/jpeg', 'image/png'].includes(file.type)) { notify('仅支持 JPG / PNG 图片', 'warn'); continue }
    if (file.size > 5 * 1024 * 1024) { notify('单张图片不能超过 5MB', 'warn'); continue }
    try {
      const res = await uploadImage(file)
      const url = res && res.url ? res.url : ''
      if (url) reportForm.images.push(url)
    } catch (err) {
      notifyError(err, '图片上传失败')
    }
  }
}

async function submitReportAction() {
  if (!reportForm.reason) { notify('请选择举报原因', 'warn'); return }
  if (reportForm.description.length < 2) { notify('请填写至少 2 个字的补充说明', 'warn'); return }
  reporting.value = true
  try {
    await submitReport({
      targetType: 'GOODS',
      targetId: goods.value.id,
      targetSnapshot: {
        title: goods.value.title,
        excerpt: goods.value.description || '',
        image: (goods.value.images && goods.value.images[0]) || ''
      },
      category: reportForm.reason,
      description: reportForm.description,
      evidenceImages: [...reportForm.images]
    })
    reportModal.value = false
    notify('举报已提交，管理员会尽快核实', 'success')
  } catch (e) {
    notifyError(e, '举报提交失败')
  } finally {
    reporting.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.detail-page { display: grid; grid-template-columns: minmax(0, 1fr) 320px; gap: 20px; align-items: start; }
.detail-main { display: flex; flex-direction: column; gap: 16px; min-width: 0; }
.detail-side { display: flex; flex-direction: column; gap: 16px; position: sticky; top: 76px; }
.gallery { padding: 12px; }
.main-img { position: relative; height: 380px; background: #f9f2de; border-radius: 8px; overflow: hidden; }
.main-img img { width: 100%; height: 100%; object-fit: contain; }
.status-float { position: absolute; right: 10px; top: 10px; background: rgba(0, 0, 0, .55); color: #fff; padding: 4px 10px; border-radius: 4px; font-size: 12px; }
.thumbs { display: flex; gap: 8px; margin-top: 10px; overflow-x: auto; }
.thumbs img { width: 64px; height: 64px; object-fit: cover; border-radius: 6px; cursor: pointer; border: 2px solid transparent; }
.thumbs img.active { border-color: var(--primary-text); }
.detail-title { font-size: 22px; margin: 0 0 10px; }
.detail-price-row { display: flex; gap: 8px; align-items: baseline; flex-wrap: wrap; }
.price-big { font-size: 26px; color: #e4393c; font-weight: 700; }
.detail-meta { display: flex; flex-wrap: wrap; gap: 8px 20px; margin: 14px 0; color: #666; font-size: 13px; }
.detail-desc { white-space: pre-wrap; color: #444; line-height: 1.8; margin: 0 0 12px; }
.seller-row { display: flex; align-items: center; gap: 12px; }
.seller-avatar { width: 44px; height: 44px; border-radius: 50%; background: var(--primary); color: var(--primary-ink); display: flex; align-items: center; justify-content: center; font-weight: 700; font-size: 18px; flex-shrink: 0; }
.seller-info { flex: 1; min-width: 0; }
.seller-tags { display: flex; gap: 6px; margin-top: 6px; flex-wrap: wrap; }
.head-row { display: flex; justify-content: space-between; align-items: baseline; }
.review-item { padding: 10px 0; border-bottom: 1px dashed #eee; }
.review-item:last-child { border-bottom: none; }
.review-head { display: flex; gap: 10px; align-items: baseline; font-size: 13px; }
.stars { color: #f5a623; letter-spacing: 1px; }
.review-content { margin: 6px 0 0; color: #444; font-size: 14px; }
.review-reply { margin: 6px 0 0; font-size: 13px; color: #666; background: #fffdf5; padding: 6px 10px; border-radius: 4px; }
.deposit-tag { font-size: 13px; color: #8a6a00; background: #fff3c4; border-radius: 999px; padding: 2px 10px; }
.deposit-tip { margin: 0 0 8px; font-size: 12px; color: #9a8a62; }
.counter { text-align: right; font-size: 12px; color: #999; margin-top: 4px; }
.similar-row { display: flex; gap: 12px; overflow-x: auto; }
.similar-card { min-width: 130px; max-width: 130px; cursor: pointer; }
.similar-card img { width: 100%; height: 90px; object-fit: cover; border-radius: 6px; background: #f9f2de; }
.similar-title { font-size: 13px; margin: 6px 0 2px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.action-card .side-price { font-size: 26px; color: #e4393c; font-weight: 700; }
.side-hint { font-size: 13px; color: #666; margin: 6px 0 14px; }
.side-actions { display: flex; flex-direction: column; gap: 8px; }
.side-tip { margin: 12px 0 0; }
.side-tip a { color: var(--primary-text); }
.tips { margin: 0; padding-left: 18px; color: #555; line-height: 2; font-size: 13px; }
.form-error { color: var(--danger); font-size: 13px; margin: 0 0 8px; }
@media (max-width: 860px) {
  .detail-page { grid-template-columns: 1fr; }
  .detail-side { position: static; }
  .main-img { height: 240px; }
}
</style>

<style scoped>
/* 闲鱼黄细节增强 */
.detail-page { padding-bottom: 8px; }
.detail-main .card { border-radius: 20px; }
.main-img {
  border-radius: 16px;
  overflow: hidden;
  background: #f9f2de;
  aspect-ratio: 4 / 3;
}
.main-img img { width: 100%; height: 100%; object-fit: cover; display: block; }
.status-float {
  position: absolute;
  left: 12px;
  top: 12px;
  background: rgba(35, 26, 0, .82);
  color: #ffd400;
  padding: 3px 12px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 700;
}
.thumbs { margin-top: 10px; gap: 8px; }
.thumbs img { border-radius: 12px; cursor: pointer; transition: transform .15s, box-shadow .15s; }
.thumbs img.active { box-shadow: 0 0 0 2px #ffc400, 0 4px 12px rgba(255, 190, 0, .35); }
.thumbs img:hover { transform: translateY(-2px); }
.detail-title { font-size: 24px; font-weight: 900; line-height: 1.35; margin: 0 0 10px; }
.detail-price-row { align-items: center; gap: 8px; flex-wrap: wrap; }
.price-big { color: #ff4d1c; font-size: 32px; font-weight: 900; letter-spacing: -.5px; }
.detail-meta { background: #fff9e8; border: 1px dashed #f0dc9c; border-radius: 12px; padding: 10px 12px; gap: 6px 16px; }
.detail-desc { font-size: 14px; line-height: 1.9; color: #4a4030; margin: 14px 0 10px; }
.goods-tags .tag { background: #fff3c4; color: #8a6a00; }
.seller-row {
  background: linear-gradient(135deg, #fffdf5, #fff5cf);
  border: 1px solid #f6e7b5;
  border-radius: 16px;
  padding: 14px;
}
.seller-avatar {
  width: 46px;
  height: 46px;
  border-radius: 50%;
  background: linear-gradient(135deg, #ffe14d, #ffc400);
  color: #231a00;
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 900;
  font-size: 19px;
  box-shadow: 0 4px 10px rgba(255, 190, 0, .3);
}
.side-card .card { border-radius: 20px; }
.action-bar .btn { border-radius: 999px; }
.upload-list { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 6px; }
.upload-item { position: relative; width: 64px; height: 64px; border-radius: 8px; overflow: hidden; }
.upload-item img { width: 100%; height: 100%; object-fit: cover; }
.upload-item .rm { position: absolute; top: 0; right: 0; width: 18px; height: 18px; line-height: 18px; border: none; border-radius: 50%; background: rgba(0, 0, 0, .6); color: #fff; cursor: pointer; }
.upload-trigger { width: 64px; height: 64px; border: 1px dashed #ccc; border-radius: 8px; display: flex; align-items: center; justify-content: center; font-size: 22px; color: #999; cursor: pointer; }
</style>

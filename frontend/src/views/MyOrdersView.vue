<template>
  <div class="orders-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">我的预约</h1>
      </div>
      <router-link to="/services" class="btn btn-ghost">预约校园服务</router-link>
    </div>

    <div class="card toolbar">
      <div class="tabs">
        <button v-for="t in tabs" :key="t.key" class="tab" :class="{ active: tab === t.key }" @click="setTab(t.key)">
          {{ t.label }}<span class="count">{{ counts[t.key] }}</span>
        </button>
      </div>
      <select v-model="statusFilter" class="status-filter">
        <option value="">全部状态</option>
        <option v-for="(label, key) in APPOINT_STATUS" :key="key" :value="key">{{ label }}</option>
      </select>
    </div>

    <div v-if="loading && !goodsList.length && !serviceList.length" class="card empty">正在加载预约…</div>
    <div v-else-if="!filtered.length" class="card empty">
      暂无记录。<router-link to="/goods">去闲置广场逛逛</router-link>
    </div>
    <div v-else class="order-list">
      <div v-for="a in filtered" :key="a.id" class="order-card card">
        <div class="order-head">
          <div class="order-title">
            <span class="mode-badge">{{ a.isService ? '服务' : (a.role === 'seller' ? '卖出' : '买入') }}</span>
            <b>{{ a.isService ? a.serviceName : a.goodsTitle }}</b>
            <span v-if="a.status === 'CONFIRMED' && a.tradeMode === 'RENT'" class="stage-tag">租赁 · {{ APPOINT_STAGE[a.stage] || a.stage }}</span>
          </div>
          <span class="tag" :class="`s-${a.status}`">{{ APPOINT_STATUS[a.status] || a.status }}</span>
        </div>

        <div v-if="!a.isService" class="order-body">
          <img :src="a.targetSnapshot?.cover || '/images/goods-1.svg'" :alt="a.goodsTitle" class="order-img" />
          <div class="order-info">
            <div class="info-line"><span class="label">对方</span>{{ a.other }}</div>
            <div class="info-line"><span class="label">方式</span>{{ TRADE_MODE_MAP[a.tradeMode] || '交易' }}</div>
            <div class="info-line"><span class="label">时间</span>{{ a.appointTime || '待协商' }}</div>
            <div v-if="a.tradeMode === 'RENT' && a.rentEndAt" class="info-line"><span class="label">租期至</span>{{ a.rentEndAt }}</div>
            <div v-if="a.tradeMode === 'RENT'" class="info-line"><span class="label">押金</span>¥{{ a.targetSnapshot?.deposit ?? a.deposit ?? 0 }}<span class="sub-hint">（{{ DEPOSIT_TIP }}）</span></div>
            <div class="info-line"><span class="label">地点</span>{{ a.pickupPlace || '待协商' }}</div>
            <div v-if="a.remark" class="info-line"><span class="label">备注</span>{{ a.remark }}</div>
            <div v-if="a.exchangeItemDesc || a.exchangeGoodsId" class="info-line"><span class="label">交换物</span>{{ a.exchangeItemDesc || a.exchangeGoodsId }}<span v-if="Number(a.priceDiff)" class="sub-hint">（补差价 ¥{{ a.priceDiff }}）</span></div>
            <div v-if="a.donateTo" class="info-line"><span class="label">领取对象</span>{{ a.donateTo }}</div>
            <div v-if="a.reschedule && a.reschedule.status === 'PENDING'" class="info-line reschedule-line"><span class="label">改期申请</span>{{ a.reschedule.proposedTime }} · {{ a.reschedule.place || a.pickupPlace }}（{{ a.reschedule.proposedBy === myId ? '我方发起，等待对方回应' : '对方发起，等待我方回应' }}）</div>
            <div v-if="a.cancelReason" class="info-line cancel"><span class="label">取消原因</span>{{ a.cancelReason }}</div>
          </div>
        </div>
        <div v-else class="order-body">
          <div class="service-icon">🛠️</div>
          <div class="order-info">
            <div class="info-line"><span class="label">服务商</span>{{ a.merchantName || a.other }}</div>
            <div class="info-line"><span class="label">时间</span>{{ a.appointTime || '待协商' }}</div>
            <div class="info-line"><span class="label">地点</span>{{ a.pickupPlace || '待协商' }}</div>
            <div v-if="a.remark" class="info-line"><span class="label">备注</span>{{ a.remark }}</div>
            <div v-if="a.reply" class="info-line"><span class="label">商家回复</span>{{ a.reply }}</div>
            <div v-if="a.reschedule && a.reschedule.status === 'PENDING'" class="info-line reschedule-line"><span class="label">改期申请</span>{{ a.reschedule.proposedTime }} · {{ a.reschedule.place || a.pickupPlace }}（{{ a.reschedule.proposedBy === myId ? '我方发起，等待对方回应' : '对方发起，等待我方回应' }}）</div>
            <div v-if="a.cancelReason" class="info-line cancel"><span class="label">取消原因</span>{{ a.cancelReason }}</div>
          </div>
        </div>

        <div v-if="a.status === 'CONFIRMED' && !a.isService && a.tradeMode !== 'RENT' && (a.fromConfirmed || a.toConfirmed)" class="confirm-line">
          {{ myConfirmed(a) ? '我方已确认，等待对方确认' : '对方已确认，等待我方确认' }}（双方都确认后预约才会完成）
        </div>
        <div v-if="a.status === 'CONFIRMED' && a.tradeMode === 'RENT' && a.stage === 'HANDOVER' && (a.fromConfirmed || a.toConfirmed)" class="confirm-line">
          {{ myConfirmed(a) ? '我方已确认交付，等待对方确认' : '对方已确认交付，等待我方确认' }}
        </div>
        <div v-if="a.status === 'CONFIRMED' && a.isService && (a.fromConfirmed || a.toConfirmed)" class="confirm-line">
          {{ myConfirmed(a) ? '我方已确认完成，等待对方确认' : '对方已确认完成，等待我方确认' }}
        </div>

        <div class="order-actions">
          <button class="btn btn-sm btn-ghost" @click="openChat(a)">联系{{ a.isService ? '服务商' : '对方' }}</button>

          <template v-if="a.status === 'PENDING'">
            <template v-if="isReceiver(a)">
              <button class="btn btn-sm" @click="confirm(a)">确认预约</button>
              <button class="btn btn-sm btn-plain" @click="openReject(a)">拒绝预约</button>
            </template>
            <template v-else>
              <button class="btn btn-sm btn-plain" @click="openReschedule(a)">改期</button>
              <button class="btn btn-sm btn-danger" @click="openCancel(a)">取消预约</button>
            </template>
          </template>

          <template v-if="a.status === 'CONFIRMED'">
            <button v-if="canComplete(a)" class="btn btn-sm" :disabled="myConfirmed(a)" @click="openComplete(a)">
              {{ completeLabel(a) }}{{ myConfirmed(a) ? '（已确认）' : '' }}
            </button>
            <button v-if="canReschedule(a)" class="btn btn-sm btn-plain" @click="openReschedule(a)">改期</button>
            <button v-if="canCancel(a)" class="btn btn-sm btn-danger" @click="openCancel(a)">取消预约</button>
          </template>

          <button v-if="pendingReschedule(a)" class="btn btn-sm" @click="respondRescheduleAction(a, true)">同意改期</button>
          <button v-if="pendingReschedule(a)" class="btn btn-sm btn-plain" @click="respondRescheduleAction(a, false)">拒绝改期</button>

          <button v-if="a.status === 'COMPLETED' && canEvaluate(a)" class="btn btn-sm" :disabled="a._evaluated" @click="evaluate(a)">
            {{ a._evaluated ? '已评价' : (a.isService ? '评价服务' : '去评价') }}
          </button>
          <span v-if="a.status === 'COMPLETED' && a._evaluated" class="done-hint">已评价</span>
          <span v-else-if="a.status === 'COMPLETED' && a._deadline && !a._canEvaluate" class="done-hint">评价已截止</span>
          <span v-else-if="a.status === 'COMPLETED' && a._canEvaluate && a._deadline && !a._evaluated" class="done-hint">评价截止 {{ a._deadline }}</span>

          <router-link v-if="!a.isService" :to="`/goods/${a.goodsId}`" class="btn btn-sm btn-plain">查看物品</router-link>
        </div>
      </div>
    </div>

    <!-- 改期弹窗 -->
    <div v-if="rescheduleTarget" class="modal-mask" @click.self="rescheduleTarget = null">
      <div class="modal">
        <h3 class="modal-title">申请改期</h3>
        <p class="hint">提交后会生成改期提议，需要对方同意或拒绝才会生效，不会立刻改变预约状态。</p>
        <div class="form-item">
          <label>新的时间<span class="req">*</span></label>
          <input v-model="rescheduleForm.time" type="datetime-local" />
        </div>
        <div class="form-item">
          <label>新的地点<span class="req">*</span></label>
          <input v-model.trim="rescheduleForm.place" placeholder="请输入交付地点" />
        </div>
        <p v-if="dialogError" class="form-error">{{ dialogError }}</p>
        <div class="form-actions">
          <button class="btn btn-plain" @click="rescheduleTarget = null">取消</button>
          <button class="btn" :disabled="dialogBusy" @click="submitReschedule">提交改期</button>
        </div>
      </div>
    </div>

    <!-- 拒绝预约弹窗 -->
    <div v-if="rejectTarget" class="modal-mask" @click.self="rejectTarget = null">
      <div class="modal">
        <h3 class="modal-title">拒绝预约</h3>
        <p class="hint">拒绝后预约将被取消，请填写拒绝原因便对方了解情况。</p>
        <div class="form-item">
          <label>拒绝原因<span class="req">*</span></label>
          <textarea v-model.trim="rejectReason" rows="3" placeholder="例如：物品已卖出 / 时间冲突"></textarea>
        </div>
        <p v-if="dialogError" class="form-error">{{ dialogError }}</p>
        <div class="form-actions">
          <button class="btn btn-plain" @click="rejectTarget = null">再想想</button>
          <button class="btn btn-danger" :disabled="dialogBusy" @click="submitReject">确认拒绝</button>
        </div>
      </div>
    </div>

    <!-- 取消弹窗 -->
    <div v-if="cancelTarget" class="modal-mask" @click.self="cancelTarget = null">
      <div class="modal">
        <h3 class="modal-title">取消预约</h3>
        <p class="hint">取消后物品将释放为可预约状态，请填写取消原因；租赁物品交付后不可取消。</p>
        <div class="form-item">
          <label>取消原因<span class="req">*</span></label>
          <textarea v-model.trim="cancelReason" rows="3" placeholder="例如：时间冲突 / 物品已售出 / 协商一致不交易"></textarea>
        </div>
        <p v-if="dialogError" class="form-error">{{ dialogError }}</p>
        <div class="form-actions">
          <button class="btn btn-plain" @click="cancelTarget = null">再想想</button>
          <button class="btn btn-danger" :disabled="dialogBusy" @click="submitCancel">确认取消</button>
        </div>
      </div>
    </div>

    <!-- 履约确认弹窗 -->
    <div v-if="completeTarget" class="modal-mask" @click.self="completeTarget = null">
      <div class="modal">
        <h3 class="modal-title">{{ completeLabel(completeTarget) }}</h3>
        <p class="hint">
          <template v-if="completeTarget.tradeMode === 'RENT' && completeTarget.stage === 'HANDOVER'">双方都确认交付后，租赁将进入「使用中」。</template>
          <template v-else-if="completeTarget.tradeMode === 'RENT' && completeTarget.stage === 'IN_USE'">发起归还后，由对方确认归还，预约才会完成。</template>
          <template v-else-if="completeTarget.tradeMode === 'RENT' && completeTarget.stage === 'RETURNING'">确认归还后租赁完成，双方可在 7 天内评价。</template>
          <template v-else>需要双方各自确认，双方都确认后预约才会完成。</template>
        </p>
        <div v-if="!(completeTarget.tradeMode === 'RENT' && completeTarget.stage !== 'HANDOVER')" class="form-item">
          <label>交付时间<span class="req">*</span></label>
          <input v-model="completeForm.deliveredAt" type="datetime-local" />
        </div>
        <div class="form-item">
          <label>履约备注</label>
          <textarea v-model.trim="completeForm.note" rows="2" :placeholder="completeTarget.tradeMode === 'RENT' && completeTarget.stage === 'RETURNING' ? '可填写归还情况，如：完好归还，配件齐全' : '可填写验货结果、金额确认等'"></textarea>
        </div>
        <p v-if="dialogError" class="form-error">{{ dialogError }}</p>
        <div class="form-actions">
          <button class="btn btn-plain" @click="completeTarget = null">取消</button>
          <button class="btn" :disabled="dialogBusy" @click="submitComplete">确认</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  cancelAppoint,
  cancelServiceAppoint,
  completeAppoint,
  confirmAppoint,
  getAppoints,
  getEvaluateCheck,
  getMyServiceAppoints,
  rejectAppoint,
  rescheduleAppoint,
  respondReschedule
} from '@/api'
import { useUserStore } from '@/stores/user'
import { APPOINT_STAGE, APPOINT_STATUS, DEPOSIT_TIP, TRADE_MODE_MAP } from '@/utils/constants'
import { notify, notifyError } from '@/utils/ui'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const tabs = [
  { key: 'buyer', label: '我买到的' },
  { key: 'seller', label: '我卖出的' },
  { key: 'service', label: '服务预约' }
]
const tab = ref('buyer')
const statusFilter = ref('')
const loading = ref(false)
const goodsList = ref([])
const serviceList = ref([])
const counts = reactive({ buyer: 0, seller: 0, service: 0 })

const dialogError = ref('')
const dialogBusy = ref(false)
const rescheduleTarget = ref(null)
const rescheduleForm = reactive({ time: '', place: '' })
const cancelTarget = ref(null)
const cancelReason = ref('')
const rejectTarget = ref(null)
const rejectReason = ref('')
const completeTarget = ref(null)
const completeForm = reactive({ mode: 'selfPickup', deliveredAt: '', returnNote: '', exchangedItem: '', note: '' })

const myId = computed(() => userStore.userInfo?.id || '')

const filtered = computed(() => {
  let source
  if (tab.value === 'service') {
    source = serviceList.value
  } else {
    source = goodsList.value.filter(a => a.role === tab.value)
  }
  if (statusFilter.value) source = source.filter(a => a.status === statusFilter.value)
  return source
})

function setTab(key) {
  tab.value = key
  router.replace({ path: '/orders', query: { ...route.query, tab: key } })
}

function openChat(a) {
  router.push(`/chat/${a.chatSessionId || a.id}`)
}

function isReceiver(a) {
  return a.toUserId === myId.value
}
function isSender(a) {
  return a.fromUserId === myId.value
}
function myConfirmed(a) {
  return a.fromUserId === myId.value ? !!a.fromConfirmed : !!a.toConfirmed
}

function canCancel(a) {
  if (!['PENDING', 'CONFIRMED'].includes(a.status)) return false
  if (a.tradeMode === 'RENT' && a.stage && a.stage !== 'HANDOVER') return false
  return true
}
function canReschedule(a) {
  if (!['PENDING', 'CONFIRMED'].includes(a.status)) return false
  if (a.tradeMode === 'RENT' && ['IN_USE', 'RETURNING'].includes(a.stage)) return false
  return !a.reschedule || a.reschedule.status !== 'PENDING'
}
function pendingReschedule(a) {
  return !!a.reschedule && a.reschedule.status === 'PENDING' && a.reschedule.proposedBy !== myId.value && ['PENDING', 'CONFIRMED'].includes(a.status)
}
function canComplete(a) {
  if (a.status !== 'CONFIRMED') return false
  if (a.tradeMode === 'RENT') {
    if (a.stage === 'HANDOVER') return true
    if (a.stage === 'IN_USE') return isSender(a)
    if (a.stage === 'RETURNING') return isReceiver(a)
    return false
  }
  return true
}
function completeLabel(a) {
  if (a.tradeMode === 'RENT') {
    if (a.stage === 'HANDOVER') return '确认交付'
    if (a.stage === 'IN_USE') return '发起归还'
    if (a.stage === 'RETURNING') return '确认归还'
  }
  return '确认完成'
}
function canEvaluate(a) {
  if (a.status !== 'COMPLETED') return false
  if (a.isService && !isSender(a)) return false
  return !!a._canEvaluate
}

async function load() {
  loading.value = true
  try {
    const [buyerAppoints, sellerAppoints, svcAppoints] = await Promise.all([
      getAppoints({ side: 'from' }),
      getAppoints({ side: 'to' }),
      getMyServiceAppoints()
    ])
    const merged = [...(buyerAppoints || []), ...(sellerAppoints || [])]
    const seen = new Set()
    const appoints = merged.filter(a => (seen.has(a.id) ? false : (seen.add(a.id), true)))
    const items = []
    for (const a of appoints || []) {
      const item = { ...a, isService: false, role: a.toUserId === myId.value ? 'seller' : 'buyer', _evaluated: false, _canEvaluate: false, _deadline: '' }
      if (item.status === 'COMPLETED') {
        try {
          const ck = await getEvaluateCheck(item.id)
          item._evaluated = !!ck?.evaluated
          item._canEvaluate = !!ck?.canEvaluate
          item._deadline = ck?.deadline || item.evaluateDeadline || ''
        } catch (e) { /* 忽略 */ }
      }
      items.push(item)
    }
    goodsList.value = items
    const svcItems = []
    for (const s of svcAppoints || []) {
      const item = { ...s, isService: true, other: s.merchantName, _evaluated: false, _canEvaluate: false, _deadline: '' }
      if (item.status === 'COMPLETED') {
        try {
          const ck = await getEvaluateCheck(item.id)
          item._evaluated = !!ck?.evaluated
          item._canEvaluate = !!ck?.canEvaluate
          item._deadline = ck?.deadline || item.evaluateDeadline || ''
        } catch (e) { /* 忽略 */ }
      }
      svcItems.push(item)
    }
    serviceList.value = svcItems
    counts.buyer = items.filter(a => a.role === 'buyer').length
    counts.seller = items.filter(a => a.role === 'seller').length
    counts.service = svcItems.length
  } catch (e) {
    notifyError(e, '预约列表加载失败')
  } finally {
    loading.value = false
  }
}

async function confirm(a) {
  try {
    await confirmAppoint(a.id)
    notify('已确认预约，等待对方按约定交付', 'success')
    await load()
  } catch (e) {
    notifyError(e, '确认失败')
  }
}

function openReject(a) {
  dialogError.value = ''
  rejectTarget.value = a
  rejectReason.value = ''
}
async function submitReject() {
  if (!rejectReason.value) { dialogError.value = '请填写拒绝原因'; return }
  dialogBusy.value = true
  try {
    await rejectAppoint(rejectTarget.value.id, rejectReason.value)
    notify('已拒绝预约', 'success')
    rejectTarget.value = null
    await load()
  } catch (e) {
    dialogError.value = e.message || '操作失败'
  } finally {
    dialogBusy.value = false
  }
}

function openReschedule(a) {
  dialogError.value = ''
  rescheduleTarget.value = a
  rescheduleForm.time = ''
  rescheduleForm.place = a.pickupPlace || ''
}

async function submitReschedule() {
  if (!rescheduleForm.time) { dialogError.value = '请选择新的时间'; return }
  if (!rescheduleForm.place) { dialogError.value = '请填写新的地点'; return }
  dialogBusy.value = true
  try {
    await rescheduleAppoint(rescheduleTarget.value.id, rescheduleForm.time.replace('T', ' '), rescheduleForm.place)
    notify('改期申请已提交，需对方同意后生效', 'success')
    rescheduleTarget.value = null
    await load()
  } catch (e) {
    dialogError.value = e.message || '改期失败'
  } finally {
    dialogBusy.value = false
  }
}

async function respondRescheduleAction(a, accept) {
  try {
    await respondReschedule(a.id, accept)
    notify(accept ? '已同意改期' : '已拒绝改期', 'success')
    await load()
  } catch (e) {
    notifyError(e, '操作失败')
  }
}

function openCancel(a) {
  dialogError.value = ''
  cancelTarget.value = a
  cancelReason.value = ''
}

async function submitCancel() {
  if (!cancelReason.value) { dialogError.value = '请填写取消原因'; return }
  dialogBusy.value = true
  try {
    if (cancelTarget.value.isService) {
      await cancelServiceAppoint(cancelTarget.value.id, cancelReason.value)
    } else {
      await cancelAppoint(cancelTarget.value.id, cancelReason.value)
    }
    notify('预约已取消', 'success')
    cancelTarget.value = null
    await load()
  } catch (e) {
    dialogError.value = e.message || '取消失败'
  } finally {
    dialogBusy.value = false
  }
}

function openComplete(a) {
  dialogError.value = ''
  completeTarget.value = a
  completeForm.mode = 'selfPickup'
  completeForm.deliveredAt = ''
  completeForm.returnNote = ''
  completeForm.exchangedItem = ''
  completeForm.note = ''
}

async function submitComplete() {
  const a = completeTarget.value
  if (!a) return
  const needTime = !(a.tradeMode === 'RENT' && a.stage !== 'HANDOVER')
  if (needTime && !completeForm.deliveredAt) { dialogError.value = '请选择时间'; return }
  dialogBusy.value = true
  try {
    const payload = { note: completeForm.note }
    if (needTime) payload.deliveredAt = completeForm.deliveredAt.replace('T', ' ')
    await completeAppoint(a.id, payload)
    notify('已提交履约确认', 'success')
    completeTarget.value = null
    await load()
  } catch (e) {
    dialogError.value = e.message || '操作失败'
  } finally {
    dialogBusy.value = false
  }
}

function evaluate(a) {
  router.push(`/evaluate/${a.id}`)
}

watch(() => route.query.tab, v => {
  const key = ['buyer', 'seller', 'service'].includes(v) ? v : 'buyer'
  if (key !== tab.value) tab.value = key
})

onMounted(() => {
  const key = ['buyer', 'seller', 'service'].includes(route.query.tab) ? route.query.tab : 'buyer'
  tab.value = key
  load()
})
</script>

<style scoped>
.toolbar { display: flex; justify-content: space-between; align-items: center; gap: 12px; flex-wrap: wrap; }
.status-filter { width: 140px; }
.order-list { display: flex; flex-direction: column; gap: 14px; }
.order-card { padding: 16px; }
.order-head { display: flex; justify-content: space-between; align-items: center; gap: 10px; flex-wrap: wrap; padding-bottom: 10px; border-bottom: 1px solid #f0f0f0; }
.order-title { display: flex; align-items: center; gap: 8px; min-width: 0; }
.order-title b { font-size: 15px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.mode-badge { background: var(--primary); color: var(--primary-ink); font-size: 12px; padding: 1px 7px; border-radius: 4px; flex-shrink: 0; }
.stage-tag { background: #fff3c4; color: #8a6a00; font-size: 12px; padding: 1px 8px; border-radius: 999px; flex-shrink: 0; }
.order-body { display: flex; gap: 14px; padding: 12px 0; flex-wrap: wrap; }
.order-img { width: 84px; height: 84px; object-fit: cover; border-radius: 8px; background: #f9f2de; flex-shrink: 0; }
.service-icon { width: 84px; height: 84px; border-radius: 8px; background: #fff6d9; display: flex; align-items: center; justify-content: center; font-size: 34px; flex-shrink: 0; }
.order-info { flex: 1; min-width: 200px; display: flex; flex-direction: column; gap: 4px; }
.info-line { font-size: 13px; color: #444; word-break: break-word; }
.info-line .label { display: inline-block; width: 60px; color: #999; }
.sub-hint { color: #9a8a62; font-size: 12px; }
.reschedule-line { color: #a86a00; }
.info-line.cancel { color: #c0392b; }
.confirm-line { font-size: 12px; color: #a86a00; background: #fff8e0; border-radius: 6px; padding: 6px 10px; margin-bottom: 8px; }
.order-actions { display: flex; gap: 8px; flex-wrap: wrap; justify-content: flex-end; align-items: center; border-top: 1px solid #f0f0f0; padding-top: 10px; }
.done-hint { font-size: 12px; color: #999; }
.form-error { color: var(--danger); font-size: 13px; margin: 0 0 8px; }
@media (max-width: 640px) {
  .order-actions { justify-content: flex-start; }
}
</style>

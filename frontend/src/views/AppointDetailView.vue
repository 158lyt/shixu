<template>
  <div class="appoint-detail-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">预约详情</h1>
      </div>
      <button class="btn btn-ghost" @click="router.back()">返回</button>
    </div>

    <div v-if="loading" class="card empty">正在加载预约信息…</div>
    <div v-else-if="!appoint" class="card empty">预约不存在或已被删除。</div>
    <template v-else>
      <div class="card head-card">
        <div class="head-main">
          <img v-if="coverImage" :src="coverImage" :alt="title" @click="goGoods" />
          <div class="head-info">
            <div class="head-title">
              <b>{{ title }}</b>
              <span class="tag" :class="`s-${appoint.status}`">{{ statusLabel(appoint.status) }}</span>
              <span v-if="appoint.status === 'CONFIRMED' && appoint.tradeMode === 'RENT'" class="stage-tag">租赁 · {{ stageLabel }}</span>
            </div>
            <div class="head-tags">
              <span class="tag">{{ appoint.kind === 'service' ? '校园服务' : '闲置交易' }}</span>
              <span class="tag">{{ roleLabel }}</span>
              <span class="tag" v-if="appoint.tradeMode && appoint.kind !== 'service'">{{ tradeModeLabel(appoint.tradeMode) }}</span>
            </div>
            <p class="head-desc">
              {{ appoint.kind === 'service' ? `联系商家：${appoint.merchantName || '-'}` : `联系对方：${appoint.other || '-'}` }}
            </p>
          </div>
        </div>
      </div>

      <div class="card info-card">
        <h3>预约信息</h3>
        <div class="info-grid">
          <div class="info-row"><span>预约时间</span><b>{{ appoint.appointTime || '未填写' }}</b></div>
          <div class="info-row" v-if="appoint.tradeMode === 'RENT' && appoint.rentEndAt"><span>租期结束</span><b>{{ appoint.rentEndAt }}</b></div>
          <div class="info-row" v-if="appoint.tradeMode === 'RENT'"><span>押金</span><b>¥{{ appoint.targetSnapshot?.deposit ?? appoint.deposit ?? 0 }}（{{ DEPOSIT_TIP }}）</b></div>
          <div class="info-row"><span>{{ appoint.kind === 'service' ? '服务地点' : '交易地点' }}</span><b>{{ appoint.pickupPlace || '未填写' }}</b></div>
          <div class="info-row" v-if="appoint.originalAppointTime"><span>原预约时间</span><b>{{ appoint.originalAppointTime }}</b></div>
          <div class="info-row"><span>备注</span><b>{{ appoint.remark || '无' }}</b></div>
          <div class="info-row" v-if="appoint.kind === 'service' && appoint.reply"><span>商家回复</span><b>{{ appoint.reply }}</b></div>
          <div class="info-row" v-if="appoint.kind !== 'service' && appoint.exchangeItemDesc"><span>交换物品</span><b>{{ appoint.exchangeItemDesc }}</b></div>
          <div class="info-row" v-if="appoint.kind !== 'service' && Number(appoint.priceDiff)"><span>补差价</span><b>¥{{ appoint.priceDiff }}</b></div>
          <div class="info-row" v-if="appoint.kind !== 'service' && appoint.donateTo"><span>领取对象</span><b>{{ appoint.donateTo }}</b></div>
          <div class="info-row" v-if="appoint.reschedule && appoint.reschedule.status === 'PENDING'"><span>待处理改期申请</span><b>{{ appoint.reschedule.proposedTime }} · {{ appoint.reschedule.place || appoint.pickupPlace }}</b></div>
          <div class="info-row" v-if="appoint.cancelReason"><span>取消原因</span><b>{{ appoint.cancelReason }}</b></div>
          <div class="info-row" v-if="appoint.fulfilledAt"><span>完成时间</span><b>{{ appoint.fulfilledAt }}</b></div>
        </div>
      </div>

      <div class="card timeline-card">
        <h3>流转进度</h3>
        <div class="timeline">
          <div v-for="(s, i) in steps" :key="i" class="tl-item" :class="{ done: s.done, canceled: s.canceled }">
            <div class="tl-dot"></div>
            <div class="tl-body">
              <b>{{ s.title }}</b>
              <span>{{ s.desc }}</span>
            </div>
          </div>
        </div>
      </div>

      <div class="actions-card card">
        <button class="btn btn-ghost" @click="openChat">💬 联系对方</button>
        <button v-if="canConfirm" class="btn" @click="confirm">确认预约</button>
        <button v-if="canReject" class="btn btn-plain" @click="openReject">拒绝预约</button>
        <button v-if="canReschedule" class="btn btn-plain" @click="openReschedule">改期</button>
        <button v-if="canRespondReschedule" class="btn" @click="respondRescheduleAction(true)">同意改期</button>
        <button v-if="canRespondReschedule" class="btn btn-plain" @click="respondRescheduleAction(false)">拒绝改期</button>
        <button v-if="canCancel" class="btn btn-danger" @click="openCancel">取消预约</button>
        <button v-if="canComplete" class="btn" :disabled="myConfirmed" @click="openComplete">
          {{ completeLabel }}{{ myConfirmed ? '（已确认）' : '' }}
        </button>
        <span v-if="confirmNote" class="confirm-note">{{ confirmNote }}</span>
        <router-link v-if="canEvaluate && !evaluated" :to="`/evaluate/${appoint.id}`" class="btn">去评价</router-link>
        <router-link v-if="evaluated" :to="`/evaluate/${appoint.id}`" class="btn btn-plain">查看评价</router-link>
        <span v-if="appoint.status === 'COMPLETED' && !evaluated && !canEvaluate" class="confirm-note">
          {{ deadline ? `评价已截止（${deadline}）` : '评价已截止' }}
        </span>
        <span v-if="appoint.status === 'COMPLETED' && canEvaluate && !evaluated && deadline" class="confirm-note">评价截止 {{ deadline }}</span>
      </div>
    </template>

    <div v-if="cancelModal" class="modal-mask" @click.self="cancelModal = false">
      <div class="modal">
        <h3 class="modal-title">取消预约</h3>
        <p class="hint">取消后物品将释放为可预约状态；租赁物品交付后不可取消。</p>
        <div class="form-item">
          <label>取消原因<span class="req">*</span></label>
          <textarea v-model.trim="cancelReason" rows="3" placeholder="请说明取消原因，方便对方了解情况"></textarea>
        </div>
        <p v-if="error" class="form-error">{{ error }}</p>
        <div class="form-actions">
          <button class="btn btn-plain" @click="cancelModal = false">再想想</button>
          <button class="btn btn-danger" :disabled="submitting" @click="doCancel">确认取消</button>
        </div>
      </div>
    </div>

    <div v-if="rejectModal" class="modal-mask" @click.self="rejectModal = false">
      <div class="modal">
        <h3 class="modal-title">拒绝预约</h3>
        <p class="hint">拒绝后预约将被取消，请填写拒绝原因。</p>
        <div class="form-item">
          <label>拒绝原因<span class="req">*</span></label>
          <textarea v-model.trim="rejectReason" rows="3" placeholder="例如：物品已卖出 / 时间冲突"></textarea>
        </div>
        <p v-if="error" class="form-error">{{ error }}</p>
        <div class="form-actions">
          <button class="btn btn-plain" @click="rejectModal = false">再想想</button>
          <button class="btn btn-danger" :disabled="submitting" @click="doReject">确认拒绝</button>
        </div>
      </div>
    </div>

    <div v-if="rescheduleModal" class="modal-mask" @click.self="rescheduleModal = false">
      <div class="modal">
        <h3 class="modal-title">发起改期提议</h3>
        <p class="hint">提交后需要对方同意或拒绝才会生效，不会立刻改变预约状态。</p>
        <div class="form-item">
          <label>新的预约时间<span class="req">*</span></label>
          <input v-model="rescheduleForm.time" type="datetime-local" />
        </div>
        <div class="form-item">
          <label>新的地点<span class="req">*</span></label>
          <input v-model.trim="rescheduleForm.place" placeholder="例如：3号楼楼下" />
        </div>
        <p v-if="error" class="form-error">{{ error }}</p>
        <div class="form-actions">
          <button class="btn btn-plain" @click="rescheduleModal = false">取消</button>
          <button class="btn" :disabled="submitting" @click="doReschedule">提交改期</button>
        </div>
      </div>
    </div>

    <div v-if="completeModal" class="modal-mask" @click.self="completeModal = false">
      <div class="modal">
        <h3 class="modal-title">{{ completeLabel }}</h3>
        <p class="hint">{{ completeHint }}</p>
        <div class="form-item">
          <label>{{ appoint.tradeMode === 'RENT' ? '确认时间' : '交付时间' }}</label>
          <input v-model="completeForm.deliveredAt" type="datetime-local" />
        </div>
        <div class="form-item" v-if="appoint.tradeMode === 'RENT' && appoint.stage === 'RETURNING'">
          <label>归还情况</label>
          <input v-model.trim="completeForm.returnNote" placeholder="例如：完好归还，配件齐全" />
        </div>
        <div class="form-item">
          <label>履约备注</label>
          <input v-model.trim="completeForm.note" placeholder="例如：当面验货无误 / 服务已完成" />
        </div>
        <p v-if="error" class="form-error">{{ error }}</p>
        <div class="form-actions">
          <button class="btn btn-plain" @click="completeModal = false">取消</button>
          <button class="btn" :disabled="submitting" @click="doComplete">确认</button>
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
  getAppointDetail,
  getEvaluateCheck,
  rejectAppoint,
  rescheduleAppoint,
  respondReschedule,
  startChatSession
} from '@/api'
import { useUserStore } from '@/stores/user'
import { APPOINT_STAGE, APPOINT_STATUS, DEPOSIT_TIP, TRADE_MODE_MAP } from '@/utils/constants'
import { notify, notifyError } from '@/utils/ui'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const loading = ref(false)
const appoint = ref(null)
const evaluated = ref(false)
const canEvaluate = ref(false)
const deadline = ref('')
const error = ref('')
const submitting = ref(false)

const cancelModal = ref(false)
const cancelReason = ref('')
const rejectModal = ref(false)
const rejectReason = ref('')
const rescheduleModal = ref(false)
const rescheduleForm = reactive({ time: '', place: '' })
const completeModal = ref(false)
const completeForm = reactive({ deliveredAt: '', note: '', returnNote: '' })

const myId = computed(() => userStore.userInfo?.id || '')
const title = computed(() => {
  if (!appoint.value) return ''
  return appoint.value.kind === 'service'
    ? (appoint.value.serviceName || appoint.value.targetSnapshot?.title || '校园服务')
    : (appoint.value.goodsTitle || appoint.value.targetSnapshot?.title || '闲置物品')
})
const coverImage = computed(() => appoint.value?.targetSnapshot?.cover || '')
const isFrom = computed(() => !!appoint.value && appoint.value.fromUserId === myId.value)
const isTo = computed(() => !!appoint.value && appoint.value.toUserId === myId.value)
const isSeller = computed(() => appoint.value?.kind === 'goods' && isTo.value)
const roleLabel = computed(() => {
  if (!appoint.value) return ''
  if (appoint.value.kind === 'service') return isFrom.value ? '我是学生' : '我是服务商'
  return isSeller.value ? '我是卖家' : '我是买家'
})
const statusLabel = s => APPOINT_STATUS[s] || s
const stageLabel = computed(() => APPOINT_STAGE[appoint.value?.stage] || appoint.value?.stage || '')
const tradeModeLabel = m => TRADE_MODE_MAP[m] || m

const myConfirmed = computed(() => {
  if (!appoint.value) return false
  return isFrom.value ? !!appoint.value.fromConfirmed : !!appoint.value.toConfirmed
})
const otherConfirmed = computed(() => {
  if (!appoint.value) return false
  return isFrom.value ? !!appoint.value.toConfirmed : !!appoint.value.fromConfirmed
})
const canConfirm = computed(() => appoint.value?.status === 'PENDING' && isTo.value)
const canReject = computed(() => appoint.value?.status === 'PENDING' && isTo.value)
const canReschedule = computed(() => {
  if (!appoint.value) return false
  if (!['PENDING', 'CONFIRMED'].includes(appoint.value.status)) return false
  if (appoint.value.tradeMode === 'RENT' && ['IN_USE', 'RETURNING'].includes(appoint.value.stage)) return false
  return !appoint.value.reschedule || appoint.value.reschedule.status !== 'PENDING'
})
const canRespondReschedule = computed(() => {
  const a = appoint.value
  return !!a && !!a.reschedule && a.reschedule.status === 'PENDING' && a.reschedule.proposedBy !== myId.value && ['PENDING', 'CONFIRMED'].includes(a.status)
})
const canCancel = computed(() => {
  const a = appoint.value
  if (!a || !['PENDING', 'CONFIRMED'].includes(a.status)) return false
  if (a.tradeMode === 'RENT' && a.stage && a.stage !== 'HANDOVER') return false
  return true
})
const canComplete = computed(() => {
  const a = appoint.value
  if (!a || a.status !== 'CONFIRMED') return false
  if (a.tradeMode === 'RENT') {
    if (a.stage === 'HANDOVER') return true
    if (a.stage === 'IN_USE') return isFrom.value
    if (a.stage === 'RETURNING') return isTo.value
    return false
  }
  return true
})
const completeLabel = computed(() => {
  const a = appoint.value
  if (!a) return ''
  if (a.tradeMode === 'RENT') {
    if (a.stage === 'HANDOVER') return '确认交付'
    if (a.stage === 'IN_USE') return '发起归还'
    if (a.stage === 'RETURNING') return '确认归还'
  }
  return '确认完成'
})
const completeHint = computed(() => {
  const a = appoint.value
  if (!a) return ''
  if (a.tradeMode === 'RENT' && a.stage === 'HANDOVER') return '双方都确认交付后，租赁将进入「使用中」。'
  if (a.tradeMode === 'RENT' && a.stage === 'IN_USE') return '发起归还后，由对方确认归还，预约才会完成。'
  if (a.tradeMode === 'RENT' && a.stage === 'RETURNING') return '确认归还后租赁完成，双方可在 7 天内评价。'
  return '需要双方各自确认，双方都确认后预约才会完成。'
})
const confirmNote = computed(() => {
  const a = appoint.value
  if (!a || a.status !== 'CONFIRMED') return ''
  if (!myConfirmed.value && !otherConfirmed.value) return ''
  return myConfirmed.value ? '我方已确认，等待对方确认' : '对方已确认，等待我方确认'
})

const steps = computed(() => {
  const a = appoint.value
  if (!a) return []
  const list = []
  const canceled = a.status === 'CANCELLED' || a.status === 'EXPIRED'
  list.push({ title: '提交预约', desc: '预约已创建并通知对方', done: true, canceled: false })
  list.push({
    title: a.kind === 'service' ? '商家确认' : '卖家确认',
    desc: a.status === 'PENDING' ? '等待确认' : (a.status === 'CANCELLED' && !['CONFIRMED', 'COMPLETED'].includes(a.status) && a.cancelReason ? '已取消' : '已确认，请按约定时间地点见面'),
    done: ['CONFIRMED', 'COMPLETED'].includes(a.status),
    canceled: canceled && !['CONFIRMED', 'COMPLETED'].includes(a.status)
  })
  if (a.kind !== 'service' && a.tradeMode === 'RENT') {
    list.push({
      title: '交付确认', desc: a.status === 'CONFIRMED' && a.stage === 'HANDOVER' ? '待双方确认交付' : (['IN_USE', 'RETURNING'].includes(a.stage) || a.status === 'COMPLETED' ? '已交付' : '—'),
      done: ['IN_USE', 'RETURNING'].includes(a.stage) || a.status === 'COMPLETED', canceled: false
    })
    list.push({
      title: '使用中', desc: a.status === 'CONFIRMED' && a.stage === 'IN_USE' ? '使用中，可发起归还' : ((a.stage === 'RETURNING' || a.status === 'COMPLETED') ? '已发起归还' : '待交付'),
      done: a.stage === 'RETURNING' || a.status === 'COMPLETED', canceled: false
    })
    list.push({
      title: '归还确认', desc: a.status === 'COMPLETED' ? '归还完成' : (a.stage === 'RETURNING' ? '等待对方确认归还' : '待发起归还'),
      done: a.status === 'COMPLETED', canceled: false
    })
  }
  list.push({
    title: a.status === 'CANCELLED' || a.status === 'EXPIRED' ? '预约取消' : '完成交付',
    desc: a.status === 'CANCELLED' ? `已取消${a.cancelReason ? `：${a.cancelReason}` : ''}`
      : a.status === 'EXPIRED' ? '预约已过期'
      : a.status === 'COMPLETED' ? (a.fulfilledAt || '已完成')
      : '等待双方确认完成后结束',
    done: a.status === 'COMPLETED',
    canceled: canceled
  })
  list.push({
    title: '评价',
    desc: evaluated.value ? '已评价'
      : (a.status === 'COMPLETED' ? (canEvaluate.value ? (deadline.value ? `评价截止 ${deadline.value}` : '可对本次交易进行评价') : '评价已截止') : '完成交付后可评价'),
    done: evaluated.value,
    canceled: ['CANCELLED', 'EXPIRED'].includes(a.status)
  })
  return list
})

async function load() {
  loading.value = true
  try {
    const res = await getAppointDetail(route.params.id)
    appoint.value = res || null
    if (appoint.value) {
      if (appoint.value.status === 'COMPLETED') {
        const ck = await getEvaluateCheck(appoint.value.id)
        evaluated.value = !!ck?.evaluated
        canEvaluate.value = !!ck?.canEvaluate
        deadline.value = ck?.deadline || appoint.value.evaluateDeadline || ''
      } else {
        evaluated.value = false
        canEvaluate.value = false
        deadline.value = appoint.value.evaluateDeadline || ''
      }
    } else {
      evaluated.value = false
      canEvaluate.value = false
      deadline.value = ''
    }
  } catch (e) {
    appoint.value = null
    notifyError(e, '预约信息加载失败')
  } finally {
    loading.value = false
  }
}

function goGoods() {
  if (appoint.value?.goodsId) router.push(`/goods/${appoint.value.goodsId}`)
}

async function openChat() {
  const a = appoint.value
  if (!a) return
  if (a.chatSessionId) { router.push(`/chat/${a.chatSessionId}`); return }
  try {
    const peerId = isFrom.value ? a.toUserId : a.fromUserId
    const sid = await startChatSession({ goodsId: a.goodsId || '', peerId })
    if (sid) router.push(`/chat/${sid}`)
    else router.push('/messages')
  } catch (e) {
    notifyError(e, '会话创建失败')
  }
}

async function confirm() {
  try {
    await confirmAppoint(appoint.value.id)
    notify('已确认预约', 'success')
    await load()
  } catch (e) {
    notifyError(e, '确认失败')
  }
}

function openReject() {
  rejectReason.value = ''
  error.value = ''
  rejectModal.value = true
}
async function doReject() {
  error.value = ''
  if (!rejectReason.value) { error.value = '请填写拒绝原因'; return }
  submitting.value = true
  try {
    await rejectAppoint(appoint.value.id, rejectReason.value)
    notify('已拒绝预约', 'success')
    rejectModal.value = false
    await load()
  } catch (e) {
    error.value = e.message || '操作失败'
  } finally {
    submitting.value = false
  }
}

function openCancel() {
  cancelReason.value = ''
  error.value = ''
  cancelModal.value = true
}

async function doCancel() {
  error.value = ''
  if (!cancelReason.value) { error.value = '请填写取消原因'; return }
  submitting.value = true
  try {
    if (appoint.value.kind === 'service') {
      await cancelServiceAppoint(appoint.value.id, cancelReason.value)
    } else {
      await cancelAppoint(appoint.value.id, cancelReason.value)
    }
    notify('预约已取消', 'success')
    cancelModal.value = false
    await load()
  } catch (e) {
    error.value = e.message || '取消失败'
  } finally {
    submitting.value = false
  }
}

function openReschedule() {
  rescheduleForm.time = (appoint.value.appointTime || '').replace(' ', 'T')
  rescheduleForm.place = appoint.value.pickupPlace || ''
  error.value = ''
  rescheduleModal.value = true
}

async function doReschedule() {
  error.value = ''
  if (!rescheduleForm.time) { error.value = '请选择新的预约时间'; return }
  if (!rescheduleForm.place) { error.value = '请填写新的地点'; return }
  submitting.value = true
  try {
    await rescheduleAppoint(appoint.value.id, rescheduleForm.time.replace('T', ' '), rescheduleForm.place)
    notify('改期申请已提交，需对方同意后生效', 'success')
    rescheduleModal.value = false
    await load()
  } catch (e) {
    error.value = e.message || '修改失败'
  } finally {
    submitting.value = false
  }
}

async function respondRescheduleAction(accept) {
  try {
    await respondReschedule(appoint.value.id, accept)
    notify(accept ? '已同意改期' : '已拒绝改期', 'success')
    await load()
  } catch (e) {
    notifyError(e, '操作失败')
  }
}

function openComplete() {
  completeForm.deliveredAt = ''
  completeForm.note = ''
  completeForm.returnNote = ''
  error.value = ''
  completeModal.value = true
}

async function doComplete() {
  error.value = ''
  submitting.value = true
  try {
    await completeAppoint(appoint.value.id, {
      deliveredAt: completeForm.deliveredAt ? completeForm.deliveredAt.replace('T', ' ') : '',
      note: completeForm.note,
      returnNote: appoint.value.tradeMode === 'RENT' ? completeForm.returnNote : ''
    })
    notify('已提交履约确认', 'success')
    completeModal.value = false
    await load()
  } catch (e) {
    error.value = e.message || '操作失败'
  } finally {
    submitting.value = false
  }
}

watch(() => route.params.id, load)
onMounted(load)
</script>

<style scoped>
.head-card { padding: 16px; }
.head-main { display: flex; gap: 14px; }
.head-main img { width: 96px; height: 96px; object-fit: cover; border-radius: 8px; background: #f9f2de; cursor: pointer; flex-shrink: 0; }
.head-info { flex: 1; min-width: 0; }
.head-title { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; margin-bottom: 8px; }
.head-title b { font-size: 17px; }
.stage-tag { background: #fff3c4; color: #8a6a00; font-size: 12px; padding: 1px 8px; border-radius: 999px; }
.head-tags { display: flex; gap: 6px; flex-wrap: wrap; margin-bottom: 8px; }
.head-desc { color: #666; font-size: 13px; margin: 0; }
.info-card, .timeline-card { padding: 16px; margin-top: 14px; }
.info-card h3, .timeline-card h3 { font-size: 15px; margin: 0 0 12px; }
.info-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(240px, 1fr)); gap: 10px; }
.info-row { display: flex; flex-direction: column; gap: 4px; padding: 10px; background: #f8fafa; border-radius: 8px; font-size: 13px; }
.info-row span { color: #888; font-size: 12px; }
.info-row b { font-weight: 600; word-break: break-word; }
.timeline { display: flex; flex-direction: column; gap: 0; }
.tl-item { display: flex; gap: 12px; padding: 10px 0; position: relative; }
.tl-dot { width: 12px; height: 12px; border-radius: 50%; background: #e6d9b8; margin-top: 4px; flex-shrink: 0; z-index: 1; }
.tl-item.done .tl-dot { background: var(--primary); }
.tl-item.canceled .tl-dot { background: var(--danger); }
.tl-body { display: flex; flex-direction: column; gap: 3px; font-size: 13px; }
.tl-body span { color: #777; font-size: 12px; }
.actions-card { display: flex; gap: 10px; flex-wrap: wrap; align-items: center; padding: 14px 16px; margin-top: 14px; }
.confirm-note { font-size: 12px; color: #a86a00; background: #fff8e0; border-radius: 6px; padding: 4px 10px; }
.form-error { color: var(--danger); font-size: 13px; margin: 8px 0 6px; }
.hint { font-size: 13px; color: #666; margin-bottom: 12px; line-height: 1.6; }
</style>

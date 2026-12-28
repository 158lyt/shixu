<template>
  <div class="merchant-appoints-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">预约处理</h1>
        <p class="page-sub">处理学生发起的校园服务预约：确认、拒绝、改期、双方确认完成</p>
      </div>
      <button class="btn btn-ghost" @click="load">刷新</button>
    </div>

    <div class="card toolbar">
      <div class="tabs">
        <button v-for="t in tabs" :key="t.key" class="tab" :class="{ active: activeTab === t.key }" @click="activeTab = t.key">
          {{ t.label }}<span class="count">{{ countOf(t.key) }}</span>
        </button>
      </div>
    </div>

    <div v-if="loading && !list.length" class="card empty">正在加载服务预约…</div>
    <div v-else-if="!filtered.length" class="card empty">暂无服务预约。</div>
    <div v-else class="appoint-list">
      <div v-for="a in filtered" :key="a.id" class="appoint-card card">
        <div class="appoint-head">
          <div class="appoint-title">
            <b>{{ a.serviceName || a.targetSnapshot?.title }}</b>
            <span class="tag">{{ a.other || a.studentName || a.fromName || '同学' }}</span>
            <span v-if="a.status === 'CONFIRMED'" class="tag tag-gold">
              {{ myConfirmed(a) ? '我方已确认，等待学生确认' : (otherConfirmed(a) ? '学生已确认，等待我方确认' : '待双方确认完成') }}
            </span>
          </div>
          <span class="tag" :class="`s-${a.status}`">{{ statusLabel(a.status) }}</span>
        </div>
        <div class="appoint-grid">
          <div class="info-row"><span>预约时间</span><b>{{ a.appointTime || '-' }}</b></div>
          <div class="info-row"><span>服务地点</span><b>{{ a.pickupPlace || '-' }}</b></div>
          <div class="info-row"><span>需求备注</span><b>{{ a.remark || '无' }}</b></div>
          <div class="info-row" v-if="a.reply"><span>我的回复</span><b>{{ a.reply }}</b></div>
          <div class="info-row" v-if="a.reschedule && a.reschedule.status === 'PENDING'"><span>待处理改期</span><b>{{ a.reschedule.proposedTime }} · {{ a.reschedule.place || a.pickupPlace }}</b></div>
          <div class="info-row" v-if="a.originalAppointTime"><span>原预约时间</span><b>{{ a.originalAppointTime }}</b></div>
          <div class="info-row" v-if="a.cancelReason"><span>取消原因</span><b>{{ a.cancelReason }}</b></div>
          <div class="info-row" v-if="a.fulfilledAt"><span>完成时间</span><b>{{ a.fulfilledAt }}</b></div>
        </div>
        <div class="appoint-actions">
          <button class="btn btn-sm btn-ghost" @click="openChat(a)">💬 联系学生</button>
          <button v-if="a.status === 'PENDING'" class="btn btn-sm" @click="open('confirm', a)">确认预约</button>
          <button v-if="a.status === 'PENDING'" class="btn btn-sm btn-plain" @click="open('reject', a)">拒绝预约</button>
          <button v-if="canReschedule(a)" class="btn btn-sm btn-plain" @click="open('reschedule', a)">改期</button>
          <button v-if="canRespond(a)" class="btn btn-sm" @click="respond(a, true)">同意改期</button>
          <button v-if="canRespond(a)" class="btn btn-sm btn-plain" @click="respond(a, false)">拒绝改期</button>
          <button v-if="canComplete(a)" class="btn btn-sm" @click="open('complete', a)">
            {{ myConfirmed(a) ? '已确认完成' : '确认完成' }}
          </button>
          <button v-if="canCancel(a)" class="btn btn-sm btn-danger" @click="open('cancel', a)">取消预约</button>
          <router-link v-if="a.status === 'COMPLETED'" :to="`/appoint/${a.id}`" class="btn btn-sm btn-plain">查看详情</router-link>
        </div>
      </div>
    </div>

    <div v-if="dialog" class="modal-mask" @click.self="close">
      <div class="modal">
        <h3 class="modal-title">{{ dialogTitle }}</h3>
        <div class="hint">{{ dialog.serviceName }} · {{ dialog.other || dialog.studentName || '同学' }}</div>

        <template v-if="dialog.type === 'reject'">
          <p class="hint">拒绝后预约将被取消，请填写拒绝原因。</p>
          <div class="form-item">
            <label>拒绝原因<span class="req">*</span></label>
            <textarea v-model.trim="text" rows="3" placeholder="例如：当天已约满 / 服务范围无法覆盖"></textarea>
          </div>
        </template>
        <template v-else-if="dialog.type === 'cancel'">
          <p class="hint">取消后学生将收到通知，请填写取消原因。</p>
          <div class="form-item">
            <label>取消原因<span class="req">*</span></label>
            <textarea v-model.trim="text" rows="3" placeholder="请说明取消原因"></textarea>
          </div>
        </template>
        <template v-else-if="dialog.type === 'reschedule'">
          <p class="hint">提交改期后需学生同意才会生效。</p>
          <div class="form-item">
            <label>新的预约时间<span class="req">*</span></label>
            <input v-model="time" type="datetime-local" />
          </div>
          <div class="form-item">
            <label>新的服务地点<span class="req">*</span></label>
            <input v-model.trim="place" placeholder="例如：3号楼楼下" />
          </div>
        </template>
        <template v-else-if="dialog.type === 'complete'">
          <p class="hint">需要双方各自确认，学生和商家都确认后预约才会完成。</p>
          <div class="form-item">
            <label>服务完成时间</label>
            <input v-model="time" type="datetime-local" />
          </div>
          <div class="form-item">
            <label>履约备注</label>
            <textarea v-model.trim="text" rows="2" placeholder="例如：服务已完成，学生已验收"></textarea>
          </div>
        </template>
        <template v-else>
          <p class="hint">确认后请按约定时间地点提供服务。</p>
          <div class="form-item">
            <label>给学生的回复（选填）</label>
            <textarea v-model.trim="text" rows="3" placeholder="例如：已安排师傅上门，请保持电话畅通"></textarea>
          </div>
        </template>

        <p v-if="error" class="form-error">{{ error }}</p>
        <div class="form-actions">
          <button class="btn btn-plain" @click="close">取消</button>
          <button class="btn" :class="{ 'btn-danger': dialog.type === 'reject' || dialog.type === 'cancel' }" :disabled="submitting" @click="submit">确定</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  cancelServiceAppoint,
  completeAppoint,
  confirmAppoint,
  getServiceAppoints,
  rejectAppoint,
  rescheduleAppoint,
  respondReschedule,
  startChatSession
} from '@/api'
import { useUserStore } from '@/stores/user'
import { APPOINT_STATUS } from '@/utils/constants'
import { notify, notifyError } from '@/utils/ui'

const router = useRouter()
const userStore = useUserStore()
const myId = computed(() => userStore.userInfo?.id || '')

const tabs = [
  { key: 'all', label: '全部' },
  { key: 'PENDING', label: '待确认' },
  { key: 'CONFIRMED', label: '已确认' },
  { key: 'COMPLETED', label: '已完成' },
  { key: 'CANCELLED', label: '已取消' }
]
const activeTab = ref('all')
const list = ref([])
const loading = ref(false)
const dialog = ref(null)
const text = ref('')
const time = ref('')
const place = ref('')
const error = ref('')
const submitting = ref(false)

const filtered = computed(() => activeTab.value === 'all' ? list.value : list.value.filter(a => a.status === activeTab.value))
const dialogTitle = computed(() => {
  if (!dialog.value) return ''
  return { confirm: '确认服务预约', reject: '拒绝预约', cancel: '取消预约', reschedule: '发起改期提议', complete: '确认完成' }[dialog.value.type]
})
function statusLabel(s) { return APPOINT_STATUS[s] || s }
function countOf(key) {
  if (key === 'all') return list.value.length
  return list.value.filter(a => a.status === key).length
}
function myConfirmed(a) {
  return a.fromUserId === myId.value ? !!a.fromConfirmed : !!a.toConfirmed
}
function otherConfirmed(a) {
  return a.fromUserId === myId.value ? !!a.toConfirmed : !!a.fromConfirmed
}
function canReschedule(a) {
  return ['PENDING', 'CONFIRMED'].includes(a.status) && (!a.reschedule || a.reschedule.status !== 'PENDING')
}
function canRespond(a) {
  return !!a.reschedule && a.reschedule.status === 'PENDING' && a.reschedule.proposedBy !== myId.value && ['PENDING', 'CONFIRMED'].includes(a.status)
}
function canComplete(a) {
  return a.status === 'CONFIRMED' && !myConfirmed(a)
}
function canCancel(a) {
  return ['PENDING', 'CONFIRMED'].includes(a.status)
}

async function load() {
  loading.value = true
  try {
    list.value = (await getServiceAppoints()) || []
  } catch (e) {
    notifyError(e, '预约加载失败')
  } finally {
    loading.value = false
  }
}

function open(type, a) {
  dialog.value = { type, ...a }
  text.value = ''
  time.value = (a.appointTime || '').replace(' ', 'T')
  place.value = a.pickupPlace || ''
  error.value = ''
}
function close() {
  if (submitting.value) return
  dialog.value = null
  error.value = ''
}

async function submit() {
  const d = dialog.value
  if (!d) return
  error.value = ''
  if (d.type === 'reject' && !text.value) { error.value = '请填写拒绝原因'; return }
  if (d.type === 'cancel' && !text.value) { error.value = '请填写取消原因'; return }
  if (d.type === 'reschedule') {
    if (!time.value) { error.value = '请选择新的预约时间'; return }
    if (!place.value) { error.value = '请填写新的服务地点'; return }
  }
  submitting.value = true
  try {
    if (d.type === 'confirm') await confirmAppoint(d.id)
    else if (d.type === 'reject') await rejectAppoint(d.id, text.value)
    else if (d.type === 'cancel') await cancelServiceAppoint(d.id, text.value)
    else if (d.type === 'reschedule') await rescheduleAppoint(d.id, time.value.replace('T', ' '), place.value)
    else if (d.type === 'complete') await completeAppoint(d.id, {
      deliveredAt: time.value ? time.value.replace('T', ' ') : '',
      note: text.value
    })
    notify('操作成功', 'success')
    dialog.value = null
    await load()
  } catch (e) {
    error.value = e.message || '操作失败'
  } finally {
    submitting.value = false
  }
}

async function respond(a, accept) {
  try {
    await respondReschedule(a.id, accept)
    notify(accept ? '已同意改期' : '已拒绝改期', 'success')
    await load()
  } catch (e) {
    notifyError(e, '操作失败')
  }
}

async function openChat(a) {
  if (a.chatSessionId) { router.push(`/chat/${a.chatSessionId}`); return }
  try {
    const sid = await startChatSession({ peerId: a.fromUserId })
    if (sid) router.push(`/chat/${sid}`)
    else router.push('/messages')
  } catch (e) {
    notifyError(e, '会话创建失败')
  }
}

onMounted(load)
</script>

<style scoped>
.token-toolbar { display: flex; justify-content: space-between; align-items: center; gap: 10px; flex-wrap: wrap; }
.page-sub { color: #888; font-size: 13px; margin: 6px 0 0; }
.appoint-list { display: flex; flex-direction: column; gap: 12px; }
.appoint-card { padding: 16px; }
.appoint-head { display: flex; justify-content: space-between; align-items: center; gap: 10px; flex-wrap: wrap; margin-bottom: 10px; }
.appoint-title { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.appoint-title b { font-size: 15px; }
.tag-gold { background: #fff3c4; color: #8a6a00; }
.appoint-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 8px; }
.info-row { display: flex; flex-direction: column; gap: 3px; padding: 8px 10px; background: #f8fafa; border-radius: 8px; font-size: 13px; }
.info-row span { color: #888; font-size: 12px; }
.info-row b { font-weight: 500; word-break: break-word; }
.appoint-actions { display: flex; gap: 8px; flex-wrap: wrap; justify-content: flex-end; margin-top: 12px; }
.form-error { color: var(--danger); font-size: 13px; margin: 8px 0 6px; }
.hint { font-size: 13px; color: #666; margin-bottom: 12px; line-height: 1.6; }
</style>

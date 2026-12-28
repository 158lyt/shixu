<template>
  <div class="admin-reports-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">举报处理</h1>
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

    <div v-if="loading && !list.length" class="card empty">正在加载举报…</div>
    <div v-else-if="!filtered.length" class="card empty">没有符合条件的举报。</div>
    <div v-else class="report-list">
      <div v-for="r in filtered" :key="r.id" class="report-card card">
        <div class="report-head">
          <div class="report-title">
            <b>{{ r.targetTitle || r.targetName || r.targetId || '被举报对象' }}</b>
            <span class="tag">{{ TARGET_TYPE_MAP[r.targetType] || r.targetType || '物品' }}</span>
          </div>
          <span class="tag" :class="`s-${r.status}`">{{ statusLabel(r.status) }}</span>
        </div>
        <div class="report-grid">
          <div class="info-row"><span>举报人</span><b>{{ r.reporter || r.reporterId || '-' }}</b></div>
          <div class="info-row"><span>举报原因</span><b>{{ REPORT_REASON_MAP[r.category] || r.reason || '-' }}</b></div>
          <div class="info-row"><span>补充说明</span><b>{{ r.description || '无' }}</b></div>
          <div class="info-row"><span>举报时间</span><b>{{ r.createdAt || r.time || '-' }}</b></div>
          <div class="info-row" v-if="r.handleResult || r.result"><span>处理结果</span><b>{{ r.handleResult || r.result }}</b></div>
          <div class="info-row" v-if="r.punishAction && r.punishAction !== 'NONE'"><span>处罚动作</span><b>{{ punishLabel(r.punishAction) }}</b></div>
          <div class="info-row" v-if="r.handledAt || r.handleTime"><span>处理时间</span><b>{{ r.handledAt || r.handleTime }}</b></div>
          <div class="info-row"><span>对象 ID</span><b>{{ r.targetId }}</b></div>
        </div>
        <div class="report-actions">
          <template v-if="r.status === 'PENDING'">
            <button class="btn btn-sm" @click="openHandle(r, 'RESOLVED')">处理举报</button>
            <button class="btn btn-sm btn-plain" @click="openHandle(r, 'DISMISSED')">驳回</button>
          </template>
          <span v-else class="hint">已处理</span>
        </div>
      </div>
    </div>

    <div v-if="target" class="modal-mask" @click.self="target = null">
      <div class="modal">
        <h3 class="modal-title">{{ action === 'DISMISSED' ? '驳回举报' : '处理举报' }}</h3>
        <div class="hint">{{ target.targetTitle || target.targetName || target.targetId }} · {{ REPORT_REASON_MAP[target.category] || target.reason }}</div>
        <div class="form-item">
          <label>{{ action === 'DISMISSED' ? '驳回说明' : '处理结果' }}<span class="req">*</span></label>
          <textarea v-model.trim="result" rows="4" placeholder="例如：核实违规，已下架物品并警告发布者 / 信息属实，驳回举报" />
        </div>
        <div v-if="action === 'RESOLVED'" class="form-item">
          <label>处罚动作</label>
          <select v-model="punishAction">
            <option v-for="p in punishOptions" :key="p.value" :value="p.value">{{ p.label }}</option>
          </select>
        </div>
        <p v-if="error" class="form-error">{{ error }}</p>
        <div class="form-actions">
          <button class="btn btn-plain" @click="target = null">取消</button>
          <button class="btn" :disabled="submitting" @click="submit">提交处理结果</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { getReports, handleReport } from '@/api'
import { REPORT_REASON_MAP, TARGET_TYPE_MAP } from '@/utils/constants'
import { notify, notifyError } from '@/utils/ui'

const tabs = [
  { key: 'all', label: '全部' },
  { key: 'PENDING', label: '待处理' },
  { key: 'RESOLVED', label: '已处理' },
  { key: 'DISMISSED', label: '已驳回' }
]
const activeTab = ref('all')
const list = ref([])
const loading = ref(false)
const target = ref(null)
const result = ref('')
const action = ref('RESOLVED')
const punishAction = ref('NONE')
const error = ref('')
const submitting = ref(false)

const filtered = computed(() => activeTab.value === 'all' ? list.value : list.value.filter(r => r.status === activeTab.value))

const punishOptions = [
  { value: 'NONE', label: '无' },
  { value: 'WARN', label: '警告' },
  { value: 'LIMITED', label: '限制账号' },
  { value: 'BANNED', label: '封禁账号' },
  { value: 'OFFLINE_GOODS', label: '下架物品' },
  { value: 'SUSPEND_MERCHANT', label: '服务商停业' }
]
function punishLabel(v) {
  return (punishOptions.find(p => p.value === v) || {}).label || v
}
function statusLabel(s) {
  return { PENDING: '待处理', RESOLVED: '已处理', DISMISSED: '已驳回' }[s] || s
}
function countOf(key) {
  if (key === 'all') return list.value.length
  return list.value.filter(r => r.status === key).length
}

async function load() {
  loading.value = true
  try {
    list.value = (await getReports()) || []
  } catch (e) {
    notifyError(e, '举报加载失败')
  } finally {
    loading.value = false
  }
}

function openHandle(r, act = 'RESOLVED') {
  target.value = r
  action.value = act
  result.value = ''
  punishAction.value = 'NONE'
  error.value = ''
}

async function submit() {
  error.value = ''
  if (!result.value) { error.value = '请填写处理说明'; return }
  submitting.value = true
  try {
    await handleReport(
      target.value.id,
      result.value,
      action.value,
      action.value === 'RESOLVED' ? punishAction.value : 'NONE'
    )
    notify(action.value === 'DISMISSED' ? '举报已驳回' : '举报已处理并通知举报人', 'success')
    target.value = null
    await load()
  } catch (e) {
    error.value = e.message || '操作失败'
  } finally {
    submitting.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.report-list { display: flex; flex-direction: column; gap: 12px; }
.report-card { padding: 16px; }
.report-head { display: flex; justify-content: space-between; align-items: center; gap: 10px; flex-wrap: wrap; margin-bottom: 10px; }
.report-title { display: flex; align-items: center; gap: 8px; }
.report-title b { font-size: 15px; }
.report-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 8px; }
.info-row { display: flex; flex-direction: column; gap: 3px; padding: 8px 10px; background: #f8fafa; border-radius: 8px; font-size: 13px; }
.info-row span { color: #888; font-size: 12px; }
.info-row b { font-weight: 500; word-break: break-word; }
.report-actions { display: flex; justify-content: flex-end; margin-top: 12px; }
.hint { font-size: 13px; color: #666; }
.form-error { color: var(--danger); font-size: 13px; margin: 8px 0 6px; }
</style>

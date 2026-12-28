<template>
  <div class="admin-merchants-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">服务商管理</h1>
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

    <div v-if="loading && !list.length" class="card empty">正在加载服务商…</div>
    <div v-else-if="!filtered.length" class="card empty">没有符合条件的服务商。</div>
    <div v-else class="merchant-list">
      <div v-for="m in filtered" :key="m.id" class="merchant-card card">
        <div class="merchant-head">
          <div class="merchant-title">
            <b>{{ m.name || m.shopName || '未命名店铺' }}</b>
            <span class="tag" :class="`s-${m.status}`">{{ statusLabel(m.status) }}</span>
          </div>
          <span class="hint">申请时间：{{ m.createdAt || m.applyTime || '-' }}</span>
        </div>
        <div class="merchant-grid">
          <div class="info-row"><span>服务范围</span><b>{{ m.serviceScope || m.scope || '-' }}</b></div>
          <div class="info-row"><span>联系方式</span><b>{{ m.contact || '-' }}</b></div>
          <div class="info-row"><span>服务商编号</span><b>{{ m.id }}</b></div>
          <div class="info-row" v-if="m.description"><span>服务介绍</span><b>{{ m.description }}</b></div>
          <div class="info-row" v-if="m.adminRemark || m.remark"><span>审核备注</span><b>{{ m.adminRemark || m.remark }}</b></div>
        </div>
        <div v-if="m.licenseImage || m.qualification" class="qualification">
          <span>资质证明：</span>
          <img :src="m.licenseImage || m.qualification" alt="资质证明" @click="preview = m.licenseImage || m.qualification" />
        </div>
        <div class="merchant-actions">
          <template v-if="m.status === 'PENDING'">
            <button class="btn btn-sm" @click="openAudit(m, 'APPROVED')">通过</button>
            <button class="btn btn-sm btn-plain" @click="openAudit(m, 'REJECTED')">驳回</button>
          </template>
          <template v-else-if="m.status === 'APPROVED'">
            <button class="btn btn-sm btn-danger" @click="openAudit(m, 'SUSPENDED')">停业整顿</button>
          </template>
          <template v-else-if="m.status === 'SUSPENDED'">
            <button class="btn btn-sm" @click="openAudit(m, 'APPROVED')">恢复营业</button>
          </template>
          <span v-else class="hint">已驳回，等待商家重新提交</span>
        </div>
      </div>
    </div>

    <div v-if="target" class="modal-mask" @click.self="target = null">
      <div class="modal">
        <h3 class="modal-title">{{ modalTitle }}</h3>
        <div class="hint">{{ target.name || target.shopName }} · {{ target.serviceScope || target.scope }}</div>
        <div class="form-item">
          <label>{{ action === 'SUSPENDED' ? '停业整顿原因' : (action === 'REJECTED' ? '驳回原因（选填）' : '备注（选填）') }}<span v-if="action === 'SUSPENDED'" class="req">*</span></label>
          <textarea v-model.trim="remark" rows="3" placeholder="填写审核说明" />
        </div>
        <p v-if="error" class="form-error">{{ error }}</p>
        <div class="form-actions">
          <button class="btn btn-plain" @click="target = null">取消</button>
          <button class="btn" :class="{ 'btn-danger': action === 'REJECTED' }" :disabled="submitting" @click="submit">确定</button>
        </div>
      </div>
    </div>

    <div v-if="preview" class="modal-mask" @click="preview = ''">
      <img :src="preview" alt="资质证明大图" class="preview-img" />
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { auditMerchant, getAdminMerchants } from '@/api'
import { notify, notifyError } from '@/utils/ui'

const tabs = [
  { key: 'all', label: '全部' },
  { key: 'PENDING', label: '待审核' },
  { key: 'APPROVED', label: '已通过' },
  { key: 'SUSPENDED', label: '停业整顿' },
  { key: 'REJECTED', label: '已驳回' }
]
const activeTab = ref('all')
const list = ref([])
const loading = ref(false)
const target = ref(null)
const action = ref('')
const remark = ref('')
const error = ref('')
const submitting = ref(false)
const preview = ref('')

const filtered = computed(() => activeTab.value === 'all' ? list.value : list.value.filter(m => m.status === activeTab.value))
const modalTitle = computed(() => {
  if (action.value === 'APPROVED') return target.value && target.value.status === 'SUSPENDED' ? '恢复营业' : '通过服务商入驻'
  if (action.value === 'REJECTED') return '驳回入驻申请'
  if (action.value === 'SUSPENDED') return '停业整顿'
  return '服务商审核'
})

function statusLabel(s) {
  return { PENDING: '待审核', APPROVED: '已通过', SUSPENDED: '停业整顿', REJECTED: '已驳回', NONE: '未申请' }[s] || s
}
function countOf(key) {
  if (key === 'all') return list.value.length
  return list.value.filter(m => m.status === key).length
}

async function load() {
  loading.value = true
  try {
    list.value = (await getAdminMerchants()) || []
  } catch (e) {
    notifyError(e, '服务商加载失败')
  } finally {
    loading.value = false
  }
}

function openAudit(m, act) {
  target.value = m
  action.value = act
  remark.value = ''
  error.value = ''
}

async function submit() {
  error.value = ''
  if (action.value === 'SUSPENDED' && !remark.value) {
    error.value = '请填写停业整顿原因'
    return
  }
  submitting.value = true
  try {
    await auditMerchant(target.value.id, action.value, remark.value)
    notify('服务商审核已提交', 'success')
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
.merchant-list { display: flex; flex-direction: column; gap: 12px; }
.merchant-card { padding: 16px; }
.merchant-head { display: flex; justify-content: space-between; align-items: center; gap: 10px; flex-wrap: wrap; margin-bottom: 10px; }
.merchant-title { display: flex; align-items: center; gap: 8px; }
.merchant-title b { font-size: 15px; }
.merchant-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(200px, 1fr)); gap: 8px; }
.info-row { display: flex; flex-direction: column; gap: 3px; padding: 8px 10px; background: #f8fafa; border-radius: 8px; font-size: 13px; }
.info-row span { color: #888; font-size: 12px; }
.info-row b { font-weight: 500; word-break: break-word; }
.qualification { display: flex; align-items: center; gap: 10px; margin-top: 10px; font-size: 12px; color: #888; }
.qualification img { width: 72px; height: 72px; object-fit: cover; border-radius: 6px; border: 1px solid #f0e6cc; cursor: zoom-in; }
.merchant-actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 12px; }
.preview-img { max-width: 88vw; max-height: 82vh; border-radius: 10px; }
.hint { font-size: 13px; color: #666; }
</style>

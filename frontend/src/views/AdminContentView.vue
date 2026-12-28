<template>
  <div class="admin-content-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">内容审核</h1>
      </div>
      <button class="btn btn-ghost" @click="load">刷新</button>
    </div>

    <div class="card toolbar">
      <div class="tabs">
        <button class="tab" :class="{ active: mainTab === 'goods' }" @click="mainTab = 'goods'">物品审核</button>
        <button class="tab" :class="{ active: mainTab === 'services' }" @click="mainTab = 'services'">服务项目</button>
      </div>
      <div v-if="mainTab === 'goods'" class="tabs">
        <button v-for="t in goodsTabs" :key="t.key" class="tab" :class="{ active: goodsTab === t.key }" @click="goodsTab = t.key">
          {{ t.label }}<span class="count">{{ goodsCountOf(t.key) }}</span>
        </button>
      </div>
    </div>

    <!-- 物品审核 -->
    <template v-if="mainTab === 'goods'">
      <div v-if="loading && !auditGoodsList.length" class="card empty">正在加载审核列表…</div>
      <div v-else-if="!filteredGoods.length" class="card empty">没有符合条件的物品。</div>
      <div v-else class="goods-list">
        <div v-for="g in filteredGoods" :key="g.id" class="goods-card card">
          <div class="goods-main">
            <div class="goods-icon">📦</div>
            <div class="goods-info">
              <div class="goods-title">
                <b>{{ g.title }}</b>
                <span class="tag" :class="`s-${g.status}`">{{ goodsStatusLabel(g.status) }}</span>
              </div>
              <div class="goods-meta">
                <span>发布人：{{ g.sellerName || g.seller || '-' }}</span>
                <span>分类：{{ CATEGORY_MAP[g.category] || g.category || '-' }}</span>
                <span>编号：{{ g.id }}</span>
              </div>
              <div v-if="g.auditRemark || g.reason" class="reason">驳回/审核说明：{{ g.auditRemark || g.reason }}</div>
            </div>
          </div>
          <div class="goods-actions">
            <template v-if="g.status === 'PENDING'">
              <button class="btn btn-sm" @click="openAudit(g, 'ON_SALE')">通过</button>
              <button class="btn btn-sm btn-plain" @click="openAudit(g, 'REJECTED')">驳回</button>
            </template>
            <button v-if="g.status !== 'OFFLINE'" class="btn btn-sm btn-danger" @click="openAudit(g, 'OFFLINE')">强制下架</button>
            <span v-if="g.status !== 'PENDING'" class="hint">{{ g.status === 'OFFLINE' ? '已下架' : '已处理' }}</span>
          </div>
        </div>
      </div>
    </template>

    <!-- 服务项目 -->
    <template v-else>
      <div v-if="loading && !services.length" class="card empty">正在加载服务项目…</div>
      <div v-else-if="!services.length" class="card empty">暂无服务项目。</div>
      <div v-else class="service-list">
        <div v-for="s in services" :key="s.id" class="service-card card">
          <div class="service-info">
            <div class="service-title">
              <b>{{ s.name }}</b>
              <span class="tag" :class="s.status === 'ON' ? 's-online' : 's-offline'">{{ s.status === 'ON' ? '已上架' : '已下架' }}</span>
            </div>
            <div class="service-meta">
              <span>服务商：{{ s.merchantName || merchantName(s.merchantId) }}</span>
              <span>价格：{{ s.price ? `¥${s.price}` : '免费/面议' }}</span>
              <span>地点：{{ s.location || '-' }}</span>
            </div>
            <p class="service-desc">{{ s.description || '暂无说明' }}</p>
            <div v-if="s.forcedOff" class="reason">管理员已下架：{{ s.offlineReason || '违规' }}</div>
          </div>
          <div class="service-actions">
            <button class="btn btn-sm" :class="s.status === 'ON' ? 'btn-danger' : 'btn-ghost'" @click="toggleService(s)">
              {{ s.status === 'ON' ? '下架' : '恢复上架' }}
            </button>
          </div>
        </div>
      </div>
    </template>

    <div v-if="target" class="modal-mask" @click.self="target = null">
      <div class="modal">
        <h3 class="modal-title">{{ modalTitle }}</h3>
        <div class="hint">{{ target.title }} · {{ target.sellerName || target.seller }}</div>
        <div class="form-item">
          <label>{{ action === 'OFFLINE' ? '下架原因' : (action === 'REJECTED' ? '驳回原因' : '备注（选填）') }}<span v-if="action === 'REJECTED' || action === 'OFFLINE'" class="req">*</span></label>
          <textarea v-model.trim="reason" rows="3" placeholder="填写审核意见" />
        </div>
        <p v-if="error" class="form-error">{{ error }}</p>
        <div class="form-actions">
          <button class="btn btn-plain" @click="target = null">取消</button>
          <button class="btn" :class="{ 'btn-danger': action === 'REJECTED' }" :disabled="submitting" @click="submitAudit">确定</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { CATEGORY_MAP } from '@/utils/constants'
import { adminUpdateServiceStatus, auditGoods, forceOfflineGoods, getAuditGoods, getAllServices } from '@/api'
import { notify, notifyError } from '@/utils/ui'

const mainTab = ref('goods')
const goodsTab = ref('all')
const goodsTabs = [
  { key: 'all', label: '全部' },
  { key: 'PENDING', label: '待审核' },
  { key: 'ON_SALE', label: '已通过' },
  { key: 'REJECTED', label: '已驳回' }
]
const auditGoodsList = ref([])
const services = ref([])
const loading = ref(false)
const target = ref(null)
const action = ref('')
const reason = ref('')
const error = ref('')
const submitting = ref(false)

const filteredGoods = computed(() => goodsTab.value === 'all' ? auditGoodsList.value : auditGoodsList.value.filter(g => g.status === goodsTab.value))
const modalTitle = computed(() => {
  if (action.value === 'ON_SALE') return '通过物品审核'
  if (action.value === 'REJECTED') return '驳回物品审核'
  if (action.value === 'OFFLINE') return '强制下架物品'
  return '物品审核'
})

function goodsStatusLabel(s) {
  return { PENDING: '待审核', ON_SALE: '已通过', REJECTED: '已驳回', OFFLINE: '已强制下架' }[s] || s
}
function goodsCountOf(key) {
  if (key === 'all') return auditGoodsList.value.length
  return auditGoodsList.value.filter(g => g.status === key).length
}
function merchantName(id) {
  if (id === 'me1') return '拾序搬运队'
  if (id === 'me2') return '校园快修'
  return id || '服务商'
}

async function load() {
  loading.value = true
  try {
    const [g, s] = await Promise.all([getAuditGoods(), getAllServices()])
    auditGoodsList.value = g || []
    services.value = s || []
  } catch (e) {
    notifyError(e, '审核列表加载失败')
  } finally {
    loading.value = false
  }
}

function openAudit(g, act) {
  target.value = g
  action.value = act
  reason.value = ''
  error.value = ''
}

async function submitAudit() {
  error.value = ''
  if ((action.value === 'REJECTED' || action.value === 'OFFLINE') && !reason.value) {
    error.value = action.value === 'OFFLINE' ? '请填写下架原因' : '请填写驳回原因'
    return
  }
  submitting.value = true
  try {
    if (action.value === 'OFFLINE') {
      await forceOfflineGoods(target.value.id, reason.value)
    } else {
      await auditGoods(target.value.id, action.value, reason.value)
    }
    notify('审核已提交', 'success')
    target.value = null
    await load()
  } catch (e) {
    error.value = e.message || '操作失败'
  } finally {
    submitting.value = false
  }
}

async function toggleService(s) {
  try {
    await adminUpdateServiceStatus(s.id, s.status === 'ON' ? 'OFF' : 'ON')
    notify(s.status === 'ON' ? '服务已下架' : '服务已恢复上架', 'success')
    await load()
  } catch (e) {
    notifyError(e, '操作失败')
  }
}

onMounted(load)
</script>

<style scoped>
.toolbar { display: flex; flex-direction: column; gap: 10px; }
.goods-list, .service-list { display: flex; flex-direction: column; gap: 12px; }
.goods-card, .service-card { padding: 16px; display: flex; justify-content: space-between; align-items: center; gap: 12px; flex-wrap: wrap; }
.goods-main, .service-info { display: flex; align-items: center; gap: 12px; min-width: 0; flex: 1; }
.goods-icon { width: 44px; height: 44px; border-radius: 8px; background: #fff6d9; display: flex; align-items: center; justify-content: center; font-size: 22px; flex-shrink: 0; }
.goods-info { min-width: 0; }
.goods-title, .service-title { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.goods-title b, .service-title b { font-size: 15px; }
.goods-meta, .service-meta { display: flex; gap: 12px; flex-wrap: wrap; font-size: 12px; color: #888; margin-top: 5px; }
.reason { margin-top: 6px; font-size: 12px; color: #c13; }
.service-desc { margin: 6px 0 0; font-size: 13px; color: #666; }
.goods-actions, .service-actions { display: flex; gap: 8px; }
.hint { font-size: 13px; color: #666; }
.form-error { color: var(--danger); font-size: 13px; margin: 8px 0 6px; }
</style>

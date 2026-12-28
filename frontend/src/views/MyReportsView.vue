<template>
  <div class="my-reports-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">我的举报</h1>
      </div>
      <router-link to="/goods" class="btn btn-ghost">去物品广场</router-link>
    </div>

    <div class="card toolbar">
      <div class="tabs">
        <button v-for="t in tabs" :key="t.key" class="tab" :class="{ active: activeTab === t.key }" @click="activeTab = t.key">
          {{ t.label }}<span class="count">{{ countOf(t.key) }}</span>
        </button>
      </div>
      <span class="hint">举报可在物品详情页提交</span>
    </div>

    <div v-if="loading && !list.length" class="card empty">正在加载举报记录…</div>
    <div v-else-if="!filtered.length" class="card empty">暂无举报记录。</div>
    <div v-else class="report-list">
      <div v-for="r in filtered" :key="r.id" class="report-card card">
        <div class="report-head">
          <div class="report-title">
            <b>{{ r.targetTitle || r.targetName || r.targetId || '被举报对象' }}</b>
            <span class="tag">{{ TARGET_TYPE_MAP[r.targetType] || r.targetType }}</span>
          </div>
          <span class="tag" :class="`s-${r.status}`">{{ statusLabel(r.status) }}</span>
        </div>
        <div class="report-row"><span>举报原因</span><b>{{ REPORT_REASON_MAP[r.category] || r.category || '未填写' }}</b></div>
        <div class="report-row" v-if="r.description"><span>补充说明</span><b>{{ r.description }}</b></div>
        <div class="report-row"><span>提交时间</span><b>{{ r.createdAt || '-' }}</b></div>
        <div class="report-row" v-if="r.handleResult"><span>处理结果</span><b>{{ r.handleResult }}</b></div>
        <div class="report-foot">
          <span class="hint" v-if="r.status === 'PENDING'">平台正在核实，请耐心等待处理结果</span>
          <span class="hint" v-else-if="r.status === 'DISMISSED'">经核实暂未发现违规，如有新证据可再次举报</span>
          <span class="hint" v-else>感谢你的监督，平台已处理该举报</span>
          <button v-if="r.targetType === 'GOODS' && r.targetId" class="btn btn-sm btn-ghost" @click="router.push(`/goods/${r.targetId}`)">查看物品</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { getMyReports } from '@/api'
import { REPORT_REASON_MAP, TARGET_TYPE_MAP } from '@/utils/constants'
import { notifyError } from '@/utils/ui'

const router = useRouter()

const STATUS_LABELS = { PENDING: '处理中', RESOLVED: '已处理', DISMISSED: '已驳回' }
const tabs = [
  { key: 'all', label: '全部' },
  { key: 'PENDING', label: '处理中' },
  { key: 'RESOLVED', label: '已处理' },
  { key: 'DISMISSED', label: '已驳回' }
]
const activeTab = ref('all')
const list = ref([])
const loading = ref(false)

const filtered = computed(() => activeTab.value === 'all' ? list.value : list.value.filter(r => r.status === activeTab.value))

function statusLabel(s) {
  return STATUS_LABELS[s] || s
}

function countOf(key) {
  if (key === 'all') return list.value.length
  return list.value.filter(r => r.status === key).length
}

async function load() {
  loading.value = true
  try {
    list.value = (await getMyReports()) || []
  } catch (e) {
    notifyError(e, '举报记录加载失败')
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.toolbar { display: flex; justify-content: space-between; align-items: center; gap: 10px; flex-wrap: wrap; }
.report-list { display: flex; flex-direction: column; gap: 12px; }
.report-card { padding: 16px; }
.report-head { display: flex; justify-content: space-between; align-items: center; gap: 10px; flex-wrap: wrap; margin-bottom: 10px; }
.report-title { display: flex; align-items: center; gap: 8px; min-width: 0; }
.report-title b { font-size: 15px; }
.report-row { display: flex; gap: 10px; font-size: 13px; padding: 5px 0; line-height: 1.6; }
.report-row span { color: #888; flex-shrink: 0; width: 68px; }
.report-row b { font-weight: 500; word-break: break-word; }
.report-foot { display: flex; justify-content: space-between; align-items: center; gap: 10px; flex-wrap: wrap; border-top: 1px solid #f0f0f0; padding-top: 10px; margin-top: 8px; }
</style>

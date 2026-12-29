<template>
  <div class="merchant-stats-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">经营数据</h1>
      </div>
      <select v-model="range" class="range-select" @change="load">
        <option value="all">全部时间</option>
        <option value="month">近 30 天</option>
        <option value="week">近 7 天</option>
        <option value="day">近 1 天</option>
      </select>
    </div>

    <div v-if="loading" class="card empty">正在统计数据…</div>
    <template v-else-if="stats">
      <div class="stat-grid">
        <div class="stat-card card">
          <div class="stat-label">服务预约总数</div>
          <div class="stat-value">{{ stats.total }}</div>
        </div>
        <div class="stat-card card">
          <div class="stat-label">已完成服务</div>
          <div class="stat-value">{{ stats.done }}</div>
        </div>
        <div class="stat-card card">
          <div class="stat-label">已取消预约</div>
          <div class="stat-value">{{ stats.cancelled }}</div>
        </div>
        <div class="stat-card card">
          <div class="stat-label">平均评分</div>
          <div class="stat-value">{{ stats.avg }}<span class="unit">分</span></div>
        </div>
      </div>

      <div class="chart-grid">
        <div class="card chart-card">
          <h3>完成率</h3>
          <div class="progress-line">
            <div class="progress-bar"><div class="progress-inner" :style="{ width: doneRate + '%' }"></div></div>
            <b>{{ doneRate }}%</b>
          </div>
          <div class="hint">完成 {{ stats.done }} 单，共 {{ stats.total }} 单</div>
        </div>

        <div class="card chart-card">
          <h3>热门服务（预约量 Top 5）</h3>
          <div v-if="!stats.hot || !stats.hot.length" class="empty-inline">暂无数据</div>
          <div v-else class="hot-list">
            <div v-for="(h, i) in stats.hot" :key="i" class="hot-row">
              <span class="hot-name">{{ h.name }}</span>
              <div class="hot-bar"><div class="hot-inner" :style="{ width: barWidth(h.count) + '%' }"></div></div>
              <span class="hot-count">{{ h.count }} 单</span>
            </div>
          </div>
        </div>
      </div>

      <div class="card chart-card">
        <h3>近一周预约量（按星期）</h3>
        <div class="week-chart">
          <div v-for="(d, i) in stats.weekly || []" :key="i" class="week-col">
            <div class="week-count">{{ d.count }}</div>
            <div class="week-bar"><div class="week-inner" :style="{ height: weekHeight(d.count) + '%' }"></div></div>
            <div class="week-label">{{ weekLabel(d.label) }}</div>
          </div>
        </div>
      </div>
    </template>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { getMerchantStats } from '@/api'
import { notifyError } from '@/utils/ui'

const range = ref('all')
const stats = ref(null)
const loading = ref(false)

const doneRate = computed(() => {
  if (!stats.value || !stats.value.total) return 0
  return Math.round((stats.value.done / stats.value.total) * 100)
})

function maxCount(arr, key) {
  return Math.max(1, ...(arr || []).map(x => (typeof x === 'number' ? x : x[key])))
}

function barWidth(count) {
  return Math.round((count / maxCount(stats.value?.hot, 'count')) * 100) || 0
}

function weekHeight(count) {
  return Math.round((count / maxCount(stats.value?.weekly, 'count')) * 100) || 0
}

function weekLabel(label) {
  const s = String(label || '').trim()
  return /^[一二三四五六日天]$/.test(s) ? '周' + s : s
}

async function load() {
  loading.value = true
  try {
    stats.value = await getMerchantStats(range.value)
  } catch (e) {
    notifyError(e, '数据加载失败')
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.range-select { padding: 8px 12px; border: 1px solid #e6d9b8; border-radius: 8px; font-size: 14px; }
.stat-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(160px, 1fr)); gap: 14px; margin-bottom: 14px; }
.stat-card { padding: 18px; }
.stat-label { font-size: 13px; color: #888; margin-bottom: 8px; }
.stat-value { font-size: 28px; font-weight: 700; color: #b8860b; }
.unit { font-size: 13px; color: #888; margin-left: 4px; font-weight: 400; }
.chart-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(280px, 1fr)); gap: 14px; margin-bottom: 14px; }
.chart-card { padding: 18px; }
.chart-card h3 { font-size: 15px; margin: 0 0 14px; }
.progress-line { display: flex; align-items: center; gap: 12px; margin-bottom: 10px; }
.progress-bar { flex: 1; height: 12px; background: #f7f1e3; border-radius: 6px; overflow: hidden; }
.progress-inner { height: 100%; background: linear-gradient(90deg, #b8860b, #ffe58a); border-radius: 6px; transition: width .3s; }
.progress-line b { width: 46px; text-align: right; color: #b8860b; }
.hot-list { display: flex; flex-direction: column; gap: 10px; }
.hot-row { display: grid; grid-template-columns: 100px 1fr 52px; align-items: center; gap: 10px; font-size: 13px; }
.hot-name { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; color: #444; }
.hot-bar { height: 10px; background: #f7f1e3; border-radius: 5px; overflow: hidden; }
.hot-inner { height: 100%; background: linear-gradient(90deg, #b8860b, #ffe58a); border-radius: 5px; }
.hot-count { text-align: right; color: #888; }
.week-chart { display: flex; align-items: flex-end; gap: 12px; height: 180px; padding-top: 10px; }
.week-col { flex: 1; display: flex; flex-direction: column; align-items: center; gap: 6px; height: 100%; justify-content: flex-end; }
.week-count { font-size: 12px; color: #888; }
.week-bar { width: 100%; max-width: 34px; height: 120px; background: #f7f1e3; border-radius: 6px; display: flex; align-items: flex-end; overflow: hidden; }
.week-inner { width: 100%; background: linear-gradient(180deg, #b8860b, #ffe58a); border-radius: 6px; min-height: 2px; }
.week-label { font-size: 12px; color: #888; }
.empty-inline { font-size: 13px; color: #999; text-align: center; padding: 20px 0; }
.hint { font-size: 12px; color: #888; }
</style>

<template>
  <div class="admin-stats-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">数据统计</h1>
      </div>
      <div class="stats-actions">
        <button class="btn btn-ghost" :disabled="exporting" @click="exportCsv">{{ exporting ? '导出中…' : '导出 CSV' }}</button>
        <div class="range-tabs">
          <button v-for="r in ranges" :key="r.value" class="tab" :class="{ active: range === r.value }" @click="changeRange(r.value)">{{ r.label }}</button>
        </div>
      </div>
    </div>

    <div v-if="loading" class="card empty">正在统计数据…</div>
    <template v-else-if="stats">
      <div class="stat-grid">
        <div class="stat-card card">
          <div class="stat-label">注册用户</div>
          <div class="stat-value">{{ stats.registerCount }}</div>
        </div>
        <div class="stat-card card">
          <div class="stat-label">活跃用户</div>
          <div class="stat-value">{{ stats.activeCount }}</div>
        </div>
        <div class="stat-card card">
          <div class="stat-label">物品总量</div>
          <div class="stat-value">{{ stats.goodsCount }}</div>
        </div>
        <div class="stat-card card">
          <div class="stat-label">完成交易</div>
          <div class="stat-value">{{ stats.dealCount }}</div>
        </div>
        <div class="stat-card card">
          <div class="stat-label">服务完成单</div>
          <div class="stat-value">{{ stats.merchantDeals }}</div>
        </div>
      </div>

      <div class="chart-grid">
        <div class="card chart-card">
          <h3>流转方式分布</h3>
          <div class="mode-legend">
            <span v-for="t in TRADE_MODES" :key="t.value"><i :style="{ background: modeColor(t.value) }"></i>{{ t.label }}</span>
          </div>
          <div class="mode-list">
            <div v-for="m in stats.modes || []" :key="m.tradeMode || m.name" class="mode-row">
              <span class="mode-name">{{ m.name || m.tradeMode }}</span>
              <div class="mode-bar"><div class="mode-inner" :style="{ width: modeWidth(m.count) + '%', background: modeColor(m.tradeMode) }"></div></div>
              <span class="mode-count">{{ m.count }}</span>
            </div>
          </div>
        </div>

        <div class="card chart-card">
          <h3>近 7 天趋势</h3>
          <div class="legend">
            <span><i class="dot dot-register"></i>注册</span>
            <span><i class="dot dot-goods"></i>发布</span>
            <span><i class="dot dot-deal"></i>成交</span>
          </div>
          <div class="trend-chart">
            <div v-for="(d, i) in stats.trend || []" :key="i" class="trend-col">
              <div class="trend-bars">
                <div class="tbar tbar-register" :style="{ height: trendHeight(d.register) + '%' }" :title="`注册 ${d.register}`"></div>
                <div class="tbar tbar-goods" :style="{ height: trendHeight(d.goods) + '%' }" :title="`发布 ${d.goods}`"></div>
                <div class="tbar tbar-deal" :style="{ height: trendHeight(d.deal) + '%' }" :title="`成交 ${d.deal}`"></div>
              </div>
              <div class="trend-date">{{ d.date }}</div>
            </div>
          </div>
        </div>
      </div>
    </template>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { exportAdminStats, getAdminStats } from '@/api'
import { notifyError } from '@/utils/ui'
import { TRADE_MODES } from '@/utils/constants'

const ranges = [
  { value: 'day', label: '今日' },
  { value: 'week', label: '近一周' },
  { value: 'month', label: '近 30 天' }
]
const range = ref('month')
const stats = ref(null)
const loading = ref(false)
const exporting = ref(false)

const MODE_COLORS = {
  SELL: '#f5a623',
  RENT: '#3b82f6',
  EXCHANGE: '#10b981',
  DONATE: '#ef4444'
}
function modeColor(code) {
  return MODE_COLORS[code] || '#b8860b'
}

const maxMode = computed(() => Math.max(1, ...((stats.value && stats.value.modes) || []).map(m => m.count)))
const maxTrend = computed(() => {
  const trend = (stats.value && stats.value.trend) || []
  return Math.max(1, ...trend.map(d => Math.max(d.register || 0, d.goods || 0, d.deal || 0)))
})

function modeWidth(count) {
  return Math.round((count / maxMode.value) * 100)
}
function trendHeight(count) {
  return Math.round((count / maxTrend.value) * 100)
}

async function load() {
  loading.value = true
  try {
    stats.value = await getAdminStats(range.value)
  } catch (e) {
    notifyError(e, '统计加载失败')
  } finally {
    loading.value = false
  }
}

function changeRange(r) {
  range.value = r
  load()
}

async function exportCsv() {
  exporting.value = true
  try {
    const blob = await exportAdminStats(range.value)
    const file = blob instanceof Blob ? blob : new Blob([blob], { type: 'text/csv;charset=utf-8' })
    const url = URL.createObjectURL(file)
    const a = document.createElement('a')
    a.href = url
    a.download = `拾序统计-${range.value}.csv`
    document.body.appendChild(a)
    a.click()
    a.remove()
    URL.revokeObjectURL(url)
  } catch (e) {
    notifyError(e, '导出失败')
  } finally {
    exporting.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.stats-actions { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.range-tabs { display: flex; gap: 4px; background: #faf6ea; border-radius: 8px; padding: 4px; }
.mode-legend { display: flex; gap: 12px; flex-wrap: wrap; font-size: 12px; color: #777; margin-bottom: 12px; }
.mode-legend span { display: flex; align-items: center; gap: 5px; }
.mode-legend i { width: 9px; height: 9px; border-radius: 50%; display: inline-block; }
.stat-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(150px, 1fr)); gap: 14px; margin-bottom: 14px; }
.stat-card { padding: 18px; }
.stat-label { font-size: 13px; color: #888; margin-bottom: 8px; }
.stat-value { font-size: 26px; font-weight: 700; color: #b8860b; }
.chart-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(300px, 1fr)); gap: 14px; }
.chart-card { padding: 18px; }
.chart-card h3 { font-size: 15px; margin: 0 0 14px; }
.mode-list { display: flex; flex-direction: column; gap: 12px; }
.mode-row { display: grid; grid-template-columns: 60px 1fr 40px; align-items: center; gap: 10px; font-size: 13px; }
.mode-bar { height: 12px; background: #f7f1e3; border-radius: 6px; overflow: hidden; }
.mode-inner { height: 100%; background: linear-gradient(90deg, #b8860b, #ffe58a); border-radius: 6px; }
.mode-count { text-align: right; color: #888; }
.legend { display: flex; gap: 14px; font-size: 12px; color: #777; margin-bottom: 10px; }
.legend span { display: flex; align-items: center; gap: 5px; }
.dot { width: 8px; height: 8px; border-radius: 50%; display: inline-block; }
.dot-register { background: #b8860b; }
.dot-goods { background: #ffe58a; }
.dot-deal { background: #f0b35b; }
.trend-chart { display: flex; align-items: flex-end; gap: 8px; height: 170px; padding-top: 8px; }
.trend-col { flex: 1; display: flex; flex-direction: column; align-items: center; gap: 6px; height: 100%; justify-content: flex-end; }
.trend-bars { display: flex; align-items: flex-end; gap: 3px; height: 130px; width: 100%; justify-content: center; }
.tbar { width: 8px; border-radius: 3px; min-height: 2px; }
.tbar-register { background: #b8860b; }
.tbar-goods { background: #ffe58a; }
.tbar-deal { background: #f0b35b; }
.trend-date { font-size: 11px; color: #999; }
</style>

<template>
  <div class="admin-home-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">管理后台</h1>
      </div>
      <button class="btn btn-ghost" @click="load">刷新数据</button>
    </div>

    <div v-if="loading" class="card empty">正在加载后台数据…</div>
    <template v-else>
      <div class="todo-grid">
        <router-link to="/admin/content" class="todo-card card">
          <span class="todo-icon">📦</span>
          <div>
            <div class="todo-num">{{ todo.auditGoods }}</div>
            <div class="todo-label">待审核物品</div>
          </div>
        </router-link>
        <router-link to="/admin/users" class="todo-card card">
          <span class="todo-icon">🪪</span>
          <div>
            <div class="todo-num">{{ todo.verifyUsers }}</div>
            <div class="todo-label">待审核实名</div>
          </div>
        </router-link>
        <router-link to="/admin/reports" class="todo-card card">
          <span class="todo-icon">🚩</span>
          <div>
            <div class="todo-num">{{ todo.reports }}</div>
            <div class="todo-label">待处理举报</div>
          </div>
        </router-link>
        <router-link to="/admin/merchants" class="todo-card card">
          <span class="todo-icon">🏪</span>
          <div>
            <div class="todo-num">{{ todo.merchants }}</div>
            <div class="todo-label">待审核服务商</div>
          </div>
        </router-link>
      </div>

      <div class="stat-grid" v-if="stats">
        <div class="stat-card card">
          <div class="stat-label">近 30 天新增用户</div>
          <div class="stat-value">{{ stats.registerCount }}</div>
        </div>
        <div class="stat-card card">
          <div class="stat-label">近 30 天发布物品</div>
          <div class="stat-value">{{ stats.goodsCount }}</div>
        </div>
        <div class="stat-card card">
          <div class="stat-label">近 30 天完成交易</div>
          <div class="stat-value">{{ stats.dealCount }}</div>
        </div>
        <div class="stat-card card">
          <div class="stat-label">近 30 天活跃用户</div>
          <div class="stat-value">{{ stats.activeCount }}</div>
        </div>
      </div>

      <div class="grid-two">
        <div class="card quick-card">
          <h3>快捷入口</h3>
          <div class="quick-grid">
            <router-link to="/admin/users" class="quick-item">👥 用户与实名审核</router-link>
            <router-link to="/admin/merchants" class="quick-item">🏪 服务商审核</router-link>
            <router-link to="/admin/content" class="quick-item">📦 内容审核</router-link>
            <router-link to="/admin/reports" class="quick-item">🚩 举报处理</router-link>
            <router-link to="/admin/stats" class="quick-item">📊 数据统计</router-link>
            <router-link to="/admin/system" class="quick-item">🧰 系统维护</router-link>
          </div>
        </div>

        <div class="card log-card">
          <h3>最近操作日志</h3>
          <div v-if="!logs.length" class="empty-inline">暂无日志</div>
          <div v-else class="log-list">
            <div v-for="l in logs.slice(0, 6)" :key="l.id" class="log-row">
              <span class="log-time">{{ l.createdAt || l.time }}</span>
              <span class="log-action">{{ OPER_ACTIONS[l.action] || l.action }}</span>
              <span class="log-detail">{{ l.detail }}</span>
            </div>
          </div>
        </div>
      </div>
    </template>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { getAdminStats, getAdminTodo, getLogs } from '@/api'
import { OPER_ACTIONS } from '@/utils/constants'
import { notifyError } from '@/utils/ui'

const loading = ref(false)
const todo = reactive({ auditGoods: 0, verifyUsers: 0, reports: 0, merchants: 0 })
const stats = ref(null)
const logs = ref([])

async function load() {
  loading.value = true
  try {
    const [t, s, l] = await Promise.all([getAdminTodo(), getAdminStats('month'), getLogs()])
    Object.assign(todo, t || {})
    // 后端 /admin/todo 返回字段名为 merchantPending（待审核服务商数）
    todo.merchants = (t && (t.merchantPending ?? t.merchants)) || 0
    stats.value = s
    logs.value = l || []
  } catch (e) {
    notifyError(e, '后台数据加载失败')
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.todo-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(180px, 1fr)); gap: 14px; margin-bottom: 14px; }
.todo-card { display: flex; align-items: center; gap: 14px; padding: 18px; text-decoration: none; color: inherit; transition: box-shadow .2s, transform .2s; }
.todo-card:hover { box-shadow: 0 6px 18px rgba(0, 0, 0, .07); transform: translateY(-1px); }
.todo-icon { font-size: 28px; }
.todo-num { font-size: 26px; font-weight: 700; color: #b8860b; line-height: 1.1; }
.todo-label { font-size: 13px; color: #777; margin-top: 4px; }
.stat-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(160px, 1fr)); gap: 14px; margin-bottom: 14px; }
.stat-card { padding: 18px; }
.stat-label { font-size: 13px; color: #888; margin-bottom: 8px; }
.stat-value { font-size: 26px; font-weight: 700; color: #b8860b; }
.grid-two { display: grid; grid-template-columns: repeat(auto-fit, minmax(300px, 1fr)); gap: 14px; }
.quick-card, .log-card { padding: 18px; }
.quick-card h3, .log-card h3 { font-size: 15px; margin: 0 0 12px; }
.quick-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(180px, 1fr)); gap: 10px; }
.quick-item { padding: 12px 14px; border-radius: 8px; background: #fffdf5; border: 1px solid #f7f1e3; font-size: 14px; color: #333; text-decoration: none; transition: all .2s; }
.quick-item:hover { background: #fff6d9; border-color: #f0d98a; color: #b8860b; }
.log-list { display: flex; flex-direction: column; }
.log-row { display: grid; grid-template-columns: 110px 92px 1fr; gap: 8px; padding: 8px 0; border-bottom: 1px dashed #f0f0f0; font-size: 12px; color: #666; }
.log-row:last-child { border-bottom: none; }
.log-time { color: #999; }
.log-action { font-weight: 600; color: #444; }
.log-detail { word-break: break-word; }
.empty-inline { font-size: 13px; color: #999; text-align: center; padding: 16px 0; }
</style>

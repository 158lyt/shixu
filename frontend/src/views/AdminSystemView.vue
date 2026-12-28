<template>
  <div class="admin-system-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">系统维护</h1>
      </div>
      <button class="btn btn-ghost" @click="loadAll">刷新</button>
    </div>

    <div class="card toolbar">
      <div class="tabs">
        <button v-for="t in tabs" :key="t.key" class="tab" :class="{ active: activeTab === t.key }" @click="activeTab = t.key">{{ t.label }}</button>
      </div>
      <button v-if="activeTab === 'notices'" class="btn btn-sm" @click="openNotice">+ 发布公告</button>
    </div>

    <!-- 公告 -->
    <template v-if="activeTab === 'notices'">
      <div v-if="loading && !notices.length" class="card empty">正在加载公告…</div>
      <div v-else-if="!notices.length" class="card empty">暂无公告。</div>
      <div v-else class="notice-list">
        <div v-for="n in notices" :key="n.id" class="notice-card card">
          <div class="notice-head">
            <b>{{ n.title }}</b>
            <span class="tag" :class="n.status === 'PUBLISHED' ? 's-online' : 's-offline'">{{ n.status === 'PUBLISHED' ? '已发布' : '已撤回' }}</span>
          </div>
          <p class="notice-content">{{ n.content || '' }}</p>
          <div class="notice-foot">
            <span class="hint">{{ n.createdAt || n.time || '-' }}</span>
            <button v-if="n.status === 'PUBLISHED'" class="btn btn-sm btn-plain" @click="toggleNotice(n)">撤回</button>
          </div>
        </div>
      </div>
    </template>

    <!-- 操作日志 -->
    <template v-else-if="activeTab === 'logs'">
      <div v-if="loading && !logs.length" class="card empty">正在加载日志…</div>
      <div v-else-if="!logs.length" class="card empty">暂无操作日志。</div>
      <div v-else class="card log-table">
        <div class="log-row log-head">
          <span>时间</span><span>操作人</span><span>操作</span><span>详情</span>
        </div>
        <div v-for="l in logs" :key="l.id" class="log-row">
          <span>{{ l.createdAt || l.time }}</span><span>{{ l.operator || l.adminId }}</span><span>{{ OPER_ACTIONS[l.action] || l.action }}</span><span>{{ l.detail }}</span>
        </div>
      </div>
    </template>

    <!-- 登录日志 -->
    <template v-else-if="activeTab === 'loginLogs'">
      <div v-if="loading && !loginLogs.length" class="card empty">正在加载登录日志…</div>
      <div v-else-if="!loginLogs.length" class="card empty">暂无登录日志。</div>
      <div v-else class="card log-table">
        <div class="log-row login-row log-head">
          <span>时间</span><span>账号</span><span>IP</span><span>设备</span><span>结果</span>
        </div>
        <div v-for="l in loginLogs" :key="l.id" class="log-row login-row">
          <span>{{ l.createdAt || l.time }}</span><span>{{ l.phone || l.account }}</span><span>{{ l.ip }}</span><span>{{ l.userAgent || l.device }}</span>
          <span :class="l.success ? 'ok' : 'fail'">{{ l.success ? '成功' : (l.failReason || '失败') }}</span>
        </div>
      </div>
    </template>

    <!-- 数据维护 -->
    <template v-else>
      <div class="maint-grid">
        <div class="card maint-card">
          <h3>缓存管理</h3>
          <p class="hint">清理首页推荐与分类缓存，减少过期数据影响。</p>
          <button class="btn" :disabled="working" @click="doRefreshCache">{{ working ? '处理中…' : '刷新缓存' }}</button>
        </div>
        <div class="card maint-card">
          <h3>数据备份</h3>
          <p class="hint">对平台集合数据做一次完整备份（课程设计为模拟操作）。</p>
          <button class="btn" :disabled="working" @click="doBackup">{{ working ? '备份中…' : '立即备份' }}</button>
        </div>
      </div>
      <div class="card backup-card">
        <h3>备份记录</h3>
        <div v-if="!backups.length" class="empty-inline">暂无备份记录。</div>
        <div v-else class="log-table">
          <div class="log-row backup-row log-head"><span>时间</span><span>大小</span><span>类型</span><span>状态</span></div>
          <div v-for="b in backups" :key="b.id" class="log-row backup-row">
            <span>{{ b.createdAt || b.time }}</span><span>{{ b.size }}</span><span>{{ b.type || (b.operator ? '手动备份' : '自动备份') }}</span>
            <span :class="isSuccess(b.status) ? 'ok' : 'fail'">{{ isSuccess(b.status) ? '成功' : (b.status || '-') }}</span>
          </div>
        </div>
      </div>
    </template>

    <div v-if="noticeModal" class="modal-mask" @click.self="noticeModal = false">
      <div class="modal">
        <h3 class="modal-title">发布公告</h3>
        <div class="form-item">
          <label>公告标题<span class="req">*</span></label>
          <input v-model.trim="noticeForm.title" maxlength="40" placeholder="例如：期末闲置物品清仓活动" />
        </div>
        <div class="form-item">
          <label>公告内容<span class="req">*</span></label>
          <textarea v-model.trim="noticeForm.content" rows="4" placeholder="填写公告正文" />
        </div>
        <p v-if="error" class="form-error">{{ error }}</p>
        <div class="form-actions">
          <button class="btn btn-plain" @click="noticeModal = false">取消</button>
          <button class="btn" :disabled="submitting" @click="publishNotice">发布</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { backupData, getBackups, getLoginLogs, getLogs, getNotices, refreshCache, saveNotice, withdrawNotice } from '@/api'
import { OPER_ACTIONS } from '@/utils/constants'
import { notify, notifyError } from '@/utils/ui'

const tabs = [
  { key: 'notices', label: '通知公告' },
  { key: 'logs', label: '操作日志' },
  { key: 'loginLogs', label: '登录日志' },
  { key: 'maintenance', label: '数据维护' }
]
const activeTab = ref('notices')
const loading = ref(false)
const notices = ref([])
const logs = ref([])
const loginLogs = ref([])
const backups = ref([])
const working = ref(false)
const noticeModal = ref(false)
const noticeForm = reactive({ title: '', content: '' })
const error = ref('')
const submitting = ref(false)

async function loadNotices() {
  loading.value = true
  try { notices.value = (await getNotices()) || [] } catch (e) { notifyError(e, '公告加载失败') } finally { loading.value = false }
}
async function loadLogs() {
  loading.value = true
  try { logs.value = (await getLogs()) || [] } catch (e) { notifyError(e, '日志加载失败') } finally { loading.value = false }
}
async function loadLoginLogs() {
  loading.value = true
  try { loginLogs.value = (await getLoginLogs()) || [] } catch (e) { notifyError(e, '登录日志加载失败') } finally { loading.value = false }
}
async function loadBackups() {
  try { backups.value = (await getBackups()) || [] } catch (e) { notifyError(e, '备份记录加载失败') }
}

async function loadAll() {
  await Promise.all([loadNotices(), loadLogs(), loadLoginLogs(), loadBackups()])
}

function isSuccess(v) {
  return v === true || v === 'success' || v === 'SUCCESS' || v === '成功'
}

function openNotice() {
  noticeForm.title = ''
  noticeForm.content = ''
  error.value = ''
  noticeModal.value = true
}

async function publishNotice() {
  error.value = ''
  if (!noticeForm.title) { error.value = '请填写公告标题'; return }
  if (!noticeForm.content) { error.value = '请填写公告内容'; return }
  submitting.value = true
  try {
    await saveNotice({ ...noticeForm })
    notify('公告已发布', 'success')
    noticeModal.value = false
    await Promise.all([loadNotices(), loadLogs()])
  } catch (e) {
    error.value = e.message || '发布失败'
  } finally {
    submitting.value = false
  }
}

async function toggleNotice(n) {
  try {
    await withdrawNotice(n.id)
    notify('公告已撤回', 'success')
    await Promise.all([loadNotices(), loadLogs()])
  } catch (e) {
    notifyError(e, '操作失败')
  }
}

async function doRefreshCache() {
  working.value = true
  try {
    const res = await refreshCache()
    notify(res.message || '缓存已刷新', 'success')
    await loadLogs()
  } catch (e) {
    notifyError(e, '刷新失败')
  } finally {
    working.value = false
  }
}

async function doBackup() {
  working.value = true
  try {
    const res = await backupData()
    notify(res.message || '备份完成', 'success')
    await Promise.all([loadBackups(), loadLogs()])
  } catch (e) {
    notifyError(e, '备份失败')
  } finally {
    working.value = false
  }
}

onMounted(loadAll)
</script>

<style scoped>
.toolbar { display: flex; justify-content: space-between; align-items: center; gap: 10px; flex-wrap: wrap; }
.notice-list { display: flex; flex-direction: column; gap: 12px; }
.notice-card { padding: 16px; }
.notice-head { display: flex; justify-content: space-between; align-items: center; gap: 10px; margin-bottom: 8px; }
.notice-head b { font-size: 15px; }
.notice-content { font-size: 13px; color: #555; line-height: 1.7; margin: 0 0 10px; white-space: pre-wrap; }
.notice-foot { display: flex; justify-content: space-between; align-items: center; gap: 10px; }
.log-table { padding: 8px 16px; overflow-x: auto; }
.log-row { display: grid; grid-template-columns: 140px 96px 130px 1fr; gap: 10px; padding: 9px 0; border-bottom: 1px dashed #f7f1e3; font-size: 13px; color: #555; }
.login-row { grid-template-columns: 140px 120px 120px 160px 70px; }
.backup-row { grid-template-columns: 150px 90px 110px 90px; }
.log-head { color: #999; font-size: 12px; font-weight: 600; }
.log-row:last-child { border-bottom: none; }
.ok { color: #b8860b; }
.fail { color: #c13; }
.maint-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(280px, 1fr)); gap: 14px; margin-bottom: 14px; }
.maint-card { padding: 20px; }
.maint-card h3, .backup-card h3 { font-size: 15px; margin: 0 0 10px; }
.maint-card .hint { margin-bottom: 14px; }
.backup-card { padding: 16px 4px; }
.backup-card h3 { padding: 0 12px; }
.hint { font-size: 13px; color: #777; }
.empty-inline { font-size: 13px; color: #999; text-align: center; padding: 16px 0; }
.form-error { color: var(--danger); font-size: 13px; margin: 8px 0 6px; }
</style>

<template>
  <div class="admin-users-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">用户管理</h1>
      </div>
      <button class="btn btn-ghost" @click="load">刷新</button>
    </div>

    <div class="card toolbar">
      <input v-model.trim="keyword" class="search-input" placeholder="搜索昵称 / 手机号 / 学号 / 学院" />
      <div class="tabs">
        <button v-for="t in tabs" :key="t.key" class="tab" :class="{ active: activeTab === t.key }" @click="activeTab = t.key">
          {{ t.label }}<span class="count">{{ countOf(t.key) }}</span>
        </button>
      </div>
    </div>

    <div v-if="loading && !users.length" class="card empty">正在加载用户…</div>
    <div v-else-if="!filtered.length" class="card empty">没有符合条件的用户。</div>
    <div v-else class="user-list">
      <div v-for="u in filtered" :key="u.id" class="user-card card">
        <div class="user-head">
          <div class="user-info">
            <span class="avatar">{{ (u.realName || u.nickname || '用').slice(0, 1) }}</span>
            <div>
              <div class="user-name">
                <b>{{ u.nickname || u.username || u.id }}</b>
                <span v-if="u.realName" class="real-name">真实姓名：{{ u.realName }}</span>
                <span class="tag" :class="`s-${u.realNameStatus}`">{{ verifyLabel(u.realNameStatus) }}</span>
                <span v-if="u.status !== 'NORMAL'" class="tag tag-danger">{{ accountLabel(u.status) }}</span>
              </div>
              <div class="user-meta">
                <span>{{ u.phone }}</span>
                <span v-if="u.studentNo">学号 {{ u.studentNo }}</span>
                <span v-if="u.college">{{ u.college }}</span>
                <span v-if="u.campus">{{ campusLabel(u.campus) }}</span>
              </div>
            </div>
          </div>
          <div class="user-actions">
            <button class="btn btn-sm btn-ghost" @click="openDetail(u)">查看资料</button>
            <template v-if="u.realNameStatus === 'PENDING'">
              <button class="btn btn-sm" @click="openAction(u, 'APPROVED')">通过实名</button>
              <button class="btn btn-sm btn-plain" @click="openAction(u, 'REJECTED')">驳回</button>
            </template>
            <button v-if="u.status === 'NORMAL'" class="btn btn-sm btn-danger" @click="openAction(u, 'LIMITED')">限制账号</button>
            <button v-if="u.status !== 'BANNED'" class="btn btn-sm btn-plain" @click="openAction(u, 'WARN')">警告</button>
            <button v-if="u.status !== 'BANNED'" class="btn btn-sm btn-danger" @click="openAction(u, 'BANNED')">封禁</button>
            <button v-if="u.status !== 'NORMAL'" class="btn btn-sm btn-ghost" @click="openAction(u, 'NORMAL')">恢复正常</button>
          </div>
        </div>
        <div v-if="u.statusReason || u.realNameRejectReason || u.remark" class="remark">
          备注：{{ u.statusReason || u.realNameRejectReason || u.remark }}
        </div>
      </div>
    </div>

    <div v-if="target" class="modal-mask" @click.self="target = null">
      <div class="modal">
        <h3 class="modal-title">{{ modalTitle }}</h3>
        <div class="hint">{{ target.nickname || target.id }} · {{ target.phone }}</div>

        <div v-if="showProfile" class="verify-profile">
          <h4>实名资料</h4>
          <div class="profile-grid">
            <div class="profile-row"><span>真实姓名</span><b>{{ orEmpty(target.realName) }}</b></div>
            <div class="profile-row"><span>学号</span><b>{{ orEmpty(target.studentNo) }}</b></div>
            <div class="profile-row"><span>院系</span><b>{{ orEmpty(target.college) }}</b></div>
            <div class="profile-row"><span>校区</span><b>{{ target.campus ? campusLabel(target.campus) : '未填写' }}</b></div>
            <div class="profile-row"><span>楼栋</span><b>{{ orEmpty(target.building) }}</b></div>
            <div class="profile-row"><span>联系方式</span><b>{{ orEmpty(target.contact) }}</b></div>
          </div>
          <div v-if="target.realNameRejectReason" class="last-reject">上次驳回原因：{{ target.realNameRejectReason }}</div>
        </div>
        <div v-if="showProfile && action === '' && target.realNameStatus === 'PENDING'" class="review-actions">
          <button class="btn btn-sm" @click="action = 'APPROVED'">通过实名</button>
          <button class="btn btn-sm btn-danger" @click="action = 'REJECTED'">驳回</button>
        </div>

        <div v-if="action === 'NORMAL'" class="hint">确认将该账号恢复正常状态？</div>
        <div v-else-if="action === '' && (!target.realNameStatus || target.realNameStatus === 'NONE')" class="hint">该用户尚未提交实名资料。</div>
        <div v-else-if="action" class="form-item">
          <label>{{ remarkLabel }}<span v-if="remarkRequired" class="req">*</span></label>
          <textarea v-model.trim="remark" rows="3" placeholder="填写审核或处理说明" />
        </div>
        <p v-if="error" class="form-error">{{ error }}</p>
        <div class="form-actions">
          <button class="btn btn-plain" @click="target = null">取消</button>
          <button v-if="action" class="btn" :class="{ 'btn-danger': action === 'REJECTED' || action === 'LIMITED' || action === 'BANNED' }" :disabled="submitting" @click="submit">确定</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { auditUser, getAdminUsers, handleViolation, warnUser } from '@/api'
import { CAMPUS_MAP } from '@/utils/constants'
import { notify, notifyError } from '@/utils/ui'

const tabs = [
  { key: 'all', label: '全部' },
  { key: 'PENDING', label: '待审核' },
  { key: 'APPROVED', label: '已通过' },
  { key: 'REJECTED', label: '已驳回' },
  { key: 'LIMITED', label: '受限账号' },
  { key: 'BANNED', label: '封禁账号' }
]
const activeTab = ref('all')
const keyword = ref('')
const users = ref([])
const loading = ref(false)
const target = ref(null)
const action = ref('')
const remark = ref('')
const error = ref('')
const submitting = ref(false)

const filtered = computed(() => {
  const kw = keyword.value.toLowerCase()
  return users.value.filter(u => {
    const tabOk = activeTab.value === 'all'
      || (['LIMITED', 'BANNED'].includes(activeTab.value) ? u.status === activeTab.value : u.realNameStatus === activeTab.value)
    const kwOk = !kw || `${u.nickname || ''} ${u.realName || ''} ${u.phone || ''} ${u.studentNo || ''} ${u.college || ''} ${u.id || ''}`.toLowerCase().includes(kw)
    return tabOk && kwOk
  })
})

const modalTitle = computed(() => {
  if (action.value === 'APPROVED') return '通过实名认证'
  if (action.value === 'REJECTED') return '驳回实名认证'
  if (action.value === 'WARN') return '警告用户'
  if (action.value === 'LIMITED') return '限制账号发布'
  if (action.value === 'BANNED') return '封禁账号'
  if (action.value === 'NORMAL') return '恢复账号正常'
  return '用户资料'
})

const showProfile = computed(() => ['APPROVED', 'REJECTED', ''].includes(action.value))
const remarkLabel = computed(() => {
  if (action.value === 'APPROVED') return '备注（选填）'
  if (action.value === 'REJECTED') return '驳回原因'
  if (action.value === 'WARN') return '警告内容'
  if (action.value === 'BANNED') return '封禁原因'
  return '原因说明（选填）'
})
const remarkRequired = computed(() => ['REJECTED', 'WARN', 'BANNED'].includes(action.value))

function verifyLabel(s) {
  return { PENDING: '实名待审核', APPROVED: '已实名', REJECTED: '实名未通过' }[s] || s || '未提交'
}
function accountLabel(s) {
  return { NORMAL: '正常', LIMITED: '受限', BANNED: '封禁' }[s] || s
}
function campusLabel(c) {
  return CAMPUS_MAP[c] || c || '未填写'
}
function orEmpty(v) {
  return v === null || v === undefined || String(v).trim() === '' ? '未填写' : String(v)
}
function countOf(key) {
  if (key === 'all') return users.value.length
  if (['LIMITED', 'BANNED'].includes(key)) return users.value.filter(u => u.status === key).length
  return users.value.filter(u => u.realNameStatus === key).length
}

async function load() {
  loading.value = true
  try {
    users.value = (await getAdminUsers()) || []
  } catch (e) {
    notifyError(e, '用户加载失败')
  } finally {
    loading.value = false
  }
}

function openAction(u, act) {
  target.value = u
  action.value = act
  remark.value = ''
  error.value = ''
}
function openDetail(u) {
  target.value = u
  action.value = ''
  remark.value = ''
  error.value = ''
}

async function submit() {
  error.value = ''
  if (remarkRequired.value && !remark.value) {
    error.value = `请填写${remarkLabel.value}`
    return
  }
  submitting.value = true
  try {
    if (action.value === 'APPROVED' || action.value === 'REJECTED') {
      await auditUser(target.value.id, action.value, remark.value)
      notify('实名审核已提交', 'success')
    } else if (action.value === 'WARN') {
      await warnUser(target.value.id, remark.value)
      notify('警告已发送', 'success')
    } else {
      await handleViolation(target.value.id, action.value, remark.value)
      notify('账号状态已更新', 'success')
    }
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
.toolbar { display: flex; flex-direction: column; gap: 12px; }
.search-input { max-width: 360px; }
.user-list { display: flex; flex-direction: column; gap: 12px; }
.user-card { padding: 16px; }
.user-head { display: flex; justify-content: space-between; align-items: center; gap: 12px; flex-wrap: wrap; }
.user-info { display: flex; align-items: center; gap: 12px; min-width: 0; }
.avatar { width: 40px; height: 40px; border-radius: 50%; background: #fff6d9; color: #b8860b; display: flex; align-items: center; justify-content: center; font-weight: 700; flex-shrink: 0; }
.user-name { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.user-name b { font-size: 15px; }
.real-name { font-size: 13px; color: #333; }
.user-meta { display: flex; gap: 12px; flex-wrap: wrap; font-size: 12px; color: #888; margin-top: 4px; }
.user-actions { display: flex; gap: 8px; flex-wrap: wrap; }
.remark { margin-top: 10px; padding: 8px 10px; background: #f8fafa; border-radius: 6px; font-size: 12px; color: #777; }
.hint { font-size: 13px; color: #666; margin-bottom: 12px; }
.tag-danger { background: #fdecec; color: #c13; }
.verify-profile { border: 1px solid #f0e6cc; background: #fffdf5; border-radius: 10px; padding: 12px 14px; margin-bottom: 14px; }
.verify-profile h4 { margin: 0 0 10px; font-size: 13px; color: #8a6a00; }
.profile-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 8px 14px; }
.profile-row { display: flex; flex-direction: column; gap: 2px; font-size: 13px; }
.profile-row span { font-size: 12px; color: #999; }
.profile-row b { font-weight: 500; word-break: break-word; }
.last-reject { margin-top: 10px; padding: 8px 10px; background: #fff1f0; border-radius: 8px; font-size: 13px; color: #c0392b; }
.review-actions { display: flex; gap: 8px; margin: -4px 0 14px; }
.form-error { color: var(--danger); font-size: 13px; margin: 8px 0 6px; }
</style>

<template>
  <div class="message-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">消息中心</h1>
      </div>
      <button class="btn btn-sm btn-ghost" :disabled="!unreadCount" @click="readAll">全部标为已读</button>
    </div>

    <div class="card toolbar">
      <div class="tabs">
        <button v-for="t in tabs" :key="t.key" class="tab" :class="{ active: activeTab === t.key }" @click="activeTab = t.key">
          {{ t.label }}
          <span v-if="t.key === 'all' || t.key === 'unread'" class="count">{{ countOf(t.key) }}</span>
        </button>
      </div>
    </div>

    <div v-if="loading && !messages.length && !notices.length && !sessions.length" class="card empty">正在加载消息…</div>

    <template v-else-if="activeTab === 'sessions'">
      <div v-if="!sessions.length" class="card empty">暂无聊天会话。</div>
      <div v-else class="message-list">
        <div v-for="s in sessions" :key="s.sessionId" class="message-card card" :class="{ unread: s.unreadCount }" @click="goSession(s)">
          <div class="msg-head">
            <span class="type-badge appoint">聊天</span>
            <b>{{ s.sellerName || '对方' }}</b>
            <span v-if="s.unreadCount" class="dot">{{ s.unreadCount }} 未读</span>
            <span class="msg-time">{{ s.lastTime || '' }}</span>
          </div>
          <div v-if="s.goodsTitle" class="msg-title">{{ s.goodsTitle }}</div>
          <div class="msg-content">{{ s.lastContent || '暂无消息' }}</div>
        </div>
      </div>
    </template>

    <template v-else-if="activeTab === 'notice'">
      <div v-if="!notices.length" class="card empty">暂无平台公告。</div>
      <div v-else class="message-list">
        <div v-for="n in notices" :key="n.id" class="message-card card notice" @click="openNotice(n)">
          <div class="msg-head">
            <span class="type-badge notice">公告</span>
            <span class="msg-time">{{ n.createdAt || n.time }}</span>
          </div>
          <div class="msg-title">{{ n.title }}</div>
          <div class="msg-content">{{ n.content }}</div>
        </div>
      </div>
    </template>

    <template v-else>
      <div v-if="!filtered.length" class="card empty">
        {{ activeTab === 'unread' ? '没有未读消息，' : '暂无该类型消息，' }}
        <router-link to="/goods">去逛逛</router-link>
      </div>
      <div v-else class="message-list">
        <div v-for="m in filtered" :key="m.id" class="message-card card" :class="{ unread: !m.read }" @click="openMessage(m)">
          <div class="msg-head">
            <span class="type-badge" :class="typeClass(m.type)">{{ NOTICE_TYPES[m.type] || m.type || '通知' }}</span>
            <span v-if="!m.read" class="dot">未读</span>
            <span class="msg-time">{{ m.createdAt || m.time }}</span>
          </div>
          <div class="msg-content">{{ m.content }}</div>
          <div v-if="m.bizType && m.bizId" class="msg-action">点击查看详情 →</div>
        </div>
      </div>
    </template>

    <div v-if="activeNotice" class="modal-mask" @click.self="activeNotice = null">
      <div class="modal">
        <h3 class="modal-title">{{ activeNotice.title }}</h3>
        <div class="hint">{{ activeNotice.createdAt || activeNotice.time }}</div>
        <p class="notice-body">{{ activeNotice.content }}</p>
        <div class="form-actions">
          <button class="btn" @click="activeNotice = null">我知道了</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { getChatSessions, getMessages, getPublishedNotices, readMessage, readAllMessages } from '@/api'
import { NOTICE_TYPES } from '@/utils/constants'
import { notifyError } from '@/utils/ui'

const router = useRouter()

const tabs = [
  { key: 'all', label: '全部' },
  { key: 'unread', label: '未读' },
  { key: 'APPOINT', label: '预约' },
  { key: 'MATCH', label: '撮合' },
  { key: 'EVALUATE', label: '评价' },
  { key: 'SYSTEM', label: '系统' },
  { key: 'sessions', label: '聊天' },
  { key: 'notice', label: '公告' }
]
const activeTab = ref('all')
const messages = ref([])
const notices = ref([])
const sessions = ref([])
const loading = ref(false)
const activeNotice = ref(null)

const unreadCount = computed(() => messages.value.filter(m => !m.read).length)

const filtered = computed(() => {
  if (activeTab.value === 'all') return messages.value
  if (activeTab.value === 'unread') return messages.value.filter(m => !m.read)
  return messages.value.filter(m => m.type === activeTab.value)
})

function countOf(key) {
  if (key === 'all') return messages.value.length
  return messages.value.filter(m => !m.read).length
}

function typeClass(type) {
  return {
    APPOINT: 'appoint',
    MATCH: 'want',
    EVALUATE: 'eval',
    SYSTEM: 'system',
    预约: 'appoint',
    求购: 'want',
    评价: 'eval',
    公告: 'notice',
    系统: 'system'
  }[type] || 'system'
}

async function load() {
  loading.value = true
  try {
    const [msgs, nts, sess] = await Promise.all([getMessages(), getPublishedNotices(), getChatSessions()])
    messages.value = msgs || []
    notices.value = nts || []
    sessions.value = sess || []
  } catch (e) {
    notifyError(e, '消息加载失败')
  } finally {
    loading.value = false
  }
}

async function openMessage(m) {
  try {
    if (!m.read) {
      await readMessage(m.id)
      m.read = true
    }
  } catch (e) { /* 忽略已读失败 */ }
  if (m.bizType === 'APPOINT' && m.bizId) { router.push(`/appoint/${m.bizId}`); return }
  if (m.bizType === 'GOODS' && m.bizId) { router.push(`/goods/${m.bizId}`); return }
  if (m.bizType === 'EVALUATE' && m.bizId) { router.push(`/evaluate/${m.bizId}`); return }
  if (m.bizType === 'WANT_BUY' && m.bizId) { router.push('/want-buy'); return }
  if (m.sessionId) { router.push(`/chat/${m.sessionId}`); return }
  if (m.noticeId) {
    const n = notices.value.find(x => x.id === m.noticeId)
    if (n) activeNotice.value = n
  }
}

function openNotice(n) {
  activeNotice.value = n
}

function goSession(s) {
  router.push(`/chat/${s.sessionId}`)
}

async function readAll() {
  try {
    await readAllMessages()
    messages.value.forEach(m => { m.read = true })
  } catch (e) {
    notifyError(e, '操作失败')
  }
}

onMounted(load)
</script>

<style scoped>
.toolbar { display: flex; align-items: center; justify-content: space-between; }
.message-list { display: flex; flex-direction: column; gap: 10px; }
.message-card { padding: 14px 16px; cursor: pointer; transition: border-color .15s; }
.message-card:hover { border-color: var(--primary-text); }
.message-card.unread { border-left: 3px solid var(--primary); background: #fffdf5; }
.msg-head { display: flex; align-items: center; gap: 8px; margin-bottom: 6px; }
.type-badge { font-size: 12px; padding: 2px 8px; border-radius: 4px; background: #fff6d9; color: var(--primary-text); }
.type-badge.appoint { background: #e8f1ff; color: #2f6bd8; }
.type-badge.want { background: #fff3e0; color: #c47a12; }
.type-badge.eval { background: #f3e8ff; color: #7b3fa8; }
.type-badge.notice { background: #ffecec; color: #c0392b; }
.dot { font-size: 11px; color: #e4393c; border: 1px solid #e4393c; border-radius: 3px; padding: 0 4px; }
.msg-time { margin-left: auto; font-size: 12px; color: #999; }
.msg-title { font-weight: 600; margin-bottom: 4px; }
.msg-content { font-size: 14px; color: #444; line-height: 1.7; word-break: break-word; }
.msg-action { margin-top: 6px; font-size: 12px; color: var(--primary-text); }
.notice-body { white-space: pre-wrap; line-height: 1.8; color: #444; }
</style>

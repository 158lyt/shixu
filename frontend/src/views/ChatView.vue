<template>
  <div class="chat-page">
    <div class="chat-head card">
      <router-link to="/messages" class="back">← 消息</router-link>
      <div class="chat-peer">
        <div class="peer-avatar">{{ (session.sellerName || '对').slice(0, 1) }}</div>
        <div>
          <b>{{ session.sellerName || '对方' }}</b>
          <div class="peer-sub">
            <template v-if="session.kind === 'service'">服务预约沟通</template>
            <template v-else-if="session.goodsId">
              关于
              <router-link :to="`/goods/${session.goodsId}`">{{ session.goodsTitle || '物品' }}</router-link>
            </template>
            <template v-else>{{ session.goodsTitle || '私聊' }}</template>
          </div>
        </div>
      </div>
      <router-link v-if="session.appointId" :to="`/appoint/${session.appointId}`" class="btn btn-sm btn-ghost">查看预约</router-link>
    </div>

    <div ref="listEl" class="chat-body card">
      <div v-if="loading && !messages.length" class="empty-inline">正在加载聊天记录…</div>
      <div v-else-if="!messages.length" class="empty-inline">还没有消息，打个招呼吧。</div>
      <div v-for="m in messages" :key="m.id" class="msg-row" :class="{ me: m.senderId === myId }">
        <div class="bubble" :class="m.msgType === 'IMAGE' ? 'img' : ''">
          <img v-if="m.msgType === 'IMAGE'" :src="m.content" alt="图片消息" class="msg-img" />
          <span v-else>{{ m.content }}</span>
        </div>
        <span class="msg-time">{{ m.createdAt || m.time || '' }}</span>
      </div>
    </div>

    <div class="chat-input card">
      <input
        v-model="input"
        placeholder="输入消息，Enter 发送"
        maxlength="500"
        @keyup.enter="send"
      />
      <button class="btn" :disabled="sending || !input.trim()" @click="send">{{ sending ? '发送中…' : '发送' }}</button>
    </div>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getChatPage, getChatSession, sendChat } from '@/api'
import { useUserStore } from '@/stores/user'
import { notifyError } from '@/utils/ui'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const myId = computed(() => userStore.userInfo?.id || '')

const PAGE = 100
const sessionId = ref('')
const session = ref({})
const messages = ref([])
const input = ref('')
const loading = ref(true)
const sending = ref(false)
const listEl = ref(null)

function scrollToBottom() {
  nextTick(() => {
    if (listEl.value) listEl.value.scrollTop = listEl.value.scrollHeight
  })
}

async function loadSession() {
  try {
    session.value = (await getChatSession(sessionId.value)) || {}
  } catch (e) { /* 忽略 */ }
}

async function loadMessages() {
  try {
    const first = await getChatPage(sessionId.value, 0, PAGE)
    let all = first.content || []
    const total = first.totalElements || all.length
    if (total > PAGE) {
      const pages = Math.ceil(total / PAGE)
      for (let p = pages - 1; p >= 1; p--) {
        const pageData = await getChatPage(sessionId.value, p, PAGE)
        all = (pageData.content || []).concat(all)
      }
    }
    messages.value = all
  } catch (e) {
    notifyError(e, '聊天记录加载失败')
  } finally {
    loading.value = false
  }
  scrollToBottom()
}

async function send() {
  const text = input.value.trim()
  if (!text || sending.value) return
  sending.value = true
  try {
    const msg = await sendChat(sessionId.value, text)
    messages.value.push(msg && msg.content ? msg : { id: 't' + Date.now(), sessionId: sessionId.value, senderId: myId.value, receiverId: session.value.sellerId || '', content: text, msgType: 'TEXT', createdAt: '刚刚' })
    input.value = ''
    scrollToBottom()
  } catch (e) {
    notifyError(e, '发送失败')
  } finally {
    sending.value = false
  }
}

onMounted(async () => {
  sessionId.value = String(route.params.id || '')
  if (!sessionId.value) {
    router.replace('/messages')
    return
  }
  await Promise.all([loadSession(), loadMessages()])
})
</script>

<style scoped>
.chat-page { display: flex; flex-direction: column; height: calc(100vh - 140px); min-height: 520px; max-width: 860px; margin: 0 auto; gap: 10px; }
.chat-head { display: flex; align-items: center; gap: 14px; padding: 12px 16px; }
.back { font-size: 13px; color: var(--primary-text); flex-shrink: 0; }
.chat-peer { display: flex; align-items: center; gap: 10px; flex: 1; min-width: 0; }
.peer-avatar { width: 38px; height: 38px; border-radius: 50%; background: var(--primary); color: var(--primary-ink); display: flex; align-items: center; justify-content: center; font-weight: 700; flex-shrink: 0; }
.peer-sub { font-size: 12px; color: #888; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.peer-sub a { color: var(--primary-text); }
.chat-body { flex: 1; overflow-y: auto; padding: 16px; display: flex; flex-direction: column; gap: 10px; background: #fffdf5; }
.msg-row { display: flex; flex-direction: column; align-items: flex-start; gap: 4px; }
.msg-row.me { align-items: flex-end; }
.bubble { max-width: 72%; padding: 9px 12px; border-radius: 10px; background: #fff; font-size: 14px; line-height: 1.6; box-shadow: 0 1px 2px rgba(0, 0, 0, .05); word-break: break-word; }
.msg-row.me .bubble { background: var(--primary); color: var(--primary-ink); }
.msg-img { max-width: 200px; border-radius: 6px; display: block; }
.msg-time { font-size: 11px; color: #aaa; }
.chat-input { display: flex; gap: 10px; padding: 12px; }
.chat-input input { flex: 1; }
.empty-inline { color: #999; text-align: center; padding: 30px 0; font-size: 13px; }
</style>

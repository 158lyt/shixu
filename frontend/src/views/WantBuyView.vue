<template>
  <div class="want-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">求购广场</h1>
      </div>
      <button class="btn" @click="openPublish">+ 发布求购</button>
    </div>

    <div class="card toolbar">
      <div class="tabs">
        <button v-for="t in tabs" :key="t.key" class="tab" :class="{ active: activeTab === t.key }" @click="activeTab = t.key">
          {{ t.label }}<span class="count">{{ countOf(t.key) }}</span>
        </button>
      </div>
    </div>

    <div v-if="loading && !list.length" class="card empty">正在加载求购信息…</div>
    <div v-else-if="!filtered.length" class="card empty">
      暂无求购需求，<button class="link-btn" @click="openPublish">发布第一条求购</button>
    </div>
    <div v-else class="want-list">
      <div v-for="w in filtered" :key="w.id" class="want-card card">
        <div class="want-head">
          <div class="want-title">
            <b>{{ w.title }}</b>
            <span v-if="w.userId === myId" class="mine-badge">我的求购</span>
          </div>
          <span class="tag" :class="`s-${w.status}`">{{ statusLabel(w.status) }}</span>
        </div>
        <div class="want-tags">
          <span class="tag">{{ CATEGORY_MAP[w.category] || '不限分类' }}</span>
          <span class="tag">📍 {{ CAMPUS_MAP[w.campus] || w.campus || '不限校区' }}</span>
          <span class="tag" v-if="w.expectPrice">预算 ≤ ¥{{ w.expectPrice }}</span>
          <span class="tag" v-else>预算不限</span>
          <span class="tag" v-if="w.status !== 'CLOSED'">已匹配 {{ w.matchCount || 0 }} 件</span>
        </div>
        <p class="want-desc">{{ w.description || '暂无补充说明。' }}</p>
        <div class="want-foot">
          <span class="hint">求购人 {{ w.userId === myId ? '我' : (w.ownerName || '同学') }} · {{ w.createdAt || w.createTime }}</span>
          <div class="want-actions">
            <button class="btn btn-sm btn-ghost" @click="openMatches(w)">查看匹配</button>
            <template v-if="w.userId === myId && w.status !== 'CLOSED'">
              <button class="btn btn-sm btn-plain" @click="openEdit(w)">编辑</button>
              <button class="btn btn-sm btn-danger" @click="close(w)">关闭求购</button>
            </template>
          </div>
        </div>
      </div>
    </div>

    <!-- 发布 / 编辑弹窗 -->
    <div v-if="formModal" class="modal-mask" @click.self="formModal = false">
      <div class="modal">
        <h3 class="modal-title">{{ editId ? '编辑求购' : '发布求购' }}</h3>
        <div class="form-item">
          <label>想要的物品<span class="req">*</span></label>
          <input v-model.trim="form.title" maxlength="20" placeholder="例如：英语四级词典 / 二手显示器" />
        </div>
        <div class="form-item">
          <label>补充关键词（选填）</label>
          <input v-model.trim="form.keywordsText" maxlength="120" placeholder="用逗号或空格分隔，例如：四级 教材 英语" />
        </div>
        <div class="form-row">
          <div class="form-item">
            <label>分类</label>
            <select v-model="form.category">
              <option value="">不限分类</option>
              <option v-for="c in CATEGORIES" :key="c.value" :value="c.value">{{ c.label }}</option>
            </select>
          </div>
          <div class="form-item">
            <label>期望校区</label>
            <select v-model="form.campus">
              <option value="">不限校区</option>
              <option v-for="c in CAMPUSES" :key="c.value" :value="c.value">{{ c.label }}</option>
            </select>
          </div>
        </div>
        <div class="form-item">
          <label>最高预算（元，选填）</label>
          <input v-model.number="form.expectPrice" type="number" min="0" placeholder="留空表示预算不限" />
        </div>
        <div class="form-item">
          <label>需求说明</label>
          <textarea v-model.trim="form.description" rows="3" maxlength="200" placeholder="成色要求、版本、可接受价格区间等（2-200 字）"></textarea>
        </div>
        <p v-if="formError" class="form-error">{{ formError }}</p>
        <div class="form-actions">
          <button class="btn btn-plain" @click="formModal = false">取消</button>
          <button class="btn" :disabled="submitting" @click="submitForm">{{ submitting ? '提交中…' : '提交' }}</button>
        </div>
      </div>
    </div>

    <!-- 匹配结果弹窗 -->
    <div v-if="matchModal" class="modal-mask" @click.self="matchModal = false">
      <div class="modal modal-wide">
        <h3 class="modal-title">匹配结果 · {{ matchTarget && matchTarget.title }}</h3>
        <div v-if="matchLoading" class="empty-inline">正在匹配…</div>
        <div v-else-if="!matches.length" class="empty-inline">
          暂时没有符合条件的在售物品，可以调整分类、校区或预算后再看看。
        </div>
        <div v-else class="match-list">
          <div v-for="g in matches" :key="g.id" class="match-card">
            <img :src="g.cover || (g.images && g.images[0]) || '/images/goods-1.svg'" :alt="g.title" @click="goGoods(g.id)" />
            <div class="match-info">
              <div class="match-title" @click="goGoods(g.id)">{{ g.title }}</div>
              <div class="match-meta">
                <span class="price">{{ priceText(g) }}</span>
                <span>{{ g.sellerName }}</span>
                <span>{{ CAMPUS_MAP[g.campus] || g.campus }} · {{ g.building || '校内' }}</span>
              </div>
              <div class="match-actions">
                <button class="btn btn-sm btn-ghost" @click="contact(g)">联系卖家</button>
                <button class="btn btn-sm btn-plain" @click="goGoods(g.id)">查看详情</button>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  closeWantBuy,
  getWantBuyMatches,
  getWantBuys,
  getMyWantBuys,
  publishWantBuy,
  startChatWithSeller,
  updateWantBuy
} from '@/api'
import { useUserStore } from '@/stores/user'
import { CAMPUSES, CATEGORIES, CATEGORY_MAP, CAMPUS_MAP } from '@/utils/constants'
import { notify, notifyError } from '@/utils/ui'

const router = useRouter()
const userStore = useUserStore()

const STATUS_LABELS = { OPEN: '待匹配', MATCHED: '已匹配', CLOSED: '已关闭' }
const tabs = [
  { key: 'all', label: '全部' },
  { key: 'mine', label: '我的求购' },
  { key: 'OPEN', label: '待匹配' },
  { key: 'MATCHED', label: '已匹配' },
  { key: 'CLOSED', label: '已关闭' }
]
const activeTab = ref('all')
const list = ref([])
const myList = ref([])
const loading = ref(false)

const myId = computed(() => userStore.userInfo?.id || '')

const filtered = computed(() => {
  if (activeTab.value === 'all') return list.value
  if (activeTab.value === 'mine') return myList.value
  return list.value.filter(w => w.status === activeTab.value)
})

function countOf(key) {
  if (key === 'all') return list.value.length
  if (key === 'mine') return myList.value.length
  return list.value.filter(w => w.status === key).length
}

function statusLabel(s) {
  return STATUS_LABELS[s] || s
}

function priceText(g) {
  if (g.tradeMode === 'DONATE') return '免费赠送'
  if (g.tradeMode === 'EXCHANGE') return '以物换物'
  if (g.tradeMode === 'RENT') return `¥${g.rent || 0}/天`
  return `¥${g.price || 0}`
}

const formModal = ref(false)
const editId = ref('')
const form = reactive({ title: '', category: '', campus: '', expectPrice: '', description: '', keywordsText: '' })
const formError = ref('')
const submitting = ref(false)

const matchModal = ref(false)
const matchTarget = ref(null)
const matches = ref([])
const matchLoading = ref(false)

async function load() {
  loading.value = true
  try {
    list.value = (await getWantBuys()) || []
    myList.value = userStore.token ? ((await getMyWantBuys()) || []) : []
  } catch (e) {
    notifyError(e, '求购信息加载失败')
  } finally {
    loading.value = false
  }
}

function requireLogin() {
  if (userStore.token) return true
  notify('请先登录', 'warn')
  router.push('/login')
  return false
}

function openPublish() {
  if (!requireLogin()) return
  editId.value = ''
  Object.assign(form, { title: '', category: '', campus: '', expectPrice: '', description: '', keywordsText: '' })
  formError.value = ''
  formModal.value = true
}

function openEdit(w) {
  editId.value = w.id
  Object.assign(form, {
    title: w.title || (w.keywords && w.keywords[0]) || '',
    category: w.category || '',
    campus: w.campus || '',
    expectPrice: w.expectPrice ?? '',
    description: w.description || '',
    keywordsText: (w.keywords || []).slice(1).join(' ')
  })
  formError.value = ''
  formModal.value = true
}

async function submitForm() {
  formError.value = ''
  if (!form.title) { formError.value = '请填写想要的物品'; return }
  if (form.title.length > 20) { formError.value = '想要的物品不超过 20 个字'; return }
  const extra = (form.keywordsText || '').split(/[,，\s]+/).map(k => k.trim()).filter(Boolean)
  const keywords = [...new Set([form.title, ...extra])]
  if (keywords.length > 10) { formError.value = '关键词最多 10 个'; return }
  if (keywords.some(k => k.length > 20)) { formError.value = '每个关键词不超过 20 个字'; return }
  if (!form.description || form.description.length < 2) { formError.value = '请填写至少 2 个字的需求说明'; return }
  if (form.description.length > 200) { formError.value = '需求说明不超过 200 个字'; return }
  const payload = { description: form.description, keywords }
  if (form.category) payload.category = form.category
  if (form.campus) payload.campus = form.campus
  if (form.expectPrice !== '') payload.expectPrice = Number(form.expectPrice)
  submitting.value = true
  try {
    if (editId.value) {
      await updateWantBuy(editId.value, payload)
      notify('求购信息已更新', 'success')
    } else {
      const res = await publishWantBuy(payload)
      notify(`发布成功，已匹配 ${res.matchCount || 0} 件在售闲置`, 'success')
    }
    formModal.value = false
    await load()
  } catch (e) {
    formError.value = e.message || '提交失败'
  } finally {
    submitting.value = false
  }
}

async function close(w) {
  try {
    await closeWantBuy(w.id)
    notify('求购已关闭', 'success')
    await load()
  } catch (e) {
    notifyError(e, '关闭失败')
  }
}

async function openMatches(w) {
  matchTarget.value = w
  matches.value = []
  matchModal.value = true
  matchLoading.value = true
  try {
    matches.value = (await getWantBuyMatches(w.id)) || []
  } catch (e) {
    notifyError(e, '匹配结果加载失败')
  } finally {
    matchLoading.value = false
  }
}

function goGoods(id) {
  router.push(`/goods/${id}`)
}

async function contact(g) {
  if (!requireLogin()) return
  try {
    const sessionId = await startChatWithSeller(g)
    matchModal.value = false
    router.push(`/chat/${sessionId}?goodsId=${g.id}&goodsTitle=${encodeURIComponent(g.title)}&seller=${encodeURIComponent(g.sellerName)}`)
  } catch (e) {
    notifyError(e, '联系卖家失败')
  }
}

onMounted(load)
</script>

<style scoped>
.toolbar { display: flex; justify-content: space-between; align-items: center; gap: 12px; flex-wrap: wrap; }
.want-list { display: flex; flex-direction: column; gap: 12px; }
.want-card { padding: 16px; }
.want-head { display: flex; justify-content: space-between; align-items: center; gap: 10px; flex-wrap: wrap; }
.want-title { display: flex; align-items: center; gap: 8px; min-width: 0; }
.want-title b { font-size: 16px; }
.mine-badge { background: var(--primary); color: var(--primary-ink); font-size: 11px; padding: 1px 6px; border-radius: 3px; }
.want-tags { display: flex; gap: 6px; flex-wrap: wrap; margin: 10px 0; }
.want-desc { color: #555; font-size: 14px; line-height: 1.7; margin: 0 0 12px; white-space: pre-wrap; }
.want-foot { display: flex; justify-content: space-between; align-items: center; gap: 10px; flex-wrap: wrap; border-top: 1px solid #f0f0f0; padding-top: 10px; }
.want-actions { display: flex; gap: 8px; flex-wrap: wrap; }
.link-btn { background: none; border: none; color: var(--primary-text); cursor: pointer; text-decoration: underline; }
.form-error { color: var(--danger); font-size: 13px; margin: 8px 0 6px; }
.modal-wide { max-width: 660px; }
.match-list { display: flex; flex-direction: column; gap: 10px; max-height: 56vh; overflow-y: auto; }
.match-card { display: flex; gap: 12px; padding: 10px; border: 1px solid #f7f1e3; border-radius: 8px; }
.match-card img { width: 84px; height: 84px; object-fit: cover; border-radius: 6px; background: #f9f2de; cursor: pointer; flex-shrink: 0; }
.match-info { flex: 1; min-width: 0; }
.match-title { font-weight: 600; cursor: pointer; }
.match-meta { display: flex; gap: 10px; flex-wrap: wrap; font-size: 12px; color: #777; margin: 6px 0; align-items: baseline; }
.match-meta .price { color: #e4393c; font-weight: 700; font-size: 15px; }
.match-actions { display: flex; gap: 8px; }
</style>

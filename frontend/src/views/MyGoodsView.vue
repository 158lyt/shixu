<template>
  <div class="my-goods-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">我的发布</h1>
      </div>
      <router-link to="/publish" class="btn">发布闲置</router-link>
    </div>

    <div class="card toolbar">
      <div class="tabs">
        <button v-for="t in tabs" :key="t.key" class="tab" :class="{ active: activeTab === t.key }" @click="activeTab = t.key">
          {{ t.label }}<span class="count">{{ countOf(t.key) }}</span>
        </button>
      </div>
    </div>

    <div v-if="loading && !list.length" class="card empty">正在加载…</div>
    <div v-else-if="!filtered.length" class="card empty">
      {{ activeTab === 'all' ? '你还没有发布过闲置，' : '该状态下暂无物品，' }}
      <router-link to="/publish">去发布一件</router-link>
    </div>
    <div v-else class="my-goods-list">
      <div v-for="g in filtered" :key="g.id" class="goods-row card">
        <img class="row-img" :src="g.cover || (g.images && g.images[0]) || '/images/goods-1.svg'" :alt="g.title" @click="goDetail(g.id)" />
        <div class="row-info">
          <div class="row-title" @click="goDetail(g.id)">{{ g.title }}</div>
          <div class="row-tags">
            <span class="tag" :class="`s-${g.status}`">{{ GOODS_STATUS[g.status] || g.status }}</span>
            <span class="tag">{{ TRADE_MODE_MAP[g.tradeMode] || '交易' }}</span>
            <span class="tag">{{ CATEGORY_MAP[g.category] || '其他' }}</span>
            <span class="tag">{{ CONDITION_MAP[g.condition] || g.condition }}</span>
          </div>
          <div class="row-meta">
            <span class="price">{{ priceText(g) }}</span>
            <span>{{ CAMPUS_MAP[g.campus] || g.campus }} · {{ g.pickupPlace || g.building || '校内' }}</span>
            <span>👁 {{ g.viewCount ?? g.views ?? 0 }}</span>
            <span>{{ g.createdAt || g.createTime }}</span>
          </div>
        </div>
        <div class="row-actions">
          <router-link :to="{ path: '/publish', query: { id: g.id } }" class="btn btn-sm btn-ghost">编辑</router-link>
          <button v-if="g.status === 'ON_SALE' || g.status === 'RESERVED'" class="btn btn-sm btn-plain" @click="offline(g)">下架</button>
          <button v-if="g.status === 'OFFLINE'" class="btn btn-sm" @click="online(g)">重新提交审核</button>
          <button class="btn btn-sm btn-plain" @click="goDetail(g.id)">查看</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { canOfflineGoods, getMyGoods, updateGoodsStatus } from '@/api'
import { CAMPUS_MAP, CATEGORY_MAP, CONDITION_MAP, GOODS_STATUS, RENT_UNIT_MAP, TRADE_MODE_MAP } from '@/utils/constants'
import { notify, notifyError } from '@/utils/ui'

const router = useRouter()

const tabs = [
  { key: 'all', label: '全部' },
  { key: 'ON_SALE', label: '在售' },
  { key: 'PENDING', label: '待审核' },
  { key: 'RESERVED', label: '已预约' },
  { key: 'OFFLINE', label: '已下架' },
  { key: 'COMPLETED', label: '已完成' },
  { key: 'REJECTED', label: '已驳回' }
]
const activeTab = ref('all')
const list = ref([])
const loading = ref(false)

const filtered = computed(() => {
  if (activeTab.value === 'all') return list.value
  return list.value.filter(g => g.status === activeTab.value)
})

function countOf(key) {
  return key === 'all' ? list.value.length : list.value.filter(g => g.status === key).length
}

function priceText(g) {
  if (g.tradeMode === 'DONATE') return '免费赠送'
  if (g.tradeMode === 'EXCHANGE') return '以物换物'
  if (g.tradeMode === 'RENT') return `¥${g.rent || 0}/${RENT_UNIT_MAP[g.rentUnit] || '天'}`
  return `¥${g.price || 0}`
}

async function load() {
  loading.value = true
  try {
    list.value = (await getMyGoods()) || []
  } catch (e) {
    notifyError(e, '我的发布加载失败')
  } finally {
    loading.value = false
  }
}

function goDetail(id) {
  router.push(`/goods/${id}`)
}

async function offline(g) {
  try {
    const res = await canOfflineGoods(g.id)
    const ok = res && typeof res === 'object' ? res.canOffline : res
    if (!ok) {
      notify((res && typeof res === 'object' && res.reason) || '该物品存在进行中的预约，暂不能下架', 'warn')
      return
    }
    await updateGoodsStatus(g.id, 'OFFLINE')
    notify('已下架', 'success')
    await load()
  } catch (e) {
    notifyError(e, '下架失败')
  }
}

async function online(g) {
  try {
    await updateGoodsStatus(g.id, 'ON_SALE')
    notify('已提交审核，请等待管理员审核', 'success')
    await load()
  } catch (e) {
    notifyError(e, '上架失败')
  }
}

onMounted(load)
</script>

<style scoped>
.my-goods-list { display: flex; flex-direction: column; gap: 12px; }
.goods-row { display: flex; gap: 14px; padding: 14px; align-items: center; flex-wrap: wrap; }
.row-img { width: 92px; height: 92px; object-fit: cover; border-radius: 8px; background: #f9f2de; cursor: pointer; flex-shrink: 0; }
.row-info { flex: 1; min-width: 200px; }
.row-title { font-weight: 600; font-size: 15px; cursor: pointer; margin-bottom: 8px; }
.row-tags { display: flex; gap: 6px; flex-wrap: wrap; margin-bottom: 8px; }
.row-meta { display: flex; gap: 14px; flex-wrap: wrap; font-size: 12px; color: #777; align-items: baseline; }
.row-meta .price { font-size: 16px; color: #e4393c; font-weight: 700; }
.row-actions { display: flex; gap: 8px; flex-wrap: wrap; }
@media (max-width: 640px) {
  .row-actions { width: 100%; }
}
</style>

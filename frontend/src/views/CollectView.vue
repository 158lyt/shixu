<template>
  <div class="collect-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">我的收藏</h1>
      </div>
      <router-link to="/goods" class="btn btn-ghost">去闲置广场</router-link>
    </div>

    <div v-if="loading && !list.length" class="card empty">正在加载…</div>
    <div v-else-if="!list.length" class="card empty">
      还没有收藏任何物品，<router-link to="/goods">去逛逛</router-link>
    </div>
    <div v-else class="collect-grid">
      <div v-for="c in list" :key="c.id" class="collect-card card">
        <img class="cover" :src="coverOf(c)" :alt="c.title" @click="goDetail(goodsIdOf(c))" />
        <div class="info">
          <div class="title" @click="goDetail(goodsIdOf(c))">{{ c.title }}</div>
          <div class="price">{{ priceOf(c) }}</div>
          <div class="meta">收藏于 {{ c.createdAt || c.createTime || '—' }}</div>
          <div class="actions">
            <button class="btn btn-sm btn-ghost" @click="goDetail(goodsIdOf(c))">查看详情</button>
            <button class="btn btn-sm btn-plain" @click="remove(c)">取消收藏</button>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { getCollects, removeCollect } from '@/api'
import { notify, notifyError } from '@/utils/ui'
import { RENT_UNIT_MAP } from '@/utils/constants'

const router = useRouter()
const list = ref([])
const loading = ref(false)

// mock 数据项带 goodsId；真实后端 /goods/collect/my 返回 GoodsItemVO，以物品 id 作为主键
function goodsIdOf(c) {
  return c.goodsId || c.id
}

function coverOf(c) {
  return c.cover || (c.images && c.images[0]) || c.goodsCover || '/images/goods-1.svg'
}

// 兼容 mock（price 为文案字符串）与真实后端 GoodsItemVO（price/rent 数值 + tradeMode）
function priceOf(c) {
  if (typeof c.price === 'string' && c.price) return c.price
  if (c.tradeMode === 'RENT') return `出租 ¥${c.rent || 0}/${RENT_UNIT_MAP[c.rentUnit] || '天'}`
  if (c.tradeMode === 'DONATE') return '免费赠送'
  if (c.tradeMode === 'EXCHANGE') return '以物换物'
  return c.price != null ? `¥${c.price}` : ''
}

async function load() {
  loading.value = true
  try {
    list.value = (await getCollects()) || []
  } catch (e) {
    notifyError(e, '收藏加载失败')
  } finally {
    loading.value = false
  }
}

function goDetail(goodsId) {
  router.push(`/goods/${goodsId}`)
}

async function remove(c) {
  try {
    await removeCollect(goodsIdOf(c))
    notify('已取消收藏', 'success')
    await load()
  } catch (e) {
    notifyError(e, '取消收藏失败')
  }
}

onMounted(load)
</script>

<style scoped>
.collect-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(320px, 1fr)); gap: 14px; }
.collect-card { display: flex; gap: 12px; padding: 12px; }
.cover { width: 96px; height: 96px; object-fit: cover; border-radius: 8px; background: #f9f2de; cursor: pointer; flex-shrink: 0; }
.info { flex: 1; min-width: 0; display: flex; flex-direction: column; }
.title { font-weight: 600; cursor: pointer; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.price { color: #e4393c; font-weight: 600; margin: 4px 0; }
.meta { font-size: 12px; color: #999; }
.actions { display: flex; gap: 8px; margin-top: auto; padding-top: 8px; flex-wrap: wrap; }
</style>

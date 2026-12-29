<template>
  <div class="goods-page">
    <!-- 闲鱼黄 Hero -->
    <section class="hero">
      <div class="hero-deco" aria-hidden="true">
        <span class="deco d1">📚</span>
        <span class="deco d2">🎧</span>
        <span class="deco d3">🚲</span>
        <span class="deco d4">⚽</span>
        <span class="deco d5">🎒</span>
      </div>
      <div class="hero-text">
        <span class="hero-kicker">✨ 校园闲置 · 当面交易更安心</span>
        <h1>把闲置，交给<br />下一位同学</h1>
        <form class="hero-search" @submit.prevent="applyFilters">
          <span class="search-icon">🔍</span>
          <input v-model.trim="filters.keyword" placeholder="搜索教材、耳机、自行车、宿舍好物…" aria-label="搜索闲置" />
          <button type="submit" class="search-btn">搜一下</button>
        </form>
        <div class="hot-words">
          <span>热门：</span>
          <button v-for="w in hotKeywords" :key="w" type="button" class="hot-word" @click="quickSearch(w)">{{ w }}</button>
        </div>
        <div v-if="userStore.role !== 'ADMIN'" class="hero-actions">
          <router-link to="/publish" class="btn-hero">＋ 发布闲置</router-link>
        </div>
      </div>
      <div class="hero-side">
        <div class="hero-stats">
          <div><b>{{ total }}</b><span>在架物品</span></div>
          <div><b>{{ stats.sold }}</b><span>已成交</span></div>
          <div><b>{{ stats.service }}</b><span>服务预约</span></div>
        </div>
        <div class="hero-bubble">
          <span class="bubble-emoji">💛</span>
          <div>
            <b>闲置不闲</b>
            <span>校内自提 · 当面验货</span>
          </div>
        </div>
      </div>
    </section>

    <!-- 分类入口 -->
    <section class="cat-row card">
      <button
        type="button"
        class="cat-item"
        :class="{ on: !filters.category }"
        @click="pickCategory('')"
      >
        <span class="cat-icon" style="background: linear-gradient(135deg, #fff1a8, #ffd400)">✨</span>
        <span class="cat-label">全部</span>
      </button>
      <button
        v-for="c in CATEGORIES"
        :key="c.value"
        type="button"
        class="cat-item"
        :class="{ on: filters.category === c.value }"
        @click="pickCategory(c.value)"
      >
        <span class="cat-icon" :style="{ background: catBg[c.value] }">{{ catEmoji[c.value] || '📦' }}</span>
        <span class="cat-label">{{ c.label }}</span>
      </button>
    </section>

    <!-- 为你推荐 -->
    <section v-if="recommends.length" class="recommend-section">
      <div class="section-head">
        <h2>猜你喜欢</h2>
        <span class="hint">{{ userStore.token ? '根据你的浏览、收藏与求购记录生成' : '热门在售，逛逛同学们的好物' }}</span>
      </div>
      <div class="scroll-row">
        <div v-for="g in recommends" :key="g.id" class="rec-card" @click="goDetail(g.id)">
          <div class="rec-thumb">
            <img :src="firstImage(g)" :alt="g.title" />
          </div>
          <div class="rec-info">
            <div class="rec-title">{{ g.title }}</div>
            <div class="rec-meta">
              <span class="rec-price">{{ priceText(g) }}</span>
              <span class="rec-campus">{{ CAMPUS_MAP[g.campus] || g.campus }}</span>
            </div>
          </div>
        </div>
      </div>
    </section>

    <!-- 筛选条 -->
    <section class="card filter-card">
      <form class="filters" @submit.prevent="applyFilters">
        <div class="form-item">
          <label>交易方式</label>
          <select v-model="filters.tradeMode">
            <option value="">全部方式</option>
            <option v-for="t in TRADE_MODES" :key="t.value" :value="t.value">{{ t.label }}</option>
          </select>
        </div>
        <div class="form-item">
          <label>校区</label>
          <select v-model="filters.campus">
            <option value="">全部校区</option>
            <option v-for="c in CAMPUSES" :key="c.value" :value="c.value">{{ c.label }}</option>
          </select>
        </div>
        <div class="form-item">
          <label>楼栋</label>
          <select v-model="filters.building">
            <option value="">全部楼栋</option>
            <option v-for="b in BUILDINGS" :key="b" :value="b">{{ b }}</option>
          </select>
        </div>
        <div class="form-item price-item">
          <label>价格区间</label>
          <div class="price-range">
            <input v-model="filters.minPrice" type="number" min="0" placeholder="最低" />
            <span>—</span>
            <input v-model="filters.maxPrice" type="number" min="0" placeholder="最高" />
          </div>
        </div>
        <div class="form-item">
          <label>排序</label>
          <select v-model="filters.sort">
            <option value="newest">最新发布</option>
            <option value="priceAsc">价格从低到高</option>
            <option value="priceDesc">价格从高到低</option>
            <option value="hot">最多浏览</option>
          </select>
        </div>
        <div class="filter-actions">
          <button class="btn">筛选</button>
          <button type="button" class="btn btn-plain" @click="resetFilters">重置</button>
        </div>
      </form>
    </section>

    <div class="result-head">
      <span>为你找到 <b>{{ total }}</b> 件闲置</span>
      <span v-if="filters.keyword" class="kw-tag">“{{ filters.keyword }}”</span>
    </div>

    <div v-if="loading && !list.length" class="card empty">正在加载物品…</div>
    <div v-else-if="!list.length" class="card empty">
      没有找到符合条件的物品，试试调整筛选条件<span v-if="userStore.role !== 'ADMIN'">，或者
      <router-link to="/publish">发布一件闲置</router-link></span>。
    </div>
    <div v-else class="goods-grid">
      <div v-for="g in list" :key="g.id" class="goods-card" @click="goDetail(g.id)">
        <div class="thumb">
          <img :src="firstImage(g)" :alt="g.title" loading="lazy" />
          <span class="mode-tag">{{ TRADE_MODE_MAP[g.tradeMode] || '交易' }}</span>
          <span class="cond-tag" :class="'cond-' + g.condition">{{ CONDITION_MAP[g.condition] || g.condition }}</span>
        </div>
        <div class="goods-info">
          <div class="goods-title">{{ g.title }}</div>
          <div class="goods-tags">
            <span class="tag">{{ CATEGORY_MAP[g.category] || '其他' }}</span>
            <span v-for="t in (g.tags || []).slice(0, 2)" :key="t" class="tag soft">#{{ t }}</span>
          </div>
          <div class="goods-price-row">
            <span class="price">{{ priceText(g) }}</span>
            <span class="views">👀 {{ g.viewCount ?? g.views ?? 0 }}</span>
          </div>
          <div class="goods-meta">
            <span class="seller">
              <span class="seller-avatar">{{ (g.sellerName || '同').slice(0, 1) }}</span>
              {{ g.sellerName }}
              <span v-if="g.sellerCredit" class="credit">信用 {{ g.sellerCredit }}</span>
            </span>
            <span class="loc">📍 {{ g.building || CAMPUS_MAP[g.campus] || g.campus }}</span>
          </div>
        </div>
      </div>
    </div>

    <div v-if="totalPages > 1" class="pagination">
      <button class="btn btn-sm btn-ghost" :disabled="page <= 1" @click="goPage(page - 1)">上一页</button>
      <span class="page-info">第 {{ page }} / {{ totalPages }} 页</span>
      <button class="btn btn-sm btn-ghost" :disabled="page >= totalPages" @click="goPage(page + 1)">下一页</button>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getHotRecommendations, getMyGoods, getMyServiceAppoints, getRecommendations } from '@/api'
import { getGoodsList } from '@/api/goods'
import { useUserStore } from '@/stores/user'
import { BUILDINGS, CAMPUSES, CAMPUS_MAP, CATEGORIES, CATEGORY_MAP, CONDITION_MAP, RENT_UNIT_MAP, TRADE_MODES, TRADE_MODE_MAP } from '@/utils/constants'
import { notifyError } from '@/utils/ui'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const hotKeywords = ['教材', '耳机', '自行车', '羽绒服', '吉他']
const catEmoji = { TEXTBOOK: '📚', ELECTRONICS: '🎧', SPORTS: '🏀', DAILY: '🪑', BEAUTY: '👕', FURNITURE: '🎸' }
const catBg = {
  TEXTBOOK: 'linear-gradient(135deg, #fff3c0, #ffd54a)',
  ELECTRONICS: 'linear-gradient(135deg, #e0f1ff, #9fd0ff)',
  SPORTS: 'linear-gradient(135deg, #e6f9d8, #b6e88c)',
  DAILY: 'linear-gradient(135deg, #ffecd9, #ffc79a)',
  BEAUTY: 'linear-gradient(135deg, #ffe6ec, #ffb3c7)',
  FURNITURE: 'linear-gradient(135deg, #f0e6ff, #d4b8ff)'
}

const filters = reactive({ keyword: '', category: '', tradeMode: '', campus: '', building: '', minPrice: '', maxPrice: '', sort: 'newest' })
const list = ref([])
const total = ref(0)
const page = ref(1)
const pageSize = 12
const totalPages = ref(0)
const loading = ref(false)
const recommends = ref([])
const stats = reactive({ sold: 0, service: 0 })

function firstImage(g) {
  return g.cover || (g.images && g.images[0]) || '/images/goods-1.svg'
}

function priceText(g) {
  if (g.tradeMode === 'DONATE') return '免费赠送'
  if (g.tradeMode === 'EXCHANGE') return '以物换物'
  if (g.tradeMode === 'RENT') return `¥${g.rent || 0}/${RENT_UNIT_MAP[g.rentUnit] || '天'}`
  return `¥${g.price || 0}`
}

function syncFromQuery() {
  filters.keyword = route.query.keyword || ''
  filters.category = route.query.category || ''
  filters.tradeMode = route.query.tradeMode || ''
  filters.campus = route.query.campus || ''
  filters.building = route.query.building || ''
  filters.minPrice = route.query.minPrice || ''
  filters.maxPrice = route.query.maxPrice || ''
  filters.sort = route.query.sort || 'newest'
  page.value = Math.max(1, Number(route.query.page) || 1)
}

function applyFilters() {
  page.value = 1
  load()
}

function quickSearch(word) {
  filters.keyword = word
  page.value = 1
  load()
}

function pickCategory(cat) {
  filters.category = cat
  page.value = 1
  load()
}

function resetFilters() {
  filters.keyword = ''
  filters.category = ''
  filters.tradeMode = ''
  filters.campus = ''
  filters.building = ''
  filters.minPrice = ''
  filters.maxPrice = ''
  filters.sort = 'newest'
  page.value = 1
  load()
}

function goPage(p) {
  page.value = p
  load()
}

function goDetail(id) {
  router.push(`/goods/${id}`)
}

async function load() {
  loading.value = true
  try {
    const res = await getGoodsList({
      keyword: filters.keyword,
      category: filters.category,
      tradeMode: filters.tradeMode,
      campus: filters.campus,
      building: filters.building,
      minPrice: filters.minPrice === '' ? undefined : Number(filters.minPrice),
      maxPrice: filters.maxPrice === '' ? undefined : Number(filters.maxPrice),
      sort: filters.sort,
      page: page.value - 1,
      size: pageSize
    })
    list.value = res.content || []
    total.value = res.totalElements || 0
    totalPages.value = Math.ceil(total.value / pageSize)
  } catch (e) {
    notifyError(e, '物品列表加载失败')
  } finally {
    loading.value = false
  }
}

async function loadSide() {
  try {
    if (userStore.token) {
      recommends.value = (await getRecommendations() || []).slice(0, 8)
    }
    if (!recommends.value.length) {
      recommends.value = (await getHotRecommendations(8) || []).slice(0, 8)
    }
    // /goods/mine 与 /appoint/my 需要登录，游客不请求，避免 401 被拦截器带去登录页
    if (userStore.token) {
      const myGoods = await getMyGoods()
      stats.sold = (myGoods || []).filter(g => g.status === 'COMPLETED').length
      const appoints = await getMyServiceAppoints()
      stats.service = (appoints || []).length
    }
  } catch (e) {
    // 统计与推荐失败不影响主列表
  }
}

watch(() => route.query, () => {
  syncFromQuery()
  load()
})

onMounted(() => {
  syncFromQuery()
  load()
  loadSide()
})
</script>

<style scoped>
.goods-page { padding-bottom: 10px; }

/* ---------- Hero ---------- */
.hero {
  position: relative;
  overflow: hidden;
  display: flex;
  justify-content: space-between;
  gap: 24px;
  padding: 36px 38px;
  border-radius: 24px;
  background: linear-gradient(120deg, #ffe45c 0%, #ffd400 48%, #ffb800 100%);
  color: #231a00;
  border: 1px solid rgba(255, 255, 255, .65);
  box-shadow: 0 18px 46px rgba(255, 180, 0, .34);
  margin-bottom: 18px;
}
.hero::before {
  content: '';
  position: absolute;
  inset: 0;
  background-image: repeating-linear-gradient(115deg, rgba(255, 255, 255, .2) 0 16px, transparent 16px 40px);
  opacity: .55;
  pointer-events: none;
}
.hero::after {
  content: '';
  position: absolute;
  width: 420px;
  height: 420px;
  right: -120px;
  top: -160px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(255, 255, 255, .55), transparent 65%);
  pointer-events: none;
}
.hero-text { position: relative; z-index: 2; flex: 1; min-width: 0; }
.hero-kicker {
  display: inline-block;
  font-size: 12px;
  font-weight: 700;
  background: rgba(255, 255, 255, .75);
  padding: 4px 12px;
  border-radius: 999px;
  margin-bottom: 12px;
  letter-spacing: .5px;
  color: #7a5c00;
}
.hero-text h1 { font-size: 38px; font-weight: 900; line-height: 1.18; margin: 0 0 10px; letter-spacing: 1px; }
.hero-text p { margin: 0 0 18px; color: #5b4700; font-weight: 600; }
.hero-search {
  display: flex;
  align-items: center;
  background: #fff;
  border-radius: 999px;
  padding: 6px 6px 6px 18px;
  max-width: 560px;
  box-shadow: 0 10px 26px rgba(120, 85, 0, .2);
  border: 2px solid rgba(255, 255, 255, .9);
}
.search-icon { font-size: 16px; margin-right: 6px; }
.hero-search input {
  flex: 1;
  min-width: 0;
  border: none;
  outline: none;
  background: transparent;
  font-size: 15px;
  color: #241f14;
  padding: 8px 0;
}
.hero-search input::placeholder { color: #b9a87e; }
.search-btn {
  border: none;
  background: #231a00;
  color: #ffd400;
  font-weight: 800;
  padding: 10px 22px;
  border-radius: 999px;
  cursor: pointer;
  white-space: nowrap;
  transition: transform .15s, box-shadow .15s;
}
.search-btn:hover { transform: translateY(-1px); box-shadow: 0 6px 14px rgba(60, 40, 0, .3); }
.hot-words { display: flex; flex-wrap: wrap; gap: 6px; align-items: center; margin-top: 12px; font-size: 12px; color: #6b5200; }
.hot-word {
  background: rgba(255, 255, 255, .72);
  border: none;
  padding: 3px 11px;
  border-radius: 999px;
  cursor: pointer;
  color: #5b4700;
  font-size: 12px;
  transition: background .15s, transform .15s;
}
.hot-word:hover { background: #fff; transform: translateY(-1px); }
.hero-actions { display: flex; gap: 10px; flex-wrap: wrap; margin-top: 16px; }
.btn-hero {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: #231a00;
  color: #ffd400;
  padding: 9px 22px;
  border-radius: 999px;
  font-weight: 800;
  box-shadow: 0 6px 16px rgba(60, 40, 0, .28);
  transition: transform .15s, box-shadow .15s;
}
.btn-hero:hover { transform: translateY(-2px); box-shadow: 0 10px 22px rgba(60, 40, 0, .34); }
.btn-hero.ghost { background: rgba(255, 255, 255, .82); color: #231a00; box-shadow: none; }
.btn-hero.ghost:hover { background: #fff; box-shadow: 0 8px 18px rgba(120, 85, 0, .2); }

.hero-side { position: relative; z-index: 2; display: flex; flex-direction: column; justify-content: center; gap: 14px; flex-shrink: 0; }
.hero-stats { display: flex; gap: 10px; }
.hero-stats div {
  min-width: 84px;
  text-align: center;
  background: rgba(255, 255, 255, .55);
  border: 1px solid rgba(255, 255, 255, .7);
  border-radius: 16px;
  padding: 10px 8px;
  backdrop-filter: blur(4px);
}
.hero-stats b { display: block; font-size: 26px; font-weight: 900; color: #231a00; line-height: 1.15; }
.hero-stats span { font-size: 12px; color: #6b5200; font-weight: 600; }
.hero-bubble {
  display: flex;
  align-items: center;
  gap: 10px;
  background: #231a00;
  color: #fff;
  border-radius: 16px;
  padding: 10px 14px;
  box-shadow: 0 10px 22px rgba(60, 40, 0, .3);
}
.bubble-emoji { font-size: 26px; }
.hero-bubble b { display: block; font-size: 14px; color: #ffd400; }
.hero-bubble span { font-size: 11px; opacity: .78; }
.hero-deco { position: absolute; inset: 0; z-index: 1; pointer-events: none; }
.deco { position: absolute; font-size: 40px; filter: drop-shadow(0 6px 10px rgba(120, 85, 0, .2)); animation: floaty 4s ease-in-out infinite; }
.d1 { right: 34%; top: 14%; }
.d2 { right: 27%; top: 56%; animation-delay: .7s; }
.d3 { right: 41%; top: 66%; animation-delay: 1.4s; }
.d4 { right: 24%; top: 8%; animation-delay: .3s; }
.d5 { right: 46%; top: 22%; animation-delay: 1.1s; }
@keyframes floaty { 0%, 100% { transform: translateY(0) rotate(-4deg); } 50% { transform: translateY(-10px) rotate(4deg); } }

/* ---------- 分类入口 ---------- */
.cat-row { display: flex; gap: 8px; overflow-x: auto; padding: 14px 16px; margin-bottom: 18px; border-radius: 20px; scrollbar-width: none; }
.cat-row::-webkit-scrollbar { display: none; }
.cat-item {
  flex: 1;
  min-width: 82px;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  border: none;
  background: transparent;
  cursor: pointer;
  padding: 6px 4px;
  border-radius: 16px;
  transition: background .15s, transform .15s;
}
.cat-item:hover { background: #fff9e5; transform: translateY(-2px); }
.cat-item.on { background: #fff3c4; }
.cat-icon {
  width: 50px;
  height: 50px;
  border-radius: 18px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 24px;
  box-shadow: 0 4px 10px rgba(180, 140, 20, .14);
}
.cat-item.on .cat-icon { box-shadow: 0 0 0 2px #ffc400, 0 6px 14px rgba(255, 190, 0, .3); }
.cat-label { font-size: 12px; font-weight: 600; color: #6b5a2e; }
.cat-item.on .cat-label { color: #231a00; font-weight: 800; }

/* ---------- 推荐 ---------- */
.recommend-section { margin: 22px 0 18px; }
.section-head { display: flex; align-items: baseline; gap: 10px; margin-bottom: 10px; }
.section-head h2 { font-size: 19px; font-weight: 800; margin: 0; display: flex; align-items: center; gap: 8px; }
.section-head h2::before { content: '🔥'; font-size: 17px; }
.scroll-row { display: flex; gap: 12px; overflow-x: auto; padding: 4px 2px 12px; }
.rec-card {
  min-width: 196px;
  max-width: 196px;
  background: #fff;
  border: 1px solid #f3e7c9;
  border-radius: 16px;
  overflow: hidden;
  cursor: pointer;
  box-shadow: 0 4px 14px rgba(196, 150, 20, .08);
  transition: transform .18s, box-shadow .18s;
  flex-shrink: 0;
}
.rec-card:hover { transform: translateY(-4px); box-shadow: 0 12px 26px rgba(196, 150, 20, .2); }
.rec-thumb { height: 112px; background: #f9f2de; overflow: hidden; }
.rec-thumb img { width: 100%; height: 100%; object-fit: cover; transition: transform .3s; }
.rec-card:hover .rec-thumb img { transform: scale(1.06); }
.rec-info { padding: 8px 10px 10px; }
.rec-title { font-size: 13px; font-weight: 700; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.rec-meta { display: flex; justify-content: space-between; align-items: baseline; font-size: 12px; color: #999; margin-top: 4px; }
.rec-price { color: #ff4d1c; font-weight: 800; font-size: 14px; }
.rec-campus { font-size: 11px; }

/* ---------- 筛选条 ---------- */
.filter-card { margin: 0 0 16px; padding: 14px 16px; border-radius: 18px; background: #fffdf8; }
.filters { display: flex; flex-wrap: wrap; gap: 12px; align-items: flex-end; margin: 0; }
.filters .form-item { margin: 0; min-width: 134px; flex: 1; }
.filters .form-item > label { font-size: 12px; color: #a3956d; }
.filters .price-item { min-width: 190px; }
.price-range { display: flex; align-items: center; gap: 4px; }
.price-range input { width: 100%; }
.filter-actions { display: flex; gap: 8px; }

/* ---------- 结果与卡片 ---------- */
.result-head { display: flex; align-items: center; gap: 8px; color: #8c7c50; font-size: 13px; margin: 2px 2px 12px; }
.result-head b { color: #ff4d1c; font-size: 16px; }
.kw-tag { background: #fff3c4; color: #8a6a00; border-radius: 999px; padding: 2px 10px; font-size: 12px; font-weight: 600; }
.goods-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(238px, 1fr)); gap: 18px; }
.goods-card {
  background: #fff;
  border: 1.5px solid #f6ecd2;
  border-radius: 18px;
  overflow: hidden;
  cursor: pointer;
  transition: transform .2s, box-shadow .2s, border-color .2s;
  box-shadow: 0 4px 14px rgba(196, 150, 20, .08);
}
.goods-card:hover { transform: translateY(-5px); box-shadow: 0 16px 34px rgba(196, 150, 20, .22); border-color: #ffd400; }
.thumb { position: relative; aspect-ratio: 4 / 3; background: #f9f2de; overflow: hidden; }
.thumb img { width: 100%; height: 100%; object-fit: cover; display: block; transition: transform .35s ease; }
.goods-card:hover .thumb img { transform: scale(1.07); }
.mode-tag {
  position: absolute;
  left: 10px;
  top: 10px;
  background: rgba(35, 26, 0, .82);
  color: #ffd400;
  font-size: 12px;
  font-weight: 700;
  padding: 2px 10px;
  border-radius: 999px;
  backdrop-filter: blur(4px);
}
.cond-tag {
  position: absolute;
  right: 10px;
  top: 10px;
  font-size: 11px;
  font-weight: 700;
  padding: 2px 9px;
  border-radius: 999px;
  background: rgba(255, 255, 255, .9);
  color: #6b5a2e;
  box-shadow: 0 2px 6px rgba(0, 0, 0, .08);
}
.cond-new { background: #ff4d1c; color: #fff; }
.cond-likeNew { background: #ff9f1c; color: #fff; }
.goods-info { padding: 12px 14px 14px; }
.goods-title { font-weight: 700; font-size: 15px; line-height: 1.4; height: 2.8em; overflow: hidden; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; }
.goods-tags { display: flex; gap: 5px; margin: 8px 0 10px; flex-wrap: wrap; }
.goods-tags .tag.soft { background: #f9f4e6; color: #a8996c; }
.goods-price-row { display: flex; justify-content: space-between; align-items: baseline; }
.price { color: #ff4d1c; font-size: 20px; font-weight: 900; letter-spacing: -.5px; }
.views { font-size: 12px; color: #b3a88c; }
.goods-meta { display: flex; justify-content: space-between; align-items: center; gap: 8px; margin-top: 10px; font-size: 12px; color: #9a917b; flex-wrap: wrap; }
.seller { display: inline-flex; align-items: center; gap: 5px; }
.seller-avatar {
  width: 22px;
  height: 22px;
  border-radius: 50%;
  background: linear-gradient(135deg, #ffe14d, #ffc400);
  color: #231a00;
  font-size: 12px;
  font-weight: 800;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.credit { color: #1fa35a; margin-left: 2px; font-weight: 600; }
.loc { font-size: 11px; color: #b3a88c; }
.page-info { font-size: 13px; color: #8c7c50; }
.empty a { color: var(--primary-text); font-weight: 700; }

@media (max-width: 900px) {
  .hero { flex-direction: column; padding: 26px 22px; }
  .hero-text h1 { font-size: 30px; }
  .hero-deco { display: none; }
  .hero-side { flex-direction: row; align-items: stretch; flex-wrap: wrap; }
  .hero-stats { flex: 1; }
  .hero-stats div { flex: 1; min-width: 70px; }
  .hero-bubble { flex: 1; min-width: 180px; }
}
@media (max-width: 560px) {
  .hero-text h1 { font-size: 26px; }
  .goods-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; }
  .goods-info { padding: 10px; }
  .goods-title { font-size: 13px; }
  .price { font-size: 17px; }
  .views { display: none; }
  .cat-item { min-width: 68px; }
  .cat-icon { width: 44px; height: 44px; font-size: 21px; border-radius: 15px; }
  .filters .form-item { min-width: 120px; flex: 1 1 40%; }
  .filters .price-item { flex: 1 1 100%; }
}
</style>

<template>
  <div class="services-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">校园服务</h1>
      </div>
      <router-link v-if="userStore.role !== 'ADMIN'" to="/orders?tab=service" class="btn btn-ghost">我的服务预约</router-link>
    </div>

    <div class="card filter-bar">
      <input v-model.trim="keyword" placeholder="搜索服务名称、服务商或地点" class="search-input" />
      <select v-model="sortBy">
        <option value="default">默认排序</option>
        <option value="priceAsc">价格从低到高</option>
        <option value="priceDesc">价格从高到低</option>
      </select>
    </div>

    <section v-if="merchants.length" class="merchant-block">
      <h2 class="block-title">入驻服务商</h2>
      <div class="merchant-grid">
        <div v-for="m in merchants" :key="m.id" class="merchant-card card">
          <div class="merchant-head">
            <b>{{ m.name }}</b>
            <span class="tag">{{ CAMPUS_MAP[m.campus] || '校内' }}</span>
          </div>
          <div class="hint">{{ m.serviceScope || '' }}</div>
          <p class="merchant-desc">{{ m.description || '暂无介绍' }}</p>
          <div class="merchant-meta">
            <span>⭐ {{ m.avgScore ?? '—' }}</span>
            <span>{{ m.evaluateCount || 0 }} 条评价</span>
          </div>
        </div>
      </div>
    </section>

    <div v-if="loading && !list.length && !merchants.length" class="card empty">正在加载服务…</div>
    <div v-else-if="!filtered.length" class="card empty">暂无可预约的服务项目。</div>
    <div v-else class="service-grid">
      <div v-for="s in filtered" :key="s.id" class="service-card card">
        <div class="service-head">
          <div class="service-icon">🛠️</div>
          <div class="service-name">
            <b>{{ s.name }}</b>
            <span class="shop-name">{{ s.merchantName }}</span>
          </div>
          <span class="tag s-online">可预约</span>
        </div>
        <p class="service-desc">{{ s.description || '服务商暂未填写说明。' }}</p>
        <div class="service-meta">
          <span>📍 {{ s.location || '校内' }}</span>
          <span class="price">{{ s.price ? `¥${s.price}` : '免费 / 面议' }}</span>
        </div>
        <div class="service-actions">
          <button v-if="userStore.role !== 'ADMIN'" class="btn btn-sm" @click="openAppoint(s)">立即预约</button>
        </div>
      </div>
    </div>

    <div v-if="target" class="modal-mask" @click.self="target = null">
      <div class="modal">
        <h3 class="modal-title">预约「{{ target.name }}」</h3>
        <div class="hint">服务商：{{ target.merchantName }} · {{ target.price ? `¥${target.price}` : '免费 / 面议' }}</div>
        <div class="form-item">
          <label>预约时间<span class="req">*</span></label>
          <input v-model="form.time" type="datetime-local" />
        </div>
        <div class="form-item">
          <label>服务地点<span class="req">*</span></label>
          <input v-model.trim="form.place" :placeholder="target.location || '例如：3号楼楼下'" />
        </div>
        <div class="form-item">
          <label>需求备注</label>
          <textarea v-model.trim="form.note" rows="3" placeholder="例如：一个衣柜和两箱书，需要搬上 4 楼"></textarea>
        </div>
        <p v-if="error" class="form-error">{{ error }}</p>
        <div class="form-actions">
          <button class="btn btn-plain" @click="target = null">取消</button>
          <button class="btn" :disabled="submitting" @click="submit">{{ submitting ? '提交中…' : '提交预约' }}</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { createServiceAppoint, getMerchantList, getOnlineServices } from '@/api'
import { useUserStore } from '@/stores/user'
import { CAMPUS_MAP } from '@/utils/constants'
import { notify, notifyError } from '@/utils/ui'

const router = useRouter()
const userStore = useUserStore()

const list = ref([])
const merchants = ref([])
const loading = ref(false)
const keyword = ref('')
const sortBy = ref('default')
const target = ref(null)
const error = ref('')
const submitting = ref(false)
const form = reactive({ time: '', place: '', note: '' })

const filtered = computed(() => {
  const kw = keyword.value.toLowerCase()
  let arr = list.value.filter(s =>
    !kw || `${s.name} ${s.merchantName || ''} ${s.location || ''} ${s.description || ''}`.toLowerCase().includes(kw)
  )
  if (sortBy.value === 'priceAsc') arr = [...arr].sort((a, b) => (a.price || 0) - (b.price || 0))
  if (sortBy.value === 'priceDesc') arr = [...arr].sort((a, b) => (b.price || 0) - (a.price || 0))
  return arr
})

async function load() {
  loading.value = true
  try {
    const [services, merchantList] = await Promise.all([getOnlineServices(), getMerchantList()])
    list.value = services || []
    merchants.value = merchantList || []
  } catch (e) {
    notifyError(e, '服务列表加载失败')
  } finally {
    loading.value = false
  }
}

function openAppoint(s) {
  if (!userStore.token) {
    notify('请先登录', 'warn')
    router.push('/login')
    return
  }
  error.value = ''
  form.time = ''
  form.place = ''
  form.note = ''
  target.value = s
}

async function submit() {
  error.value = ''
  if (!form.time) { error.value = '请选择预约时间'; return }
  if (!form.place) { error.value = '请填写服务地点'; return }
  submitting.value = true
  try {
    await createServiceAppoint({
      serviceId: target.value.id,
      appointTime: form.time.replace('T', ' '),
      pickupPlace: form.place,
      remark: form.note
    })
    notify('服务预约已提交，等待商家确认', 'success')
    target.value = null
    router.push('/orders?tab=service')
  } catch (e) {
    error.value = e.message || '预约失败'
  } finally {
    submitting.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.filter-bar { display: flex; gap: 10px; align-items: center; margin-bottom: 16px; }
.search-input { flex: 1; }
.filter-bar select { width: 150px; }
.merchant-block { margin-bottom: 18px; }
.block-title { font-size: 17px; margin: 0 0 10px; }
.merchant-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(220px, 1fr)); gap: 12px; }
.merchant-card { padding: 14px; }
.merchant-head { display: flex; justify-content: space-between; align-items: center; gap: 8px; margin-bottom: 6px; }
.merchant-desc { font-size: 13px; color: #555; line-height: 1.6; margin: 6px 0; }
.merchant-meta { display: flex; justify-content: space-between; font-size: 12px; color: #777; }
.service-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(280px, 1fr)); gap: 14px; }
.service-card { padding: 16px; display: flex; flex-direction: column; }
.service-head { display: flex; align-items: center; gap: 10px; margin-bottom: 10px; }
.service-icon { width: 40px; height: 40px; border-radius: 8px; background: #fff6d9; display: flex; align-items: center; justify-content: center; font-size: 20px; flex-shrink: 0; }
.service-name { flex: 1; min-width: 0; display: flex; flex-direction: column; }
.service-name b { font-size: 15px; }
.shop-name { font-size: 12px; color: #888; }
.service-desc { color: #555; font-size: 13px; line-height: 1.7; flex: 1; margin: 0 0 12px; }
.service-meta { display: flex; justify-content: space-between; align-items: baseline; font-size: 12px; color: #777; margin-bottom: 10px; }
.service-meta .price { color: #e4393c; font-weight: 700; font-size: 16px; }
.service-actions { display: flex; justify-content: flex-end; }
.form-error { color: var(--danger); font-size: 13px; margin: 8px 0 6px; }
</style>

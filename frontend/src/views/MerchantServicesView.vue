<template>
  <div class="merchant-services-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">服务管理</h1>
      </div>
      <button class="btn" @click="openCreate">+ 新增服务</button>
    </div>

    <div v-if="loading && !services.length" class="card empty">正在加载服务项目…</div>
    <div v-else-if="!myServices.length" class="card empty">
      还没有服务项目，<button class="link-btn" @click="openCreate">创建第一个服务</button>
    </div>
    <div v-else class="service-grid">
      <div v-for="s in myServices" :key="s.id" class="service-card card">
        <div class="service-head">
          <b>{{ s.name }}</b>
          <span class="tag" :class="s.forcedOff ? 's-offline' : (s.status === 'ON' ? 's-online' : 's-offline')">{{ s.forcedOff ? '管理员已下架' : (s.status === 'ON' ? '服务中' : '已下架') }}</span>
        </div>
        <p class="service-desc">{{ s.description || '暂无服务说明。' }}</p>
        <div class="service-meta">
          <span>📍 {{ s.location || '校内' }}</span>
          <span class="price">{{ s.price ? `¥${s.price}` : '免费 / 面议' }}</span>
        </div>
        <p v-if="s.forcedOff" class="forced-tip">管理员已下架{{ s.offlineReason ? `：${s.offlineReason}` : '' }}，不能自行上架。</p>
        <div class="service-actions">
          <button class="btn btn-sm btn-plain" @click="openEdit(s)">编辑</button>
          <button v-if="!s.forcedOff" class="btn btn-sm" :class="s.status === 'ON' ? 'btn-danger' : 'btn-ghost'" @click="toggle(s)">
            {{ s.status === 'ON' ? '下架' : '重新上架' }}
          </button>
        </div>
      </div>
    </div>

    <div v-if="modal" class="modal-mask" @click.self="modal = false">
      <div class="modal">
        <h3 class="modal-title">{{ editId ? '编辑服务' : '新增服务' }}</h3>
        <div class="form-item">
          <label>服务名称<span class="req">*</span></label>
          <input v-model.trim="form.name" maxlength="20" placeholder="例如：大件搬运" />
        </div>
        <div class="form-row">
          <div class="form-item">
            <label>服务分类<span class="req">*</span></label>
            <select v-model="form.category">
              <option v-for="c in SERVICE_CATEGORIES" :key="c.value" :value="c.value">{{ c.label }}</option>
            </select>
          </div>
          <div class="form-item">
            <label>校区</label>
            <select v-model="form.campus">
              <option v-for="c in CAMPUSES" :key="c.value" :value="c.value">{{ c.label }}</option>
            </select>
          </div>
        </div>
        <div class="form-row">
          <div class="form-item">
            <label>服务价格（元）<span class="req">*</span></label>
            <input v-model.number="form.price" type="number" min="1" placeholder="请输入服务价格（元，须大于 0）" />
          </div>
          <div class="form-item">
            <label>服务地点</label>
            <input v-model.trim="form.location" placeholder="例如：3号楼楼下" />
          </div>
        </div>
        <div class="form-item">
          <label>服务说明<span class="req">*</span></label>
          <textarea v-model.trim="form.description" rows="3" placeholder="服务内容、时间范围、注意事项等"></textarea>
        </div>
        <p v-if="error" class="form-error">{{ error }}</p>
        <div class="form-actions">
          <button class="btn btn-plain" @click="modal = false">取消</button>
          <button class="btn" :disabled="submitting" @click="submit">{{ submitting ? '保存中…' : '保存' }}</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { getMerchantProfile, getMyServices, saveService, updateServiceStatus } from '@/api'
import { CAMPUSES, SERVICE_CATEGORIES } from '@/utils/constants'
import { notify, notifyError } from '@/utils/ui'

const services = ref([])
const merchantId = ref('')
const loading = ref(false)
const modal = ref(false)
const editId = ref('')
const error = ref('')
const submitting = ref(false)
const form = reactive({ name: '', category: 'MOVING', campus: 'HANGKONG', price: 1, location: '', description: '' })

const myServices = computed(() =>
  services.value.filter(s => !merchantId.value || s.merchantId === merchantId.value || s.merchantId === 'me1')
)

async function load() {
  loading.value = true
  try {
    const [profile, list] = await Promise.all([getMerchantProfile(), getMyServices()])
    merchantId.value = (profile && profile.id) || ''
    services.value = list || []
  } catch (e) {
    notifyError(e, '服务列表加载失败')
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editId.value = ''
  Object.assign(form, { name: '', category: 'MOVING', campus: 'HANGKONG', price: 1, location: '', description: '' })
  error.value = ''
  modal.value = true
}

function openEdit(s) {
  editId.value = s.id
  Object.assign(form, {
    name: s.name || '',
    category: s.category || 'MOVING',
    campus: s.campus || 'HANGKONG',
    price: s.price ?? 1,
    location: s.location || '',
    description: s.description || ''
  })
  error.value = ''
  modal.value = true
}

async function submit() {
  error.value = ''
  if (!form.name) { error.value = '请填写服务名称'; return }
  if (form.price === '' || form.price == null || Number(form.price) <= 0) { error.value = '服务价格必须大于 0'; return }
  if (!form.description) { error.value = '请填写服务说明'; return }
  submitting.value = true
  try {
    const payload = {
      name: form.name,
      category: form.category,
      campus: form.campus,
      price: Number(form.price),
      location: form.location,
      description: form.description
    }
    await saveService(editId.value ? { ...payload, id: editId.value } : payload)
    notify(editId.value ? '服务已更新' : '服务已创建', 'success')
    modal.value = false
    await load()
  } catch (e) {
    error.value = e.message || '保存失败'
  } finally {
    submitting.value = false
  }
}

async function toggle(s) {
  try {
    await updateServiceStatus(s.id, s.status === 'ON' ? 'OFF' : 'ON')
    notify(s.status === 'ON' ? '服务已下架' : '服务已上架', 'success')
    await load()
  } catch (e) {
    notifyError(e, '操作失败')
  }
}

onMounted(load)
</script>

<style scoped>
.service-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(260px, 1fr)); gap: 14px; }
.service-card { padding: 16px; display: flex; flex-direction: column; }
.service-head { display: flex; justify-content: space-between; align-items: center; gap: 8px; margin-bottom: 10px; }
.service-desc { color: #555; font-size: 13px; line-height: 1.7; flex: 1; margin: 0 0 12px; }
.service-meta { display: flex; justify-content: space-between; align-items: baseline; font-size: 12px; color: #777; margin-bottom: 10px; }
.service-meta .price { color: #e4393c; font-weight: 700; font-size: 16px; }
.forced-tip { margin: 0 0 10px; padding: 6px 10px; background: #fff1f0; border: 1px solid #ffd6d2; border-radius: 8px; font-size: 12px; color: #c0392b; }
.service-actions { display: flex; justify-content: flex-end; gap: 8px; }
.link-btn { background: none; border: none; color: var(--primary-text); cursor: pointer; text-decoration: underline; }
.form-error { color: var(--danger); font-size: 13px; margin: 8px 0 6px; }
</style>

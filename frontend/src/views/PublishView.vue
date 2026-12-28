<template>
  <div class="publish-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">{{ isEdit ? '编辑闲置' : '发布闲置' }}</h1>
      </div>
    </div>

    <div v-if="!verified" class="card warn-card">
      <b>发布前需要完成实名认证</b>
      <p>认证通过后才可以发布闲置物品。</p>
      <router-link to="/verify" class="btn btn-sm">去实名认证</router-link>
    </div>

    <div v-else class="publish-layout">
      <form class="card publish-form" @submit.prevent="onSubmit">
        <h2 class="card-title">基础信息</h2>
        <div class="form-item">
          <label>标题<span class="req">*</span></label>
          <input v-model.trim="form.title" maxlength="50" placeholder="例如：高等数学 同济第七版 上册" />
          <div class="counter">{{ form.title.length }} / 50</div>
        </div>
        <div class="form-row">
          <div class="form-item">
            <label>分类<span class="req">*</span></label>
            <select v-model="form.category">
              <option value="" disabled>请选择分类</option>
              <option v-for="c in CATEGORIES" :key="c.value" :value="c.value">{{ c.label }}</option>
            </select>
          </div>
          <div class="form-item">
            <label>成色<span class="req">*</span></label>
            <select v-model="form.condition">
              <option v-for="c in CONDITIONS" :key="c.value" :value="c.value">{{ c.label }}</option>
            </select>
          </div>
        </div>

        <h2 class="card-title">流转方式</h2>
        <div class="trade-modes">
          <button
            v-for="m in TRADE_MODES"
            :key="m.value"
            type="button"
            class="mode-btn"
            :class="{ active: form.tradeMode === m.value }"
            @click="form.tradeMode = m.value"
          >
            {{ m.label }}
          </button>
        </div>
        <div v-if="form.tradeMode === 'SELL'" class="form-item">
          <label>售价（元）<span class="req">*</span></label>
          <input v-model.number="form.price" type="number" min="0" step="0.5" placeholder="请输入价格" />
        </div>
        <template v-else-if="form.tradeMode === 'RENT'">
          <div class="form-item">
            <label>租金<span class="req">*</span></label>
            <div class="form-row">
              <input v-model.number="form.rent" type="number" min="0" step="0.5" placeholder="请输入租金" />
              <select v-model="form.rentUnit">
                <option v-for="u in RENT_UNITS" :key="u.value" :value="u.value">{{ u.label }}</option>
              </select>
            </div>
          </div>
          <div class="form-item">
            <label>押金（元）</label>
            <input v-model.number="form.deposit" type="number" min="0" step="1" placeholder="不收取请填 0" />
            <p class="hint">{{ DEPOSIT_TIP }}</p>
          </div>
        </template>
        <div v-else-if="form.tradeMode === 'EXCHANGE'" class="form-item">
          <label>希望置换为</label>
          <input v-model.trim="form.exchangeFor" placeholder="例如：英语词典、蓝牙耳机" />
        </div>
        <div v-else class="hint-box">免费赠送：请确认物品可以正常使用，并描述领取方式。</div>

        <h2 class="card-title">位置与描述</h2>
        <div class="form-row">
          <div class="form-item">
            <label>校区<span class="req">*</span></label>
            <select v-model="form.campus">
              <option v-for="c in CAMPUSES" :key="c.value" :value="c.value">{{ c.label }}</option>
            </select>
          </div>
          <div class="form-item">
            <label>宿舍楼 / 区域（可选）</label>
            <select v-model="form.building">
              <option value="">不填写</option>
              <option v-for="b in BUILDINGS" :key="b" :value="b">{{ b }}</option>
            </select>
          </div>
        </div>
        <div class="form-item">
          <label>自提地点<span class="req">*</span></label>
          <input v-model.trim="form.pickupPlace" maxlength="50" placeholder="例如：3号楼楼下 / 图书馆门口" />
        </div>
        <div class="form-item">
          <label>标签（用空格或逗号分隔，最多 10 个，每个不超过 20 字）</label>
          <input v-model.trim="form.tags" placeholder="例如：教材 考研 九成新" />
        </div>
        <div class="form-item">
          <label>详细描述<span class="req">*</span></label>
          <textarea v-model.trim="form.description" rows="5" maxlength="1000" placeholder="介绍物品的使用情况、瑕疵、配件、交易要求等"></textarea>
          <div class="counter">{{ form.description.length }} / 1000</div>
        </div>

        <h2 class="card-title">物品图片<span class="req">*</span></h2>
        <div class="upload-list">
          <div v-for="(img, i) in form.images" :key="i" class="upload-item">
            <img :src="img" :alt="`物品图片 ${i + 1}`" />
            <button type="button" class="rm" @click="removeImage(i)">×</button>
          </div>
          <label v-if="form.images.length < 5" class="upload-trigger" title="上传物品图片">
            +<input type="file" accept="image/jpeg,image/png" hidden @change="onPickImages" />
          </label>
        </div>
        <p class="hint">支持 JPG / PNG，单张不超过 5MB，最多 5 张；第一张将作为封面。</p>

        <p v-if="error" class="form-error">{{ error }}</p>
        <div class="form-actions">
          <button type="button" class="btn btn-plain" @click="resetForm">{{ isEdit ? '还原' : '清空' }}</button>
          <button class="btn" :disabled="submitting">{{ submitting ? '提交中…' : isEdit ? '保存修改' : '提交发布' }}</button>
        </div>
      </form>

      <aside class="publish-side">
        <div class="card preview-card">
          <h2 class="card-title">发布预览</h2>
          <div class="preview-img">
            <img v-if="form.images.length" :src="form.images[0]" alt="封面预览" />
            <span v-else>暂无图片</span>
          </div>
          <div class="preview-title">{{ form.title || '物品标题' }}</div>
          <div class="preview-price">{{ previewPrice }}</div>
          <div v-if="form.tradeMode === 'RENT'" class="preview-deposit">押金 ¥{{ Number(form.deposit) || 0 }} · {{ DEPOSIT_TIP }}</div>
          <div class="preview-tags">
            <span v-if="form.category" class="tag">{{ CATEGORY_MAP[form.category] }}</span>
            <span class="tag">{{ CONDITION_MAP[form.condition] }}</span>
            <span class="tag">{{ TRADE_MODE_MAP[form.tradeMode] }}</span>
          </div>
          <div class="preview-meta">{{ CAMPUS_MAP[form.campus] || form.campus }}<span v-if="form.building"> · {{ form.building }}</span></div>
        </div>
        <div class="card">
          <h2 class="card-title">发布小贴士</h2>
          <ul class="tips">
            <li>标题写清「是什么 + 版本/型号 + 成色」，更容易被搜索到。</li>
            <li>如实说明瑕疵，可以减少沟通成本，也避免争议。</li>
            <li>优先在宿舍楼下或图书馆等公共区域交付。</li>
            <li>禁止发布违禁电器、管制物品、药品与虚拟账号。</li>
          </ul>
        </div>
      </aside>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { publishGoods } from '@/api/goods'
import { getMyGoodsDetail, updateMyGoods, uploadImage } from '@/api'
import { useUserStore } from '@/stores/user'
import {
  BUILDINGS,
  CAMPUSES,
  CATEGORIES,
  CAMPUS_MAP,
  CATEGORY_MAP,
  CONDITIONS,
  CONDITION_MAP,
  RENT_UNITS,
  RENT_UNIT_MAP,
  DEPOSIT_TIP,
  TRADE_MODES,
  TRADE_MODE_MAP
} from '@/utils/constants'
import { notify, notifyError } from '@/utils/ui'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const editId = computed(() => (typeof route.query.id === 'string' ? route.query.id : ''))
const isEdit = computed(() => !!editId.value)
const verified = computed(() => !!(userStore.userInfo && userStore.userInfo.realNameStatus === 'APPROVED'))

const form = reactive({
  title: '',
  category: '',
  condition: 'SLIGHT_WEAR',
  tradeMode: 'SELL',
  price: '',
  rent: '',
  rentUnit: 'DAY',
  deposit: '',
  exchangeFor: '',
  campus: 'HANGKONG',
  building: '',
  pickupPlace: '',
  tags: '',
  description: '',
  images: []
})
const submitting = ref(false)
const error = ref('')

const previewPrice = computed(() => {
  if (form.tradeMode === 'DONATE') return '免费赠送'
  if (form.tradeMode === 'EXCHANGE') return '以物换物'
  if (form.tradeMode === 'RENT') return `¥${form.rent || 0}/${RENT_UNIT_MAP[form.rentUnit] || '天'}`
  return `¥${form.price || 0}`
})

function resetForm() {
  error.value = ''
  if (isEdit.value) {
    fillForm(originalData.value)
  } else {
    Object.assign(form, {
      title: '', category: '', condition: 'SLIGHT_WEAR', tradeMode: 'SELL',
      price: '', rent: '', rentUnit: 'DAY', deposit: '', exchangeFor: '', campus: 'HANGKONG', building: '', pickupPlace: '',
      tags: '', description: '', images: []
    })
  }
}

const originalData = ref(null)

function fillForm(data) {
  if (!data) return
  originalData.value = JSON.parse(JSON.stringify(data))
  form.title = data.title || ''
  form.category = data.category || ''
  form.condition = data.condition || 'SLIGHT_WEAR'
  form.tradeMode = data.tradeMode || 'SELL'
  form.price = data.price ?? ''
  form.rent = data.rent ?? ''
  form.rentUnit = data.rentUnit || 'DAY'
  form.deposit = data.deposit ?? ''
  form.exchangeFor = data.exchangeFor || ''
  form.campus = data.campus || 'HANGKONG'
  form.building = data.building || ''
  form.pickupPlace = data.pickupPlace || ''
  form.tags = (data.tags || []).join(' ')
  form.description = data.description || ''
  form.images = Array.isArray(data.images) ? [...data.images] : []
}

async function loadEdit() {
  try {
    const data = await getMyGoodsDetail(editId.value)
    if (!data || !data.id) {
      notify('未找到要编辑的物品', 'warn')
      router.replace('/my-goods')
      return
    }
    fillForm(data)
  } catch (e) {
    notifyError(e, '物品信息加载失败')
  }
}

async function onPickImages(e) {
  const files = Array.from(e.target.files || [])
  e.target.value = ''
  if (!files.length) return
  const room = 5 - form.images.length
  if (files.length > room) notify(`最多上传 5 张，已截取前 ${room} 张`, 'warn')
  for (const file of files.slice(0, room)) {
    try {
      const res = await uploadImage(file)
      form.images.push(res.url)
    } catch (err) {
      notifyError(err, '图片上传失败')
    }
  }
}

function removeImage(i) {
  form.images.splice(i, 1)
}

function splitTags(text) {
  return text.split(/[\s,，]+/).map(x => x.trim()).filter(Boolean).slice(0, 10)
}

async function onSubmit() {
  error.value = ''
  if (!form.title || form.title.length < 2) { error.value = '标题至少 2 个字'; return }
  if (!form.category) { error.value = '请选择分类'; return }
  if (form.tradeMode === 'SELL' && !(Number(form.price) > 0)) { error.value = '请填写正确的售价'; return }
  if (form.tradeMode === 'RENT' && !(Number(form.rent) > 0)) { error.value = '请填写正确的租金'; return }
  if (form.tradeMode === 'RENT' && !form.rentUnit) { error.value = '请选择租金单位'; return }
  if (!form.pickupPlace) { error.value = '请填写自提地点'; return }
  if (form.pickupPlace.length > 50) { error.value = '自提地点不能超过 50 个字'; return }
  if (!form.description) { error.value = '请填写详细描述'; return }
  if (!form.images.length) { error.value = '请至少上传一张物品图片'; return }
  const tagList = splitTags(form.tags)
  if (tagList.some(t => t.length > 20)) { error.value = '单个标签不能超过 20 个字'; return }

  const payload = {
    title: form.title,
    category: form.category,
    condition: form.condition,
    tradeMode: form.tradeMode,
    price: form.tradeMode === 'SELL' ? Number(form.price) : 0,
    rent: form.tradeMode === 'RENT' ? Number(form.rent) : null,
    rentUnit: form.tradeMode === 'RENT' ? form.rentUnit : null,
    exchangeFor: form.tradeMode === 'EXCHANGE' ? form.exchangeFor : '',
    deposit: form.tradeMode === 'RENT' ? (Number(form.deposit) || 0) : 0,
    campus: form.campus,
    building: form.building,
    pickupPlace: form.pickupPlace,
    tags: splitTags(form.tags),
    description: form.description,
    images: [...form.images]
  }
  submitting.value = true
  try {
    if (isEdit.value) {
      await updateMyGoods(editId.value, payload)
      notify('已保存修改', 'success')
      router.push('/my-goods')
    } else {
      await publishGoods(payload)
      notify('发布成功，等待管理员审核', 'success')
      router.push('/my-goods')
    }
  } catch (e) {
    error.value = e.message || '发布失败，请稍后重试'
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  if (isEdit.value) {
    await loadEdit()
  }
})
</script>

<style scoped>
.warn-card { border-left: 4px solid var(--warn); background: var(--warn-light); }
.warn-card p { margin: 6px 0 12px; color: #666; }
.publish-layout { display: grid; grid-template-columns: minmax(0, 1fr) 300px; gap: 20px; align-items: start; }
.publish-side { display: flex; flex-direction: column; gap: 16px; position: sticky; top: 76px; }
.publish-form .card-title { font-size: 16px; margin: 20px 0 12px; padding-bottom: 6px; border-bottom: 1px solid #f0f0f0; }
.publish-form .card-title:first-child { margin-top: 0; }
.counter { text-align: right; font-size: 12px; color: #999; margin-top: 4px; }
.trade-modes { display: flex; gap: 8px; flex-wrap: wrap; margin-bottom: 14px; }
.mode-btn { flex: 1; min-width: 90px; padding: 10px 8px; border: 1px solid var(--border); border-radius: 6px; background: #fff; cursor: pointer; font-size: 14px; color: #444; }
.mode-btn.active { border-color: var(--primary-text); background: var(--primary-light, #fff3c4); color: var(--primary-text); font-weight: 600; }
.hint-box { background: var(--primary-light, #fff3c4); color: #6b5a2e; border-radius: 6px; padding: 10px 12px; font-size: 13px; margin-bottom: 14px; }
.form-error { color: var(--danger); font-size: 13px; margin: 12px 0 8px; }
.preview-card { padding: 14px; }
.preview-img { height: 150px; background: #f9f2de; border-radius: 8px; display: flex; align-items: center; justify-content: center; color: #aaa; overflow: hidden; }
.preview-img img { width: 100%; height: 100%; object-fit: cover; }
.preview-title { font-weight: 600; margin: 10px 0 4px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.preview-price { color: #e4393c; font-weight: 700; font-size: 20px; }
.preview-tags { display: flex; gap: 6px; flex-wrap: wrap; margin: 8px 0; }
.preview-deposit { font-size: 11px; color: #9a8a62; margin-bottom: 6px; }
.preview-meta { font-size: 12px; color: #777; }
.tips { margin: 0; padding-left: 18px; color: #555; line-height: 2; font-size: 13px; }
@media (max-width: 860px) {
  .publish-layout { grid-template-columns: 1fr; }
  .publish-side { position: static; }
}
</style>

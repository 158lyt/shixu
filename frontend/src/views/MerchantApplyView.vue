<template>
  <div class="merchant-apply-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">服务商入驻</h1>
      </div>
    </div>

    <div v-if="loading" class="card empty">正在加载入驻信息…</div>

    <!-- 审核中 -->
    <div v-else-if="profile && profile.status === 'PENDING'" class="card status-card">
      <div class="status-icon">⏳</div>
      <h2>入驻申请审核中</h2>
      <p>你提交的「{{ profile.name }}」入驻申请正在等待平台审核，审核结果会通过站内消息通知你。</p>
      <div class="info-grid">
        <div class="info-row"><span>服务商名称</span><b>{{ profile.name }}</b></div>
        <div class="info-row"><span>服务范围</span><b>{{ profile.serviceScope || '-' }}</b></div>
        <div class="info-row"><span>所在校区</span><b>{{ CAMPUS_MAP[profile.campus] || profile.campus || '-' }}</b></div>
        <div class="info-row"><span>联系方式</span><b>{{ profile.contact || '-' }}</b></div>
        <div class="info-row"><span>申请时间</span><b>{{ profile.createdAt || '-' }}</b></div>
      </div>
      <div class="status-actions">
        <router-link to="/services" class="btn btn-ghost">浏览校园服务</router-link>
        <button class="btn btn-plain" @click="load">刷新审核状态</button>
      </div>
    </div>

    <!-- 未通过 -->
    <div v-else-if="profile && profile.status === 'REJECTED'" class="card status-card">
      <div class="status-icon">❌</div>
      <h2>入驻申请未通过</h2>
      <p>很抱歉，你的入驻申请未通过审核，请根据原因修改后重新提交。</p>
      <div class="reject-reason">驳回原因：{{ profile.adminRemark || '暂未说明' }}</div>
      <div class="status-actions">
        <button class="btn" @click="startReapply">修改并重新提交</button>
      </div>
    </div>

    <!-- 停业整顿 -->
    <div v-else-if="profile && profile.status === 'SUSPENDED'" class="card status-card">
      <div class="status-icon">⛔</div>
      <h2>店铺停业整顿中</h2>
      <p>你的服务商账号已被平台停业整顿，整顿期间服务项目对学生不可见，暂不能接单。</p>
      <div class="reject-reason">整顿说明：{{ profile.adminRemark || '暂未说明' }}</div>
      <div class="status-actions">
        <button class="btn btn-plain" @click="load">刷新状态</button>
      </div>
    </div>

    <!-- 已通过 -->
    <div v-else-if="profile && profile.status === 'APPROVED'" class="card status-card">
      <div class="status-icon">✅</div>
      <h2>已通过入驻审核</h2>
      <p>恭喜！你的服务商身份已生效，现在可以上架服务项目、处理学生预约。</p>
      <div class="info-grid">
        <div class="info-row"><span>服务商名称</span><b>{{ profile.name }}</b></div>
        <div class="info-row"><span>服务范围</span><b>{{ profile.serviceScope || '-' }}</b></div>
        <div class="info-row"><span>所在校区</span><b>{{ CAMPUS_MAP[profile.campus] || profile.campus || '-' }}</b></div>
        <div class="info-row"><span>联系方式</span><b>{{ profile.contact || '-' }}</b></div>
      </div>
      <div class="status-actions">
        <router-link to="/merchant/services" class="btn">进入服务管理</router-link>
        <router-link to="/merchant/appoints" class="btn btn-ghost">预约处理</router-link>
      </div>
    </div>

    <!-- 申请表单 -->
    <div v-else class="card apply-card">
      <h2 class="section-title">填写入驻信息</h2>
      <div class="form-item">
        <label>服务商名称<span class="req">*</span></label>
        <input v-model.trim="form.name" maxlength="20" placeholder="例如：拾序搬运队" />
      </div>
      <div class="form-row">
        <div class="form-item">
          <label>联系方式<span class="req">*</span></label>
          <input v-model.trim="form.contact" placeholder="手机号或微信号" />
        </div>
        <div class="form-item">
          <label>服务范围<span class="req">*</span></label>
          <select v-model="form.serviceScope">
            <option value="" disabled>请选择服务范围</option>
            <option v-for="s in scopes" :key="s" :value="s">{{ s }}</option>
          </select>
        </div>
      </div>
      <div class="form-item">
        <label>所在校区<span class="req">*</span></label>
        <select v-model="form.campus">
          <option v-for="c in CAMPUSES" :key="c.value" :value="c.value">{{ c.label }}</option>
        </select>
      </div>
      <div class="form-item">
        <label>资质证明<span class="req">*</span></label>
        <div class="upload-box">
          <img v-if="form.licenseImage" :src="form.licenseImage" alt="资质证明" class="qualification-img" />
          <div class="upload-tip">
            <input ref="fileInput" type="file" accept="image/*" class="hidden-file" @change="onFile" />
            <button class="btn btn-sm btn-plain" @click="fileInput && fileInput.click()">{{ form.licenseImage ? '重新上传' : '上传资质图片' }}</button>
            <span>营业执照、学生证或相关证明，JPG/PNG 且不超过 5MB</span>
          </div>
        </div>
      </div>
      <div class="form-item">
        <label>服务介绍</label>
        <textarea v-model.trim="form.description" rows="3" placeholder="简单介绍你的服务内容与优势"></textarea>
      </div>
      <p v-if="error" class="form-error">{{ error }}</p>
      <div class="form-actions">
        <button class="btn" :disabled="submitting" @click="submit">{{ submitting ? '提交中…' : '提交入驻申请' }}</button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { applyMerchant, getMerchantProfile, uploadImage } from '@/api'
import { useUserStore } from '@/stores/user'
import { CAMPUSES, CAMPUS_MAP } from '@/utils/constants'
import { notify, notifyError } from '@/utils/ui'

const userStore = useUserStore()

const scopes = ['搬运服务', '衣物清洗', '旧物回收', '设备维修', '其他']
const profile = ref(null)
const loading = ref(false)
const submitting = ref(false)
const error = ref('')
const fileInput = ref(null)
const form = reactive({ name: '', contact: '', serviceScope: '', licenseImage: '', description: '', campus: 'HANGKONG' })

async function load() {
  loading.value = true
  try {
    profile.value = await getMerchantProfile()
  } catch (e) {
    notifyError(e, '入驻信息加载失败')
  } finally {
    loading.value = false
  }
}

function startReapply() {
  profile.value = null
  error.value = ''
}

async function onFile(e) {
  const file = e.target.files && e.target.files[0]
  if (!file) return
  try {
    const res = await uploadImage(file)
    form.licenseImage = res.url
  } catch (err) {
    notifyError(err, '资质上传失败')
  } finally {
    if (e.target) e.target.value = ''
  }
}

async function submit() {
  error.value = ''
  if (!form.name) { error.value = '请填写服务商名称'; return }
  if (!form.contact) { error.value = '请填写联系方式'; return }
  if (!form.serviceScope) { error.value = '请选择服务范围'; return }
  if (!form.campus) { error.value = '请选择所在校区'; return }
  if (!form.licenseImage) { error.value = '请上传资质证明'; return }
  submitting.value = true
  try {
    await applyMerchant({ name: form.name, contact: form.contact, serviceScope: form.serviceScope, licenseImage: form.licenseImage, description: form.description, campus: form.campus })
    notify('入驻申请已提交，等待平台审核', 'success')
    await load()
    await userStore.loadProfile()
  } catch (e) {
    error.value = e.message || '提交失败'
  } finally {
    submitting.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.status-card { padding: 32px 24px; text-align: center; }
.status-icon { font-size: 40px; margin-bottom: 10px; }
.status-card h2 { font-size: 20px; margin: 0 0 10px; }
.status-card p { color: #666; font-size: 14px; line-height: 1.7; margin: 0 auto 18px; max-width: 520px; }
.reject-reason { background: #fff4f4; color: #c13; padding: 10px 14px; border-radius: 8px; font-size: 13px; margin-bottom: 16px; }
.info-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(200px, 1fr)); gap: 10px; margin-bottom: 18px; text-align: left; }
.info-row { display: flex; flex-direction: column; gap: 4px; padding: 10px; background: #f8fafa; border-radius: 8px; font-size: 13px; }
.info-row span { color: #888; font-size: 12px; }
.status-actions { display: flex; justify-content: center; gap: 10px; flex-wrap: wrap; }
.apply-card { padding: 20px; width: 100%; max-width: 640px; margin: 0 auto; box-sizing: border-box; }
.section-title { font-size: 16px; margin: 0 0 16px; }
.upload-box { display: flex; gap: 14px; align-items: center; }
.qualification-img { width: 110px; height: 110px; object-fit: cover; border-radius: 8px; border: 1px solid #f0e6cc; }
.upload-tip { display: flex; flex-direction: column; gap: 6px; font-size: 12px; color: #888; }
.hidden-file { display: none; }
.form-error { color: var(--danger); font-size: 13px; margin: 8px 0 6px; }
</style>

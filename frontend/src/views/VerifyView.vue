<template>
  <div class="verify-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">实名认证</h1>
      </div>
    </div>

    <div class="card status-banner" :class="`b-${status.toLowerCase()}`">
      <div v-if="status === 'APPROVED'">
        <b>已通过实名认证</b>
        <p>姓名：{{ profile.realName || '—' }}　学号：{{ profile.studentNo || '—' }}　学院：{{ profile.college || '—' }}</p>
        <p class="hint">认证信息仅用于平台核验，不会公开展示完整学号与联系方式。</p>
      </div>
      <div v-else-if="status === 'PENDING'">
        <b>认证资料审核中</b>
        <p>已提交资料，请等待管理员审核。审核结果将通过站内消息通知你。</p>
        <p v-if="profile.realNameRejectReason" class="hint">备注：{{ profile.realNameRejectReason }}</p>
      </div>
      <div v-else-if="status === 'REJECTED'">
        <b>认证未通过</b>
        <p>原因：{{ profile.realNameRejectReason || '资料不完整或信息不一致，请核对后重新提交。' }}</p>
      </div>
      <div v-else>
        <b>尚未认证</b>
        <p>提交真实姓名、学号、学院与校区，管理员审核通过后即可展示认证标识。</p>
      </div>
    </div>

    <div v-if="status !== 'APPROVED' && status !== 'PENDING'" class="card">
      <h2 class="card-title">填写认证信息</h2>
      <form @submit.prevent="onSubmit">
        <div class="form-row">
          <div class="form-item">
            <label>真实姓名<span class="req">*</span></label>
            <input v-model.trim="form.realName" placeholder="请输入真实姓名" maxlength="20" />
          </div>
          <div class="form-item">
            <label>学号<span class="req">*</span></label>
            <input v-model.trim="form.studentNo" placeholder="请输入学号" maxlength="20" />
          </div>
        </div>
        <div class="form-row">
          <div class="form-item">
            <label>学院<span class="req">*</span></label>
            <select v-model="form.college">
              <option value="" disabled>请选择学院</option>
              <option v-for="c in COLLEGES" :key="c" :value="c">{{ c }}</option>
            </select>
          </div>
          <div class="form-item">
            <label>所属校区<span class="req">*</span></label>
            <select v-model="form.campus">
              <option value="" disabled>请选择校区</option>
              <option v-for="c in CAMPUSES" :key="c.value" :value="c.value">{{ c.label }}</option>
            </select>
          </div>
        </div>
        <div class="form-row">
          <div class="form-item">
            <label>宿舍楼 / 常驻地点<span class="req">*</span></label>
            <select v-model="form.building">
              <option value="" disabled>请选择宿舍楼 / 常驻地点</option>
              <option v-for="b in BUILDINGS" :key="b" :value="b">{{ b }}</option>
            </select>
          </div>
          <div class="form-item">
            <label>联系方式（可选）</label>
            <input v-model.trim="form.contact" placeholder="手机号 / 微信等" maxlength="30" />
          </div>
        </div>
        <p v-if="error" class="form-error">{{ error }}</p>
        <div class="form-actions">
          <button type="button" class="btn btn-plain" @click="reload">重置</button>
          <button class="btn" :disabled="loading">{{ loading ? '提交中…' : '提交认证' }}</button>
        </div>
      </form>
    </div>

    <div class="card">
      <h2 class="card-title">认证说明</h2>
      <ul class="tips">
        <li>同一学号只能绑定一个账号；审核通过后不可自行修改，如需变更请联系管理员。</li>
        <li>认证通过后会在物品详情与个人主页展示「已实名」标识。</li>
        <li>未认证用户仍可浏览、收藏，但发布闲置、预约与评价前需完成认证。</li>
      </ul>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { getProfile, submitVerify } from '@/api'
import { useUserStore } from '@/stores/user'
import { BUILDINGS, CAMPUSES, COLLEGES } from '@/utils/constants'
import { notify, notifyError } from '@/utils/ui'

const route = useRoute()
const userStore = useUserStore()

const profile = ref({})
const loading = ref(false)
const error = ref('')

const form = reactive({ realName: '', studentNo: '', college: '', campus: 'HANGKONG', building: '', contact: '' })

const status = computed(() => {
  const p = profile.value
  const raw = String((p && p.realNameStatus) || 'NONE').toUpperCase()
  return raw === 'NONE' ? 'none' : raw
})

async function reload() {
  error.value = ''
  try {
    const p = await getProfile()
    profile.value = p || {}
    form.realName = p.realName || ''
    form.studentNo = p.studentNo || ''
    form.college = p.college || ''
    form.campus = p.campus || 'HANGKONG'
    form.building = p.building || ''
    form.contact = p.contact || ''
  } catch (e) {
    notifyError(e, '资料加载失败')
  }
}

async function onSubmit() {
  error.value = ''
  if (!form.realName) { error.value = '请填写真实姓名'; return }
  if (!/^\d{6,20}$/.test(form.studentNo)) { error.value = '学号格式不正确（6-20 位数字）'; return }
  if (!form.college) { error.value = '请选择学院'; return }
  if (!form.campus) { error.value = '请选择校区'; return }
  if (!form.building) { error.value = '请选择宿舍楼 / 常驻地点'; return }
  loading.value = true
  try {
    await submitVerify({ ...form })
    notify('已提交，等待管理员审核', 'success')
    await reload()
    if (userStore.token) userStore.loadProfile().catch(() => {})
  } catch (e) {
    notifyError(e)
  } finally {
    loading.value = false
  }
}

onMounted(reload)
</script>

<style scoped>
.status-banner { border-left: 4px solid var(--muted); }
.status-banner.b-approved { border-left-color: var(--success); background: var(--success-light); }
.status-banner.b-pending { border-left-color: var(--warn); background: var(--warn-light); }
.status-banner.b-rejected { border-left-color: var(--danger); background: var(--danger-light); }
.status-banner p { margin: 6px 0 0; }
.form-error { color: var(--danger); font-size: 13px; margin: 0 0 8px; }
.tips { margin: 0; padding-left: 18px; color: #555; line-height: 2; }
</style>

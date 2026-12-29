<template>
  <div class="profile-page">
    <div class="profile-head card">
      <div class="avatar-box">
        <img v-if="profile.avatar" :src="profile.avatar" alt="头像" />
        <span v-else>{{ (profile.nickname || '拾').slice(0, 1) }}</span>
        <label class="avatar-edit" title="更换头像">
          换头像<input type="file" accept="image/jpeg,image/png" hidden @change="onPickAvatar" />
        </label>
      </div>
      <div class="profile-main">
        <h1>{{ profile.nickname || '同学' }}</h1>
        <div class="profile-tags">
          <span class="tag" :class="verifyClass">{{ VERIFY_STATUS[verifyStatus] || '未认证' }}</span>
          <span class="tag">信用分 {{ profile.creditScore ?? 100 }}</span>
          <span class="tag">{{ ROLE_MAP[profile.role] || '学生' }}</span>
          <span class="tag">{{ CAMPUS_MAP[profile.campus] || profile.campus || '—' }}</span>
        </div>
        <p class="profile-sub">{{ profile.bio || '还没有填写个人简介，介绍一下自己吧。' }}</p>
        <div class="profile-actions">
          <router-link to="/verify" class="btn btn-sm btn-ghost">实名认证</router-link>
          <router-link to="/my-reports" class="btn btn-sm btn-plain">我的举报</router-link>
          <router-link to="/my-goods" class="btn btn-sm btn-plain">我的发布</router-link>
          <button class="btn btn-sm btn-plain" @click="logout">退出登录</button>
        </div>
      </div>
      <div class="profile-stats">
        <div><b>{{ stats.goods }}</b><span>发布物品</span></div>
        <div><b>{{ stats.orders }}</b><span>预约订单</span></div>
        <div><b>{{ stats.collects }}</b><span>收藏</span></div>
        <div><b>{{ stats.reports }}</b><span>我的举报</span></div>
      </div>
    </div>

    <div class="card received-card">
      <h2 class="card-title">我收到的评价</h2>
      <div v-if="!received.length" class="hint">还没有收到评价。</div>
      <div v-for="r in received" :key="r.id" class="received-item">
        <div class="received-head">
          <span class="tag">⭐ {{ r.score }} 分</span>
          <b>{{ r.reviewerName || r.fromNickname || '同学' }}</b>
          <span class="hint">{{ r.goodsTitle || r.serviceName || '' }}</span>
          <span class="received-time">{{ r.createdAt }}</span>
        </div>
        <p class="received-content">{{ r.content }}</p>
        <p v-if="r.reply" class="received-reply">回复：{{ r.reply }}</p>
      </div>
    </div>

    <div class="profile-body">
      <form class="card" @submit.prevent="saveProfile">
        <h2 class="card-title">基本资料</h2>
        <div class="form-row">
          <div class="form-item">
            <label>昵称<span class="req">*</span></label>
            <input v-model.trim="form.nickname" maxlength="20" />
          </div>
          <div class="form-item">
            <label>手机号</label>
            <input :value="profile.phone" disabled />
          </div>
        </div>
        <div class="form-row">
          <div class="form-item">
            <label>邮箱</label>
            <input v-model.trim="form.email" placeholder="用于接收通知" />
          </div>
          <div class="form-item">
            <label>联系方式</label>
            <input v-model.trim="form.contact" placeholder="微信 / QQ / 手机，仅按隐私设置展示" />
          </div>
        </div>
        <div class="form-item">
          <label>个人简介</label>
          <textarea v-model.trim="form.bio" rows="3" maxlength="100" placeholder="例如：计科大三，喜欢整理旧书，周末常在图书馆"></textarea>
        </div>
        <div class="form-item">
          <label>常驻楼栋（航空港校区）</label>
          <select v-model="form.building">
            <option value="">不填写</option>
            <option v-for="b in BUILDINGS" :key="b" :value="b">{{ b }}</option>
          </select>
        </div>
        <p v-if="saveError" class="form-error">{{ saveError }}</p>
        <div class="form-actions">
          <button class="btn" :disabled="saving">{{ saving ? '保存中…' : '保存资料' }}</button>
        </div>
      </form>

      <div class="card">
        <h2 class="card-title">隐私设置</h2>
        <p class="hint">控制他人查看你主页与物品详情时可见的信息。</p>
        <div class="privacy-list">
          <label v-for="p in PRIVACY_OPTIONS" :key="p.key" class="privacy-row">
            <span>
              <b>{{ p.label }}</b>
              <small>{{ p.desc }}</small>
            </span>
            <input type="checkbox" v-model="privacy[p.key]" @change="savePrivacy" />
          </label>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { getAppoints, getCollects, getMyGoods, getMyReceivedEvaluates, getMyReports, getProfile, updateProfile, uploadImage } from '@/api'
import { useUserStore } from '@/stores/user'
import { BUILDINGS, CAMPUS_MAP, ROLE_MAP, VERIFY_STATUS } from '@/utils/constants'
import { notify, notifyError } from '@/utils/ui'

const router = useRouter()
const userStore = useUserStore()

const PRIVACY_OPTIONS = [
  { key: 'showBuilding', label: '展示常驻楼栋', desc: '在物品详情中展示宿舍楼栋，方便就近取件' },
  { key: 'showContact', label: '展示联系方式', desc: '在联系人信息中展示微信 / QQ 等联系方式' }
]

const profile = ref({})
const form = reactive({ nickname: '', email: '', contact: '', bio: '', building: '' })
const privacy = reactive({ showBuilding: true, showContact: true })
const saving = ref(false)
const saveError = ref('')
const stats = reactive({ goods: 0, orders: 0, collects: 0, reports: 0 })
const received = ref([])

const verifyStatus = computed(() => {
  const p = profile.value
  if (p.realNameStatus) return p.realNameStatus
  return p.verified ? 'APPROVED' : 'NONE'
})
const verifyClass = computed(() => {
  const s = verifyStatus.value
  if (s === 'APPROVED') return 's-approved'
  if (s === 'PENDING') return 's-pending'
  if (s === 'REJECTED') return 's-rejected'
  return ''
})

async function loadProfile() {
  try {
    const p = await getProfile()
    profile.value = p || {}
    form.nickname = p.nickname || ''
    form.email = p.email || ''
    form.contact = p.contact || ''
    form.bio = p.bio || ''
    form.building = p.building || ''
    const pv = p.privacy || {}
    privacy.showBuilding = pv.showBuilding ?? true
    privacy.showContact = pv.showContact ?? true
  } catch (e) {
    notifyError(e, '资料加载失败')
  }
}

async function loadStats() {
  try {
    const [goods, appoints, collects, reports] = await Promise.all([
      getMyGoods(), getAppoints(), getCollects(), getMyReports()
    ])
    stats.goods = goods.length || 0
    stats.orders = (appoints || []).length
    stats.collects = (collects || []).length
    stats.reports = (reports || []).length
  } catch (e) { /* 忽略统计失败 */ }
}

async function loadReceived() {
  try {
    received.value = (await getMyReceivedEvaluates()) || []
  } catch (e) { /* 忽略 */ }
}

async function onPickAvatar(e) {
  const file = e.target.files && e.target.files[0]
  e.target.value = ''
  if (!file) return
  try {
    const res = await uploadImage(file)
    await updateProfile({ avatar: res.url })
    notify('头像已更新', 'success')
    await Promise.all([loadProfile(), userStore.loadProfile()])
  } catch (err) {
    notifyError(err, '头像更新失败')
  }
}

async function saveProfile() {
  saveError.value = ''
  if (!form.nickname) { saveError.value = '昵称不能为空'; return }
  if (form.email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email)) { saveError.value = '邮箱格式不正确'; return }
  saving.value = true
  try {
    await updateProfile({ ...form })
    notify('资料已保存', 'success')
    await Promise.all([loadProfile(), userStore.loadProfile()])
  } catch (e) {
    saveError.value = e.message || '保存失败'
  } finally {
    saving.value = false
  }
}

async function savePrivacy() {
  try {
    await updateProfile({ privacy: { ...privacy } })
    notify('隐私设置已更新', 'success')
  } catch (e) {
    notifyError(e, '隐私设置更新失败')
  }
}

async function logout() {
  await userStore.logout()
  notify('已退出登录')
  router.push('/goods')
}

onMounted(() => {
  loadProfile()
  loadStats()
  loadReceived()
})
</script>

<style scoped>
.profile-head { display: flex; gap: 20px; align-items: center; padding: 22px; flex-wrap: wrap; }
.avatar-box { position: relative; width: 84px; height: 84px; flex-shrink: 0; }
.avatar-box > img, .avatar-box > span { width: 84px; height: 84px; border-radius: 50%; object-fit: cover; background: var(--primary); color: var(--primary-ink); display: flex; align-items: center; justify-content: center; font-size: 32px; font-weight: 700; }
.avatar-edit { position: absolute; bottom: -4px; left: 50%; transform: translateX(-50%); background: #fff; border: 1px solid var(--border); border-radius: 10px; font-size: 11px; padding: 2px 8px; cursor: pointer; white-space: nowrap; }
.profile-main { flex: 1; min-width: 220px; }
.profile-main h1 { margin: 0 0 8px; font-size: 22px; }
.profile-tags { display: flex; gap: 6px; flex-wrap: wrap; }
.profile-sub { color: #666; font-size: 13px; margin: 8px 0; }
.profile-actions { display: flex; gap: 8px; flex-wrap: wrap; }
.profile-stats { display: grid; grid-template-columns: repeat(2, 80px); gap: 12px; text-align: center; }
.profile-stats b { display: block; font-size: 20px; color: var(--primary-text); }
.profile-stats span { font-size: 12px; color: #888; }
.profile-body { display: grid; grid-template-columns: minmax(0, 1.2fr) minmax(0, 1fr); gap: 20px; margin-top: 20px; align-items: start; }
.form-error { color: var(--danger); font-size: 13px; margin: 0 0 8px; }
.privacy-list { display: flex; flex-direction: column; gap: 4px; }
.privacy-row { display: flex; justify-content: space-between; align-items: center; gap: 16px; padding: 12px 0; border-bottom: 1px dashed #eee; cursor: pointer; }
.privacy-row:last-child { border-bottom: none; }
.privacy-row b { display: block; font-size: 14px; font-weight: 600; }
.privacy-row small { color: #888; font-size: 12px; }
.privacy-row input { width: 18px; height: 18px; flex-shrink: 0; accent-color: var(--primary-text); }
.received-card { margin-top: 20px; }
.received-item { padding: 12px 0; border-bottom: 1px dashed #eee; }
.received-item:last-child { border-bottom: none; }
.received-head { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.received-time { margin-left: auto; font-size: 12px; color: #999; }
.received-content { margin: 6px 0 0; font-size: 14px; color: #444; line-height: 1.7; }
.received-reply { margin: 6px 0 0; font-size: 13px; color: #8c7c50; }
@media (max-width: 860px) {
  .profile-body { grid-template-columns: 1fr; }
  .profile-stats { width: 100%; grid-template-columns: repeat(4, 1fr); }
}
</style>

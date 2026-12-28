<template>
  <div class="auth-wrap">
    <div class="auth-shell">
      <aside class="auth-promo">
        <div class="promo-deco" aria-hidden="true">
          <span class="pd p1">📚</span>
          <span class="pd p2">🎧</span>
          <span class="pd p3">🚲</span>
          <span class="pd p4">🎒</span>
        </div>
        <div class="promo-brand"><span class="promo-logo">拾</span>拾序</div>
        <h2>校园闲置<br />一搜就到</h2>
        <p>把用不上的好物，交给刚好需要的同学。</p>
        <ul class="promo-points">
          <li>💛 当面交易更安心</li>
          <li>📍 校区楼栋就近自提</li>
          <li>🎓 校园学生专属流转</li>
        </ul>
        <div class="promo-quote">“闲置不闲，流转有序。”</div>
      </aside>
      <div class="auth-card">
        <h1 class="auth-title">欢迎回到拾序</h1>
        <form @submit.prevent="onSubmit">
          <div class="form-item">
            <label>手机号 / 邮箱</label>
            <input v-model.trim="form.account" placeholder="请输入手机号或邮箱" autocomplete="username" />
          </div>
          <div class="form-item">
            <label>密码</label>
            <div class="pwd-row">
              <input v-model="form.password" :type="showPwd ? 'text' : 'password'" placeholder="请输入密码" autocomplete="current-password" />
              <button type="button" class="pwd-toggle" @click="showPwd = !showPwd">{{ showPwd ? '隐藏' : '显示' }}</button>
            </div>
          </div>
          <p v-if="error" class="form-error">{{ error }}</p>
          <button class="btn btn-block" :disabled="loading">{{ loading ? '登录中…' : '登录' }}</button>
        </form>

        <div v-if="USE_MOCK" class="demo-box">
          <div>演示账号（密码均为 <b>123456</b>）：<br />学生 <b>13800000001</b> ｜ 服务商 <b>13800000002</b> ｜ 管理员 <b>13800000099</b></div>
          <div class="demo-actions">
            <button type="button" class="btn btn-ghost btn-sm" @click="fillDemo('13800000001')">学生</button>
            <button type="button" class="btn btn-ghost btn-sm" @click="fillDemo('13800000002')">服务商</button>
            <button type="button" class="btn btn-ghost btn-sm" @click="fillDemo('13800000099')">管理员</button>
          </div>
        </div>

        <div class="auth-foot">还没有账号？<router-link to="/register">立即注册</router-link></div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { USE_MOCK } from '@/api'
import { notify } from '@/utils/ui'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const form = reactive({ account: '', password: '' })
const showPwd = ref(false)
const loading = ref(false)
const error = ref('')

function fillDemo(phone) {
  form.account = phone
  form.password = '123456'
  error.value = ''
}

async function onSubmit() {
  error.value = ''
  if (!form.account) { error.value = '请输入手机号或邮箱'; return }
  if (!form.password) { error.value = '请输入密码'; return }
  loading.value = true
  try {
    await userStore.login({ account: form.account, password: form.password })
    notify('登录成功', 'success')
    const redirect = route.query.redirect
    if (typeof redirect === 'string' && redirect) {
      router.push(redirect)
    } else if (userStore.role === 'ADMIN') {
      router.push('/admin')
    } else if (userStore.role === 'MERCHANT') {
      router.push('/goods')
    } else {
      router.push('/goods')
    }
  } catch (e) {
    error.value = e.message || '登录失败，请检查账号或密码'
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.auth-wrap { display: flex; justify-content: center; padding: 36px 0; }
.auth-shell {
  width: 100%;
  max-width: 880px;
  display: grid;
  grid-template-columns: 1.05fr 1fr;
  background: #fff;
  border-radius: 26px;
  overflow: hidden;
  border: 1px solid #f3e7c9;
  box-shadow: 0 20px 50px rgba(196, 150, 20, .18);
}
.auth-promo {
  position: relative;
  overflow: hidden;
  padding: 36px 32px;
  background: linear-gradient(140deg, #ffe45c 0%, #ffd400 50%, #ffb800 100%);
  color: #231a00;
  display: flex;
  flex-direction: column;
  justify-content: center;
}
.auth-promo::before {
  content: '';
  position: absolute;
  inset: 0;
  background-image: repeating-linear-gradient(115deg, rgba(255, 255, 255, .22) 0 14px, transparent 14px 36px);
  opacity: .55;
  pointer-events: none;
}
.promo-brand { display: flex; align-items: center; gap: 8px; font-size: 22px; font-weight: 900; position: relative; z-index: 2; }
.promo-logo {
  width: 36px;
  height: 36px;
  border-radius: 12px;
  background: #231a00;
  color: #ffd400;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 20px;
  transform: rotate(-4deg);
}
.auth-promo h2 { position: relative; z-index: 2; font-size: 36px; font-weight: 900; line-height: 1.2; margin: 22px 0 10px; letter-spacing: 1px; }
.auth-promo p { position: relative; z-index: 2; margin: 0 0 18px; color: #5b4700; font-weight: 600; }
.promo-points { position: relative; z-index: 2; list-style: none; margin: 0 0 22px; padding: 0; display: flex; flex-direction: column; gap: 8px; }
.promo-points li {
  background: rgba(255, 255, 255, .68);
  border: 1px solid rgba(255, 255, 255, .7);
  border-radius: 999px;
  padding: 6px 14px;
  font-size: 13px;
  font-weight: 700;
  color: #5b4700;
  width: fit-content;
}
.promo-quote { position: relative; z-index: 2; font-size: 13px; color: #7a5c00; font-weight: 700; }
.promo-deco { position: absolute; inset: 0; z-index: 1; pointer-events: none; }
.pd { position: absolute; font-size: 38px; filter: drop-shadow(0 6px 10px rgba(120, 85, 0, .2)); animation: floaty 4s ease-in-out infinite; }
.p1 { right: 18px; top: 18px; }
.p2 { right: 42px; bottom: 82px; animation-delay: .8s; }
.p3 { right: 90px; top: 60px; animation-delay: 1.5s; font-size: 30px; }
.p4 { right: 20px; bottom: 18px; animation-delay: .4s; font-size: 30px; }
@keyframes floaty { 0%, 100% { transform: translateY(0) rotate(-5deg); } 50% { transform: translateY(-9px) rotate(5deg); } }
.auth-card { padding: 34px 32px; }
.auth-title { font-size: 23px; margin: 0 0 6px; text-align: center; font-weight: 900; }
.pwd-row { position: relative; }
.pwd-row input { padding-right: 54px; }
.pwd-toggle { position: absolute; right: 8px; top: 50%; transform: translateY(-50%); border: none; background: none; color: var(--primary-text); cursor: pointer; font-size: 12px; font-weight: 600; }
.form-error { color: var(--danger); font-size: 13px; margin: 0 0 10px; }
.demo-box {
  margin-top: 16px;
  padding: 10px 12px;
  background: #fff9e5;
  border: 1px dashed #f0d060;
  border-radius: 12px;
  font-size: 12px;
  color: #6b5a2e;
  line-height: 1.8;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  flex-wrap: wrap;
}
.demo-actions { display: flex; gap: 6px; flex-wrap: wrap; }
.auth-foot { text-align: center; margin-top: 16px; font-size: 13px; color: #8c7c50; }
.auth-foot a { color: var(--primary-text); font-weight: 700; }
@media (max-width: 760px) {
  .auth-wrap { padding: 16px 0; }
  .auth-shell { grid-template-columns: 1fr; border-radius: 20px; }
  .auth-promo { padding: 22px; }
  .auth-promo h2 { font-size: 26px; margin: 12px 0 6px; }
  .promo-points { flex-direction: row; flex-wrap: wrap; margin-bottom: 10px; }
  .promo-quote, .promo-deco { display: none; }
  .auth-card { padding: 24px 20px; }
}
</style>

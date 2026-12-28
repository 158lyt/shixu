<template>
  <div class="auth-wrap">
    <div class="auth-card card">
      <h1 class="auth-title">注册拾序账号</h1>
      <form @submit.prevent="onSubmit">
        <div class="form-item">
          <label>昵称<span class="req">*</span></label>
          <input v-model.trim="form.nickname" placeholder="例如：张同学" maxlength="20" />
        </div>
        <div class="form-item">
          <label>手机号<span class="req">*</span></label>
          <input v-model.trim="form.phone" placeholder="请输入 11 位手机号" maxlength="11" inputmode="numeric" />
        </div>
        <div class="form-item">
          <label>邮箱</label>
          <input v-model.trim="form.email" placeholder="选填" />
        </div>
        <div class="form-row">
          <div class="form-item">
            <label>密码<span class="req">*</span></label>
            <input v-model="form.password" type="password" placeholder="至少 6 位" autocomplete="new-password" />
          </div>
          <div class="form-item">
            <label>确认密码<span class="req">*</span></label>
            <input v-model="form.confirm" type="password" placeholder="再次输入密码" autocomplete="new-password" />
          </div>
        </div>
        <label class="agree-row">
          <input v-model="form.agree" type="checkbox" />
          <span>我已阅读并同意《拾序用户协议》与《隐私说明》，承诺发布真实信息、不发布违禁物品</span>
        </label>
        <p v-if="error" class="form-error">{{ error }}</p>
        <button class="btn btn-block" :disabled="loading">{{ loading ? '提交中…' : '注册' }}</button>
      </form>
      <div class="auth-foot">已有账号？<router-link to="/login">去登录</router-link></div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { register } from '@/api/user'
import { notify } from '@/utils/ui'

const router = useRouter()
const form = reactive({ nickname: '', phone: '', email: '', password: '', confirm: '', agree: false })
const loading = ref(false)
const error = ref('')

async function onSubmit() {
  error.value = ''
  if (!form.nickname) { error.value = '请填写昵称'; return }
  if (!/^1[3-9]\d{9}$/.test(form.phone)) { error.value = '请输入正确的 11 位手机号'; return }
  if (form.email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email)) { error.value = '邮箱格式不正确'; return }
  if (form.password.length < 6) { error.value = '密码至少 6 位'; return }
  if (form.password !== form.confirm) { error.value = '两次输入的密码不一致'; return }
  if (!form.agree) { error.value = '请先阅读并同意用户协议'; return }
  loading.value = true
  try {
    await register({ nickname: form.nickname, phone: form.phone, email: form.email, password: form.password })
    notify('注册成功，请登录', 'success')
    router.push('/login')
  } catch (e) {
    error.value = e.message || '注册失败，请稍后重试'
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.auth-wrap { display: flex; justify-content: center; padding: 32px 0; }
.auth-card { width: 100%; max-width: 460px; padding: 28px; }
.auth-title { font-size: 22px; margin: 0 0 6px; text-align: center; }
.agree-row { display: flex; gap: 8px; align-items: flex-start; font-size: 12px; color: #666; line-height: 1.6; margin-bottom: 14px; }
.agree-row input { margin-top: 2px; }
.form-error { color: var(--danger); font-size: 13px; margin: 0 0 10px; }
.auth-foot { text-align: center; margin-top: 16px; font-size: 13px; color: #666; }
.auth-foot a { color: var(--primary-text); font-weight: 600; }
</style>

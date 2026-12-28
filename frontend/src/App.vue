<template>
  <div class="app-shell">
    <header class="app-header">
      <div class="header-inner">
        <button v-if="showBack" class="back-btn" aria-label="返回" @click="goBack">← 返回</button>
        <router-link class="brand" to="/goods">
          <span class="brand-logo">拾</span>
          <span class="brand-name">拾序</span>
          <span class="brand-sub">校园闲置流转</span>
        </router-link>
        <nav class="nav" aria-label="主导航">
          <template v-if="isMerchantArea">
            <template v-if="userStore.merchantStatus === 'APPROVED'">
              <router-link to="/merchant/stats">经营数据</router-link>
              <router-link to="/merchant/services">服务管理</router-link>
              <router-link to="/merchant/appoints">预约处理</router-link>
              <router-link to="/merchant/reviews">评价回复</router-link>
              <router-link to="/messages" class="nav-badge-link">
                消息
                <span v-if="unreadCount > 0" class="nav-badge">{{ unreadCount > 99 ? '99+' : unreadCount }}</span>
              </router-link>
              <router-link to="/goods">回到广场</router-link>
            </template>
          </template>
          <template v-else-if="isAdminArea">
            <router-link to="/admin">后台首页</router-link>
            <router-link to="/admin/users">用户管理</router-link>
            <router-link to="/admin/merchants">服务商管理</router-link>
            <router-link to="/admin/content">内容审核</router-link>
            <router-link to="/admin/reports">举报处理</router-link>
            <router-link to="/admin/stats">数据统计</router-link>
            <router-link to="/admin/system">系统维护</router-link>
            <router-link to="/goods">回到广场</router-link>
          </template>
          <template v-else>
            <router-link to="/goods">闲置广场</router-link>
            <template v-if="userStore.role !== 'ADMIN'">
              <router-link to="/want-buy">求购广场</router-link>
              <router-link to="/services">校园服务</router-link>
              <router-link to="/messages" class="nav-badge-link">
                消息
                <span v-if="unreadCount > 0" class="nav-badge">{{ unreadCount > 99 ? '99+' : unreadCount }}</span>
              </router-link>
              <router-link to="/merchant">服务商</router-link>
            </template>
          </template>
        </nav>
        <div class="user-area">
          <template v-if="userStore.token">
            <div ref="menuRef" class="user-menu">
              <button class="nick-btn" @click="menuOpen = !menuOpen">
                <span class="avatar">{{ (userStore.userInfo?.nickname || '我').slice(0, 1) }}</span>
                <span class="nick-name">{{ userStore.userInfo?.nickname || '已登录' }}</span>
                <span v-if="userStore.userInfo?.role && userStore.userInfo.role !== 'STUDENT'" class="role-pill">{{ ROLE_MAP[userStore.userInfo.role] || userStore.userInfo.role }}</span>
                <span class="caret">▾</span>
              </button>
              <div v-if="menuOpen" class="dropdown">
                <div class="dropdown-head">
                  <span class="mini-avatar">{{ (userStore.userInfo?.nickname || '我').slice(0, 1) }}</span>
                  <div>
                    <b>{{ userStore.userInfo?.nickname || '已登录' }}</b>
                    <span>信用分 {{ userStore.userInfo?.creditScore ?? '—' }}</span>
                  </div>
                </div>
                <template v-if="userStore.role !== 'ADMIN'">
                  <router-link to="/profile" @click="menuOpen = false">个人主页</router-link>
                  <template v-if="userStore.role !== 'ADMIN'">
                    <router-link to="/orders" @click="menuOpen = false">我的预约</router-link>
                    <router-link to="/my-goods" @click="menuOpen = false">我的发布</router-link>
                    <router-link to="/collect" @click="menuOpen = false">我的收藏</router-link>
                    <router-link to="/want-buy" @click="menuOpen = false">求购广场</router-link>
                  </template>
                  <router-link to="/my-reports" @click="menuOpen = false">我的举报</router-link>
                </template>
                <router-link v-if="userStore.role === 'ADMIN'" to="/goods" @click="menuOpen = false">回到广场</router-link>
                <router-link v-if="userStore.role !== 'ADMIN'" to="/verify" @click="menuOpen = false">实名 / 认证</router-link>
                <router-link v-if="userStore.role === 'MERCHANT'" to="/merchant" @click="menuOpen = false">服务商后台</router-link>
                <router-link v-if="userStore.role === 'ADMIN'" to="/admin" @click="menuOpen = false">管理后台</router-link>
              </div>
            </div>
            <button class="link-btn" @click="onLogout">退出</button>
          </template>
          <template v-else>
            <router-link class="login-link" to="/login">登录</router-link>
            <router-link class="register-link" to="/register">注册</router-link>
          </template>
        </div>
      </div>
    </header>

    <main class="app-main">
      <router-view />
    </main>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { getUnreadCount } from '@/api'
import { ROLE_MAP } from '@/utils/constants'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const menuOpen = ref(false)
const menuRef = ref(null)
const unreadCount = ref(0)

const isMerchantArea = computed(() => route.path.startsWith('/merchant'))
const isAdminArea = computed(() => route.path.startsWith('/admin'))
// 首页、登录注册页不显示返回按钮
const showBack = computed(() => !['/goods', '/login', '/register'].includes(route.path))

async function loadUnread() {
  if (!userStore.token) { unreadCount.value = 0; return }
  try {
    unreadCount.value = Number(await getUnreadCount()) || 0
  } catch (e) { /* 忽略 */ }
}

onMounted(async () => {
  try {
    await userStore.loadProfile()
  } catch (e) {
    // 后端未启动时忽略，不影响浏览
  }
  loadUnread()
  document.addEventListener('click', onOutsideClick)
})

onUnmounted(() => {
  document.removeEventListener('click', onOutsideClick)
})

// 进入服务商或后台前同步一次角色与入驻状态（管理员审核通过后立即生效）
watch(() => route.path, p => {
  if (userStore.token && (p.startsWith('/merchant') || p.startsWith('/admin'))) {
    userStore.loadProfile().catch(() => {})
  }
  loadUnread()
  menuOpen.value = false
})

function onOutsideClick(e) {
  if (menuRef.value && !menuRef.value.contains(e.target)) {
    menuOpen.value = false
  }
}

// 逐级返回；退到站内最顶端时统一回到默认主页面 /goods
function goBack() {
  if (router.options.history.state.back) {
    router.back()
  } else {
    router.push('/goods')
  }
}

async function onLogout() {
  menuOpen.value = false
  await userStore.logout()
  unreadCount.value = 0
  router.push('/goods')
}
</script>

<style>
body {
  margin: 0;
  font-family: "Microsoft YaHei", "PingFang SC", sans-serif;
  background: #fff9ee;
  color: #241f14;
}
a { color: inherit; text-decoration: none; }

/* ---------- 顶部：闲鱼黄 ---------- */
.app-header {
  background: linear-gradient(100deg, #ffe14d 0%, #ffd400 42%, #ffc400 100%);
  color: #231a00;
  position: sticky;
  top: 0;
  z-index: 50;
  box-shadow: 0 4px 18px rgba(200, 150, 0, .28);
  border-bottom: 1px solid rgba(255, 255, 255, .55);
}
.app-header::before {
  content: '';
  position: absolute;
  inset: 0;
  background-image: repeating-linear-gradient(115deg, rgba(255, 255, 255, .22) 0 14px, transparent 14px 34px);
  opacity: .5;
  pointer-events: none;
}
.header-inner {
  position: relative;
  max-width: 1200px;
  margin: 0 auto;
  padding: 0 20px;
  height: 64px;
  display: flex;
  align-items: center;
  gap: 14px;
}
.back-btn {
  background: rgba(255, 255, 255, .75);
  border: 1px solid rgba(60, 40, 0, .22);
  color: #231a00;
  padding: 5px 12px;
  border-radius: 999px;
  cursor: pointer;
  font-size: 13px;
  white-space: nowrap;
  font-weight: 600;
  transition: all .15s;
}
.back-btn:hover { background: #fff; transform: translateX(-2px); }
.brand { display: flex; align-items: center; gap: 8px; white-space: nowrap; }
.brand-logo {
  width: 36px;
  height: 36px;
  border-radius: 12px;
  background: #231a00;
  color: #ffd400;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 20px;
  font-weight: 900;
  box-shadow: 0 4px 10px rgba(60, 40, 0, .3);
  transform: rotate(-4deg);
}
.brand-name { font-size: 23px; font-weight: 900; letter-spacing: 1px; }
.brand-sub {
  font-size: 11px;
  font-weight: 600;
  background: rgba(255, 255, 255, .72);
  color: #6b5200;
  padding: 2px 9px;
  border-radius: 999px;
  letter-spacing: .5px;
}
.nav { display: flex; gap: 4px; flex: 1; flex-wrap: nowrap; overflow-x: auto; font-size: 14px; min-width: 0; scrollbar-width: none; }
.nav::-webkit-scrollbar { display: none; }
.nav a {
  position: relative;
  white-space: nowrap;
  flex-shrink: 0;
  padding: 6px 11px;
  border-radius: 999px;
  font-weight: 600;
  transition: background .15s, transform .15s;
}
.nav a:hover { background: rgba(255, 255, 255, .55); transform: translateY(-1px); }
.nav a.router-link-active {
  background: #fff;
  color: #231a00;
  font-weight: 800;
  box-shadow: 0 3px 10px rgba(120, 85, 0, .18);
}
.nav-badge-link { display: inline-flex; align-items: center; gap: 4px; }
.nav-badge {
  background: #ff4d1c;
  color: #fff;
  font-size: 11px;
  border-radius: 999px;
  padding: 0 6px;
  line-height: 17px;
  min-width: 17px;
  text-align: center;
  box-shadow: 0 2px 6px rgba(255, 77, 28, .4);
}

.user-area { font-size: 14px; display: flex; align-items: center; gap: 10px; white-space: nowrap; }
.user-menu { position: relative; }
.nick-btn {
  background: rgba(255, 255, 255, .72);
  border: 1px solid rgba(60, 40, 0, .12);
  color: #231a00;
  font-size: 14px;
  cursor: pointer;
  padding: 4px 12px 4px 4px;
  display: flex;
  align-items: center;
  gap: 6px;
  border-radius: 999px;
  font-weight: 600;
  transition: background .15s;
}
.nick-btn:hover { background: #fff; }
.avatar {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  background: #231a00;
  color: #ffd400;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  font-weight: 800;
}
.nick-name { max-width: 90px; overflow: hidden; text-overflow: ellipsis; }
.role-pill {
  font-size: 11px;
  background: #ffd400;
  border: 1px solid rgba(60, 40, 0, .18);
  border-radius: 999px;
  padding: 0 6px;
  line-height: 16px;
  color: #231a00;
  font-weight: 700;
}
.caret { font-size: 10px; opacity: .7; }
.dropdown {
  position: absolute;
  right: 0;
  top: 42px;
  width: 200px;
  background: #fff;
  color: #241f14;
  border: 1px solid #f3e7c9;
  border-radius: 16px;
  box-shadow: 0 16px 40px rgba(120, 85, 0, .22);
  z-index: 60;
  padding: 6px;
  animation: drop-in .16s ease-out;
}
@keyframes drop-in { from { opacity: 0; transform: translateY(-6px) scale(.98); } to { opacity: 1; transform: translateY(0) scale(1); } }
.dropdown-head {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 10px 10px;
  border-bottom: 1px dashed #f0e3c2;
  margin-bottom: 4px;
}
.mini-avatar {
  width: 34px;
  height: 34px;
  border-radius: 50%;
  background: linear-gradient(135deg, #ffe14d, #ffc400);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-weight: 800;
  color: #231a00;
  flex-shrink: 0;
}
.dropdown-head b { display: block; font-size: 13px; line-height: 1.3; }
.dropdown-head span { font-size: 11px; color: #a89a78; }
.dropdown a { display: block; padding: 8px 12px; font-size: 14px; border-radius: 10px; }
.dropdown a:hover { background: #fff7d6; color: #8a6a00; }
.link-btn {
  background: #231a00;
  border: none;
  color: #ffd400;
  padding: 6px 14px;
  border-radius: 999px;
  cursor: pointer;
  font-size: 13px;
  font-weight: 700;
  transition: transform .15s, box-shadow .15s;
  box-shadow: 0 3px 8px rgba(60, 40, 0, .25);
}
.link-btn:hover { transform: translateY(-1px); box-shadow: 0 5px 12px rgba(60, 40, 0, .3); }
.login-link { color: #231a00; font-weight: 700; padding: 5px 8px; }
.register-link {
  background: #231a00;
  color: #ffd400;
  padding: 6px 16px;
  border-radius: 999px;
  font-weight: 700;
  box-shadow: 0 3px 8px rgba(60, 40, 0, .25);
  transition: transform .15s;
}
.register-link:hover { transform: translateY(-1px); }

.app-main { max-width: 1200px; margin: 24px auto; padding: 0 20px 28px; min-height: 70vh; }

@media (max-width: 1120px) {
  .brand-sub { display: none; }
}
/* 移动端：导航换行横向滚动，缩小间距 */
@media (max-width: 860px) {
  .header-inner { flex-wrap: wrap; height: auto; padding: 8px 14px; gap: 8px 12px; }
  .brand-name { font-size: 20px; }
  .brand-sub { display: none; }
  .nav {
    order: 3;
    width: 100%;
    flex-wrap: nowrap;
    overflow-x: auto;
    gap: 4px;
    padding-bottom: 2px;
    -webkit-overflow-scrolling: touch;
    scrollbar-width: none;
  }
  .nav::-webkit-scrollbar { display: none; }
  .nav a { padding: 5px 10px; }
  .user-area { margin-left: auto; }
  .app-main { margin: 14px auto; padding: 0 12px; }
  .nick-name { max-width: 64px; }
}
</style>

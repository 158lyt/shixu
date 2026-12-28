<template>
  <div class="not-found-page">
    <div class="card not-found-card">
      <div class="code">404</div>
      <h1>页面走丢了</h1>
      <p>你访问的页面不存在，可能已被移除或链接有误。</p>
      <div class="actions">
        <router-link to="/goods" class="btn">返回物品广场</router-link>
        <button class="btn btn-plain" @click="router.back()">返回上一页</button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'
const router = useRouter()
</script>

<style scoped>
.not-found-page { display: flex; justify-content: center; padding-top: 40px; }
.not-found-card { padding: 48px 36px; text-align: center; max-width: 460px; }
.code { font-size: 64px; font-weight: 800; color: #b8860b; line-height: 1; letter-spacing: 4px; margin-bottom: 14px; }
.not-found-card h1 { font-size: 20px; margin: 0 0 10px; }
.not-found-card p { color: #777; font-size: 14px; margin: 0 0 22px; }
.actions { display: flex; justify-content: center; gap: 10px; flex-wrap: wrap; }
</style>

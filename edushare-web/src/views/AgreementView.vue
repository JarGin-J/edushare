<template>
  <div class="login-page">
    <div class="login-card agreement-card">
      <div class="login-logo"><img src="/logo.svg" alt="智学汇" style="width:38px;height:38px" /></div>
      <div class="login-title">{{ title }}</div>
      <div class="login-sub">智学汇网页版 · 更新日期 2026-12-23</div>
      <div class="agreement-body">
        <p v-for="(item, index) in clauses" :key="index">{{ item }}</p>
      </div>
      <el-button type="primary" size="large" @click="$router.back()">返回</el-button>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { WEB_TERMS, WEB_PRIVACY, WEB_TERMS_TITLE, WEB_PRIVACY_TITLE } from '../agreements'

const route = useRoute()
const isPrivacy = route.params.type === 'privacy'
const title = computed(() => isPrivacy ? WEB_PRIVACY_TITLE : WEB_TERMS_TITLE)
const clauses = computed(() => isPrivacy ? WEB_PRIVACY : WEB_TERMS)
</script>

<style scoped>
.agreement-card { max-width: 640px; }
.agreement-body { text-align: left; margin: 18px 0 22px; max-height: 56vh; overflow-y: auto; color: #5C5852; font-size: 14px; line-height: 1.9; }
.agreement-body p { margin: 0 0 12px; }
</style>

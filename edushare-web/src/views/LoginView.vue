<template>
  <div class="login-page">
    <div class="login-card">
      <div class="login-logo"><img src="/logo.svg" alt="智学汇" style="width:38px;height:38px" /></div>
      <div class="login-title">智学汇</div>
      <div class="login-sub">校园知识共同体 · 让每份知识都被沉淀</div>
      <el-alert v-if="kickNotice" :title="kickNotice" type="warning" :closable="false" show-icon style="margin-bottom:16px" />
      <el-form :model="form" @keyup.enter="submit">
        <el-form-item>
          <el-input v-model="form.username" placeholder="用户名" size="large" prefix-icon="User" clearable />
        </el-form-item>
        <el-form-item>
          <el-input v-model="form.password" type="password" show-password placeholder="密码" size="large" prefix-icon="Lock" clearable />
        </el-form-item>
        <div class="login-options">
          <el-checkbox v-model="remember">记住账号</el-checkbox>
          <el-link type="primary" @click="$router.push('/register')">还没有账号？立即注册</el-link>
        </div>
        <el-button type="primary" size="large" :loading="loading" @click="submit">登录</el-button>
      </el-form>
      <div class="agreement-tip">
        登录即表示已阅读并同意
        <el-link type="primary" @click="$router.push('/agreement/terms')">《智学汇网页版服务协议》</el-link>
        与
        <el-link type="primary" @click="$router.push('/agreement/privacy')">《智学汇网页版隐私保护协议》</el-link>
      </div>
      <div class="download-tip">
        <el-link type="primary" @click="$router.push('/app')">了解智学汇 · 下载 App →</el-link>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '../store/auth'

const REMEMBER_KEY = 'edushare_web_remember'
const USERNAME_KEY = 'edushare_web_username'
const form = reactive({ username: localStorage.getItem(REMEMBER_KEY) === '1' ? (localStorage.getItem(USERNAME_KEY) || '') : '', password: '' })
const remember = ref(localStorage.getItem(REMEMBER_KEY) === '1')
const loading = ref(false)
const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const kickNotice = sessionStorage.getItem('edushare_kick_notice') || ''
if (kickNotice) sessionStorage.removeItem('edushare_kick_notice')
if (kickNotice) document.title = '账号已下线 · 智学汇'
async function submit () {
  if (!form.username || !form.password) return ElMessage.warning('请输入用户名和密码')
  loading.value = true
  try {
    localStorage.setItem(REMEMBER_KEY, remember.value ? '1' : '0')
    if (remember.value) localStorage.setItem(USERNAME_KEY, form.username.trim())
    else localStorage.removeItem(USERNAME_KEY)
    sessionStorage.removeItem('edushare_kick_notice')
    await auth.login(form.username, form.password)
    const redirect = route.query.redirect
    router.replace(typeof redirect === 'string' && redirect.startsWith('/') ? redirect : '/home')
  } catch (e) {
    ElMessage.error(e.message || '登录失败')
  } finally { loading.value = false }
}
</script>

<style scoped>
.login-options { display: flex; align-items: center; justify-content: space-between; margin: 0 0 16px; }
.agreement-tip { margin-top: 16px; text-align: center; font-size: 12px; line-height: 1.7; color: #8A847C; }
.download-tip { margin-top: 10px; text-align: center; font-size: 13px; }
</style>

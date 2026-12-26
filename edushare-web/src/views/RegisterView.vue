<template>
  <div class="login-page">
    <div class="login-card">
      <div class="login-logo"><img src="/logo.svg" alt="智学汇" style="width:38px;height:38px" /></div>
      <div class="login-title">注册账号</div>
      <div class="login-sub">加入智学汇，开启高效学习</div>
      <el-form :model="form" @keyup.enter="submit">
        <el-form-item>
          <el-input v-model="form.username" placeholder="用户名（3-50 字符）" size="large" prefix-icon="User" clearable />
        </el-form-item>
        <el-form-item>
          <el-input v-model="form.nickname" placeholder="昵称（选填）" size="large" prefix-icon="EditPen" clearable />
        </el-form-item>
        <el-form-item>
          <el-input v-model="form.password" type="password" show-password placeholder="密码（6-100 字符）" size="large" prefix-icon="Lock" clearable />
        </el-form-item>
        <el-button type="primary" size="large" :loading="loading" @click="submit">注册并登录</el-button>
      </el-form>
      <div class="agreement-tip">
        注册即表示已阅读并同意
        <el-link type="primary" @click="$router.push('/agreement/terms')">《智学汇网页版服务协议》</el-link>
        与
        <el-link type="primary" @click="$router.push('/agreement/privacy')">《智学汇网页版隐私保护协议》</el-link>
      </div>
      <div style="text-align:center;margin-top:12px">
        <el-link type="primary" @click="$router.push('/login')">已有账号？返回登录</el-link>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '../store/auth'

const form = reactive({ username: '', password: '', nickname: '' })
const loading = ref(false)
const router = useRouter()
const auth = useAuthStore()
async function submit () {
  if (!form.username || !form.password) return ElMessage.warning('请填写用户名和密码')
  loading.value = true
  try {
    // store.register 注册成功后立即调用 login，自动完成登录并回首页
    await auth.register({ username: form.username, password: form.password, nickname: form.nickname || undefined })
    router.replace('/home')
  } catch (e) {
    ElMessage.error(e.message || '注册失败')
  } finally { loading.value = false }
}
</script>

<style scoped>
.agreement-tip { margin-top: 16px; text-align: center; font-size: 12px; line-height: 1.7; color: #8A847C; }
</style>

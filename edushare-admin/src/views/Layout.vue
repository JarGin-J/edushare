<template>
  <el-container style="height:100%">
    <el-aside width="228px" class="admin-aside">
      <div class="admin-brand">
        <img src="/logo.svg" alt="智学汇" class="admin-brand-logo" />
        <span>智学汇管理端</span>
      </div>
      <el-menu :default-active="$route.path" router background-color="#1b1f2b" text-color="#b9c0d0" active-text-color="#fff" class="admin-menu">
        <el-menu-item index="/dashboard"><el-icon><DataAnalysis /></el-icon><span>统计概览</span></el-menu-item>
        <el-menu-item index="/users"><el-icon><User /></el-icon><span>用户管理</span></el-menu-item>
        <el-menu-item index="/notes"><el-icon><Document /></el-icon><span>笔记管理</span></el-menu-item>
        <el-menu-item index="/campus"><el-icon><ChatDotRound /></el-icon><span>校园贴子</span></el-menu-item>
        <el-menu-item index="/review"><el-icon><CircleCheck /></el-icon><span>内容审核</span></el-menu-item>
        <el-menu-item index="/logs"><el-icon><Tickets /></el-icon><span>操作日志</span></el-menu-item>
        <el-menu-item index="/ai-keys"><el-icon><Key /></el-icon><span>AI API Key</span></el-menu-item>
        <el-menu-item index="/admins"><el-icon><UserFilled /></el-icon><span>管理员账号</span></el-menu-item>
        <el-menu-item index="/messages"><el-icon><Bell /></el-icon><span>系统消息</span></el-menu-item>
        <el-menu-item index="/splash"><el-icon><Picture /></el-icon><span>开屏图设置</span></el-menu-item>
        <el-menu-item index="/ads"><el-icon><Promotion /></el-icon><span>广告投放</span></el-menu-item>
        <el-menu-item index="/app-release"><el-icon><Cellphone /></el-icon><span>App 宣传与版本</span></el-menu-item>
      </el-menu>
    </el-aside>
    <el-container>
      <el-header class="admin-header">
        <div class="admin-header-title">{{ $route.meta.title || '管理端' }}</div>
        <div class="admin-header-user">
          <span class="admin-avatar">{{ (auth.user?.nickname || auth.user?.username || '管').slice(0, 1) }}</span>
          <span>{{ auth.user?.nickname || auth.user?.username }}</span>
          <el-button size="small" text @click="logout">退出登录</el-button>
        </div>
      </el-header>
      <el-main class="admin-main"><router-view /></el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { useRouter } from 'vue-router'
import { useAuthStore } from '../store/auth'
const auth = useAuthStore()
const router = useRouter()
function logout() {
  auth.logout()
  router.replace('/login')
}
</script>

<style scoped>
.admin-aside { background: #1b1f2b; color: #fff; box-shadow: 2px 0 12px rgba(0,0,0,.06); }
.admin-brand { height: 64px; display: flex; align-items: center; justify-content: center; gap: 10px; font-size: 17px; font-weight: 700; color: #fff; border-bottom: 1px solid #2b3142; background: linear-gradient(135deg, #231d2b, #1b1f2b); }
.admin-brand-logo { width: 28px; height: 28px; border-radius: 8px; }
.admin-menu { border: none; padding: 8px 0; }
.admin-menu :deep(.el-menu-item) { height: 46px; margin: 2px 10px; border-radius: 8px; }
.admin-menu :deep(.el-menu-item.is-active) { background: var(--brand) !important; box-shadow: 0 4px 12px rgba(255,36,79,.3); }
.admin-header { height: 64px; background: #fff; border-bottom: 1px solid var(--line); display: flex; align-items: center; justify-content: space-between; padding: 0 24px; }
.admin-header-title { font-size: 16px; font-weight: 600; color: var(--ink); }
.admin-header-user { display: flex; align-items: center; gap: 10px; color: var(--muted); font-size: 13px; }
.admin-avatar { width: 30px; height: 30px; border-radius: 50%; background: var(--brand-soft); color: var(--brand); display: inline-flex; align-items: center; justify-content: center; font-weight: 700; }
.admin-main { background: #f4f6fa; overflow-y: auto; }
</style>

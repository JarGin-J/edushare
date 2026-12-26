<template>
  <div class="app-header">
    <div class="brand">
      <span class="brand-icon"><img src="/logo.svg" alt="智学汇" style="width:24px;height:24px" /></span>
      <span>智学汇</span>
    </div>
    <div class="desktop-menu">
      <el-menu mode="horizontal" :default-active="activeMenu" router :ellipsis="false" style="border:none">
        <el-menu-item index="/home">首页</el-menu-item>
        <el-menu-item index="/courses">课程</el-menu-item>
        <el-menu-item index="/notes">笔记</el-menu-item>
        <el-menu-item index="/campus">校园圈</el-menu-item>
      </el-menu>
    </div>
    <div class="desktop-menu" style="display:flex;align-items:center;gap:10px">
      <el-button text circle class="ai-entry" title="AI 学习助手" @click="$router.push('/ai')"><el-icon><MagicStick /></el-icon></el-button>
      <el-badge :value="unread" :hidden="!unread">
        <el-button text circle @click="$router.push('/notifications')"><el-icon><Bell /></el-icon></el-button>
      </el-badge>
      <el-dropdown @command="onCommand">
        <span style="cursor:pointer;display:flex;align-items:center;gap:6px">
          <AvatarImage :src="auth.user?.avatar" :seed="auth.displayName" :size="32" />
          <span class="muted">{{ auth.displayName }}</span>
        </span>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item command="profile">我的</el-dropdown-item>
            <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { useAuthStore } from '../../store/auth'
import AvatarImage from '../AvatarImage.vue'
defineProps({ unread: { type: Number, default: 0 } })
const auth = useAuthStore()
const router = useRouter()
const route = useRoute()
const activeMenu = computed(() => {
  const path = route.path
  if (path.startsWith('/courses')) return '/courses'
  if (path.startsWith('/notes')) return '/notes'
  if (path.startsWith('/campus')) return '/campus'
  return path === '/' ? '/home' : path
})
function onCommand (cmd) {
  if (cmd === 'profile') router.push('/profile')
  else if (cmd === 'logout') { auth.logout(); router.replace('/login') }
}
</script>

<style scoped>
.ai-entry { color: var(--ai); font-size: 18px; }
</style>

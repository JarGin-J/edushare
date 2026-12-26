<template>
  <div class="mobile-nav">
    <div v-for="n in navs" :key="n.path" class="nav-item" :class="{active: isActive(n.path)}" @click="$router.push(n.path)">
      <el-icon class="icon"><component :is="n.icon" /></el-icon>
      <span>{{ n.label }}</span>
    </div>
  </div>
</template>

<script setup>
import { useRoute } from 'vue-router'
const route = useRoute()
const navs = [
  { path: '/home', icon: 'House', label: '首页' },
  { path: '/courses', icon: 'Collection', label: '课程' },
  { path: '/notes', icon: 'Document', label: '笔记' },
  { path: '/campus', icon: 'ChatDotRound', label: '校园圈' },
  { path: '/profile', icon: 'User', label: '我的' }
]
function isActive (path) {
  if (route.path === path || route.path.startsWith(path + '/')) return true
  if (path === '/home' && route.path === '/') return true
  return false
}
</script>

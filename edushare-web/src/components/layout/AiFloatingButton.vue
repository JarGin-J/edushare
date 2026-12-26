<template>
  <button v-if="route.path !== '/ai'" class="ai-fab" @click="$router.push('/ai')" aria-label="AI 学习助手" title="AI 学习助手">
    <el-icon><MagicStick /></el-icon>
  </button>
</template>

<script setup>
import { useRouter, useRoute } from 'vue-router'
const router = useRouter()
const route = useRoute()
</script>

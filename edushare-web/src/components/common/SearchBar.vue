<template>
  <div class="search-bar">
    <el-input v-model="model" :placeholder="placeholder" clearable :prefix-icon="SearchIcon" @keyup.enter="$emit('search')" />
    <el-button type="primary" @click="$emit('search')">搜索</el-button>
  </div>
</template>

<script setup>
import { Search as SearchIcon } from '@element-plus/icons-vue'
defineProps({ placeholder: { type: String, default: '搜索' } })
defineEmits(['search'])
const model = defineModel({ type: String, default: '' })
</script>

<style scoped>
.search-bar { display: flex; gap: var(--sp-2); }
.search-bar .el-input { flex: 1; }
</style>

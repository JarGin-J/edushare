<template>
  <el-empty :description="description" :image-size="imageSize" />
</template>

<script setup>
defineProps({ description: { type: String, default: '暂无内容' }, imageSize: { type: Number, default: 60 } })
</script>

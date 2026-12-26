<template>
  <el-skeleton :loading="loading" animated>
    <slot />
  </el-skeleton>
</template>

<script setup>
defineProps({ loading: { type: Boolean, default: false } })
</script>

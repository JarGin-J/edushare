<template>
  <el-image
    v-if="src"
    :src="current"
    fit="cover"
    class="content-image"
    :class="{ zoomable: zoomable }"
    :preview-src-list="previewSources"
    :initial-index="previewIndex"
    preview-teleported
    @error="onError"
  >
    <template #error>
      <div class="img-placeholder" :style="{background: grad(seed)}"><el-icon :size="30"><Picture /></el-icon></div>
    </template>
  </el-image>
  <div v-else class="img-placeholder" :style="{background: grad(seed)}"><el-icon :size="30"><Picture /></el-icon></div>
</template>

<script setup>
import { ref, watch, computed } from 'vue'
import { api } from '../api'
import { grad } from '../utils'

const props = defineProps({
  src: { type: String, default: '' },
  seed: { type: String, default: '' },
  zoomable: { type: Boolean, default: false },
  previewList: { type: Array, default: () => [] },
  previewIndex: { type: Number, default: 0 }
})
const emit = defineEmits(['fail'])
const current = ref(props.src)
let retried = false
watch(() => props.src, v => { current.value = v; retried = false })
const previewSources = computed(() => {
  if (!props.zoomable) return []
  return props.previewList.length ? props.previewList : (current.value ? [current.value] : [])
})

async function onError () {
  if (!retried && current.value) {
    retried = true
    try {
      const r = await api.storageResign(current.value)
      const fresh = (r && r.data) || r
      if (fresh && typeof fresh === 'string' && fresh !== current.value) {
        current.value = fresh
        return
      }
    } catch (e) { /* 未登录或非存储对象时尝试匿名重签 */ }
    try {
      const r = await api.publicResign(current.value)
      const fresh = (r && r.data) || r
      if (fresh && typeof fresh === 'string' && fresh !== current.value) {
        current.value = fresh
        return
      }
    } catch (e) { /* 重签失败走占位 */ }
  }
  emit('fail')
}
</script>

<style scoped>
.content-image { width: 100%; height: 100%; display: block; }
.content-image.zoomable { cursor: zoom-in; }
.img-placeholder { width: 100%; height: 100%; min-height: 96px; display: flex; align-items: center; justify-content: center; color: rgba(255,255,255,.85); }
</style>

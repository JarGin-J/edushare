<template>
  <el-avatar :size="size" :src="current" style="display:inline-flex;align-items:center;justify-content:center;overflow:hidden">
    <span class="avatar-gradient" :style="{ background: grad(seed), width: size + 'px', height: size + 'px', lineHeight: size + 'px', fontSize: Math.max(12, Math.round(size * 0.4)) + 'px', color: '#fff', textAlign: 'center' }">{{ initial(seed) }}</span>
  </el-avatar>
</template>

<script setup>
import { ref, watch } from 'vue'
import { api } from '../api'
import { grad, initial } from '../utils'

const props = defineProps({
  src: { type: String, default: '' },
  seed: { type: String, default: '学' },
  size: { type: Number, default: 40 }
})
const current = ref('')

watch(() => props.src, async url => {
  if (!url) { current.value = ''; return }
  if (await preload(url)) { current.value = url; return }
  try {
    const r = await api.storageResign(url)
    const fresh = (r && r.data) || r
    if (fresh && typeof fresh === 'string' && await preload(fresh)) { current.value = fresh; return }
  } catch (e) { /* 未登录时尝试匿名重签 */ }
  try {
    const r = await api.publicResign(url)
    const fresh = (r && r.data) || r
    current.value = (fresh && typeof fresh === 'string' && await preload(fresh)) ? fresh : ''
  } catch (e) { current.value = '' }
}, { immediate: true })

function preload (url) {
  return new Promise(resolve => {
    const img = new Image()
    img.onload = () => resolve(true)
    img.onerror = () => resolve(false)
    img.src = url
  })
}
</script>

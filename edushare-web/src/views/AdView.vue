<template>
  <div class="ad-page">
    <div class="ad-top">
      <el-button text @click="goBack"><el-icon><ArrowLeft /></el-icon> 返回</el-button>
      <div class="ad-title">{{ ad.displayText || ad.title || '广告' }}</div>
      <el-button text @click="shareAd"><el-icon><Share /></el-icon> 分享</el-button>
    </div>
    <iframe v-if="ad.targetUrl" class="ad-frame" :src="ad.targetUrl" frameborder="0" allow="fullscreen" />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowLeft, Share } from '@element-plus/icons-vue'
import { api } from '../api'

const route = useRoute()
const router = useRouter()
const ad = ref({})

onMounted(async () => {
  try {
    const res = await api.advertisements()
    const list = res.data?.data || res.data || []
    ad.value = (Array.isArray(list) ? list : []).find(a => String(a.id) === String(route.params.id)) || {}
    if (ad.value.id) api.advertisementClick(ad.value.id).catch(() => {})
  } catch (e) { /* 广告失效静默 */ }
})

function goBack() {
  if (window.history.length > 1) router.back()
  else router.replace('/home')
}
function shareAd() {
  const text = [ad.value.displayText, ad.value.targetUrl].filter(Boolean).join('\n')
  if (navigator.share) navigator.share({ title: ad.value.title || '广告', text }).catch(() => {})
  else if (navigator.clipboard) navigator.clipboard.writeText(text).then(() => alert('广告链接已复制'))
}
</script>

<style scoped>
.ad-page { position: fixed; inset: 0; z-index: 3000; background: #fff; display: flex; flex-direction: column; }
.ad-top { height: 56px; flex: none; display: flex; align-items: center; justify-content: space-between; padding: 0 12px; border-bottom: 1px solid #eee; }
.ad-title { flex: 1; text-align: center; font-size: 14px; font-weight: 600; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; padding: 0 8px; }
.ad-frame { flex: 1; width: 100%; border: 0; }
</style>

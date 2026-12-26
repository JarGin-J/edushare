<template>
  <div class="share-page">
    <div class="share-card">
      <div class="share-brand" @click="goHome">
        <img src="/logo.svg" alt="智学汇" />
        <span>智学汇 EduShare</span>
      </div>
      <div v-if="loading" class="share-state">正在加载分享内容…</div>
      <div v-else-if="error" class="share-state">
        <div class="share-error-title">无法查看该分享</div>
        <div class="muted">{{ error }}</div>
        <el-button type="primary" style="margin-top:16px" @click="goHome">进入智学汇</el-button>
      </div>
      <template v-else-if="data">
        <div class="share-title">{{ data.title || (data.type === 'NOTE' ? '共享笔记' : '校园帖子') }}</div>
        <div class="share-meta">
          <AvatarImage :src="data.authorAvatar" :seed="data.authorName" :size="32" />
          <div>
            <div style="font-weight:600">{{ data.authorName || '同学' }}</div>
            <div class="muted">{{ data.courseName || (data.type === 'NOTE' ? '共享笔记' : '校园圈') }} · {{ formatTime(data.createdAt) }}</div>
          </div>
          <el-tag size="small" effect="plain" style="margin-left:auto">公开分享</el-tag>
        </div>
        <div class="share-images" v-if="imageUrls.length">
          <ContentImage v-for="(u,i) in imageUrls" :key="i" :src="u" :seed="data.title" zoomable :preview-list="imageUrls" :preview-index="i" />
        </div>
        <div class="share-body">{{ cleanContent(data.content) }}</div>
        <div class="share-tags" v-if="data.topics && data.topics.length">
          <el-tag v-for="(t,i) in data.topics" :key="i" size="small" effect="plain">#{{ t }}</el-tag>
        </div>
        <div class="share-footer">
          <span class="muted">♡ {{ data.likeCount || 0 }} &nbsp; 💬 {{ data.commentCount || 0 }}</span>
          <div style="display:flex;gap:8px;align-items:center">
            <el-button size="small" @click="goDetail">登录后查看/操作</el-button>
            <el-button type="primary" size="small" @click="goApp">打开智学汇首页</el-button>
          </div>
        </div>
      </template>
    </div>
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from '../api'
import { cleanContent, noteImages, formatTime } from '../utils'
import AvatarImage from '../components/AvatarImage.vue'
import ContentImage from '../components/ContentImage.vue'

const route = useRoute()
const router = useRouter()
const data = ref(null)
const loading = ref(true)
const error = ref('')
const type = computed(() => String(route.params.type || '').toUpperCase())
const id = computed(() => route.params.id)
const imageUrls = computed(() => {
  const list = (data.value && data.value.imageUrls) || []
  return list.length ? list : noteImages(data.value && data.value.content)
})
function goHome () { router.replace('/home') }
function goApp () { goDetail() }
function goDetail () {
  const target = data.value?.type === 'CAMPUS_POST' || data.value?.type === 'CAMPUS'
    ? '/campus/' + data.value.id : '/notes/' + data.value?.id
  router.push('/login?redirect=' + encodeURIComponent(target))
}
async function load () {
  loading.value = true
  error.value = ''
  data.value = null
  try {
    if (type.value !== 'NOTE' && type.value !== 'CAMPUS_POST' && type.value !== 'CAMPUS') throw new Error('分享类型无效')
    const r = await api.publicShare(type.value, id.value)
    data.value = (r && r.data) || r
    if (!data.value) throw new Error('分享内容不存在')
  } catch (e) { error.value = e.message || '内容不存在或未公开' }
  finally { loading.value = false }
}
watch([type, id], load, { immediate: true })
</script>

<style scoped>
.share-page { min-height: 100vh; padding: 32px 16px; background: linear-gradient(135deg, #f8f9fb, #fff0f3); display: flex; justify-content: center; align-items: flex-start; }
.share-card { width: 100%; max-width: 720px; background: #fff; border-radius: 16px; box-shadow: 0 12px 40px rgba(24,32,56,.08); padding: 24px 28px; }
.share-brand { display: flex; align-items: center; gap: 8px; font-weight: 700; color: var(--brand); cursor: pointer; margin-bottom: 20px; }
.share-brand img { width: 28px; height: 28px; }
.share-title { font-size: 22px; font-weight: 700; margin-bottom: 14px; }
.share-meta { display: flex; align-items: center; gap: 10px; padding-bottom: 16px; border-bottom: 1px solid var(--line); }
.share-images { display: grid; grid-template-columns: repeat(auto-fill, minmax(180px, 1fr)); gap: 10px; margin-top: 16px; }
.share-images :deep(.el-image) { height: 180px; border-radius: 10px; cursor: zoom-in; }
.share-body { white-space: pre-wrap; font-size: 15px; line-height: 1.9; margin-top: 18px; color: var(--text-2); }
.share-tags { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 16px; }
.share-footer { display: flex; align-items: center; justify-content: space-between; border-top: 1px solid var(--line); margin-top: 20px; padding-top: 16px; }
.share-state { text-align: center; padding: 48px 0; }
.share-error-title { font-size: 18px; font-weight: 600; margin-bottom: 8px; }
</style>
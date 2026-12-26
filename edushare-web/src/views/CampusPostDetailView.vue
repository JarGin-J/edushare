<template>
  <div class="page">
    <el-button text @click="$router.back()"><el-icon><ArrowLeft /></el-icon> 返回校园圈</el-button>
    <div v-if="post" class="reader" style="margin-top:12px">
      <div class="reader-title">{{ post.title || '帖子详情' }}</div>
      <div class="muted" style="margin-bottom:16px">
        {{ post.authorNickname || '同学' }} · {{ formatTime(post.createdAt) }}
        <el-tag v-if="post.visibility === 'ALL'" size="small" effect="plain" style="margin-left:8px">全校园</el-tag>
      </div>

      <div v-if="post.imageUrls && post.imageUrls.length" style="display:grid;grid-template-columns:repeat(auto-fill,minmax(200px,1fr));gap:10px;margin-bottom:16px">
        <div v-for="(u,i) in post.imageUrls" :key="i" style="height:220px;border-radius:var(--r-md);overflow:hidden">
          <el-image v-if="!isImgFailed(i)" :src="imgSrc(i, u)" fit="cover" :preview-src-list="previewUrls" :initial-index="i" preview-teleported @error="onImgError(i, u)" style="width:100%;height:100%;cursor:zoom-in" />
          <div v-else class="xhs-cover-fallback" :style="{background: grad(post.title || post.content), width:'100%', height:'100%'}"><el-icon><Picture /></el-icon></div>
        </div>
      </div>

      <div class="reader-body">{{ post.content }}</div>

      <div style="display:flex;gap:8px;align-items:center;border-top:1px solid var(--line);padding-top:16px;margin-top:16px">
        <AvatarImage :src="post.authorAvatar" :seed="post.authorNickname" :size="32" />
        <span class="muted" style="flex:1">{{ post.authorNickname || '同学' }}</span>
        <el-button size="small" plain :type="post.isLiked ? 'primary' : 'default'" @click="toggleLike">
          <el-icon style="margin-right:4px"><Star /></el-icon>{{ post.isLiked ? '已赞' : '点赞' }} {{ post.likeCount || 0 }}
        </el-button>
      </div>

      <div style="font-weight:600;margin:20px 0 10px">评论 {{ comments.length }}</div>
      <div v-for="c in comments" :key="c.id" class="card" style="padding:10px 12px">
        <div class="muted">{{ c.authorNickname || c.userId }} · {{ formatTime(c.createdAt) }}</div>
        <div v-if="c.imageUrl" style="margin-top:4px" class="muted">暂不支持该评论请去APP查看</div>
        <div v-else style="margin-top:4px">{{ c.content }}</div>
      </div>
      <EmptyState v-if="!comments.length" description="暂无评论" :image-size="50" />
      <div style="display:flex;gap:8px;margin-top:12px">
        <el-input v-model="commentText" placeholder="说点什么..." clearable @keyup.enter="addComment" />
        <el-button type="primary" @click="addComment">发送</el-button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { api } from '../api'
import { grad, initial, formatTime } from '../utils'
import AvatarImage from '../components/AvatarImage.vue'
import EmptyState from '../components/common/EmptyState.vue'

const route = useRoute()
const id = ref(route.params.id)
const post = ref(null)
const comments = ref([])
const commentText = ref('')
const imgStates = reactive({})
function unwrap (r) { return (r?.data || r) || {} }
async function resignImages (urls) {
  return Promise.all((urls || []).map(async u => {
    try { const f = unwrap(await api.storageResign(u)); return (typeof f === 'string' && f) ? f : u }
    catch (e) { /* 继续尝试匿名重签 */ }
    try { const f = unwrap(await api.publicResign(u)); return (typeof f === 'string' && f) ? f : u }
    catch (e) { return u }
  }))
}
function imgSrc (i, url) { const k = 'img_' + i; return imgStates[k] && imgStates[k].src ? imgStates[k].src : url }
const previewUrls = computed(() => (post.value?.imageUrls || []).map((u, i) => imgSrc(i, u)))
function isImgFailed (i) { const k = 'img_' + i; return !!(imgStates[k] && imgStates[k].failed) }
async function onImgError (i, url) {
  const k = 'img_' + i
  const st = imgStates[k] || (imgStates[k] = {})
  if (!st.retried) {
    st.retried = true
    try {
      const r = await api.storageResign(url)
      const fresh = (r && r.data) || r
      if (fresh && typeof fresh === 'string' && fresh !== url) { st.src = fresh; return }
    } catch (e) { /* 未登录时尝试匿名重签 */ }
    try {
      const r = await api.publicResign(url)
      const fresh = (r && r.data) || r
      if (fresh && typeof fresh === 'string' && fresh !== url) { st.src = fresh; return }
    } catch (e) { /* 重签失败走占位 */ }
  }
  st.failed = true
}
async function load () {
  try {
    post.value = unwrap(await api.postDetail(id.value))
    const r = await api.postComments(id.value)
    comments.value = (r?.data || r) || []
    const fresh = await resignImages(post.value.imageUrls || [])
    fresh.forEach((u, i) => { imgStates['img_' + i] = { src: u, retried: true, failed: false } })
  } catch (e) { post.value = null }
}
async function toggleLike () {
  try {
    if (post.value.isLiked) await api.unlikePost(id.value); else await api.likePost(id.value)
    post.value.isLiked = !post.value.isLiked
    post.value.likeCount = (post.value.likeCount || 0) + (post.value.isLiked ? 1 : -1)
  } catch (e) { /* 静默 */ }
}
async function addComment () {
  if (!commentText.value) return
  await api.addPostComment(id.value, { content: commentText.value })
  commentText.value = ''
  const r = await api.postComments(id.value); comments.value = (r?.data || r) || []
}
watch(() => route.params.id, async value => { id.value = value; post.value = null; comments.value = []; Object.keys(imgStates).forEach(k => delete imgStates[k]); await load() }, { immediate: true })
</script>

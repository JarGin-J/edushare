<template>
  <div class="page">
    <el-button text @click="$router.back()"><el-icon><ArrowLeft /></el-icon> 返回笔记</el-button>
    <div v-if="detail" class="reader" style="margin-top:12px">
      <div class="reader-title">{{ detail.title || '笔记' }}</div>
      <div class="muted" style="margin-bottom:16px">
        {{ detail.courseName || '共享笔记' }} · {{ detail.authorNickname || '同学' }} · {{ formatTime(detail.createdAt) }}
        <el-tag v-if="detail.auditStatus === 'APPROVED'" size="small" type="success" effect="plain" style="margin-left:8px">已通过</el-tag>
      </div>

      <div class="space-tabs">
        <span class="chip" @click="analyze"><el-icon style="margin-right:4px"><MagicStick /></el-icon>AI 知识解析</span>
      </div>
      <div v-if="analysis" class="ai-advice" style="margin-bottom:16px">
        <div style="white-space:pre-wrap;font-size:14px;line-height:1.8;color:var(--text-2)">{{ analysis.summary || analysis.content || analysis.answer || '解析完成' }}</div>
      </div>

      <div class="reader-body">{{ cleanContent(detail.content) }}</div>
      <div v-if="images.length" style="display:grid;grid-template-columns:repeat(auto-fill,minmax(160px,1fr));gap:10px;margin-top:16px">
        <div v-for="(img,i) in images" :key="i" style="height:180px;border-radius:var(--r-md);overflow:hidden;cursor:zoom-in">
          <ContentImage :src="img" :seed="detail.title" zoomable :preview-list="images" :preview-index="i" />
        </div>
      </div>
      <div v-if="files.length" style="margin-top:18px">
        <div style="font-weight:600;margin-bottom:8px">📎 附件 ({{ files.length }})</div>
        <div v-for="(f,i) in files" :key="i" class="card" style="display:flex;align-items:center;gap:10px;padding:10px 14px;margin-bottom:8px">
          <el-icon style="color:var(--brand);font-size:20px"><Document /></el-icon>
          <div style="flex:1;min-width:0">
            <div style="font-size:14px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap">{{ f.name || '附件' }}</div>
            <div class="muted" style="font-size:12px">{{ f.fileSize ? formatSize(f.fileSize) : '文件' }}</div>
          </div>
          <el-button size="small" plain @click="openFile(f)">查看</el-button>
          <el-button size="small" type="primary" plain @click="downloadFile(f)">下载</el-button>
        </div>
      </div>
      <div style="display:flex;gap:8px;margin:18px 0;flex-wrap:wrap">
        <el-tag v-for="(t,i) in detail.topics || []" :key="i" effect="plain">{{ t }}</el-tag>
      </div>
      <div style="display:flex;gap:8px;align-items:center;border-top:1px solid var(--line);padding-top:16px">
        <AvatarImage :src="detail.authorAvatar" :seed="detail.authorNickname" :size="32" />
        <span class="muted" style="flex:1">{{ detail.authorNickname || '同学' }}</span>
        <el-button size="small" plain :type="detail.liked ? 'primary' : 'default'" @click="toggleLike"><el-icon style="margin-right:4px"><Star /></el-icon>{{ detail.liked ? '已赞' : '点赞' }} {{ detail.likeCount || 0 }}</el-button>
      </div>

      <div style="font-weight:600;margin:20px 0 10px">评论 {{ comments.length }}</div>
      <div v-for="c in comments" :key="c.id" class="card" style="padding:10px 12px">
        <div class="muted">{{ c.authorNickname || c.userId }} · {{ formatTime(c.createdAt) }}</div>
        <div v-if="c.imageUrl" style="margin-top:4px" class="muted">暂不支持该评论请去APP查看</div>
        <div v-else style="margin-top:4px">{{ cleanContent(c.content) }}</div>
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
import { ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api } from '../api'
import { cleanContent, noteImages, noteFiles, parseAttachments, grad, initial, formatTime } from '../utils'
import ContentImage from '../components/ContentImage.vue'
import AvatarImage from '../components/AvatarImage.vue'
import EmptyState from '../components/common/EmptyState.vue'

const route = useRoute()
const id = ref(route.params.id)
const detail = ref(null)
const comments = ref([])
const commentText = ref('')
const analysis = ref(null)
const images = ref([])
const files = ref([])
function unwrap (r) { return (r?.data || r) || {} }
async function resignImages (urls) {
  return Promise.all((urls || []).map(async u => {
    try { const f = unwrap(await api.storageResign(u)); return (typeof f === 'string' && f) ? f : u }
    catch (e) { /* 继续尝试匿名重签 */ }
    try { const f = unwrap(await api.publicResign(u)); return (typeof f === 'string' && f) ? f : u }
    catch (e) { return u }
  }))
}
async function load () {
  try {
    detail.value = unwrap(await api.noteDetail(id.value))
    comments.value = unwrap(await api.noteComments(id.value)) || []
    images.value = await resignImages(noteImages(detail.value.content))
    files.value = parseAttachments(detail.value.content).filter(a => a && a.url && a.isImage === false)
  } catch (e) { detail.value = null }
}
function fileUrl (f) {
  const u = String(f.url || '')
  if (u.startsWith('/')) return u
  try { return new URL(u, window.location.origin).href } catch (e) { return u }
}
async function freshFileUrl (f) {
  let url = fileUrl(f)
  try {
    const fresh = unwrap(await api.storageResign(url))
    if (typeof fresh === 'string' && fresh && fresh.startsWith('http')) return fresh
  } catch (e) { /* 未登录或非存储对象时尝试匿名重签 */ }
  try {
    const fresh = unwrap(await api.publicResign(url))
    if (typeof fresh === 'string' && fresh && fresh.startsWith('http')) return fresh
  } catch (e) { /* 重签失败继续使用原链接 */ }
  return url
}
async function openFile (f) {
  const url = await freshFileUrl(f)
  window.open(url, '_blank', 'noopener')
}
async function downloadFile (f) {
  const url = await freshFileUrl(f)
  try {
    const resp = await fetch(url)
    if (!resp.ok) throw new Error('HTTP ' + resp.status)
    const blob = await resp.blob()
    const objUrl = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = objUrl
    a.download = f.name || '附件'
    document.body.appendChild(a)
    a.click()
    a.remove()
    setTimeout(() => URL.revokeObjectURL(objUrl), 10000)
    return
  } catch (e) { /* 跨域或下载失败时回退到直接链接 */ }
  const a = document.createElement('a')
  a.href = url
  a.download = f.name || '附件'
  document.body.appendChild(a)
  a.click()
  a.remove()
}
function formatSize (n) {
  if (!n) return ''
  if (n < 1024) return n + ' B'
  if (n < 1024 * 1024) return (n / 1024).toFixed(1) + ' KB'
  return (n / 1024 / 1024).toFixed(1) + ' MB'
}
async function toggleLike () {
  try {
    if (detail.value.liked) await api.unlikeNote(id.value); else await api.likeNote(id.value)
    detail.value.liked = !detail.value.liked
    detail.value.likeCount = (detail.value.likeCount || 0) + (detail.value.liked ? 1 : -1)
  } catch (e) { /* 静默 */ }
}
async function analyze () {
  try {
    const submitted = unwrap(await api.analyzeNote(id.value))
    const taskId = submitted.taskId
    if (taskId) {
      ElMessage.success('分析任务已提交，正在处理')
      let finished = false
      for (let i = 0; i < 20; i++) {
        await new Promise(resolve => setTimeout(resolve, 1500))
        const task = unwrap(await api.analysisTask(taskId))
        const status = String(task.status || '').toUpperCase()
        if (status === 'SUCCESS') { finished = true; break }
        if (status === 'FAILED') throw new Error(task.errorMsg || 'AI 分析失败')
      }
      if (!finished) return ElMessage.info('分析仍在处理中，请稍后刷新查看')
    }
    analysis.value = unwrap(await api.analysisResult(id.value))
    if (!analysis.value || !Object.keys(analysis.value).length) ElMessage.info('分析仍在处理中，请稍后刷新查看')
  } catch (e) { ElMessage.error(e.message || 'AI 分析暂时不可用') }
}
async function addComment () {
  if (!commentText.value) return
  await api.addNoteComment(id.value, { content: commentText.value })
  commentText.value = ''
  comments.value = unwrap(await api.noteComments(id.value)) || []
}
watch(() => route.params.id, async value => { id.value = value; detail.value = null; analysis.value = null; images.value = []; files.value = []; comments.value = []; await load() }, { immediate: true })
</script>

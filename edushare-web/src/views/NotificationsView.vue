<template>
  <div class="page">
    <div class="page-header">
      <div class="page-title">通知</div>
      <el-button size="small" @click="markAll">全部已读</el-button>
    </div>
    <LoadingState :loading="loading">
      <div v-for="n in list" :key="n.id" class="card" :style="!n.read ? {borderLeft:'3px solid var(--brand)'} : {}">
        <div style="display:flex;justify-content:space-between;gap:8px">
          <div style="font-weight:600">{{ titleOf(n) }}</div>
          <div class="muted">{{ formatTime(n.createdAt) }}</div>
        </div>
        <div style="margin:6px 0">{{ bodyOf(n) }}</div>
        <el-button v-if="!n.read" size="small" text type="primary" @click="markOne(n)">标为已读</el-button>
      </div>
      <EmptyState v-if="!list.length" description="暂无通知" />
    </LoadingState>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { api } from '../api'
import { formatTime } from '../utils'
import EmptyState from '../components/common/EmptyState.vue'
import LoadingState from '../components/common/LoadingState.vue'

const props = defineProps({ onUnreadChange: { type: Function, default: null } })
const loading = ref(true)
const list = ref([])
function titleOf (n) {
  if (n.type === 'AUDIT') return '审核结果'
  if (n.type === 'PUBLISH') return '新笔记'
  if (n.type === 'SYSTEM') return '系统消息'
  return '新评论'
}
function bodyOf (n) {
  if (n.type === 'PUBLISH') return (n.actorName || '你关注的用户') + ' 发布了新笔记《' + (n.noteTitle || '笔记') + '》'
  if (n.type === 'AUDIT') return '《' + (n.noteTitle || '内容') + '》' + (n.commentContent || '审核状态已更新')
  if (n.type === 'SYSTEM') return n.commentContent || '系统消息'
  return (n.actorName || '有用户') + ' 评论了你插眼的笔记《' + (n.noteTitle || '笔记') + '》' + (n.commentContent ? '：' + n.commentContent : '')
}
async function load () {
  loading.value = true
  try { const r = await api.notifications({ limit: 100 }); list.value = (r?.data || r) || [] }
  finally { loading.value = false }
}
async function markOne (n) { await api.markRead(n.id); n.read = true; props.onUnreadChange?.() }
async function markAll () { await api.markAllRead(); list.value.forEach(n => { n.read = true }); props.onUnreadChange?.() }
onMounted(load)
</script>

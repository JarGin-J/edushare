<template>
  <div class="page">
    <el-button text @click="$router.back()"><el-icon><ArrowLeft /></el-icon> 返回课程</el-button>
    <div v-if="course" style="margin-top:12px">
      <CourseHeader :course="course" :members="members" />
      <div class="space-tabs">
        <span v-for="t in tabs" :key="t.key" class="chip" :class="{active: tab===t.key, ai: t.key==='ai'}" @click="selectTab(t.key)">{{ t.label }}</span>
      </div>

      <div v-if="tab==='notes'">
        <div class="section-title"><span>课程笔记（{{ notes.length }}）</span></div>
        <NoteList :notes="notes" @open="n => $router.push('/notes/'+n.id)" @like="toggleLike" />
      </div>
      <div v-else-if="tab==='chapters'">
        <div class="section-title"><span>章节目录</span></div>
        <div class="card">
          <el-timeline>
            <el-timeline-item v-for="ch in chapters" :key="ch.id" placement="top">{{ ch.chapterName || ch.sortOrder }}</el-timeline-item>
          </el-timeline>
          <EmptyState v-if="!chapters.length" description="暂无章节" :image-size="50" />
        </div>
      </div>
      <div v-else-if="tab==='ai'">
        <div class="section-title"><span>AI 课程总结</span></div>
        <div class="ai-advice">
          <div style="display:flex;gap:8px;align-items:flex-start">
            <el-icon style="color:var(--ai);font-size:18px;margin-top:2px"><MagicStick /></el-icon>
            <div style="flex:1">
              <div v-if="insight" style="white-space:pre-wrap;font-size:14px;line-height:1.8;color:var(--text-2)">{{ insight.summary || insight.content || insight.answer || '暂无总结内容' }}</div>
              <div v-else style="font-size:13px;color:var(--text-2)">AI 正在等待生成总结，点击下方按钮基于本课程共享笔记生成。</div>
              <el-button size="small" style="margin-top:10px;color:var(--ai);border-color:var(--ai)" plain :loading="insightLoading" @click="loadInsight">生成 / 刷新总结</el-button>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { api } from '../api'
import CourseHeader from '../components/course/CourseHeader.vue'
import NoteList from '../components/note/NoteList.vue'
import EmptyState from '../components/common/EmptyState.vue'

const route = useRoute()
const id = ref(route.params.id)
const course = ref(null)
const members = ref(0)
const chapters = ref([])
const notes = ref([])
const tab = ref('notes')
const insight = ref(null)
const insightLoading = ref(false)
const tabs = [
  { key: 'notes', label: '课程笔记' },
  { key: 'chapters', label: '章节目录' },
  { key: 'ai', label: 'AI 总结' }
]
function unwrap (r) { return (r?.data || r) || {} }
function listOf (r) { const d = unwrap(r); return d.records || d.list || [] }
async function load () {
  const [c, m, ch, nt] = await Promise.all([
    api.courseDetail(id.value).catch(() => null),
    api.courseMembers(id.value).catch(() => null),
    api.courseChapters(id.value).catch(() => null),
    api.searchNotes({ offeringId: id.value, page: 1, size: 30 }).catch(() => null),
  ])
  course.value = unwrap(c)
  members.value = Number(unwrap(m).count ?? (Array.isArray(unwrap(m)) ? unwrap(m).length : 0)) || 0
  chapters.value = listOf(ch).length ? listOf(ch) : (Array.isArray(unwrap(ch)) ? unwrap(ch) : [])
  notes.value = listOf(nt)
}
async function selectTab (key) {
  tab.value = key
  if (key === 'ai' && !insight.value) await loadInsight()
}
async function loadInsight () {
  insightLoading.value = true
  try { insight.value = unwrap(await api.courseNotesSummary(id.value)) } catch (e) { insight.value = null }
  finally { insightLoading.value = false }
}
async function toggleLike (n) {
  try {
    if (n.liked) await api.unlikeNote(n.id); else await api.likeNote(n.id)
    n.liked = !n.liked
    n.likeCount = (n.likeCount || 0) + (n.liked ? 1 : -1)
  } catch (e) { /* 静默 */ }
}
watch(() => route.params.id, async value => { id.value = value; course.value = null; insight.value = null; tab.value = 'notes'; await load() }, { immediate: true })
</script>

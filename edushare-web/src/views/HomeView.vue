<template>
  <div class="page">
    <div class="hero-banner">
      <div class="greet">{{ greeting }}，{{ auth.displayName }}</div>
      <div class="sub">今天也来积累一点知识吧 · 课程组织知识，分享沉淀成长</div>
      <div class="hero-search">
        <el-input v-model="keyword" placeholder="搜索笔记标题与内容" :prefix-icon="SearchIcon" clearable size="large" @keyup.enter="goSearch" />
        <el-button type="primary" size="large" @click="goSearch">搜索</el-button>
      </div>
    </div>

    <div class="section-title">
      <span>我的课程</span>
      <span class="more" @click="$router.push('/courses')">查看全部 <el-icon><ArrowRight /></el-icon></span>
    </div>
    <div v-if="myCourses.length" class="mini-course-row">
      <div v-for="c in myCourses.slice(0,8)" :key="c.id" class="mini-course" @click="openCourse(c)">
        <div class="mc-cover">
          <ContentImage v-if="c.coverUrl" :src="c.coverUrl" :seed="c.courseName" />
          <CourseCover v-else :name="c.courseName || c.courseCode || ('课程 '+c.id)" />
        </div>
        <div class="mc-name">{{ c.courseName || c.courseCode || ('课程 '+c.id) }}</div>
        <div class="mc-meta">{{ c.teacherName || '任课教师' }}</div>
      </div>
    </div>
    <EmptyState v-else description="还没有课程，去课程页看看吧" :image-size="50" />

    <div class="section-title">
      <span>最近共享的笔记</span>
      <span class="more" @click="$router.push('/notes')">更多 <el-icon><ArrowRight /></el-icon></span>
    </div>
    <div v-if="recommendFeed.length">
      <div v-for="entry in recommendFeed" :key="entry.key" class="feed-item" @click="entry.kind === 'ad' ? openAd(entry.item) : openNote(entry.item)">
        <div class="feed-thumb">
          <ContentImage v-if="entry.kind === 'ad' ? entry.item.coverUrl : firstImage(entry.item.content)" :src="entry.kind === 'ad' ? entry.item.coverUrl : firstImage(entry.item.content)" :seed="entry.item.title" />
          <div v-else class="xhs-cover-fallback" :style="{background: grad(entry.item.title), width:'100%', height:'100%'}"><el-icon><Document /></el-icon></div>
          <span v-if="entry.kind === 'ad'" class="ad-corner">广告</span>
        </div>
        <div class="feed-main">
          <div class="ft-title">{{ entry.item.title || (entry.kind === 'ad' ? '广告' : excerpt(entry.item.content, 30)) }}</div>
          <div class="ft-meta">{{ entry.kind === 'ad' ? (entry.item.displayText || entry.item.merchantName || '广告') : ((entry.item.courseName || '共享笔记') + ' · ' + (entry.item.authorNickname || '同学') + ' · ' + formatTime(entry.item.createdAt)) }}</div>
        </div>
      </div>
    </div>
    <EmptyState v-else description="暂无共享笔记" :image-size="50" />

    <div class="section-title"><span>AI 学习建议</span></div>
    <div class="ai-advice">
      <div style="display:flex;gap:8px;align-items:flex-start">
        <el-icon style="color:var(--ai);font-size:18px;margin-top:2px"><MagicStick /></el-icon>
        <div style="flex:1">
          <div v-if="report?.suggestions?.length">
            <div v-for="(s,i) in report.suggestions" :key="i" style="font-size:13px;line-height:1.9;color:var(--text-2)">· {{ s }}</div>
          </div>
          <div v-else style="font-size:13px;color:var(--text-2)">记录学习笔记后，AI 会结合你的课程与笔记生成个性化学习建议。</div>
          <el-button text type="primary" size="small" style="margin-top:8px;padding:0;color:var(--ai)" @click="$router.push('/ai')">查看详细分析 <el-icon><ArrowRight /></el-icon></el-button>
        </div>
      </div>
    </div>

    <div class="section-title"><span>最近学习动态</span></div>
    <div v-if="logs.length" class="card">
      <el-timeline>
        <el-timeline-item v-for="(l,i) in logs" :key="i" :timestamp="formatTime(l.createdAt || l.operateTime)" placement="top">
          {{ l.module || l.operation || '学习操作' }} · {{ l.success === false ? '失败' : '成功' }}
        </el-timeline-item>
      </el-timeline>
    </div>
    <EmptyState v-else description="暂无学习动态" :image-size="50" />

    <div class="section-title"><span>学习概览</span></div>
    <el-row :gutter="12">
      <el-col v-for="c in cards" :key="c.label" :xs="12" :sm="8" :md="6">
        <div class="stat-card" :class="{v2: c.ai}" style="margin-bottom:12px">
          <div class="label">{{ c.label }}</div>
          <div class="value">{{ c.value }}</div>
          <div class="stat-icon"><el-icon><component :is="c.icon" /></el-icon></div>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { computed, ref, onMounted } from 'vue'
import { Search as SearchIcon } from '@element-plus/icons-vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '../store/auth'
import { api } from '../api'
import { firstImage, excerpt, grad, formatTime, mergeAds } from '../utils'
import ContentImage from '../components/ContentImage.vue'
import CourseCover from '../components/CourseCover.vue'
import EmptyState from '../components/common/EmptyState.vue'

const router = useRouter()
const auth = useAuthStore()
const keyword = ref('')
const report = ref(null)
const stats = ref(null)
const myCourses = ref([])
const recentNotes = ref([])
const recommendAds = ref([])
const recommendFeed = computed(() => mergeAds(recentNotes.value, recommendAds.value, 'home-rec', 'ALL'))
const logs = ref([])
const greeting = computed(() => {
  const h = new Date().getHours()
  if (h < 6) return '夜深了'
  if (h < 12) return '早上好'
  if (h < 14) return '中午好'
  if (h < 18) return '下午好'
  return '晚上好'
})
const cards = computed(() => [
  { label: '笔记', value: stats.value?.noteCount ?? report.value?.totalNotes ?? 0, icon: 'Document' },
  { label: '收藏', value: stats.value?.favoriteCount ?? 0, icon: 'Star' },
  { label: '课程', value: stats.value?.courseCount ?? myCourses.value.length ?? 0, icon: 'Collection' },
  { label: '校园帖', value: stats.value?.campusPostCount ?? 0, icon: 'ChatDotRound', ai: true }
])
function goSearch () {
  if (keyword.value) router.push({ path: '/notes', query: { keyword: keyword.value } })
}
function openCourse (c) { router.push('/courses/' + c.id) }
function openNote (n) { router.push('/notes/' + n.id) }
function openAd (a) { router.push('/ad/' + a.id) }
function unwrap (r) { return (r?.data || r) || {} }
function listOf (r) { const d = unwrap(r); return d.records || d.list || [] }
onMounted(async () => {
  const [rep, st, mc, rn, lg, ads] = await Promise.all([
    api.personalReport().catch(() => null),
    api.personalStats().catch(() => null),
    api.myCourses({ page: 1, size: 8 }).catch(() => null),
    api.searchNotes({ page: 1, size: 5 }).catch(() => null),
    api.operationLogs({ page: 1, size: 5 }).catch(() => null),
    api.advertisements('RECOMMEND', 'ALL').catch(() => null)
  ])
  report.value = unwrap(rep)
  stats.value = unwrap(st)
  myCourses.value = listOf(mc)
  recentNotes.value = listOf(rn)
  logs.value = listOf(lg)
  const adBody = ads?.data || ads
  recommendAds.value = Array.isArray(adBody?.data) ? adBody.data : (Array.isArray(adBody) ? adBody : [])
})
</script>

<style scoped>
.ad-corner { position: absolute; right: 6px; bottom: 6px; background: rgba(0,0,0,.58); color:#fff; font-size: 11px; padding: 2px 6px; border-radius: 4px; }
.feed-thumb { position: relative; }
</style>

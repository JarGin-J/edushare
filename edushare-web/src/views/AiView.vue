<template>
  <div class="page ai-page">
    <div class="page-header">
      <div><div class="page-title">AI 学习助手</div><div class="muted page-subtitle">围绕课程与笔记提问，让学习分析更有上下文</div></div>
      <el-button class="mobile-history-trigger" @click="historyVisible=true"><el-icon><Clock /></el-icon> 历史会话</el-button>
    </div>

    <div class="ai-workbench">
      <aside class="ai-side">
        <el-button type="primary" class="new-chat-btn" @click="newSession"><el-icon><Plus /></el-icon> 新建会话</el-button>
        <div class="side-sec">会话历史</div>
        <div class="session-list">
          <div v-for="s in sessions" :key="s.id" class="session-item" :class="{active: currentSession===s.id}" @click="switchSession(s.id)">
            <span class="session-title">{{ s.title || ('会话 ' + s.id) }}</span>
            <el-button text circle size="small" class="session-delete" @click.stop="removeSession(s)"><el-icon><Delete /></el-icon></el-button>
          </div>
          <EmptyState v-if="!sessions.length" description="还没有会话" :image-size="44" />
        </div>
        <div class="side-sec">学习工具</div>
        <button class="side-link" @click="tab='report'">学习报告 <el-icon><ArrowRight /></el-icon></button>
        <button class="side-link" @click="$router.push('/courses')">课程空间 <el-icon><ArrowRight /></el-icon></button>
      </aside>

      <main class="ai-main">
        <div class="ai-main-head">
          <div class="space-tabs">
            <button class="chip" :class="{active: tab==='chat'}" @click="tab='chat'">AI 对话</button>
            <button class="chip" :class="{active: tab==='report'}" @click="loadReport();tab='report'">学习报告</button>
          </div>
          <el-tag v-if="activeContextLabel" type="info" effect="plain">上下文：{{ activeContextLabel }}</el-tag>
        </div>

        <section v-if="tab==='report'" class="report-panel">
          <div class="report-grid">
            <div v-for="c in reportCards" :key="c.label" class="stat-card"><div class="label">{{ c.label }}</div><div class="value">{{ c.value }}</div></div>
          </div>
          <div class="card report-content">
            <div class="section-title report-title"><span>薄弱知识点</span></div>
            <div v-if="report?.weakPoints?.length" class="weak-points"><el-tag v-for="(w,i) in report.weakPoints" :key="i" type="warning" effect="plain">{{ w }}</el-tag></div>
            <EmptyState v-else description="暂无薄弱点数据" :image-size="44" />
            <div class="section-title report-title"><span>学习建议</span></div>
            <ul v-if="report?.suggestions?.length" class="suggestion-list"><li v-for="(s,i) in report.suggestions" :key="i">{{ s }}</li></ul>
            <EmptyState v-else description="完成笔记与学习活动后，将在这里呈现建议" :image-size="44" />
            <p v-if="report?.disclaimer" class="muted">{{ report.disclaimer }}</p>
          </div>
        </section>

        <section v-else class="chat-panel">
          <div class="ai-ctx">
            <div class="ctx-copy"><strong>对话上下文</strong><span>选择一个课程或一篇笔记作为本次会话的背景</span></div>
            <div class="ctx-controls">
              <el-select v-model="ctxType" size="large" style="width:116px" @change="ctxId=''">
                <el-option label="不关联" value="" /><el-option label="课程" value="COURSE" /><el-option label="笔记" value="NOTE" />
              </el-select>
              <el-select v-if="ctxType==='COURSE'" v-model="ctxId" size="large" filterable clearable placeholder="选择课程" style="flex:1;min-width:160px">
                <el-option v-for="c in courses" :key="c.id" :label="c.courseName || c.courseCode || ('课程 '+c.id)" :value="String(c.id)" />
              </el-select>
              <el-select v-else-if="ctxType==='NOTE'" v-model="ctxId" size="large" filterable clearable placeholder="选择笔记" style="flex:1;min-width:160px">
                <el-option v-for="n in notes" :key="n.id" :label="n.title || ('笔记 '+n.id)" :value="String(n.id)" />
              </el-select>
              <el-button type="primary" plain :disabled="!ctxType || !ctxId" @click="applyContext">应用</el-button>
            </div>
          </div>
          <div class="quick-q">
            <button v-for="q in quickQuestions" :key="q" class="chip ai" @click="question=q;send()">{{ q }}</button>
          </div>
          <div ref="messageBox" class="message-list">
            <div v-for="(m,i) in messages" :key="m.id || i" class="ai-msg" :class="m.role==='USER' || m.role==='user' ? 'user' : 'assistant'">
              <div class="bubble">{{ m.content || m.message }}</div>
            </div>
            <div v-if="sending" class="ai-msg assistant"><div class="bubble typing">AI 正在思考…</div></div>
            <EmptyState v-if="!messages.length && !sending" description="你好！选择课程或笔记作为上下文，然后开始提问。" :image-size="58" />
          </div>
          <div class="composer">
            <el-input v-model="question" type="textarea" :autosize="{minRows:1,maxRows:4}" maxlength="2000" show-word-limit placeholder="输入问题，按 Enter 发送（Shift + Enter 换行）" @keydown.enter.exact.prevent="send" />
            <el-button type="primary" :loading="sending" :disabled="!question.trim()" @click="send"><el-icon><Promotion /></el-icon> 发送</el-button>
          </div>
        </section>
      </main>
    </div>

    <el-drawer v-model="historyVisible" title="会话历史" direction="ltr" size="min(86vw, 340px)">
      <el-button type="primary" class="new-chat-btn" @click="newSession();historyVisible=false">新建会话</el-button>
      <div class="session-list drawer-sessions">
        <div v-for="s in sessions" :key="s.id" class="session-item" :class="{active: currentSession===s.id}" @click="switchSession(s.id);historyVisible=false">
          <span class="session-title">{{ s.title || ('会话 ' + s.id) }}</span>
          <el-button text circle size="small" @click.stop="removeSession(s)"><el-icon><Delete /></el-icon></el-button>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'
import EmptyState from '../components/common/EmptyState.vue'

const tab = ref('chat')
const report = ref(null)
const sessions = ref([])
const currentSession = ref(null)
const messages = ref([])
const question = ref('')
const sending = ref(false)
const courses = ref([])
const notes = ref([])
const ctxType = ref('')
const ctxId = ref('')
const activeContext = ref({ type: '', id: '' })
const historyVisible = ref(false)
const messageBox = ref(null)
const quickQuestions = ['帮我梳理核心知识点', '解释这部分内容并举例', '生成一份复习提纲']
const reportCards = computed(() => [
  { label: '笔记总数', value: report.value?.totalNotes ?? 0 },
  { label: '浏览次数', value: report.value?.viewCount ?? 0 },
  { label: '已掌握', value: report.value?.masteredCount ?? 0 },
  { label: '分析篇数', value: report.value?.analyzedCount ?? 0 }
])
const activeContextLabel = computed(() => {
  if (activeContext.value.type === 'COURSE') return courses.value.find(x => String(x.id) === String(activeContext.value.id))?.courseName || '课程'
  if (activeContext.value.type === 'NOTE') return notes.value.find(x => String(x.id) === String(activeContext.value.id))?.title || '笔记'
  return ''
})
function unwrap (r) { return (r?.data || r) || {} }
function listOf (r) { const d = unwrap(r); return d.records || d.list || (Array.isArray(d) ? d : []) }
async function loadReport () { try { report.value = unwrap(await api.personalReport()) } catch { report.value = null } }
async function loadContexts () {
  const [c,n] = await Promise.all([api.myCourses({ page: 1, size: 50 }).catch(() => null), api.searchNotes({ page: 1, size: 50 }).catch(() => null)])
  courses.value = listOf(c); notes.value = listOf(n)
}
async function loadSessions (preferId) {
  sessions.value = listOf(await api.chatSessions().catch(() => null))
  const currentExists = sessions.value.some(s => String(s.id) === String(currentSession.value))
  const target = preferId ?? (currentExists ? currentSession.value : sessions.value[0]?.id)
  if (target && sessions.value.some(s => String(s.id) === String(target))) {
    currentSession.value = target
    const active = sessions.value.find(item => String(item.id) === String(target))
    activeContext.value = { type: active?.contextType || '', id: active?.contextId ? String(active.contextId) : '' }
    ctxType.value = activeContext.value.type
    ctxId.value = activeContext.value.id
    await loadMessages()
  } else { currentSession.value = null; messages.value = [] }
}
async function newSession () {
  try {
    const params = { title: '新会话' }
    if (activeContext.value.type && activeContext.value.id) { params.contextType = activeContext.value.type; params.contextId = activeContext.value.id }
    const created = unwrap(await api.openChatSession(params))
    await loadSessions(created.id)
    tab.value = 'chat'
  } catch (e) { ElMessage.error(e.message || '创建会话失败') }
}
async function applyContext () {
  activeContext.value = { type: ctxType.value, id: ctxId.value }
  await newSession()
}
async function switchSession (id) {
  currentSession.value = id
  const session = sessions.value.find(s => String(s.id) === String(id))
  activeContext.value = { type: session?.contextType || '', id: session?.contextId ? String(session.contextId) : '' }
  ctxType.value = activeContext.value.type
  ctxId.value = activeContext.value.id
  await loadMessages()
}
async function loadMessages () {
  if (!currentSession.value) { messages.value = []; return }
  try { messages.value = listOf(await api.chatMessages(currentSession.value)); await scrollToBottom() } catch { messages.value = [] }
}
async function scrollToBottom () { await nextTick(); if (messageBox.value) messageBox.value.scrollTop = messageBox.value.scrollHeight }
async function send () {
  const text = question.value.trim()
  if (!text || sending.value) return
  if (!currentSession.value) await newSession()
  if (!currentSession.value) return
  question.value = ''
  messages.value.push({ role: 'USER', content: text })
  sending.value = true
  await scrollToBottom()
  try {
    const result = unwrap(await api.chatSend(currentSession.value, text))
    if (result.answer) messages.value.push({ role: 'ASSISTANT', content: result.answer })
    else await loadMessages()
    await scrollToBottom()
  } catch (e) {
    messages.value.push({ role: 'ASSISTANT', content: '这次回答没有成功生成，请稍后重试。' })
  } finally { sending.value = false }
}
async function removeSession (session) {
  try {
    await ElMessageBox.confirm('删除后无法恢复该会话，确定继续吗？', '删除会话', { type: 'warning' })
    await api.deleteChatSession(session.id)
    const wasCurrent = String(currentSession.value) === String(session.id)
    await loadSessions(wasCurrent ? null : currentSession.value)
    ElMessage.success('会话已删除')
  } catch (e) { if (e !== 'cancel' && e !== 'close') ElMessage.error(e.message || '删除失败') }
}
onMounted(async () => { await Promise.all([loadReport(), loadContexts()]); await loadSessions() })
</script>

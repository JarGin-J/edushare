<template>
  <div class="page">
    <div class="page-header">
      <div class="page-title">笔记</div>
      <el-button type="primary" size="small" @click="openEditor()"><el-icon style="margin-right:4px"><EditPen /></el-icon>写笔记</el-button>
    </div>
    <div class="filter-bar">
      <el-input v-model="query.keyword" placeholder="搜索笔记标题 / 内容" clearable style="flex:1;min-width:180px" :prefix-icon="SearchIcon" @keyup.enter="query.page=1;load()" />
      <el-button type="primary" @click="load">搜索</el-button>
    </div>
    <LoadingState :loading="loading">
      <NoteList :notes="list" :ads="noteAds" scope="ALL" slot-prefix="notes" @open="openDetail" @like="toggleLike" @open-ad="openAd" />
    </LoadingState>
    <div class="pagination">
      <el-pagination background layout="prev, pager, next" :page-size="query.size" :total="total" v-model:current-page="query.page" @current-change="load" />
    </div>

    <el-dialog v-model="editorVisible" :title="editing?.id ? '编辑笔记' : '写笔记'" width="92%" top="5vh">
      <el-form :model="form" label-position="top">
        <el-form-item label="标题"><el-input v-model="form.title" placeholder="给笔记起个标题" /></el-form-item>
        <el-form-item label="内容"><el-input v-model="form.content" type="textarea" :rows="8" placeholder="记录你的学习心得..." /></el-form-item>
        <el-form-item label="图片 / 附件"><AttachmentEditor v-model="attachments" /></el-form-item>
        <el-form-item label="归属">
          <el-radio-group v-model="form.scopeType">
            <el-radio-button value="COURSE">课程笔记</el-radio-button>
            <el-radio-button value="OTHER">其它</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="form.scopeType==='COURSE'" label="所属课程">
          <el-select v-model="form.offeringId" placeholder="请选择课程" filterable clearable style="width:100%" :loading="loadingCourses">
            <el-option v-for="c in offerings" :key="c.id" :value="c.id" :label="courseLabel(c)" />
          </el-select>
          <div v-if="!loadingCourses && !offerings.length" class="muted" style="font-size:12px;margin-top:4px">暂无可选课程。课程由学习通课程数据关联；暂时没有可关联课程时，请选择「其它」</div>
        </el-form-item>
        <el-form-item label="公开分享"><el-switch v-model="form.share" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editorVisible=false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { Search as SearchIcon } from '@element-plus/icons-vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api } from '../api'
import { encodeAttachments, parseAttachments, cleanContent } from '../utils'
import AttachmentEditor from '../components/AttachmentEditor.vue'
import NoteList from '../components/note/NoteList.vue'
import EmptyState from '../components/common/EmptyState.vue'
import LoadingState from '../components/common/LoadingState.vue'

const router = useRouter()
const route = useRoute()
const loading = ref(true)
const list = ref([])
const noteAds = ref([])
const total = ref(0)
const query = reactive({ keyword: '', page: 1, size: 20 })
const editorVisible = ref(false)
const saving = ref(false)
const editing = ref(null)
const form = reactive({ title: '', content: '', scopeType: 'COURSE', offeringId: null, share: false })
const attachments = ref([])
const offerings = ref([])
const loadingCourses = ref(false)
async function load () {
  loading.value = true
  try {
    const [resp, adResp] = await Promise.all([
      api.searchNotes({ ...query }),
      api.advertisements('RECOMMEND', 'ALL').catch(() => null)
    ])
    const data = resp.data || resp
    list.value = data.records || data.list || []
    const adBody = adResp?.data || adResp
    noteAds.value = Array.isArray(adBody?.data) ? adBody.data : (Array.isArray(adBody) ? adBody : [])
    total.value = data.total || 0
  } finally { loading.value = false }
}
function courseLabel (c) {
  return [c.courseName || c.name || '课程', c.teacherName].filter(Boolean).join(' · ')
}
async function loadMyCourses () {
  loadingCourses.value = true
  try {
    const r = await api.myCourses({ page: 1, size: 100 })
    const d = (r && r.data) || r
    offerings.value = d.records || d.list || []
  } catch (e) { offerings.value = [] }
  finally { loadingCourses.value = false }
}
async function openEditor (n) {
  editing.value = n || null
  Object.assign(form, n ? { title: n.title, content: cleanContent(n.content), scopeType: n.scopeType || 'COURSE', offeringId: n.offeringId, share: n.visibility === 'SHARED' } : { title: '', content: '', scopeType: 'COURSE', offeringId: null, share: false })
  attachments.value = n ? parseAttachments(n.content).map(a => ({ url: a.url || '', objectKey: a.objectKey || '', name: a.name || '', isImage: a.isImage !== false, contentType: a.contentType || '', fileSize: a.fileSize || 0 })) : []
  await loadMyCourses()
  if (n && n.offeringId && !offerings.value.some(c => c.id === n.offeringId)) {
    try {
      const r = await api.courseDetail(n.offeringId)
      const d = (r && r.data) || r
      if (d && d.id) offerings.value.unshift(d)
    } catch (e) { /* 忽略 */ }
  }
  editorVisible.value = true
}
async function save () {
  if (!form.title.trim()) return ElMessage.warning('请输入标题')
  if (!form.content.trim()) return ElMessage.warning('请输入笔记内容')
  if (form.scopeType === 'COURSE' && !form.offeringId) return ElMessage.warning('请选择所属课程；没有课程时可选择「其它」')
  saving.value = true
  try {
    const payload = { ...form, offeringId: form.scopeType === 'COURSE' ? form.offeringId : null, content: encodeAttachments(form.content, attachments.value) }
    if (editing.value) await api.updateNote(editing.value.id, payload)
    else await api.createNote(payload)
    ElMessage.success('已保存')
    editorVisible.value = false
    await load()
  } finally { saving.value = false }
}
function openDetail (n) { router.push('/notes/' + n.id) }
function openAd (a) { router.push('/ad/' + a.id) }
async function toggleLike (n) {
  try {
    if (n.liked) await api.unlikeNote(n.id); else await api.likeNote(n.id)
    n.liked = !n.liked
    n.likeCount = (n.likeCount || 0) + (n.liked ? 1 : -1)
  } catch (e) { /* 静默 */ }
}
onMounted(() => {
  if (route.query.keyword) query.keyword = route.query.keyword
  load()
})
</script>

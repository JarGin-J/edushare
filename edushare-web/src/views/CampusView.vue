<template>
  <div class="page">
    <div class="page-header">
      <div class="page-title">校园圈</div>
      <el-button type="primary" size="small" @click="publishVisible=true"><el-icon style="margin-right:4px"><Plus /></el-icon>发帖</el-button>
    </div>
    <div class="filter-bar">
      <el-radio-group v-model="onlySchool" size="small" @change="load">
        <el-radio-button :value="true">本校</el-radio-button>
        <el-radio-button :value="false">全校园</el-radio-button>
      </el-radio-group>
      <span class="muted">发现同学们分享的知识与校园生活</span>
    </div>

    <LoadingState :loading="loading">
      <div class="campus-grid">
        <article v-for="entry in campusFeed" :key="entry.key" class="xhs-card" @click="entry.kind === 'ad' ? openAd(entry.item) : openDetail(entry.item)">
          <div class="xhs-cover" :style="{height: coverHeight()}">
            <template v-if="entry.kind === 'ad' || (entry.item.imageUrls && entry.item.imageUrls.length)">
              <ContentImage v-if="entry.kind === 'ad'" :src="entry.item.coverUrl" :seed="entry.item.title || entry.item.displayText" />
              <el-image v-else-if="!isImgFailed(entry.item.id, 0)" :src="imgSrc(entry.item.id, 0, entry.item.imageUrls[0])" fit="cover" @error="onImgError(entry.item, 0, entry.item.imageUrls[0])" />
              <div v-else-if="entry.kind === 'content'" class="xhs-cover-fallback" :style="{background: grad(entry.item.title || entry.item.content)}"><el-icon><Picture /></el-icon></div>
            </template>
            <div v-else class="xhs-cover-fallback" :style="{background: grad(entry.item.title || entry.item.content)}">
              <el-icon><ChatLineSquare /></el-icon>
            </div>
            <span v-if="entry.kind === 'ad'" class="ad-corner">广告</span>
            <span v-else-if="entry.item.visibility === 'ALL'" class="xhs-tag" style="position:absolute;top:8px;left:8px;background:#fff">全校园</span>
          </div>
          <div class="xhs-body">
            <div class="xhs-title">{{ entry.item.title || (entry.kind === 'ad' ? entry.item.displayText : entry.item.content) }}</div>
            <div class="xhs-author">
              <AvatarImage :src="entry.kind === 'ad' ? entry.item.merchantAvatarUrl : entry.item.authorAvatar" :seed="entry.kind === 'ad' ? entry.item.merchantName : entry.item.authorNickname" :size="24" />
              <span class="nm">{{ entry.kind === 'ad' ? (entry.item.merchantName || '广告') : (entry.item.authorNickname || '同学') }}</span>
              <span v-if="entry.kind === 'content'" class="xhs-like" :class="{on: entry.item.isLiked}" @click.stop="toggleLike(entry.item)">
                <el-icon><Star /></el-icon>{{ entry.item.likeCount || 0 }}
              </span>
            </div>
          </div>
        </article>
      </div>
      <EmptyState v-if="!list.length" description="还没有帖子，来发第一条吧" />
    </LoadingState>
    <div class="pagination">
      <el-pagination background layout="prev, pager, next" :page-size="size" :total="total" v-model:current-page="page" @current-change="load" />
    </div>

    <el-dialog v-model="publishVisible" title="发帖子" width="90%" top="5vh">
      <el-form :model="form" label-position="top">
        <el-form-item label="标题（选填）"><el-input v-model="form.title" maxlength="200" placeholder="给你的帖子起个标题" /></el-form-item>
        <el-form-item label="内容"><el-input v-model="form.content" type="textarea" :rows="6" maxlength="2000" show-word-limit placeholder="分享你的校园生活..." /></el-form-item>
        <el-form-item label="图片 / 附件">
          <AttachmentEditor v-model="publishAttachments" images-only hide-file-button />
        </el-form-item>
        <el-form-item label="可见范围">
          <el-radio-group v-model="form.visibility">
            <el-radio-button value="SCHOOL">本校</el-radio-button>
            <el-radio-button value="ALL">全校园</el-radio-button>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="publishVisible=false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="publish">发布</el-button>
      </template>
    </el-dialog>


  </div>
</template>

<script setup>
import { computed, ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { useRouter } from 'vue-router'
import { mergeAds } from '../utils'
import { api } from '../api'
import AttachmentEditor from '../components/AttachmentEditor.vue'
import AvatarImage from '../components/AvatarImage.vue'
import ContentImage from '../components/ContentImage.vue'
import EmptyState from '../components/common/EmptyState.vue'
import LoadingState from '../components/common/LoadingState.vue'

const loading = ref(true)
const list = ref([])
const campusAds = ref([])
const campusFeed = computed(() => mergeAds(list.value, campusAds.value, 'campus', onlySchool.value ? 'SCHOOL' : 'ALL'))
const total = ref(0)
const page = ref(1)
const size = ref(20)
const onlySchool = ref(true)
const publishVisible = ref(false)
const saving = ref(false)
const form = reactive({ title: '', content: '', visibility: 'SCHOOL' })
const publishAttachments = ref([])
const router = useRouter()

const imgStates = reactive({})
const gradients = [
  'linear-gradient(135deg,#365F91,#6B91B8)',
  'linear-gradient(135deg,#7568D8,#9389E6)',
  'linear-gradient(135deg,#399B79,#7FC4A8)',
  'linear-gradient(135deg,#6B91B8,#A9C4DA)',
  'linear-gradient(135deg,#5A6B8C,#8FA0BC)',
  'linear-gradient(135deg,#8E705B,#C0A58F)'
]
function grad (text) {
  let h = 0
  const s = String(text || '智学汇')
  for (let i = 0; i < s.length; i++) h = (h * 31 + s.charCodeAt(i)) >>> 0
  return gradients[h % gradients.length]
}
function initial (name) {
  const s = String(name || '学').trim()
  return s ? s.charAt(0).toUpperCase() : '学'
}
function coverHeight () { return '190px' }
function imgSrc (pid, i, url) {
  const k = pid + '_' + i
  return imgStates[k] && imgStates[k].src ? imgStates[k].src : url
}
function isImgFailed (pid, i) {
  const k = pid + '_' + i
  return !!(imgStates[k] && imgStates[k].failed)
}
async function onImgError (p, i, url) {
  const k = p.id + '_' + i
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
  loading.value = true
  try {
    const resp = await api.campusPosts({ onlySchool: onlySchool.value, page: page.value, size: size.value })
    const data = resp.data || resp
    list.value = data.records || data.list || []
    const adResp = await api.advertisements('CAMPUS', onlySchool.value ? 'SCHOOL' : 'ALL').catch(() => null)
    const adBody = adResp?.data || adResp
    campusAds.value = Array.isArray(adBody?.data) ? adBody.data : (Array.isArray(adBody) ? adBody : [])
    total.value = data.total || 0
    list.value.forEach(p => {
      (p.imageUrls || []).forEach((u, i) => { imgStates[p.id + '_' + i] = { src: u, retried: false, failed: false } })
    })
  } finally { loading.value = false }
}
function openAd (a) { router.push('/ad/' + a.id) }
async function toggleLike (p) {
  try {
    if (p.isLiked) await api.unlikePost(p.id); else await api.likePost(p.id)
    p.isLiked = !p.isLiked
    p.likeCount = (p.likeCount || 0) + (p.isLiked ? 1 : -1)
  } catch (e) { /* 静默 */ }
}
async function publish () {
  if (!form.content) return ElMessage.warning('请输入内容')
  saving.value = true
  try {
    if (publishAttachments.value.some(a => !a.isImage)) return ElMessage.warning('校园圈仅支持上传图片，请移除文件附件')
    const urls = publishAttachments.value.filter(a => a.isImage && a.url).map(a => a.url)
    await api.publishPost({ ...form, imageUrls: urls.length ? urls : undefined })
    ElMessage.success('发布成功')
    publishVisible.value = false
    Object.assign(form, { title: '', content: '', visibility: 'SCHOOL' })
    publishAttachments.value = []
    load()
  } finally { saving.value = false }
}
function openDetail (p) { router.push('/campus/' + p.id) }
onMounted(load)
</script>

<style scoped>
.ad-corner { position: absolute; right: 8px; bottom: 8px; background: rgba(0,0,0,.58); color:#fff; font-size: 11px; padding: 2px 6px; border-radius: 4px; }
.xhs-cover { position: relative; }
</style>

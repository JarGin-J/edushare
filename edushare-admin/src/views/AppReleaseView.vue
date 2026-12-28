<template>
  <div class="page">
    <div class="page-header">
      <span class="page-title">App 宣传与版本发布</span>
      <el-button @click="loadAll">刷新</el-button>
    </div>

    <el-card shadow="never" style="margin-bottom:16px">
      <template #header><span class="card-title">App 宣传页信息（官网落地页内容）</span></template>
      <el-form label-width="120px" style="max-width:860px">
        <el-form-item label="App 名称" required>
          <el-input v-model="config.appName" placeholder="如：智学汇" maxlength="60" />
        </el-form-item>
        <el-form-item label="宣传语">
          <el-input v-model="config.tagline" placeholder="如：校园知识共同体 · 让每份知识都被沉淀" maxlength="120" />
        </el-form-item>
        <el-form-item label="应用介绍">
          <el-input v-model="config.intro" type="textarea" :rows="4" placeholder="介绍 App 的定位与核心功能" />
        </el-form-item>
        <el-form-item label="开发团队">
          <el-input v-model="config.developerTeam" type="textarea" :rows="3" placeholder="开发团队名称与成员分工等" />
        </el-form-item>
        <el-form-item label="网页版入口">
          <el-input v-model="config.webUrl" placeholder="如：https://example.com/#/home；留空时落地页按钮进入本网页版首页" />
        </el-form-item>
        <el-form-item label="应用截图">
          <div style="width:100%">
            <div v-for="(shot, idx) in screenshots" :key="idx" class="shot-row">
              <el-upload
                class="shot-uploader"
                :action="uploadUrl"
                :headers="uploadHeaders"
                name="file"
                :show-file-list="false"
                :on-success="res => onShotUpload(res, idx)"
                :on-error="() => ElMessage.error('图片上传失败')"
                accept="image/*">
                <img v-if="shot.preview || shot.url" :src="shot.preview || shot.url" class="shot-preview" />
                <div v-else class="shot-placeholder">点击上传截图</div>
              </el-upload>
              <div class="shot-meta">
                <el-input v-model="shot.tagline" placeholder="该截图的宣传语，如：课程空间 · 笔记与资料一处沉淀" maxlength="100" />
                <div style="margin-top:8px;display:flex;gap:8px">
                  <el-button size="small" :disabled="idx === 0" @click="moveShot(idx, -1)">上移</el-button>
                  <el-button size="small" :disabled="idx === screenshots.length - 1" @click="moveShot(idx, 1)">下移</el-button>
                  <el-button size="small" type="danger" @click="removeShot(idx)">删除</el-button>
                </div>
              </div>
            </div>
            <el-button style="margin-top:8px" @click="addShot">+ 添加应用截图</el-button>
            <div class="hint">截图上传后自动保存为对象 key，展示时按需重新签名，不会因链接过期失效。</div>
          </div>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="savingConfig" @click="saveConfig">保存宣传页信息</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never" style="margin-bottom:16px">
      <template #header>
        <span class="card-title">{{ releaseForm.id ? '编辑版本' : '发布新版本' }}</span>
      </template>
      <el-form label-width="120px" style="max-width:860px">
        <el-form-item label="版本号" required>
          <el-input-number v-model="releaseForm.versionCode" :min="1" :step="1" />
          <span class="hint" style="margin-left:12px">整数，需大于客户端当前 versionCode 才会提示升级</span>
        </el-form-item>
        <el-form-item label="版本名" required>
          <el-input v-model="releaseForm.versionName" placeholder="如：1.1.0" maxlength="64" style="max-width:260px" />
        </el-form-item>
        <el-form-item label="本次更新内容">
          <el-input v-model="releaseForm.releaseNotes" type="textarea" :rows="5" placeholder="每行一条更新说明，App 弹窗与落地页会按行展示" />
        </el-form-item>
        <el-form-item label="下载地址" required>
          <div style="width:100%">
            <el-input v-model="releaseForm.downloadUrl" placeholder="直接填写 APK 下载直链 URL，或在下方上传 APK 包自动生成" />
            <div style="margin-top:8px;display:flex;align-items:center;gap:12px;flex-wrap:wrap">
              <el-input v-model="releaseForm.apkFileName" placeholder="自定义 APK 文件名（可选），如 edushare-2.0.0.apk" style="width:280px" clearable />
              <el-upload
                :action="apkUploadUrl"
                :headers="uploadHeaders"
                name="file"
                accept=".apk"
                :data="apkUploadData"
                :show-file-list="false"
                :before-upload="beforeApkUpload"
                :on-success="onApkUploadSuccess"
                :on-error="onApkUploadError">
                <el-button :loading="uploadingApk">上传 APK 包</el-button>
              </el-upload>
              <span v-if="releaseForm.fileName" class="hint">
                已选：{{ releaseForm.fileName }}<template v-if="releaseForm.fileSize">（{{ formatSize(releaseForm.fileSize) }}）</template>
              </span>
            </div>
            <div class="hint">可填写自定义 APK 文件名（不填则系统生成随机文件名；未写后缀自动补 .apk）；上传成功后自动填入对象 key，C 端读取版本信息时实时重签为 7 天有效下载链接；单文件不超过 50MB。</div>
          </div>
        </el-form-item>
        <el-form-item label="强制更新">
          <el-switch v-model="releaseForm.forceUpdate" active-text="强制" inactive-text="普通" />
          <span class="hint" style="margin-left:12px">开启后 App 弹窗不可关闭，必须升级</span>
        </el-form-item>
        <el-form-item label="设为当前版本">
          <el-switch v-model="releaseForm.isCurrent" active-text="发布为当前版本" inactive-text="仅保存为历史记录" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="savingRelease" @click="saveRelease">{{ releaseForm.id ? '保存修改' : '发布版本' }}</el-button>
          <el-button v-if="releaseForm.id" @click="resetReleaseForm">取消编辑</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never">
      <template #header><span class="card-title">版本与历史更新日志</span></template>
      <el-table :data="releases" style="width:100%">
        <el-table-column prop="versionName" label="版本名" width="110" />
        <el-table-column prop="versionCode" label="版本号" width="90" />
        <el-table-column label="当前版本" width="100">
          <template #default="{ row }">
            <el-tag v-if="row.isCurrent" type="success" size="small">当前</el-tag>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column label="强制更新" width="100">
          <template #default="{ row }">
            <el-tag v-if="row.forceUpdate" type="danger" size="small">强制</el-tag>
            <span v-else>否</span>
          </template>
        </el-table-column>
        <el-table-column prop="publishedAt" label="发布时间" width="180" />
        <el-table-column prop="releaseNotes" label="更新内容" min-width="240">
          <template #default="{ row }"><span style="white-space:pre-wrap">{{ row.releaseNotes }}</span></template>
        </el-table-column>
        <el-table-column label="下载地址" width="110">
          <template #default="{ row }">
            <el-button link type="primary" :disabled="!row.downloadUrl" @click="openReleaseFile(row)">打开链接</el-button>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button v-if="!row.isCurrent" link type="primary" @click="setCurrent(row)">设为当前</el-button>
            <el-button link type="primary" @click="editRelease(row)">编辑</el-button>
            <el-button link type="danger" :disabled="row.isCurrent" @click="removeRelease(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api, API_BASE } from '../api'
import { useAuthStore } from '../store/auth'

const auth = useAuthStore()
const uploadUrl = API_BASE + '/admin/upload?bizType=app-shot&objectKeyOnly=true'
const apkUploadUrl = API_BASE + '/admin/upload?bizType=apk&objectKeyOnly=true'
const uploadHeaders = computed(() => ({ Authorization: 'Bearer ' + (auth.token || '') }))

const config = reactive({ appName: '', tagline: '', intro: '', developerTeam: '', webUrl: '' })
const screenshots = ref([])
const releases = ref([])
const savingConfig = ref(false)
const savingRelease = ref(false)
const uploadingApk = ref(false)
const releaseForm = reactive({
  id: null, versionCode: 1, versionName: '', releaseNotes: '', downloadUrl: '',
  fileSize: null, fileName: '', apkFileName: '', forceUpdate: false, isCurrent: true
})
// 上传 APK 时把自定义文件名作为 fileName 表单字段传给后端存储
const apkUploadData = computed(() => {
  const name = (releaseForm.apkFileName || '').trim()
  return name ? { fileName: name } : {}
})

function unwrap (resp) {
  if (resp && typeof resp === 'object' && Object.prototype.hasOwnProperty.call(resp, 'code') && 'data' in resp) {
    if (resp.code !== 200) throw new Error(resp.message || '请求失败')
    return resp.data
  }
  return resp
}

async function previewUrl (key) {
  if (!key) return ''
  if (/^https?:\/\//i.test(key)) return key
  try {
    const d = unwrap(await api.adminResign(key))
    return typeof d === 'string' && d ? d : key
  } catch (e) { return key }
}

async function loadConfig () {
  try {
    const d = unwrap(await api.getAppLandingConfig()) || {}
    config.appName = d.appName || ''
    config.tagline = d.tagline || ''
    config.intro = d.intro || ''
    config.developerTeam = d.developerTeam || ''
    config.webUrl = d.webUrl || ''
    const list = Array.isArray(d.screenshots) ? d.screenshots : []
    screenshots.value = await Promise.all(list.map(async s => ({
      url: s.url || '', tagline: s.tagline || '', preview: await previewUrl(s.url || '')
    })))
  } catch (e) { ElMessage.error(e.message || '加载宣传页配置失败') }
}

async function loadReleases () {
  try {
    const d = unwrap(await api.appReleases())
    releases.value = Array.isArray(d) ? d : []
  } catch (e) { ElMessage.error(e.message || '加载版本列表失败') }
}

async function loadAll () { await Promise.all([loadConfig(), loadReleases()]) }

function addShot () { screenshots.value.push({ url: '', tagline: '', preview: '' }) }
function removeShot (idx) { screenshots.value.splice(idx, 1) }
function moveShot (idx, delta) {
  const target = idx + delta
  if (target < 0 || target >= screenshots.value.length) return
  const list = screenshots.value
  const item = list[idx]
  list.splice(idx, 1)
  list.splice(target, 0, item)
}

async function onShotUpload (res, idx) {
  try {
    const key = unwrap(res)
    if (!key || typeof key !== 'string') { ElMessage.error('上传返回无地址'); return }
    screenshots.value[idx].url = key
    screenshots.value[idx].preview = await previewUrl(key)
  } catch (e) { ElMessage.error(e.message || '图片上传失败') }
}

async function saveConfig () {
  if (!config.appName || !config.appName.trim()) { ElMessage.warning('请填写 App 名称'); return }
  savingConfig.value = true
  try {
    await api.saveAppLandingConfig({
      appName: config.appName.trim(),
      tagline: config.tagline,
      intro: config.intro,
      developerTeam: config.developerTeam,
      webUrl: config.webUrl,
      screenshots: screenshots.value.filter(s => s.url).map(s => ({ url: s.url, tagline: s.tagline }))
    })
    ElMessage.success('宣传页信息已保存')
    await loadConfig()
  } catch (e) { ElMessage.error(e.message || '保存失败') } finally { savingConfig.value = false }
}

function beforeApkUpload (file) {
  if (!/\.apk$/i.test(file.name || '')) { ElMessage.warning('请选择 .apk 安装包'); return false }
  if (file.size > 50 * 1024 * 1024) { ElMessage.warning('APK 不能超过 50MB'); return false }
  uploadingApk.value = true
  releaseForm.fileName = (releaseForm.apkFileName || '').trim() || file.name
  releaseForm.fileSize = file.size
  return true
}
function onApkUploadSuccess (res) {
  uploadingApk.value = false
  try {
    const key = unwrap(res)
    if (!key || typeof key !== 'string') { ElMessage.error('上传返回无地址'); return }
    releaseForm.downloadUrl = key
    // 后端会清洗/补全扩展名，回显最终保存的文件名
    const keyName = decodeURIComponent(key.split('/').pop() || '')
    if (keyName) {
      releaseForm.apkFileName = keyName
      releaseForm.fileName = keyName
    }
    ElMessage.success('APK 已上传，下载地址已自动填入')
  } catch (e) { ElMessage.error(e.message || 'APK 上传失败') }
}
function onApkUploadError (err) {
  uploadingApk.value = false
  const raw = err?.response?.data
  const msg = (raw && typeof raw === 'object' && raw.message) || err?.message || ''
  if (err?.response?.status === 413 || /50MB|too large|Maximum upload size/i.test(msg)) {
    ElMessage.error('APK 上传失败：文件超过 50MB 或 Nginx 未放开 client_max_body_size（需 ≥60m）')
  } else {
    ElMessage.error('APK 上传失败：' + (msg || '服务端无响应，请查看 C 端日志'))
  }
}
function formatSize (bytes) {
  if (!bytes) return ''
  if (bytes >= 1024 * 1024) return (bytes / 1024 / 1024).toFixed(2) + ' MB'
  if (bytes >= 1024) return (bytes / 1024).toFixed(1) + ' KB'
  return bytes + ' B'
}

function resetReleaseForm () {
  releaseForm.id = null
  releaseForm.versionCode = nextVersionCode()
  releaseForm.versionName = ''
  releaseForm.releaseNotes = ''
  releaseForm.downloadUrl = ''
  releaseForm.fileSize = null
  releaseForm.fileName = ''
  releaseForm.apkFileName = ''
  releaseForm.forceUpdate = false
  releaseForm.isCurrent = true
}
function nextVersionCode () {
  let max = 0
  for (const r of releases.value) max = Math.max(max, r.versionCode || 0)
  return max + 1
}
function editRelease (row) {
  releaseForm.id = row.id
  releaseForm.versionCode = row.versionCode
  releaseForm.versionName = row.versionName || ''
  releaseForm.releaseNotes = row.releaseNotes || ''
  releaseForm.downloadUrl = row.downloadUrl || ''
  releaseForm.fileSize = row.fileSize || null
  const keyName = row.downloadUrl && !/^https?:\/\//i.test(row.downloadUrl)
    ? decodeURIComponent(row.downloadUrl.split('/').pop() || '')
    : ''
  releaseForm.fileName = keyName
  releaseForm.apkFileName = /\.apk$/i.test(keyName) ? keyName : ''
  releaseForm.forceUpdate = !!row.forceUpdate
  releaseForm.isCurrent = !!row.isCurrent
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

async function saveRelease () {
  if (!releaseForm.versionCode || releaseForm.versionCode <= 0) { ElMessage.warning('版本号必须为正整数'); return }
  if (!releaseForm.versionName || !releaseForm.versionName.trim()) { ElMessage.warning('请填写版本名'); return }
  if (!releaseForm.downloadUrl || !releaseForm.downloadUrl.trim()) { ElMessage.warning('请填写下载地址或上传 APK 包'); return }
  savingRelease.value = true
  try {
    await api.saveAppRelease({
      id: releaseForm.id,
      versionCode: releaseForm.versionCode,
      versionName: releaseForm.versionName.trim(),
      releaseNotes: releaseForm.releaseNotes,
      downloadUrl: releaseForm.downloadUrl.trim(),
      fileSize: releaseForm.fileSize,
      forceUpdate: !!releaseForm.forceUpdate,
      isCurrent: !!releaseForm.isCurrent
    })
    ElMessage.success(releaseForm.id ? '版本已保存' : '版本已发布')
    resetReleaseForm()
    await loadReleases()
  } catch (e) { ElMessage.error(e.message || '保存失败') } finally { savingRelease.value = false }
}

async function setCurrent (row) {
  try {
    await api.setCurrentAppRelease(row.id)
    ElMessage.success('已设为当前发布版本')
    await loadReleases()
  } catch (e) { ElMessage.error(e.message || '设置失败') }
}

async function removeRelease (row) {
  try {
    await ElMessageBox.confirm('确定删除版本 ' + row.versionName + ' 吗？历史更新日志将一并移除。', '删除版本', { type: 'warning' })
  } catch (e) { return }
  try {
    await api.deleteAppRelease(row.id)
    ElMessage.success('已删除')
    await loadReleases()
  } catch (e) { ElMessage.error(e.message || '删除失败') }
}

async function openReleaseFile (row) {
  if (!row.downloadUrl) return
  const url = await previewUrl(row.downloadUrl)
  if (url) window.open(url, '_blank')
}

onMounted(() => {
  loadAll().then(() => { if (!releaseForm.versionName) resetReleaseForm() })
})
</script>

<style scoped>
.page { padding: 4px 4px 32px; }
.page-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 14px; }
.page-title { font-size: 18px; font-weight: 700; color: #1f2329; }
.card-title { font-size: 15px; font-weight: 600; color: #1f2329; }
.hint { color: #909399; font-size: 12px; margin-top: 4px; }
.shot-row { display: flex; gap: 12px; align-items: flex-start; margin-bottom: 12px; }
.shot-uploader :deep(.el-upload) { width: 130px; height: 230px; border: 1px dashed #d9d9d9; border-radius: 10px; display: flex; align-items: center; justify-content: center; overflow: hidden; cursor: pointer; background: #fafafa; }
.shot-uploader :deep(.el-upload:hover) { border-color: #409eff; }
.shot-preview { width: 100%; height: 100%; object-fit: cover; }
.shot-placeholder { color: #8f959e; font-size: 12px; text-align: center; padding: 8px; }
.shot-meta { flex: 1; max-width: 520px; }
</style>

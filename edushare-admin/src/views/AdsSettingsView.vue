<template>
  <div class="page">
    <div class="page-header"><span class="page-title">广告投放管理</span></div>
    <el-alert type="info" :closable="false" style="margin-bottom:16px"
      description="广告以普通笔记/校园圈卡片形式插入发现页瀑布流，右下角固定标注「广告」；点击后可打开全屏广告页（顶部返回、中间文案、右侧分享）。频率表示每 N 条普通内容出现 1 条广告，仅在启用时生效。" />
    <div style="margin-bottom:12px">
      <el-button type="primary" @click="openEditor()">新增广告</el-button>
      <el-button @click="load">刷新</el-button>
    </div>
    <el-table :data="list" v-loading="loading" border style="width:100%">
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column label="位置" width="100">
        <template #default="{ row }">{{ row.slot === 'CAMPUS' ? '校园圈' : '推荐' }}</template>
      </el-table-column>
      <el-table-column label="显示范围" width="110">
        <template #default="{ row }">{{ row.scope === 'SCHOOL' ? '仅本校' : (row.scope === 'ALL' ? '仅全校园' : '两种模式') }}</template>
      </el-table-column>
      <el-table-column prop="title" label="卡片标题" min-width="160" show-overflow-tooltip />
      <el-table-column prop="merchantName" label="商家" width="120" />
      <el-table-column prop="frequency" label="频率(条/次)" width="110" />
      <el-table-column label="启用" width="90">
        <template #default="{ row }">
          <el-switch :model-value="row.enabled === 1" @change="v => toggle(row, v)" />
        </template>
      </el-table-column>
      <el-table-column prop="targetUrl" label="广告链接" min-width="200" show-overflow-tooltip />
      <el-table-column label="操作" width="150">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEditor(row)">编辑</el-button>
          <el-button link type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="editorVisible" :title="form.id ? '编辑广告' : '新增广告'" width="680px" top="5vh">
      <el-form :model="form" label-width="120px">
        <el-form-item label="投放位置">
          <el-radio-group v-model="form.slot">
            <el-radio-button value="RECOMMEND">发现页推荐</el-radio-button>
            <el-radio-button value="CAMPUS">校园圈</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="显示范围">
          <el-radio-group v-model="form.scope">
            <el-radio-button value="BOTH">两种模式</el-radio-button>
            <el-radio-button value="SCHOOL">仅本校</el-radio-button>
            <el-radio-button value="ALL">仅全校园</el-radio-button>
          </el-radio-group>
          <span style="margin-left:10px;color:#909399;font-size:12px">可分别控制本校与全校园模式下是否展示</span>
        </el-form-item>
        <el-form-item label="卡片标题"><el-input v-model="form.title" placeholder="瀑布流卡片显示的标题" maxlength="200" /></el-form-item>
        <el-form-item label="卡片封面">
          <div style="display:flex;align-items:flex-start;gap:12px;width:100%">
            <el-upload
              class="ad-cover-uploader"
              :action="uploadUrl"
              :headers="uploadHeaders"
              name="file"
              :show-file-list="false"
              :before-upload="beforeCoverUpload"
              :on-success="onCoverUploadSuccess"
              :on-error="onCoverUploadError"
              accept="image/*">
              <template #tip><div v-if="form.coverUrl" style="color:#909399;font-size:12px;margin-top:4px">存储为对象 key，编辑时自动换取可预览地址</div></template>
              <img v-if="form.coverPreview || form.coverUrl" :src="form.coverPreview || form.coverUrl" class="ad-cover-preview" />
              <div v-else class="ad-cover-placeholder">点击上传封面</div>
            </el-upload>
            <div style="flex:1">
              <el-input v-model="form.coverUrl" placeholder="上传图片后自动填入地址（可留空使用渐变占位）" />
              <div style="color:#909399;font-size:12px;margin-top:4px">直接上传图片自动转换为地址，留空使用渐变占位</div>
              <el-button v-if="form.coverUrl" link type="danger" size="small" style="margin-top:2px" @click="form.coverUrl = ''">清除封面</el-button>
            </div>
          </div>
        </el-form-item>
        <el-form-item label="商家名称"><el-input v-model="form.merchantName" placeholder="瀑布流展示的用户名 / 商家名" maxlength="100" /></el-form-item>
        <el-form-item label="商家头像"><el-input v-model="form.merchantAvatarUrl" placeholder="商家头像 URL（可留空）" /></el-form-item>
        <el-form-item label="广告页中间文本"><el-input v-model="form.displayText" type="textarea" :rows="3" placeholder="全屏广告页中间显示的文案" maxlength="500" /></el-form-item>
        <el-form-item label="广告链接"><el-input v-model="form.targetUrl" placeholder="https://... 全屏浏览器加载的链接" /></el-form-item>
        <el-form-item label="出现频率">
          <el-input-number v-model="form.frequency" :min="1" :max="1000" />
          <span style="margin-left:10px;color:#909399;font-size:12px">每多少条普通内容出现一次广告，如 20 / 50 / 80</span>
        </el-form-item>
        <el-form-item label="本校频率(可选)">
          <el-input-number v-model="form.schoolFrequency" :min="1" :max="1000" placeholder="留空沿用默认频率" />
        </el-form-item>
        <el-form-item label="全校园频率(可选)">
          <el-input-number v-model="form.allFrequency" :min="1" :max="1000" placeholder="留空沿用默认频率" />
        </el-form-item>
        <el-form-item label="排序"><el-input-number v-model="form.sortOrder" :min="0" :max="9999" /></el-form-item>
        <el-form-item label="启用"><el-switch v-model="form.enabled" active-text="启用" inactive-text="停用" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editorVisible=false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api, API_BASE } from '../api'
import { useAuthStore } from '../store/auth'

const auth = useAuthStore()
const uploadUrl = API_BASE + '/admin/upload?bizType=other&objectKeyOnly=true'
const uploadHeaders = computed(() => ({ Authorization: 'Bearer ' + (auth.token || '') }))

function beforeCoverUpload(file) {
  if (!file.type || !file.type.startsWith('image/')) {
    ElMessage.warning('封面仅支持上传图片')
    return false
  }
  return true
}
function onCoverUploadSuccess(res) {
  const d = res.data === undefined ? res : res.data
  const key = typeof d === 'string' ? d : (d && (d.objectKey || d.url))
  if (key) {
    form.coverUrl = key
    previewUrl(key).then(u => { form.coverPreview = u })
    ElMessage.success('封面图片已上传')
  } else ElMessage.error('上传返回无地址')
}
function onCoverUploadError() { ElMessage.error('封面图片上传失败') }

const loading = ref(false)
const saving = ref(false)
const list = ref([])
const editorVisible = ref(false)
const form = reactive({ id: null, slot: 'RECOMMEND', scope: 'BOTH', title: '', coverUrl: '', merchantName: '', merchantAvatarUrl: '', displayText: '', targetUrl: '', frequency: 20, schoolFrequency: null, allFrequency: null, sortOrder: 0, enabled: true })

function reset(row) {
  Object.assign(form, row ? {
    id: row.id, slot: row.slot || 'RECOMMEND', scope: row.scope || 'BOTH', title: row.title || '', coverUrl: row.coverUrl || '',
    merchantName: row.merchantName || '', merchantAvatarUrl: row.merchantAvatarUrl || '',
    displayText: row.displayText || '', targetUrl: row.targetUrl || '', frequency: row.frequency || 20,
    schoolFrequency: row.schoolFrequency ?? null, allFrequency: row.allFrequency ?? null,
    sortOrder: row.sortOrder || 0, enabled: row.enabled === 1
  } : {
    id: null, slot: 'RECOMMEND', scope: 'BOTH', title: '', coverUrl: '', merchantName: '', merchantAvatarUrl: '',
    displayText: '', targetUrl: '', frequency: 20, schoolFrequency: null, allFrequency: null, sortOrder: 0, enabled: true
  })
}
async function previewUrl(key) {
  if (!key) return ''
  if (/^https?:\/\//i.test(key)) return key
  try {
    const r = await api.adminResign(key)
    const d = r.data === undefined ? r : r.data
    return typeof d === 'string' && d ? d : key
  } catch (e) { return key }
}
async function openEditor(row) {
  reset(row)
  form.coverPreview = await previewUrl(form.coverUrl)
  editorVisible.value = true
}
async function load() {
  loading.value = true
  try {
    const r = await api.advertisements()
    const d = r.data === undefined ? r : r.data
    list.value = d.records || []
    for (const row of list.value) {
      row.coverPreview = await previewUrl(row.coverUrl)
    }
  } catch (e) { list.value = [] }
  finally { loading.value = false }
}
async function save() {
  if (!form.title.trim() || !form.merchantName.trim() || !form.targetUrl.trim()) return ElMessage.warning('请填写标题、商家名称与广告链接')
  saving.value = true
  try {
    await api.saveAdvertisement({ ...form, enabled: form.enabled ? 1 : 0 })
    ElMessage.success('已保存')
    editorVisible.value = false
    await load()
  } finally { saving.value = false }
}
async function toggle(row, val) {
  try {
    await api.setAdvertisementEnabled(row.id, val ? 1 : 0)
    RowEnabled(row, val)
    ElMessage.success(val ? '已启用' : '已停用')
  } catch (e) { /* 接口已提示 */ }
}
function RowEnabled(row, val) { row.enabled = val ? 1 : 0 }
async function remove(row) {
  try {
    await ElMessageBox.confirm('确定删除该广告？', '提示', { type: 'warning' })
    await api.deleteAdvertisement(row.id)
    ElMessage.success('已删除')
    await load()
  } catch (e) { /* 取消或失败 */ }
}
onMounted(load)
</script>

<style scoped>
.ad-cover-uploader :deep(.el-upload) { border: 1px dashed #d9d9d9; border-radius: 8px; cursor: pointer; width: 160px; height: 90px; display: flex; align-items: center; justify-content: center; overflow: hidden; flex-shrink: 0; }
.ad-cover-uploader :deep(.el-upload:hover) { border-color: #409eff; }
.ad-cover-preview { width: 100%; height: 100%; object-fit: cover; }
.ad-cover-placeholder { color: #8f959e; font-size: 13px; }
</style>

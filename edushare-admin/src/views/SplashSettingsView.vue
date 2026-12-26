<template>
  <div class="page">
    <div class="page-header"><span class="page-title">App 开屏图设置</span></div>
    <el-alert type="info" :closable="false" style="margin-bottom:16px"
      description="设置 App 启动页上方 2/3 区域展示的开屏图片。上传图片后自动填入访问地址，App 会在闲置时预缓存到本地。" />
    <el-form :model="form" label-width="100px" style="max-width:680px">
      <el-form-item label="开屏图片">
        <el-upload
          class="splash-uploader"
          :action="uploadUrl"
          :headers="uploadHeaders"
          name="file"
          :show-file-list="false"
          :on-success="onUploadSuccess"
          :on-error="onUploadError"
          accept="image/*">
          <img v-if="form.imagePreview || form.imageUrl" :src="form.imagePreview || form.imageUrl" class="splash-preview" />
          <div v-else class="splash-placeholder">点击上传开屏图</div>
        </el-upload>
        <div style="color:#909399;font-size:12px;margin-top:4px">建议竖版图，比例约 2:1（上2/3区域）</div>
      </el-form-item>
      <el-form-item label="图片地址">
        <el-input v-model="form.imageUrl" placeholder="也可直接粘贴图片 URL" />
      </el-form-item>
      <el-form-item label="启用开屏图">
        <el-switch v-model="enabled" active-text="启用" inactive-text="停用" />
        <div style="color:#909399;font-size:12px;margin-left:12px">停用或未配置时，App 使用品牌渐变+logo 作为开屏</div>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" :loading="saving" @click="save">保存设置</el-button>
        <el-button @click="load">重新加载</el-button>
      </el-form-item>
    </el-form>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { api, API_BASE } from '../api'
import { useAuthStore } from '../store/auth'

const auth = useAuthStore()
const form = ref({ imageUrl: '' })
const enabled = ref(false)
const saving = ref(false)

const uploadUrl = API_BASE + '/admin/upload?bizType=splash&objectKeyOnly=true'
const uploadHeaders = computed(() => ({ Authorization: 'Bearer ' + (auth.token || '') }))

async function load() {
  try {
    const resp = await api.getSplash()
    const d = resp.data === undefined ? resp : resp.data
    form.value.imageUrl = d.imageUrl || ''
    enabled.value = !!d.enabled
    form.value.imagePreview = await previewUrl(form.value.imageUrl)
  } catch (e) { ElMessage.error('加载配置失败') }
}
async function onUploadSuccess(res) {
  const d = res.data === undefined ? res : res.data
  // B 端代理接口直接返回 url 字符串（Result<String> 的 data）
  const url = typeof d === 'string' ? d : (d && d.url)
  if (url) { form.value.imageUrl = url; form.value.imagePreview = await previewUrl(url); ElMessage.success('图片已上传，请保存设置') }
  else ElMessage.error('上传返回无地址')
}
function onUploadError() { ElMessage.error('图片上传失败') }
async function previewUrl (key) {
  if (!key) return ''
  if (/^https?:\/\//i.test(key)) return key
  try {
    const r = await api.adminResign(key)
    const d = r.data === undefined ? r : r.data
    return typeof d === 'string' && d ? d : key
  } catch (e) { return key }
}
async function save() {
  if (!form.value.imageUrl) { ElMessage.warning('请先上传图片或填写地址'); return }
  saving.value = true
  try {
    await api.saveSplash({ imageUrl: form.value.imageUrl, enabled: enabled.value ? 1 : 0 })
    ElMessage.success('已保存')
  } finally { saving.value = false }
}
onMounted(load)
</script>

<style scoped>
.splash-uploader :deep(.el-upload) { border: 1px dashed #d9d9d9; border-radius: 8px; cursor: pointer; width: 320px; height: 160px; display: flex; align-items: center; justify-content: center; overflow: hidden; }
.splash-uploader :deep(.el-upload:hover) { border-color: #409eff; }
.splash-preview { width: 100%; height: 100%; object-fit: cover; }
.splash-placeholder { color: #8f959e; font-size: 14px; }
</style>

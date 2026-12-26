<template>
  <div class="page">
    <div class="page-header">
      <span class="page-title">AI API Key 管理</span>
      <el-button type="primary" @click="openAdd">新增 / 更新留档</el-button>
    </div>
    <el-alert :type="envStatus.envConfigured ? 'success' : 'warning'" :closable="false" style="margin-bottom:16px">
      <template #title>
        {{ envStatus.envConfigured
          ? 'B 端当前已读取 env 中的 DEEPSEEK_API_KEY（掩码：' + envStatus.apiKeyMasked + '）'
          : 'B 端进程未检测到 DEEPSEEK_API_KEY 环境变量，仍使用配置文件默认值' }}
      </template>
      <div class="env-hint">读取的环境变量：{{ (envStatus.envNames || []).join('、') }}；B 端 provider={{ envStatus.provider || '-' }}，model={{ envStatus.modelName || '-' }}。</div>
    </el-alert>

    <el-card shadow="never" style="margin-bottom:16px">
      <template #header><span>C 端 env 配置（保存后重启 C 端服务生效）</span></template>
      <el-form :model="coreEnvForm" label-width="120px" style="max-width:620px">
        <el-form-item label="env 文件路径">
          <el-input :model-value="coreEnvStatus.envFile || '-'" readonly />
        </el-form-item>
        <el-form-item label="当前 API Key">
          <el-input :model-value="coreEnvStatus.apiKeyMasked || '未配置'" readonly />
        </el-form-item>
        <el-form-item label="新 API Key">
          <el-input v-model="coreEnvForm.apiKey" type="password" show-password placeholder="留空则保持当前 env 中的密钥不变" />
        </el-form-item>
        <el-form-item label="Base URL">
          <el-input v-model="coreEnvForm.baseUrl" placeholder="https://api.deepseek.com（留空则保持原值）" />
        </el-form-item>
        <el-form-item label="模型名称">
          <el-input v-model="coreEnvForm.modelName" placeholder="deepseek-flash（留空则保持原值）" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="savingCoreEnv" @click="saveCoreEnv">保存 C 端 env</el-button>
          <span style="margin-left:12px;color:#909399;font-size:12px">明文仅经内网写入挂载的 env 文件，不回显、不写操作日志；保存后需在 1panel 重启 C 端容器。</span>
        </el-form-item>
      </el-form>
    </el-card>

    <el-table :data="rows" v-loading="loading" border stripe>
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="provider" label="服务商" width="120" />
      <el-table-column prop="apiKeyMasked" label="API Key" width="200" />
      <el-table-column prop="baseUrl" label="Base URL" show-overflow-tooltip />
      <el-table-column prop="modelName" label="模型" width="140" />
      <el-table-column prop="enabled" label="状态" width="90">
        <template #default="{ row }"><el-tag :type="row.enabled ? 'success' : 'info'">{{ row.enabled ? '启用' : '停用' }}</el-tag></template>
      </el-table-column>
      <el-table-column prop="updatedAt" label="更新时间" width="170" />
      <el-table-column label="操作" width="100">
        <template #default="{ row }">
          <el-button size="small" type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialog" title="配置 AI API Key 留档" width="480px">
      <el-form :model="form" label-width="100px">
        <el-form-item label="服务商"><el-input v-model="form.provider" placeholder="deepseek / openai" /></el-form-item>
        <el-form-item label="API Key"><el-input v-model="form.apiKey" type="password" show-password placeholder="留空则保持原值" /></el-form-item>
        <el-form-item label="Base URL"><el-input v-model="form.baseUrl" placeholder="https://api.deepseek.com" /></el-form-item>
        <el-form-item label="模型名称"><el-input v-model="form.modelName" placeholder="deepseek-flash" /></el-form-item>
        <el-form-item label="启用"><el-switch v-model="form.enabled" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'

const rows = ref([]), loading = ref(false), dialog = ref(false), saving = ref(false)
const envStatus = ref({ envConfigured: false, apiKeyMasked: '', provider: '', modelName: '', envNames: [] })
const coreEnvStatus = ref({ envFile: '', apiKeyMasked: '', envConfigured: false, baseUrl: '', modelName: '', provider: '' })
const coreEnvForm = reactive({ apiKey: '', baseUrl: '', modelName: '' })
const savingCoreEnv = ref(false)
const form = reactive({ provider: '', apiKey: '', baseUrl: '', modelName: '', enabled: 1 })

async function load() {
  loading.value = true
  try {
    const [keyResp, envResp, coreResp] = await Promise.all([
      api.aiKeys(), api.aiEnv().catch(() => null), api.coreAiEnv().catch(() => null)
    ])
    const d = keyResp.data || keyResp
    rows.value = Array.isArray(d) ? d : (d.records || [])
    if (envResp) envStatus.value = envResp.data || envResp
    if (coreResp) {
      coreEnvStatus.value = coreResp.data || coreResp
      coreEnvForm.baseUrl = coreEnvStatus.value.baseUrl || ''
      coreEnvForm.modelName = coreEnvStatus.value.modelName || ''
      coreEnvForm.apiKey = ''
    }
  } finally { loading.value = false }
}
function openAdd() {
  Object.assign(form, { provider: '', apiKey: '', baseUrl: '', modelName: '', enabled: 1 })
  dialog.value = true
}
async function save() {
  if (!form.provider) return ElMessage.warning('请填写服务商')
  saving.value = true
  try {
    await api.saveAiKey({ ...form, enabled: form.enabled ? 1 : 0 })
    ElMessage.success('已保存留档')
    dialog.value = false
    load()
  } finally { saving.value = false }
}
async function saveCoreEnv() {
  if (!coreEnvForm.apiKey && !coreEnvForm.baseUrl && !coreEnvForm.modelName) {
    return ElMessage.warning('请填写要修改的内容')
  }
  savingCoreEnv.value = true
  try {
    const payload = { ...coreEnvForm }
    Object.keys(payload).forEach(k => { if (!payload[k]) delete payload[k] })
    const resp = await api.updateCoreAiEnv(payload)
    coreEnvStatus.value = resp.data || resp
    coreEnvForm.apiKey = ''
    await ElMessageBox.alert((data.restartMessage || '已写入 C 端 env 文件。') + ' 当前掩码：' + (data.apiKeyMasked || '-'), '保存成功', { type: 'success' })
    load()
  } finally { savingCoreEnv.value = false }
}
async function remove(row) {
  try {
    await ElMessageBox.confirm(`确认删除 ${row.provider} 的密钥配置？`, '提示', { type: 'warning' })
  } catch { return }
  await api.deleteAiKey(row.id)
  ElMessage.success('已删除')
  load()
}
load()
</script>

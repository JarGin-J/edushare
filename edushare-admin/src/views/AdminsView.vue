<template>
  <div class="page">
    <div class="page-header">
      <span class="page-title">管理员账号</span>
      <el-button type="primary" @click="openCreate">新增管理员</el-button>
    </div>
    <el-table :data="rows" v-loading="loading" border stripe>
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="username" label="账号" width="160" />
      <el-table-column prop="nickname" label="昵称" width="160" />
      <el-table-column prop="role" label="角色" width="100" />
      <el-table-column prop="status" label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 0 ? 'danger' : 'success'">{{ row.status === 0 ? '已封禁' : '正常' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createdAt" label="创建时间" width="170" />
      <el-table-column label="操作" width="120">
        <template #default="{ row }">
          <el-button size="small" type="danger" :disabled="row.id === selfId" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialog" title="新增管理员" width="420px">
      <el-form :model="form" label-width="80px">
        <el-form-item label="账号"><el-input v-model="form.username" placeholder="登录账号" /></el-form-item>
        <el-form-item label="昵称"><el-input v-model="form.nickname" placeholder="显示名称（可选）" /></el-form-item>
        <el-form-item label="初始密码"><el-input v-model="form.password" type="password" placeholder="初始密码" show-password /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'
import { useAuthStore } from '../store/auth'

const auth = useAuthStore()
const selfId = auth.user && auth.user.id
const rows = ref([]), loading = ref(false)
const dialog = ref(false), saving = ref(false)
const form = ref({ username: '', nickname: '', password: '' })

async function load() {
  loading.value = true
  try {
    const resp = await api.admins()
    rows.value = resp.data || resp || []
  } finally { loading.value = false }
}
function openCreate() {
  form.value = { username: '', nickname: '', password: '' }
  dialog.value = true
}
async function submit() {
  if (!form.value.username || !form.value.password) {
    ElMessage.warning('账号与初始密码不能为空')
    return
  }
  saving.value = true
  try {
    await api.createAdmin(Object.assign({}, form.value))
    ElMessage.success('管理员已创建')
    dialog.value = false
    load()
  } finally { saving.value = false }
}
async function remove(row) {
  try {
    await ElMessageBox.confirm('确认删除管理员 ' + row.username + '？', '提示', { type: 'warning' })
  } catch { return }
  await api.deleteAdmin(row.id)
  ElMessage.success('已删除')
  load()
}
load()
</script>

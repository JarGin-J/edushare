<template>
  <div class="page">
    <div class="page-header"><span class="page-title">用户管理</span></div>
    <div class="filter-bar">
      <el-input v-model="keyword" placeholder="账号/昵称" clearable style="width:220px" @keyup.enter="load(1)" />
      <el-select v-model="certStatus" placeholder="认证状态" clearable style="width:160px">
        <el-option label="已认证" value="CERTIFIED" />
        <el-option label="待审核" value="PENDING" />
        <el-option label="未认证" value="UNVERIFIED" />
        <el-option label="已驳回" value="REJECTED" />
      </el-select>
      <el-button type="primary" @click="load(1)">查询</el-button>
    </div>
    <el-table :data="rows" v-loading="loading" border stripe>
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="username" label="账号" width="140" />
      <el-table-column prop="nickname" label="昵称" width="140" />
      <el-table-column prop="role" label="角色" width="100" />
      <el-table-column prop="certStatus" label="认证状态" width="110" />
      <el-table-column prop="certRealName" label="真实姓名" width="110" />
      <el-table-column prop="status" label="账号状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 0 ? 'danger' : 'success'">{{ row.status === 0 ? '已封禁' : '正常' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createdAt" label="注册时间" width="170" />
      <el-table-column label="操作" width="120">
        <template #default="{ row }">
          <el-button size="small" :type="row.status === 0 ? 'success' : 'danger'" @click="toggleStatus(row)">
            {{ row.status === 0 ? '解封' : '封禁' }}
          </el-button>
        </template>
      </el-table-column>
    </el-table>
    <div class="pagination">
      <el-pagination background layout="total,prev,pager,next" :total="total" :page-size="size" :current-page="page" @current-change="load" />
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'

const rows = ref([]), total = ref(0), page = ref(1), size = 20
const keyword = ref(''), certStatus = ref(''), loading = ref(false)

async function load(p = page.value) {
  page.value = p
  loading.value = true
  try {
    const resp = await api.users({ page: p, size, keyword: keyword.value, certStatus: certStatus.value })
    const d = resp.data || resp
    rows.value = d.records || []
    total.value = d.total || 0
  } finally { loading.value = false }
}
async function toggleStatus(row) {
  const next = row.status === 0 ? 1 : 0
  try {
    await ElMessageBox.confirm(`确认${next === 0 ? '封禁' : '解封'}用户 ${row.username}？`, '提示', { type: 'warning' })
  } catch { return }
  await api.updateUserStatus(row.id, next)
  ElMessage.success('操作成功')
  load()
}
load(1)
</script>

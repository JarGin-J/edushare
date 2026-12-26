<template>
  <div class="page">
    <div class="page-header"><div><div class="page-title">笔记管理</div><div class="page-subtitle">按创建时间倒序展示，最新发布的笔记在前</div></div></div>
    <div class="filter-bar">
      <el-input v-model="keyword" placeholder="标题/内容" clearable style="width:240px" @keyup.enter="load(1)" />
      <el-select v-model="auditStatus" placeholder="审核状态" clearable style="width:150px">
        <el-option label="待审核" value="PENDING" />
        <el-option label="已通过" value="APPROVED" />
        <el-option label="已驳回" value="REJECTED" />
      </el-select>
      <el-button type="primary" @click="load(1)">查询</el-button>
    </div>
    <div class="table-card">
    <el-table :data="rows" v-loading="loading" stripe>
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="authorName" label="作者" width="130" />
      <el-table-column prop="title" label="标题" width="180" show-overflow-tooltip />
      <el-table-column prop="content" label="内容" class-name="content-cell" show-overflow-tooltip />
      <el-table-column prop="visibility" label="可见性" width="90" />
      <el-table-column prop="auditStatus" label="审核状态" width="100">
        <template #default="{ row }">
          <el-tag :type="tagType(row.auditStatus)">{{ row.auditStatus || '-' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="viewCount" label="浏览" width="80" />
      <el-table-column prop="createdAt" label="创建时间" width="170" />
      <el-table-column label="操作" width="140">
        <template #default="{ row }">
          <el-button size="small" @click="aiReview(row)">AI 预审</el-button>
          <el-button size="small" type="warning" @click="changeAudit(row)">改审核状态</el-button>
          <el-button size="small" type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    </div>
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
const keyword = ref(''), auditStatus = ref(''), loading = ref(false)
const tagType = s => s === 'APPROVED' ? 'success' : s === 'REJECTED' ? 'danger' : 'warning'

async function load(p = page.value) {
  page.value = p
  loading.value = true
  try {
    const resp = await api.notes({ page: p, size, keyword: keyword.value, auditStatus: auditStatus.value })
    const d = resp.data || resp
    rows.value = d.records || []
    total.value = d.total || 0
  } finally { loading.value = false }
}
async function aiReview(row) {
  const resp = await api.aiReview({ type: 'NOTE', noteId: row.id })
  const d = resp.data || resp
  ElMessageBox.alert(`结论：${d.decision}\n原因：${d.reason || '-'}`, 'AI 内容预审', { type: 'info' })
}
async function remove(row) {
  try {
    await ElMessageBox.confirm(`确认删除笔记 #${row.id}？`, '提示', { type: 'warning' })
  } catch { return }
  await api.deleteNote(row.id)
  ElMessage.success('已删除')
  load()
}
async function changeAudit(row) {
  const { value: status } = await ElMessageBox.prompt(
    `当前：${row.auditStatus || '-'}。输入新状态：PENDING / APPROVED / REJECTED`,
    '修改审核状态',
    { inputValue: row.auditStatus === 'APPROVED' ? 'REJECTED' : 'APPROVED', inputPattern: /^(PENDING|APPROVED|REJECTED)$/, inputErrorMessage: '只能填 PENDING / APPROVED / REJECTED' }
  ).catch(() => ({ value: null }))
  if (!status) return
  await api.updateNoteAuditStatus(row.id, { auditStatus: status, reason: '管理端手动修改' })
  ElMessage.success('审核状态已更新')
  load()
}
load(1)
</script>

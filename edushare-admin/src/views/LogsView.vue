<template>
  <div class="page">
    <div class="page-header"><span class="page-title">管理端操作日志</span></div>
    <div class="filter-bar">
      <el-input v-model="operator" placeholder="操作者账号" clearable style="width:200px" @keyup.enter="load(1)" />
      <el-select v-model="module" placeholder="功能模块" clearable style="width:160px">
        <el-option label="认证" value="认证" />
        <el-option label="笔记" value="笔记" />
        <el-option label="校园圈" value="校园圈" />
        <el-option label="内容审核" value="内容审核" />
      </el-select>
      <el-button type="primary" @click="load(1)">查询</el-button>
    </div>
    <el-table :data="rows" v-loading="loading" border stripe>
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="username" label="操作者" width="130" />
      <el-table-column prop="module" label="功能" width="100" />
      <el-table-column prop="operation" label="操作" width="140" />
      <el-table-column prop="success" label="结果" width="90">
        <template #default="{ row }">
          <el-tag :type="row.success ? 'success' : 'danger'">{{ row.success ? '成功' : '失败' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="ip" label="IP地址" width="140" />
      <el-table-column prop="detail" label="详情" show-overflow-tooltip />
      <el-table-column prop="createdAt" label="时间" width="170" />
    </el-table>
    <div class="pagination">
      <el-pagination background layout="total,prev,pager,next" :total="total" :page-size="size" :current-page="page" @current-change="load" />
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { api } from '../api'

const rows = ref([]), total = ref(0), page = ref(1), size = 20
const operator = ref(''), module = ref(''), loading = ref(false)

async function load(p = page.value) {
  page.value = p
  loading.value = true
  try {
    const resp = await api.operationLogs({ page: p, size, operator: operator.value, module: module.value })
    const d = resp.data || resp
    rows.value = d.records || []
    total.value = d.total || 0
  } finally { loading.value = false }
}
load(1)
</script>

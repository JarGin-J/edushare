<template>
  <div class="page">
    <div class="page-header">
      <span class="page-title">内容审核（AI 预审 → 人工复核）</span>
      <el-button @click="loadAll">刷新全部</el-button>
    </div>
    <el-tabs v-model="active">
      <el-tab-pane label="Redis 待审队列" name="queue">
        <el-alert type="info" :closable="false" style="margin-bottom:12px"
          description="新发笔记分享与校园帖写入 Redis 待审队列；AI 预审认为需人工复核的留在本工作台，过审后固化到 SQL 状态。" />
        <el-table :data="queue" v-loading="loading" border stripe>
          <el-table-column prop="type" label="类型" width="120" />
          <el-table-column prop="bizId" label="业务ID" width="90" />
          <el-table-column prop="authorName" label="作者" width="130" />
          <el-table-column prop="title" label="标题" width="160" show-overflow-tooltip />
          <el-table-column prop="content" label="内容" class-name="content-cell" show-overflow-tooltip />
          <el-table-column prop="submittedAt" label="提交时间" width="170" />
          <el-table-column label="操作" width="280">
            <template #default="{ row }">
              <el-button size="small" @click="aiPreReview(row)">AI 预审</el-button>
              <el-button size="small" type="success" @click="approve(row)">通过</el-button>
              <el-button size="small" type="danger" @click="reject(row)">驳回</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
      <el-tab-pane label="待审笔记（SQL）" name="notes">
        <el-table :data="notePending" v-loading="loading" border stripe>
          <el-table-column prop="id" label="ID" width="80" />
          <el-table-column prop="authorId" label="作者ID" width="90" />
          <el-table-column prop="title" label="标题" width="180" show-overflow-tooltip />
          <el-table-column prop="content" label="内容" class-name="content-cell" show-overflow-tooltip />
          <el-table-column label="操作" width="240">
            <template #default="{ row }">
              <el-button size="small" type="success" @click="auditNote(row, 'APPROVED')">通过</el-button>
              <el-button size="small" type="danger" @click="auditNote(row, 'REJECTED')">驳回</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
      <el-tab-pane label="学校认证人工复核" name="school">
        <el-table :data="schoolVerifies" v-loading="loading" border stripe>
          <el-table-column prop="id" label="ID" width="80" />
          <el-table-column prop="schoolName" label="待核验学校" width="200" />
          <el-table-column prop="schoolNameRaw" label="识别学校原文" width="180" show-overflow-tooltip />
          <el-table-column prop="realName" label="真实姓名" width="110" />
          <el-table-column prop="userId" label="申请人ID" width="100" />
          <el-table-column prop="status" label="状态" width="100" />
          <el-table-column label="学信网截图" width="140">
            <template #default="{ row }">
              <el-image v-if="row.reportImageUrl" :src="api.certImageUrl(row.reportImageUrl)" :preview-src-list="[api.certImageUrl(row.reportImageUrl)]" preview-teleported fit="cover" style="width:96px;height:60px;border-radius:6px;cursor:zoom-in" />
              <span v-else class="muted">未上传</span>
            </template>
          </el-table-column>
          <el-table-column prop="createdAt" label="提交时间" width="170" />
          <el-table-column label="操作" width="220">
            <template #default="{ row }">
              <el-button size="small" type="success" @click="auditSchool(row, 'APPROVED')">认定为真实学校</el-button>
              <el-button size="small" type="danger" @click="auditSchool(row, 'REJECTED')">驳回</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
      <el-tab-pane label="用户学校认证审核" name="cert">
        <el-table :data="certPending" v-loading="loading" border stripe>
          <el-table-column prop="userId" label="用户ID" width="100" />
          <el-table-column prop="certRealName" label="真实姓名" width="120" />
          <el-table-column prop="certSchoolName" label="认证学校" width="180" />
          <el-table-column label="学信网截图" width="140">
            <template #default="{ row }">
              <el-image v-if="row.certReportImageUrl" :src="api.certImageUrl(row.certReportImageUrl)" :preview-src-list="[api.certImageUrl(row.certReportImageUrl)]" preview-teleported fit="cover" style="width:96px;height:60px;border-radius:6px;cursor:zoom-in" />
              <span v-else class="muted">未上传</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="220">
            <template #default="{ row }">
              <el-button size="small" type="success" @click="auditCert(row, 'APPROVED')">通过</el-button>
              <el-button size="small" type="danger" @click="auditCert(row, 'REJECTED')">驳回</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'

const active = ref('queue')
const queue = ref([]), notePending = ref([]), schoolVerifies = ref([]), certPending = ref([])
const loading = ref(false)

function pick(d) { return d?.data ?? d }
async function loadAll() {
  loading.value = true
  try {
    const [q, n, s, c] = await Promise.allSettled([
      api.reviewQueue({ page: 1, size: 100 }),
      api.notes({ page: 1, size: 50, auditStatus: 'PENDING' }),
      api.pendingSchoolVerifies(),
      request.get('/certification/pending-details')
    ])
    queue.value = q.status === 'fulfilled' ? (pick(q.value).records || pick(q.value) || []) : []
    notePending.value = n.status === 'fulfilled' ? (pick(n.value).records || []) : []
    schoolVerifies.value = s.status === 'fulfilled' ? (pick(s.value) || []) : []
    certPending.value = c.status === 'fulfilled' ? (pick(c.value).records || pick(c.value) || []) : []
  } finally { loading.value = false }
}

async function aiPreReview(row) {
  const resp = await api.aiReview({ type: row.type, noteId: row.bizId })
  const d = pick(resp)
  ElMessageBox.alert(`AI 预审结论：${d.decision}\n理由：${d.reason || '-'}\n\nPASS 可直接过审；MANUAL_REVIEW / REJECT 请人工判断。`, 'AI 预审结果')
}

async function approve(row) {
  try {
    await ElMessageBox.confirm(`确认通过 ${row.type} #${row.bizId}？`, '审核', { type: 'warning' })
  } catch { return }
  if (row.type === 'CAMPUS_POST') {
    await api.auditCampusPost({ type: 'CAMPUS_POST', bizId: row.bizId, decision: 'APPROVED' })
  } else {
    await api.auditNote({ noteId: row.bizId, decision: 'APPROVED', source: 'MANUAL', reason: '管理端审核通过' })
  }
  ElMessage.success('已通过')
  loadAll()
}
async function reject(row) {
  try {
    await ElMessageBox.confirm(`确认驳回 ${row.type} #${row.bizId}？`, '审核', { type: 'warning' })
  } catch { return }
  if (row.type === 'CAMPUS_POST') {
    await api.auditCampusPost({ type: 'CAMPUS_POST', bizId: row.bizId, decision: 'REJECTED' })
  } else {
    await api.auditNote({ noteId: row.bizId, decision: 'REJECTED', source: 'MANUAL', reason: '管理端审核驳回' })
  }
  ElMessage.success('已驳回')
  loadAll()
}
async function auditNote(row, decision) {
  await api.auditNote({ noteId: row.id, decision, source: 'MANUAL', reason: '管理端人工审核' })
  ElMessage.success('已处理')
  loadAll()
}
async function auditSchool(row, decision) {
  await api.auditSchoolVerify({ requestId: row.id, decision, reason: '管理端人工核验' })
  ElMessage.success('已处理')
  loadAll()
}
async function auditCert(row, decision) {
  await api.certificationAudit({ userId: row.userId, decision, reason: '管理端人工审核' })
  ElMessage.success('已处理')
  loadAll()
}
loadAll()
</script>

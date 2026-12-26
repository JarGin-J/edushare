<template>
  <div class="page">
    <div class="page-header"><span class="page-title">系统消息推送</span></div>
    <el-alert type="info" :closable="false" style="margin-bottom:16px"
      description="向指定用户或全部有效用户发送站内系统消息。消息落库到 edu_notification 表；开启 Redis 广播后，在线用户可实时收到推送。" />
    <el-form :model="form" label-width="100px" style="max-width:640px">
      <el-form-item label="接收用户">
        <el-select v-model="form.userId" filterable clearable remote :remote-method="searchUsers"
          :loading="loadingUsers" placeholder="输入账号/昵称搜索；留空=发给全部有效用户" style="width:100%">
          <el-option v-for="u in users" :key="u.id"
            :label="(u.username || '') + (u.nickname ? ' · ' + u.nickname : '') + ' (#' + u.id + ')'"
            :value="u.id" />
        </el-select>
        <div style="color:#909399;font-size:12px;margin-top:4px">不选择用户 = 广播给全部有效用户</div>
      </el-form-item>
      <el-form-item label="消息内容">
        <el-input v-model="form.content" type="textarea" :rows="5" placeholder="输入系统消息内容" maxlength="500" show-word-limit />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" :loading="sending" @click="send">发送推送</el-button>
      </el-form-item>
    </el-form>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api'

const form = ref({ userId: null, content: '' })
const sending = ref(false)
const users = ref([])
const loadingUsers = ref(false)

async function loadUsers(keyword) {
  loadingUsers.value = true
  try {
    const resp = await api.users({ page: 1, size: 100, keyword: keyword || '' })
    const d = resp.data === undefined ? resp : resp.data
    users.value = d.records || []
  } finally { loadingUsers.value = false }
}
function searchUsers(keyword) { loadUsers(keyword) }

onMounted(() => loadUsers(''))

async function send() {
  if (!form.value.content || !form.value.content.trim()) {
    ElMessage.warning('消息内容不能为空')
    return
  }
  sending.value = true
  try {
    const resp = await api.sendSystemMessage({ userId: form.value.userId, content: form.value.content.trim() })
    const d = resp.data === undefined ? resp : resp.data
    const count = typeof d === 'number' ? d : '目标'
    ElMessage.success('已发送给 ' + count + ' 位用户')
    form.value.content = ''
  } finally { sending.value = false }
}
</script>

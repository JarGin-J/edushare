<template>
  <div class="page">
    <div class="page-header"><div class="page-title">我的</div></div>
    <div class="card" style="display:flex;gap:14px;align-items:center">
      <div class="avatar-uploader" title="点击更换头像">
        <AvatarImage :src="auth.user?.avatar" :seed="auth.displayName" :size="60" />
        <input ref="avatarInput" type="file" accept="image/*" hidden @change="onAvatarChange" />
        <span class="avatar-edit" @click="avatarInput?.click()"><el-icon><Camera /></el-icon></span>
      </div>
      <div style="flex:1">
        <div style="font-size:18px;font-weight:600">{{ auth.displayName }}</div>
        <div class="muted">@{{ auth.user?.username }}</div>
        <el-tag v-if="auth.user?.certStatus" size="small" :type="certType(auth.user.certStatus)" style="margin-top:6px">{{ certLabel(auth.user.certStatus) }}</el-tag>
      </div>
      <el-button size="small" plain @click="$router.push('/ai')"><el-icon style="margin-right:4px"><MagicStick /></el-icon>AI 学习报告</el-button>
    </div>
    <div class="card">
      <div class="section-title" style="margin:0 0 10px"><span>个人资料</span></div>
      <el-form :model="form" label-position="top">
        <el-form-item label="昵称"><el-input v-model="form.nickname" /></el-form-item>
        <el-form-item label="简介"><el-input v-model="form.bio" type="textarea" :rows="3" /></el-form-item>
        <el-button type="primary" size="small" :loading="saving" @click="saveProfile">保存资料</el-button>
      </el-form>
    </div>
    <div class="card">
      <div class="section-title" style="margin:0 0 10px"><span>修改密码</span></div>
      <el-form :model="pwd" label-position="top">
        <el-form-item label="原密码"><el-input v-model="pwd.oldPassword" type="password" show-password /></el-form-item>
        <el-form-item label="新密码"><el-input v-model="pwd.newPassword" type="password" show-password /></el-form-item>
        <el-button size="small" @click="changePwd">修改密码</el-button>
      </el-form>
    </div>
    <div class="card">
      <div class="section-title" style="margin:0 0 10px"><span>操作记录</span></div>
      <el-timeline>
        <el-timeline-item v-for="log in logs" :key="log.id" :timestamp="formatTime(log.createdAt)" placement="top">
          {{ log.module }} · {{ log.operation }} · {{ log.success ? '成功' : '失败' }}
        </el-timeline-item>
      </el-timeline>
      <EmptyState v-if="!logs.length" description="暂无记录" :image-size="50" />
      <div v-if="total > size" class="pagination">
        <el-pagination background layout="prev, pager, next" :page-size="size" :total="total" v-model:current-page="page" @current-change="loadLogs" />
      </div>
    </div>
    <div class="card" style="text-align:center">
      <el-button plain @click="logout">退出登录</el-button>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '../store/auth'
import { api } from '../api'
import { formatTime } from '../utils'
import EmptyState from '../components/common/EmptyState.vue'
import AvatarImage from '../components/AvatarImage.vue'

const auth = useAuthStore()
const router = useRouter()
const saving = ref(false)
const form = reactive({ nickname: '', bio: '' })
const pwd = reactive({ oldPassword: '', newPassword: '' })
const logs = ref([])
const page = ref(1)
const size = 10
const total = ref(0)
const avatarInput = ref(null)
const uploadingAvatar = ref(false)
const certType = s => s === 'CERTIFIED' ? 'success' : s === 'REJECTED' ? 'danger' : 'warning'
const certLabel = s => ({ CERTIFIED: '已认证', PENDING: '审核中', REJECTED: '已驳回', UNVERIFIED: '未认证' }[s] || s)
async function saveProfile () {
  if (!form.nickname.trim()) return ElMessage.warning('昵称不能为空')
  saving.value = true
  try { await api.updateProfile({ ...form }); await auth.loadProfile(); ElMessage.success('已保存') }
  finally { saving.value = false }
}
async function changePwd () {
  if (!pwd.oldPassword || !pwd.newPassword) return ElMessage.warning('请填写完整')
  if (pwd.newPassword.length < 6) return ElMessage.warning('新密码至少需要 6 位')
  await api.changePassword({ ...pwd })
  ElMessage.success('密码已修改')
  Object.assign(pwd, { oldPassword: '', newPassword: '' })
}
async function loadLogs () {
  try { const r = await api.operationLogs({ page: page.value, size }); const d = r?.data || r; logs.value = d.records || d.list || []; total.value = Number(d.total || 0) || logs.value.length }
  catch (e) { logs.value = [] }
}
async function onAvatarChange (e) {
  const file = e.target.files?.[0]
  e.target.value = ''
  if (!file) return
  if (!file.type.startsWith('image/')) return ElMessage.warning('请选择图片文件')
  if (file.size > 5 * 1024 * 1024) return ElMessage.warning('头像不能超过 5MB')
  uploadingAvatar.value = true
  try {
    const r = await api.uploadAvatar(file)
    const url = (r && r.data) || r
    await auth.loadProfile()
    ElMessage.success('头像已提交 AI 审核，通过后会通知你')
  } catch (err) { /* api 拦截器已提示 */ }
  finally { uploadingAvatar.value = false }
}
async function logout () { await auth.logout(); router.replace('/login') }
onMounted(async () => {
  const me = await auth.loadProfile().catch(() => null)
  if (me) Object.assign(form, { nickname: me.nickname || '', bio: me.bio || '' })
  loadLogs()
})
</script>

<style scoped>
.avatar-uploader { position: relative; display: inline-flex; cursor: pointer; }
.avatar-edit {
  position: absolute; right: -4px; bottom: -4px; width: 22px; height: 22px;
  display: flex; align-items: center; justify-content: center;
  background: var(--brand); color: #fff; border-radius: 50%;
  box-shadow: 0 2px 6px rgba(54,95,145,.35); font-size: 12px;
}
</style>

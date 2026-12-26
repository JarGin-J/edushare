import axios from 'axios'
import { ElMessage } from 'element-plus'

// API 基地址：构建时可用 VITE_API_BASE_URL 指定；未指定时默认使用 B 端 API 域名（Nginx 反代 8081）。
// 管理端前端（admin.example.com:5174）与 B 端 API（admin-api.example.com:8081）跨域，由 B 端 CORS 放行。
export const API_BASE = import.meta.env.VITE_API_BASE_URL || 'https://admin-api.example.com/api/v1'
const request = axios.create({
  baseURL: API_BASE,
  timeout: 60000
})

request.interceptors.request.use(config => {
  const token = localStorage.getItem('edushare_admin_token')
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

request.interceptors.response.use(
  res => {
    const data = res.data
    if (data && typeof data.code !== 'undefined' && data.code !== 200) {
      const msg = data.message || '请求失败'
      if (data.code === 401) {
        localStorage.removeItem('edushare_admin_token')
        localStorage.removeItem('edushare_admin_user')
        if (window.location.hash !== '#/login') window.location.hash = '#/login'
      }
      ElMessage.error(msg)
      return Promise.reject(new Error(msg))
    }
    return data
  },
  err => {
    const msg = err.response?.data?.message || err.message || '网络异常'
    if (err.response?.status === 401) {
      localStorage.removeItem('edushare_admin_token')
      localStorage.removeItem('edushare_admin_user')
      if (window.location.hash !== '#/login') window.location.hash = '#/login'
    }
    ElMessage.error(msg)
    return Promise.reject(err)
  }
)

export default request

export const api = {
  adminResign: key => request.get('/admin/upload/resign', { params: { key } }),
  login: (username, password) => request.post('/auth/login', { username, password }),
  me: () => request.get('/users/me'),
  overview: () => request.get('/admin/statistics/overview'),
  users: params => request.get('/admin/users', { params }),
  updateUserStatus: (id, status) => request.put(`/admin/users/${id}/status`, { status }),
  notes: params => request.get('/admin/notes', { params }),
  deleteNote: id => request.delete(`/admin/notes/${id}`),
  campusPosts: params => request.get('/admin/campus-posts', { params }),
  deleteCampusPost: id => request.delete(`/admin/campus-posts/${id}`),
  operationLogs: params => request.get('/admin/operation-logs', { params }),
  aiKeys: () => request.get('/admin/ai-keys'),
  aiEnv: () => request.get('/admin/ai-env'),
  coreAiEnv: () => request.get('/admin/ai-env/core'),
  updateCoreAiEnv: data => request.put('/admin/ai-env/core', data),
  saveAiKey: data => request.post('/admin/ai-keys', data),
  deleteAiKey: id => request.delete(`/admin/ai-keys/${id}`),
  aiReview: data => request.post('/admin/ai-review', data),

  // 审核队列 / UGC 与学校认证审核
  reviewQueue: params => request.get('/admin/review-queue', { params }),
  reviewQueueCount: () => request.get('/admin/review-queue/count'),
  reviewQueueRemove: data => request.post('/admin/review-queue/remove', data),
  auditNote: data => request.post('/audit/notes', data),
  auditCampusPost: data => request.post('/admin/review-queue/campus-post/audit', data),
  pendingSchoolVerifies: () => request.get('/certification/school-verifies/pending'),
  auditSchoolVerify: data => request.post('/certification/school-verifies/audit', data),
  certificationPending: () => request.get('/certification/pending'),
  certificationAudit: data => request.post('/certification/audit', data),
  certSchools: () => request.get('/certification/schools'),
  certPendingDetails: () => request.get('/certification/pending-details'),
  /** 管理端人工审核显示学信网截图（B 端代理匿名读取 C 端存储对象） */
  certImageUrl: url => API_BASE + '/admin/cert-image?url=' + encodeURIComponent(url),

  // 管理员账号 / 笔记审核状态 / 系统消息推送
  admins: () => request.get('/admin/admins'),
  createAdmin: data => request.post('/admin/admins', data),
  deleteAdmin: id => request.delete(`/admin/admins/${id}`),
  updateNoteAuditStatus: (id, data) => request.put(`/admin/notes/${id}/audit-status`, data),
  sendSystemMessage: data => request.post('/admin/notifications/system', data),
  getSplash: () => request.get('/admin/app-config/splash'),
  saveSplash: data => request.post('/admin/app-config/splash', data),
  advertisements: () => request.get('/admin/advertisements'),
  saveAdvertisement: data => request.post('/admin/advertisements', data),
  setAdvertisementEnabled: (id, enabled) => request.put(`/admin/advertisements/${id}/enabled?enabled=${enabled}`),
  deleteAdvertisement: id => request.delete(`/admin/advertisements/${id}`),

  // App 宣传页与版本发布
  getAppLandingConfig: () => request.get('/admin/app-release/config'),
  saveAppLandingConfig: data => request.put('/admin/app-release/config', data),
  appReleases: () => request.get('/admin/app-release/releases'),
  saveAppRelease: data => request.post('/admin/app-release/releases', data),
  setCurrentAppRelease: id => request.post(`/admin/app-release/releases/${id}/current`),
  deleteAppRelease: id => request.delete(`/admin/app-release/releases/${id}`)
}

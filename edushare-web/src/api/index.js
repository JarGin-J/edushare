import axios from 'axios'

// 用户端统一请求入口。保持 /api/v1 路径及后端既有参数、响应结构不变。
// API 基地址：构建时可用 VITE_API_BASE_URL 指定；未指定时默认使用 C 端 API 域名（Nginx 反代 8080）。
// 跨域由 C 端 Spring Security CORS 放行（allowedOriginPatterns + allowCredentials），无需相对路径同源代理。
const API_BASE = import.meta.env.VITE_API_BASE_URL || 'https://api.example.com/api/v1'
const request = axios.create({ baseURL: API_BASE, timeout: 60000 })
const refreshClient = axios.create({ baseURL: API_BASE, timeout: 20000 })

const TOKEN_KEY = 'edushare_web_token'
const USER_KEY = 'edushare_web_user'
const REFRESH_KEY = 'edushare_web_refresh_token'
const DEVICE_KEY = 'edushare_web_device_id'
let refreshing = null

// 浏览器设备标识（持久化在本地）：用于后端区分「同一设备重新登录」与「另一台设备登录」
function getWebDeviceId () {
  let id = localStorage.getItem(DEVICE_KEY)
  if (!id) {
    id = (typeof crypto !== 'undefined' && crypto.randomUUID)
      ? crypto.randomUUID()
      : ('web-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 12))
    localStorage.setItem(DEVICE_KEY, id)
  }
  return id
}

function clearSession () {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
  localStorage.removeItem(REFRESH_KEY)
}
function redirectLogin () {
  clearSession()
  if (window.location.hash !== '#/login') window.location.hash = '#/login'
}
// 登录态静默校验：直连 /users/me，不经过 request 拦截器，避免自动刷新与踢下线弹窗相互竞争。
async function checkSession () {
  const token = localStorage.getItem(TOKEN_KEY)
  if (!token) return { valid: false }
  try {
    const res = await axios.get(API_BASE + '/users/me', {
      headers: { Authorization: `Bearer ${token}` }, timeout: 10000
    })
    const data = res.data?.data || res.data
    if (res.status === 200 && data && (data.code === undefined || data.code === 200)) {
      return { valid: true, user: data }
    }
    return { valid: false, code: data?.code, message: String(data?.message || '') }
  } catch (e) {
    const data = e.response?.data || {}
    return { valid: false, status: e.response?.status, code: data.code, message: String(data.message || '') }
  }
}
function unwrapBusinessError (data) {
  return data && typeof data.code !== 'undefined' && data.code !== 200
}
async function refreshAccessToken () {
  const refreshToken = localStorage.getItem(REFRESH_KEY)
  if (!refreshToken) throw new Error('登录状态已过期')
  if (!refreshing) {
    refreshing = refreshClient.post('/auth/refresh', { refreshToken })
      .then(res => {
        const body = res.data?.data || res.data
        if (!body?.token) throw new Error('刷新登录状态失败')
        localStorage.setItem(TOKEN_KEY, body.token)
        if (body.refreshToken) localStorage.setItem(REFRESH_KEY, body.refreshToken)
        if (body.userId || body.username) {
          let oldUser = {}
          try { oldUser = JSON.parse(localStorage.getItem(USER_KEY) || 'null') || {} } catch { oldUser = {} }
          localStorage.setItem(USER_KEY, JSON.stringify({ ...oldUser, id: body.userId ?? oldUser.id, username: body.username ?? oldUser.username, nickname: body.nickname ?? oldUser.nickname, avatar: body.avatar ?? oldUser.avatar }))
        }
        return body.token
      })
      .finally(() => { refreshing = null })
  }
  return refreshing
}

request.interceptors.request.use(config => {
  const token = localStorage.getItem(TOKEN_KEY)
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

request.interceptors.response.use(async response => {
  const data = response.data
  if (!unwrapBusinessError(data)) return data
  const error = new Error(data.message || '请求失败')
  error.code = data.code
  if (String(data.message || '').includes('账号已在其他设备登录')) {
    // 只处理当前 token 的 1003：旧请求迟到 401 不能误踢刚登录的新会话
    const requestToken = response.config?.headers?.Authorization?.replace(/^Bearer\s+/i, '')
    if (requestToken && requestToken === localStorage.getItem(TOKEN_KEY)) {
      const detail = String(data.message || '账号已在其他设备登录，当前设备已下线')
      sessionStorage.setItem('edushare_kick_notice', detail)
      window.dispatchEvent(new CustomEvent('edushare:kickout', { detail }))
      return Promise.reject(new Error(detail))
    }
    return Promise.reject(new Error(data.message || '请求失败'))
  }
  if (data.code === 401 && !response.config?._retry) {
    response.config._retry = true
    try {
      const token = await refreshAccessToken()
      response.config.headers = response.config.headers || {}
      response.config.headers.Authorization = `Bearer ${token}`
      return request(response.config)
    } catch (e) {
      redirectLogin()
    }
  }
  return Promise.reject(error)
}, async error => {
  const config = error.config || {}
  const kickMsg = error.response?.data?.message || ''
  if (kickMsg.includes('账号已在其他设备登录')) {
    const requestToken = config?.headers?.Authorization?.replace(/^Bearer\s+/i, '')
    if (requestToken && requestToken === localStorage.getItem(TOKEN_KEY)) {
      const detail = kickMsg || '账号已在其他设备登录，当前设备已下线'
      sessionStorage.setItem('edushare_kick_notice', detail)
      window.dispatchEvent(new CustomEvent('edushare:kickout', { detail }))
      return Promise.reject(error)
    }
    return Promise.reject(error)
  }
  if (error.response?.status === 401 && !config._retry && !config.url?.includes('/auth/refresh')) {
    config._retry = true
    try {
      const token = await refreshAccessToken()
      config.headers = config.headers || {}
      config.headers.Authorization = `Bearer ${token}`
      return request(config)
    } catch (e) {
      redirectLogin()
    }
  }
  if (error.response?.status === 401) redirectLogin()
  return Promise.reject(error)
})

export { TOKEN_KEY, USER_KEY, REFRESH_KEY, clearSession, checkSession, refreshAccessToken }
export default request

// 用户端接口：仅封装后端已存在的接口，不在前端虚构服务端能力。
export const api = {
  // 认证 / 用户
  register: data => request.post('/auth/register', data),
  login: (username, password) => request.post('/auth/login', { username, password, platform: 'WEB', deviceId: getWebDeviceId() }),
  refresh: refreshToken => request.post('/auth/refresh', { refreshToken }),
  logout: token => request.post('/auth/logout', null, token ? { headers: { Authorization: `Bearer ${token}` } } : {}),
  changePassword: data => request.post('/auth/change-password', data),
  me: () => request.get('/users/me'),
  updateProfile: data => request.put('/users/me', data),
  userProfile: id => request.get('/users/' + id + '/profile'),
  searchUsers: params => request.get('/users/search', { params }),

  // 课程
  courses: params => request.get('/courses/all', { params }),
  myCourses: params => request.get('/courses', { params }),
  courseDetail: id => request.get('/courses/' + id),
  courseChapters: id => request.get('/courses/' + id + '/chapters'),
  courseMembers: id => request.get('/courses/' + id + '/members'),
  joinCourse: id => request.post('/courses/' + id + '/join'),
  leaveCourse: id => request.post('/courses/' + id + '/leave'),

  // 笔记
  createNote: data => request.post('/notes', data),
  noteDetail: id => request.get('/notes/' + id),
  updateNote: (id, data) => request.put('/notes/' + id, data),
  deleteNote: id => request.delete('/notes/' + id),
  searchNotes: params => request.get('/notes/search', { params }),
  notesByAuthor: authorId => request.get('/notes/by-author', { params: { authorId } }),
  noteComments: id => request.get('/notes/' + id + '/comments'),
  addNoteComment: (id, data) => request.post('/notes/' + id + '/comments', data),
  likeNote: id => request.post('/notes/' + id + '/like'),
  unlikeNote: id => request.delete('/notes/' + id + '/like'),
  favoriteNote: id => request.post('/notes/' + id + '/favorite'),
  unfavoriteNote: id => request.delete('/notes/' + id + '/favorite'),
  favoriteStatus: id => request.get('/notes/' + id + '/favorite/status'),
  shareNote: id => request.post('/notes/' + id + '/share'),
  setNoteMastered: (id, status) => request.put('/notes/' + id + '/mastered', { status }),

  // 校园圈
  campusPosts: params => request.get('/campus/posts', { params }),
  publishPost: data => request.post('/campus/posts', data),
  updatePost: (id, data) => request.put('/campus/posts/' + id, data),
  postDetail: id => request.get('/campus/posts/' + id),
  likePost: id => request.post('/campus/posts/' + id + '/like'),
  unlikePost: id => request.delete('/campus/posts/' + id + '/like'),
  postComments: id => request.get('/campus/posts/' + id + '/comments'),
  addPostComment: (id, data) => request.post('/campus/posts/' + id + '/comments', data),
  deletePost: id => request.delete('/campus/posts/' + id),

  // 存储
  storageResign: (url, expireSeconds) => request.get('/storage/resign', { params: { url, expireSeconds } }),
  publicResign: (url, expireSeconds) => request.get('/storage/public-resign', { params: { url, expireSeconds } }),
  storageStatus: () => request.get('/storage/status'),
  uploadAttachment: file => { const fd = new FormData(); fd.append('file', file); return request.post('/notes/attachment', fd) },
  uploadAvatar: file => { const fd = new FormData(); fd.append('file', file); return request.post('/users/avatar', fd) },

  // AI
  personalReport: () => request.get('/ai/personal/report'),
  courseInsight: id => request.get('/ai/courses/' + id + '/insight'),
  courseNotesSummary: id => request.post('/ai/courses/' + id + '/notes/summary'),
  analyzeNote: id => request.post('/ai/notes/' + id + '/analyze'),
  analysisTask: id => request.get('/ai/tasks/' + id),
  analysisResult: id => request.get('/ai/notes/' + id + '/result'),
  diagnoseReport: data => request.post('/ai/report/diagnosis', data),
  chatSessions: () => request.get('/ai/chat/sessions'),
  openChatSession: params => request.post('/ai/chat/sessions', null, { params }),
  chatMessages: id => request.get('/ai/chat/sessions/' + id + '/messages'),
  chatSend: (id, question) => request.post('/ai/chat/sessions/' + id + '/send', null, { params: { question } }),
  deleteChatSession: id => request.delete('/ai/chat/sessions/' + id),

  // 通知 / 统计
  notifications: params => request.get('/notifications', { params }),
  // 15 秒未读轮询属于后台被动请求，不视为用户操作，不续期登录会话
  unreadCount: () => request.get('/notifications/unread-count', { headers: { 'X-Edushare-Passive': '1' } }),
  markRead: id => request.post('/notifications/' + id + '/read'),
  markAllRead: () => request.post('/notifications/read-all'),
  personalStats: () => request.get('/statistics/personal'),
  courseGroupStats: id => request.get('/statistics/courses/' + id + '/group'),
  operationLogs: params => request.get('/operation-log/mine', { params }),
  certificationStatus: () => request.get('/certification/status'),
  schools: () => request.get('/certification/schools'),
  publicShare: (type, id) => request.get('/public/share/' + type + '/' + id),
  // 广告投放
  advertisements: (slot, scope) => request.get('/advertisements', { params: { ...(slot ? { slot } : {}), ...(scope ? { scope } : {}) } }),
  advertisementClick: id => request.post('/advertisements/' + id + '/click')
}

// App 宣传页匿名读取：直接走 axios，不带 Authorization，避免本地过期 token 触发刷新/跳登录。
export async function fetchAppLanding () {
  const res = await axios.get(API_BASE + '/app-release/landing', { timeout: 15000 })
  const body = res.data
  if (body && typeof body.code !== 'undefined' && body.code !== 200) {
    throw new Error(body.message || '宣传页加载失败')
  }
  return (body && body.data) || body || {}
}

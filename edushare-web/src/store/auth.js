import { defineStore } from 'pinia'
import { api, TOKEN_KEY, USER_KEY, REFRESH_KEY, clearSession, checkSession, refreshAccessToken } from '../api'

function readUser () {
  try { return JSON.parse(localStorage.getItem(USER_KEY) || 'null') } catch { return null }
}

let restoring = null

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem(TOKEN_KEY) || '',
    refreshToken: localStorage.getItem(REFRESH_KEY) || '',
    user: readUser()
  }),
  getters: {
    isLogin: state => !!state.token,
    displayName: state => state.user?.nickname || state.user?.username || '用户'
  },
  actions: {
    syncFromStorage () {
      this.token = localStorage.getItem(TOKEN_KEY) || ''
      this.refreshToken = localStorage.getItem(REFRESH_KEY) || ''
      this.user = readUser()
    },
    applyProfile (me) {
      if (!me) return null
      const user = {
        id: me.id, username: me.username, nickname: me.nickname, avatar: me.avatar,
        schoolId: me.schoolId, bio: me.bio, role: me.role,
        certStatus: me.certStatus, certSchoolName: me.certSchoolName
      }
      this.user = user
      localStorage.setItem(USER_KEY, JSON.stringify(user))
      return user
    },
    /** 静默恢复会话：token 有效直接进入；仅 token 过期时用 refreshToken 续期，绝不调用 /auth/login 产生新会话。 */
    async restoreSession () {
      if (!localStorage.getItem(TOKEN_KEY)) {
        this.syncFromStorage()
        return false
      }
      if (restoring) return restoring
      restoring = (async () => {
        const result = await checkSession()
        if (result.valid) {
          this.syncFromStorage()
          this.applyProfile(result.user)
          window.dispatchEvent(new CustomEvent('edushare:session-restored'))
          return true
        }
        const msg = String(result.message || '')
        if (msg.includes('账号已在其他设备登录')) {
          sessionStorage.setItem('edushare_kick_notice', msg || '账号已在其他设备登录，当前设备已下线')
          this.token = ''
          this.refreshToken = ''
          this.user = null
          clearSession()
          return false
        }
        try {
          await refreshAccessToken()
          this.syncFromStorage()
          await this.loadProfile().catch(() => null)
          window.dispatchEvent(new CustomEvent('edushare:session-restored'))
          return true
        } catch (e) {
          this.token = ''
          this.refreshToken = ''
          this.user = null
          clearSession()
          return false
        }
      })().finally(() => { restoring = null })
      return restoring
    },
    async login (username, password) {
      localStorage.setItem('edushare_web_username', username)
      const resp = await api.login(username, password)
      const data = resp.data || resp
      this.applyLogin(data)
      await this.loadProfile()
      return this.user
    },
    async register (payload) {
      await api.register(payload)
      return this.login(payload.username, payload.password)
    },
    applyLogin (data) {
      this.token = data.token || ''
      this.refreshToken = data.refreshToken || ''
      localStorage.setItem(TOKEN_KEY, this.token)
      if (this.refreshToken) localStorage.setItem(REFRESH_KEY, this.refreshToken)
      const basic = { id: data.userId, username: data.username, nickname: data.nickname, avatar: data.avatar }
      this.user = basic
      localStorage.setItem(USER_KEY, JSON.stringify(basic))
    },
    async loadProfile () {
      if (!this.token) return null
      const resp = await api.me()
      const me = resp.data || resp
      const user = {
        id: me.id, username: me.username, nickname: me.nickname, avatar: me.avatar,
        schoolId: me.schoolId, bio: me.bio, role: me.role,
        certStatus: me.certStatus, certSchoolName: me.certSchoolName
      }
      this.user = user
      localStorage.setItem(USER_KEY, JSON.stringify(user))
      return user
    },
    async logout () {
      const token = localStorage.getItem(TOKEN_KEY) || this.token
      api.logout(token).catch(() => { /* 服务端退出失败不影响本地退出 */ })
      this.token = ''
      this.refreshToken = ''
      this.user = null
      clearSession()
      localStorage.removeItem('edushare_web_remember')
    }
  }
})

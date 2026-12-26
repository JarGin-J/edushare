import { defineStore } from 'pinia'
import { api } from '../api'

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem('edushare_admin_token') || '',
    user: JSON.parse(localStorage.getItem('edushare_admin_user') || 'null')
  }),
  getters: {
    isAdmin: state => state.user?.role === 'ADMIN'
  },
  actions: {
    async login(username, password) {
      const resp = await api.login(username, password)
      const data = resp.data || resp
      const token = data.token
      this.token = token
      localStorage.setItem('edushare_admin_token', token)
      const meResp = await api.me()
      const me = meResp.data || meResp
      const user = {
        id: me.id,
        username: me.username,
        nickname: me.nickname,
        role: me.role,
        avatar: me.avatar
      }
      this.user = user
      localStorage.setItem('edushare_admin_user', JSON.stringify(user))
      if (user.role !== 'ADMIN') {
        this.logout()
        throw new Error('仅管理员可登录管理端')
      }
      return user
    },
    logout() {
      this.token = ''
      this.user = null
      localStorage.removeItem('edushare_admin_token')
      localStorage.removeItem('edushare_admin_user')
    }
  }
})

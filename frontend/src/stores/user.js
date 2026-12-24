import { defineStore } from 'pinia'
import api from '../api'

export const useUserStore = defineStore('user', {
  state: () => ({
    token: localStorage.getItem('token') || '',
    user: JSON.parse(localStorage.getItem('user') || 'null'),
    unread: 0
  }),
  getters: {
    loggedIn: s => !!s.token,
    roleLevel: () => ({ GUEST: 1, DEVELOPER: 2, ADMIN: 3, OWNER: 4 })
  },
  actions: {
    setLogin(data) {
      this.token = data.token
      this.user = data.user
      localStorage.setItem('token', data.token)
      localStorage.setItem('user', JSON.stringify(data.user))
    },
    logout() {
      this.token = ''
      this.user = null
      localStorage.removeItem('token')
      localStorage.removeItem('user')
    },
    async refreshUnread() {
      if (!this.loggedIn) return
      try { this.unread = await api.get('/notifications/unread-count') } catch { /* 忽略 */ }
    }
  }
})
import { defineStore } from 'pinia'
import api from '../api'

// localStorage.user 被手改/截断成非法 JSON 时不能让应用启动崩溃
function readStoredUser() {
  try {
    const raw = localStorage.getItem('user')
    const parsed = raw ? JSON.parse(raw) : null
    return parsed && typeof parsed === 'object' ? parsed : null
  } catch (e) {
    localStorage.removeItem('user')
    return null
  }
}

export const useUserStore = defineStore('user', {
  state: () => ({
    token: localStorage.getItem('token') || '',
    user: readStoredUser(),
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
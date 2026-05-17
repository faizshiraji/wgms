import { defineStore } from 'pinia'
import axios from 'axios'

export const api = axios.create({ baseURL: '/api' })
api.interceptors.request.use(config => {
  const token = localStorage.getItem('wgms_token')
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem('wgms_token'),
    user: JSON.parse(localStorage.getItem('wgms_user') || 'null'),
  }),
  getters: {
    isLoggedIn: s => !!s.token,
    isManager: s => s.user?.role === 'manager',
  },
  actions: {
    async login(username, password) {
      const { data } = await api.post('/auth/login', { username, password })
      if (!data.success) {
        throw new Error(data.message || 'Login failed')
      }
      this.token = data.data.token
      this.user = { username: data.data.username, name: data.data.name, role: data.data.role }
      localStorage.setItem('wgms_token', this.token)
      localStorage.setItem('wgms_user', JSON.stringify(this.user))
    },
    logout() {
      this.token = null; this.user = null
      localStorage.removeItem('wgms_token'); localStorage.removeItem('wgms_user')
    }
  }
})

import { defineStore } from 'pinia'
import { ref } from 'vue'
import api from '../api/client.js'

export const useAuthStore = defineStore('auth', () => {
  const token = ref(localStorage.getItem('wgms_token') || '')
  const user = ref(JSON.parse(localStorage.getItem('wgms_user') || 'null'))

  async function login(email, password) {
    const res = await api.post('/auth/login', { email, password })
    token.value = res.data.data.token
    user.value = res.data.data
    localStorage.setItem('wgms_token', token.value)
    localStorage.setItem('wgms_user', JSON.stringify(user.value))
  }

  function logout() {
    token.value = ''
    user.value = null
    localStorage.removeItem('wgms_token')
    localStorage.removeItem('wgms_user')
  }

  return { token, user, login, logout }
})

<template>
  <div class="login-page">
    <div class="login-card">
      <div class="brand">
        <div class="brand-icon">📡</div>
        <h1>WGMS</h1>
        <p>WhatsApp Group Monitoring System</p>
      </div>
      <form @submit.prevent="handleLogin">
        <div class="field">
          <label>Username</label>
          <input v-model="form.username" type="text" placeholder="admin" required />
        </div>
        <div class="field">
          <label>Password</label>
          <input v-model="form.password" type="password" placeholder="••••••••" required />
        </div>
        <button class="btn btn-primary" type="submit" :disabled="loading" style="width:100%;justify-content:center">
          {{ loading ? 'Signing in...' : 'Sign In' }}
        </button>
        <p v-if="error" class="error-msg">{{ error }}</p>
      </form>
      <p class="hint">Default: admin / Admin@1234</p>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth.js'

const router = useRouter()
const auth = useAuthStore()
const form = ref({ username: '', password: '' })
const loading = ref(false)
const error = ref('')

async function handleLogin() {
  loading.value = true; error.value = ''
  try {
    await auth.login(form.value.username, form.value.password)
    router.push('/')
  } catch (e) {
    error.value = 'Invalid username or password'
  } finally { loading.value = false }
}
</script>

<style scoped>
.login-page { min-height: 100vh; display: flex; align-items: center; justify-content: center; background: radial-gradient(ellipse at 50% 0%, rgba(59,130,246,0.15) 0%, var(--bg) 60%); }
.login-card { background: var(--card); border: 1px solid var(--border); border-radius: 20px; padding: 40px; width: 100%; max-width: 400px; }
.brand { text-align: center; margin-bottom: 32px; }
.brand-icon { font-size: 48px; margin-bottom: 8px; }
.brand h1 { font-size: 28px; font-weight: 800; background: linear-gradient(135deg, #3b82f6, #6366f1); -webkit-background-clip: text; -webkit-text-fill-color: transparent; }
.brand p { color: var(--muted); font-size: 13px; margin-top: 4px; }
.field { margin-bottom: 16px; }
.field label { display: block; color: var(--muted); font-size: 12px; font-weight: 600; text-transform: uppercase; letter-spacing: 0.5px; margin-bottom: 6px; }
.field input { width: 100%; }
.error-msg { color: var(--red); font-size: 13px; margin-top: 12px; text-align: center; }
.hint { text-align: center; color: var(--muted); font-size: 12px; margin-top: 20px; }
form { display: flex; flex-direction: column; }
</style>

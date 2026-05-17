<template>
  <aside class="sidebar">
    <div class="sidebar-brand">
      <span class="brand-icon">📡</span>
      <div>
        <div class="brand-name">WGMS</div>
        <div class="brand-sub">Support Intelligence</div>
      </div>
    </div>
    <nav class="sidebar-nav">
      <router-link v-for="item in navItems" :key="item.path" :to="item.path" class="nav-item" :class="{ active: $route.path === item.path }">
        <span class="nav-icon">{{ item.icon }}</span>
        <span>{{ item.label }}</span>
      </router-link>
    </nav>
    <div class="sidebar-footer">
      <div class="user-info">
        <div class="user-avatar">{{ auth.user?.name?.[0] || 'A' }}</div>
        <div>
          <div class="user-name">{{ auth.user?.name }}</div>
          <div class="user-role">{{ auth.user?.role }}</div>
        </div>
      </div>
      <button class="btn btn-ghost btn-sm" @click="logout">Logout</button>
    </div>
  </aside>
</template>

<script setup>
import { useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth.js'
const router = useRouter()
const auth = useAuthStore()
const navItems = [
  { path: '/', icon: '📊', label: 'Dashboard' },
  { path: '/tickets', icon: '🎫', label: 'Tickets' },
  { path: '/groups', icon: '💬', label: 'Groups' },
  { path: '/agents', icon: '👤', label: 'Agents' },
  { path: '/phonebook', icon: '📇', label: 'Phonebook' },
  { path: '/reports', icon: '📋', label: 'Reports' },
]
function logout() { auth.logout(); router.push('/login') }
</script>

<style scoped>
.sidebar { width: 240px; min-height: 100vh; background: var(--bg2); border-right: 1px solid var(--border); display: flex; flex-direction: column; flex-shrink: 0; }
.sidebar-brand { padding: 24px; display: flex; align-items: center; gap: 12px; border-bottom: 1px solid var(--border); }
.brand-icon { font-size: 28px; }
.brand-name { font-family: 'Syne', sans-serif; font-weight: 800; font-size: 18px; background: linear-gradient(135deg, #3b82f6, #6366f1); -webkit-background-clip: text; -webkit-text-fill-color: transparent; }
.brand-sub { font-size: 10px; color: var(--muted); letter-spacing: 0.5px; }
.sidebar-nav { flex: 1; padding: 16px 12px; display: flex; flex-direction: column; gap: 4px; }
.nav-item { display: flex; align-items: center; gap: 10px; padding: 10px 12px; border-radius: 10px; text-decoration: none; color: var(--muted); font-size: 14px; font-weight: 500; transition: all 0.2s; }
.nav-item:hover { background: var(--bg3); color: var(--text); }
.nav-item.active { background: rgba(59,130,246,0.15); color: #60a5fa; }
.nav-icon { font-size: 16px; }
.sidebar-footer { padding: 16px; border-top: 1px solid var(--border); }
.user-info { display: flex; align-items: center; gap: 10px; margin-bottom: 12px; }
.user-avatar { width: 32px; height: 32px; background: linear-gradient(135deg, var(--accent), var(--accent2)); border-radius: 50%; display: flex; align-items: center; justify-content: center; font-weight: 700; font-size: 14px; flex-shrink: 0; }
.user-name { font-size: 13px; font-weight: 600; }
.user-role { font-size: 11px; color: var(--muted); text-transform: capitalize; }
</style>

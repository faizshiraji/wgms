<template>
  <div class="layout">
    <aside class="sidebar">
      <div class="sidebar-logo">
        <span class="s-dot">●</span>
        <div>
          <div class="s-title">WGMS</div>
          <div class="s-sub">MIME BD</div>
        </div>
      </div>

      <nav class="nav">
        <RouterLink v-for="item in nav" :key="item.path" :to="item.path" class="nav-item">
          <span class="nav-icon">{{ item.icon }}</span>
          <span>{{ item.label }}</span>
        </RouterLink>
      </nav>

      <div class="sidebar-footer">
        <div class="user-info">
          <div class="user-avatar">{{ initials }}</div>
          <div>
            <div class="user-name">{{ auth.user?.name }}</div>
            <div class="user-role">{{ auth.user?.role }}</div>
          </div>
        </div>
        <button class="logout-btn" @click="logout">↩</button>
      </div>
    </aside>

    <main class="content">
      <RouterView />
    </main>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { RouterLink, RouterView, useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth.js'

const auth = useAuthStore()
const router = useRouter()
const initials = computed(() => auth.user?.name?.split(' ').map(w => w[0]).join('').toUpperCase() || 'U')

const nav = [
  { path: '/dashboard', label: 'Dashboard', icon: '⬡' },
  { path: '/tickets', label: 'Tickets', icon: '◈' },
  { path: '/groups', label: 'Groups', icon: '◎' },
  { path: '/agents', label: 'Agents', icon: '◉' },
  { path: '/reports', label: 'Reports', icon: '◫' },
]

function logout() {
  auth.logout()
  router.push('/login')
}
</script>

<style scoped>
.layout { display: flex; height: 100vh; overflow: hidden; }
.sidebar {
  width: 220px; flex-shrink: 0; background: var(--bg2);
  border-right: 1px solid var(--border); display: flex;
  flex-direction: column; padding: 20px 0;
}
.sidebar-logo { display: flex; align-items: center; gap: 12px; padding: 0 20px 24px; border-bottom: 1px solid var(--border); }
.s-dot { font-size: 22px; color: var(--accent); }
.s-title { font-size: 16px; font-weight: 700; }
.s-sub { font-size: 10px; color: var(--text3); font-family: var(--mono); }
.nav { flex: 1; padding: 16px 12px; display: flex; flex-direction: column; gap: 2px; }
.nav-item {
  display: flex; align-items: center; gap: 10px; padding: 9px 12px;
  border-radius: 8px; color: var(--text2); text-decoration: none;
  font-size: 13px; font-weight: 500; transition: all 0.15s;
}
.nav-item:hover { background: var(--bg3); color: var(--text); }
.nav-item.router-link-active { background: rgba(0,212,255,.1); color: var(--accent); }
.nav-icon { font-size: 16px; width: 20px; text-align: center; }
.sidebar-footer { padding: 16px 20px 0; border-top: 1px solid var(--border); display: flex; align-items: center; gap: 10px; }
.user-info { flex: 1; display: flex; align-items: center; gap: 10px; }
.user-avatar { width: 32px; height: 32px; border-radius: 50%; background: var(--accent2); display: flex; align-items: center; justify-content: center; font-size: 12px; font-weight: 700; color: white; flex-shrink: 0; }
.user-name { font-size: 12px; font-weight: 500; }
.user-role { font-size: 10px; color: var(--text3); font-family: var(--mono); }
.logout-btn { background: none; border: none; color: var(--text3); cursor: pointer; font-size: 16px; padding: 4px; }
.logout-btn:hover { color: var(--red); }
.content { flex: 1; overflow-y: auto; padding: 28px; }
</style>

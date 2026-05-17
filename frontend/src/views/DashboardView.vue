<template>
  <div class="layout">
    <Sidebar />
    <main class="main">
      <div class="page-header">
        <div>
          <h2>Dashboard</h2>
          <p class="sub">Real-time support intelligence overview</p>
        </div>
        <div class="header-meta">{{ now }}</div>
      </div>

      <div v-if="loading" class="center-loader"><div class="spinner"></div></div>

      <template v-else>
        <div class="stat-grid">
          <div class="stat-card" v-for="s in statCards" :key="s.label">
            <div class="stat-icon" :style="{ background: s.bg }">{{ s.icon }}</div>
            <div>
              <div class="stat-val">{{ s.value }}</div>
              <div class="stat-label">{{ s.label }}</div>
            </div>
          </div>
        </div>

        <div class="grid-2">
          <div class="card">
            <h3 class="section-title">Recent Tickets</h3>
            <table>
              <thead><tr><th>Client</th><th>Category</th><th>Priority</th><th>Status</th></tr></thead>
              <tbody>
                <tr v-for="t in stats?.recentTickets" :key="t.id">
                  <td>{{ t.client }}</td>
                  <td><span class="cat-tag">{{ t.category }}</span></td>
                  <td><span class="badge" :class="'badge-' + t.priority?.toLowerCase()">{{ t.priority }}</span></td>
                  <td><span class="badge" :class="statusClass(t.status)">{{ t.status }}</span></td>
                </tr>
              </tbody>
            </table>
          </div>

          <div class="card">
            <h3 class="section-title">Agent Performance</h3>
            <div class="agent-list">
              <div class="agent-row" v-for="a in stats?.agentPerformance" :key="a.agentId">
                <div class="agent-avatar">{{ a.agentName?.[0] }}</div>
                <div class="agent-info">
                  <div class="agent-name">{{ a.agentName }}</div>
                  <div class="agent-bar-wrap">
                    <div class="agent-bar" :style="{ width: a.resolutionRate + '%' }"></div>
                  </div>
                </div>
                <div class="agent-stat">{{ Math.round(a.resolutionRate || 0) }}%</div>
              </div>
            </div>
          </div>
        </div>

        <div class="card">
          <h3 class="section-title">Issue Category Breakdown (7 days)</h3>
          <div class="category-bars">
            <div class="cat-row" v-for="[cat, count] in categoryEntries" :key="cat">
              <div class="cat-name">{{ cat }}</div>
              <div class="cat-bar-wrap"><div class="cat-bar" :style="{ width: barPct(count) + '%' }"></div></div>
              <div class="cat-count">{{ count }}</div>
            </div>
          </div>
        </div>
      </template>
    </main>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import Sidebar from '../components/Sidebar.vue'
import { api } from '../stores/auth.js'

const stats = ref(null)
const loading = ref(true)
const now = ref(new Date().toLocaleString('en-BD', { timeZone: 'Asia/Dhaka' }))

onMounted(async () => {
  try {
    const { data } = await api.get('/dashboard/stats')
    stats.value = data.data
  } catch (e) { console.error(e) }
  finally { loading.value = false }
  setInterval(() => now.value = new Date().toLocaleString('en-BD', { timeZone: 'Asia/Dhaka' }), 60000)
})

const statCards = computed(() => {
  const s = stats.value || {}
  return [
    { label: 'Total Tickets', value: s.totalTickets ?? 0, icon: '🎫', bg: 'rgba(59,130,246,0.15)' },
    { label: 'Open / Active', value: s.openTickets ?? 0, icon: '🔓', bg: 'rgba(245,158,11,0.15)' },
    { label: 'Resolved', value: s.resolvedTickets ?? 0, icon: '✅', bg: 'rgba(16,185,129,0.15)' },
    { label: 'Escalated', value: s.escalatedTickets ?? 0, icon: '🚨', bg: 'rgba(239,68,68,0.15)' },
    { label: 'Total Messages', value: s.totalMessages ?? 0, icon: '💬', bg: 'rgba(99,102,241,0.15)' },
    { label: 'Active Groups', value: s.totalGroups ?? 0, icon: '👥', bg: 'rgba(16,185,129,0.1)' },
    { label: 'Active Agents', value: s.totalAgents ?? 0, icon: '👤', bg: 'rgba(59,130,246,0.1)' },
    { label: 'Avg Response', value: s.avgResponseMins ? Math.round(s.avgResponseMins) + 'm' : 'N/A', icon: '⏱', bg: 'rgba(245,158,11,0.1)' },
  ]
})

const categoryEntries = computed(() => Object.entries(stats.value?.categoryBreakdown || {}))
const maxCat = computed(() => Math.max(1, ...Object.values(stats.value?.categoryBreakdown || {})))
function barPct(count) { return Math.round(count / maxCat.value * 100) }
function statusClass(s) {
  const m = { OPEN: 'badge-open', IN_PROGRESS: 'badge-progress', RESOLVED: 'badge-resolved', ESCALATED: 'badge-escalated' }
  return m[s] || 'badge-open'
}
</script>

<style scoped>
.layout { display: flex; min-height: 100vh; }
.main { flex: 1; padding: 32px; overflow: auto; }
.page-header { display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 28px; }
.page-header h2 { font-size: 24px; font-weight: 800; }
.sub { color: var(--muted); font-size: 13px; margin-top: 2px; }
.header-meta { color: var(--muted); font-size: 12px; margin-top: 8px; }
.center-loader { display: flex; justify-content: center; padding: 80px; }
.stat-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 16px; margin-bottom: 24px; }
.stat-card { background: var(--card); border: 1px solid var(--border); border-radius: 14px; padding: 20px; display: flex; align-items: center; gap: 16px; }
.stat-icon { width: 44px; height: 44px; border-radius: 12px; display: flex; align-items: center; justify-content: center; font-size: 20px; flex-shrink: 0; }
.stat-val { font-size: 26px; font-weight: 800; font-family: 'Syne', sans-serif; }
.stat-label { font-size: 12px; color: var(--muted); margin-top: 2px; }
.grid-2 { display: grid; grid-template-columns: 1fr 1fr; gap: 20px; margin-bottom: 20px; }
.section-title { font-size: 14px; font-weight: 700; margin-bottom: 16px; color: var(--muted); text-transform: uppercase; letter-spacing: 0.5px; }
.cat-tag { font-size: 11px; color: var(--muted); background: var(--bg3); padding: 2px 6px; border-radius: 4px; }
.agent-list { display: flex; flex-direction: column; gap: 14px; }
.agent-row { display: flex; align-items: center; gap: 12px; }
.agent-avatar { width: 32px; height: 32px; background: linear-gradient(135deg, var(--accent), var(--accent2)); border-radius: 50%; display: flex; align-items: center; justify-content: center; font-size: 12px; font-weight: 700; flex-shrink: 0; }
.agent-info { flex: 1; }
.agent-name { font-size: 13px; font-weight: 600; margin-bottom: 4px; }
.agent-bar-wrap { height: 4px; background: var(--bg3); border-radius: 2px; overflow: hidden; }
.agent-bar { height: 100%; background: linear-gradient(90deg, var(--accent), var(--accent2)); border-radius: 2px; transition: width 0.8s ease; }
.agent-stat { font-size: 13px; font-weight: 700; color: var(--accent); width: 36px; text-align: right; }
.category-bars { display: flex; flex-direction: column; gap: 12px; }
.cat-row { display: flex; align-items: center; gap: 12px; }
.cat-name { width: 160px; font-size: 12px; color: var(--muted); flex-shrink: 0; }
.cat-bar-wrap { flex: 1; height: 6px; background: var(--bg3); border-radius: 3px; overflow: hidden; }
.cat-bar { height: 100%; background: linear-gradient(90deg, var(--accent2), var(--accent)); border-radius: 3px; transition: width 0.8s ease; }
.cat-count { font-size: 13px; font-weight: 700; width: 32px; text-align: right; }
</style>

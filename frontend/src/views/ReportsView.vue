<template>
  <div class="layout">
    <Sidebar />
    <main class="main">
      <div class="page-header">
        <div>
          <h2>Daily Reports</h2>
          <p class="sub">Per-group summaries — select a monitored group</p>
        </div>
        <div class="header-actions">
          <select v-model="selectedGroupId" class="group-filter" @change="loadReports">
            <option value="">Select group…</option>
            <option v-for="g in groups" :key="g.id" :value="g.id">{{ g.name }}</option>
          </select>
          <button class="btn btn-primary" @click="generateReport" :disabled="generating || !selectedGroupId">
            {{ generating ? 'Generating...' : 'Generate Today' }}
          </button>
        </div>
      </div>

      <div v-if="!selectedGroupId" class="empty card">Choose a group to view its reports.</div>

      <template v-else>
        <div v-if="loading" class="center-loader"><div class="spinner"></div></div>
        <div v-else>
          <div class="reports-grid">
            <div class="report-card card" v-for="r in reports" :key="r.id" @click="selected = r" :class="{ active: selected?.id === r.id }">
              <div class="report-date">{{ r.reportDate }}</div>
              <div class="report-group">{{ groupName(r) }}</div>
              <div class="report-stats">
                <div class="rs"><div class="rs-val">{{ r.totalMessages }}</div><div class="rs-label">Messages</div></div>
                <div class="rs"><div class="rs-val">{{ r.totalTickets }}</div><div class="rs-label">Tickets</div></div>
                <div class="rs"><div class="rs-val text-green">{{ r.resolvedTickets }}</div><div class="rs-label">Resolved</div></div>
                <div class="rs"><div class="rs-val text-red">{{ r.escalatedTickets }}</div><div class="rs-label">Escalated</div></div>
              </div>
              <div class="report-avg">Avg Response: {{ r.avgResponseMins ? Number(r.avgResponseMins).toFixed(1) + ' min' : 'N/A' }}</div>
            </div>
          </div>

          <div v-if="selected" class="card detail-panel">
            <h3>Report: {{ selected.reportDate }} — {{ groupName(selected) }}</h3>
            <div class="detail-stats">
              <div class="ds-item" v-for="(val, key) in detailStats" :key="key">
                <div class="ds-val">{{ val }}</div>
                <div class="ds-label">{{ key }}</div>
              </div>
            </div>
            <div v-if="breakdown.sentiment" class="breakdown">
              <h4>Sentiment</h4>
              <div class="breakdown-row" v-for="(count, label) in breakdown.sentiment" :key="label">
                <span>{{ label }}</span><span>{{ count }}</span>
              </div>
            </div>
            <div v-if="breakdown.category" class="breakdown">
              <h4>Categories</h4>
              <div class="breakdown-row" v-for="(count, label) in breakdown.category" :key="label">
                <span>{{ label }}</span><span>{{ count }}</span>
              </div>
            </div>
            <div class="generated-at">Generated: {{ formatDate(selected.generatedAt) }}</div>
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

const groups = ref([])
const selectedGroupId = ref('')
const reports = ref([])
const selected = ref(null)
const loading = ref(false)
const generating = ref(false)

onMounted(async () => {
  const { data } = await api.get('/groups', { params: { configured: true } })
  groups.value = data.data || []
  if (groups.value.length > 0) {
    selectedGroupId.value = groups.value[0].id
    await loadReports()
  }
})

async function loadReports() {
  if (!selectedGroupId.value) return
  loading.value = true
  try {
    const { data } = await api.get('/reports', { params: { groupId: selectedGroupId.value } })
    reports.value = data.data || []
    selected.value = reports.value[0] || null
  } finally { loading.value = false }
}

async function generateReport() {
  generating.value = true
  try {
    await api.post('/reports/generate', null, { params: { groupId: selectedGroupId.value } })
    await loadReports()
  } finally { generating.value = false }
}

const detailStats = computed(() => {
  if (!selected.value) return {}
  return {
    'Total Messages': selected.value.totalMessages,
    'Total Tickets': selected.value.totalTickets,
    'Resolved': selected.value.resolvedTickets,
    'Escalated': selected.value.escalatedTickets,
    'Avg Response (min)': selected.value.avgResponseMins ? Number(selected.value.avgResponseMins).toFixed(1) : 'N/A',
  }
})

const breakdown = computed(() => {
  if (!selected.value?.reportJson) return {}
  try {
    const j = JSON.parse(selected.value.reportJson)
    return { sentiment: j.sentimentBreakdown, category: j.categoryBreakdown }
  } catch { return {} }
})

function groupName(r) {
  try {
    const j = JSON.parse(r.reportJson || '{}')
    return j.groupName || groups.value.find(g => g.id === selectedGroupId.value)?.name || ''
  } catch { return '' }
}

function formatDate(d) { return d ? new Date(d).toLocaleString('en-BD') : 'N/A' }
</script>

<style scoped>
.layout { display: flex; min-height: 100vh; }
.main { flex: 1; padding: 32px; overflow: auto; }
.page-header { display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 28px; flex-wrap: wrap; gap: 16px; }
.page-header h2 { font-size: 24px; font-weight: 800; }
.sub { color: var(--muted); font-size: 13px; }
.header-actions { display: flex; gap: 12px; align-items: center; }
.group-filter { padding: 8px 12px; border-radius: 8px; background: var(--bg3); border: 1px solid var(--border); color: var(--text); min-width: 200px; }
.center-loader { display: flex; justify-content: center; padding: 80px; }
.empty { text-align: center; color: var(--muted); padding: 48px; }
.reports-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(220px, 1fr)); gap: 16px; margin-bottom: 24px; }
.report-card { cursor: pointer; transition: border-color 0.2s; }
.report-card:hover { border-color: var(--accent); }
.report-card.active { border-color: var(--accent); background: rgba(59,130,246,0.05); }
.report-date { font-family: 'Syne', sans-serif; font-size: 16px; font-weight: 700; margin-bottom: 4px; }
.report-group { font-size: 12px; color: var(--muted); margin-bottom: 12px; }
.report-stats { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; margin-bottom: 12px; }
.rs-val { font-size: 22px; font-weight: 800; }
.rs-label { font-size: 11px; color: var(--muted); text-transform: uppercase; }
.text-green { color: var(--green); }
.text-red { color: var(--red); }
.report-avg { font-size: 12px; color: var(--muted); }
.detail-panel h3 { font-size: 18px; font-weight: 800; margin-bottom: 20px; }
.detail-stats { display: flex; gap: 24px; flex-wrap: wrap; margin-bottom: 16px; }
.ds-item { background: var(--bg3); border-radius: 10px; padding: 16px 20px; }
.ds-val { font-size: 28px; font-weight: 800; margin-bottom: 4px; }
.ds-label { font-size: 12px; color: var(--muted); }
.breakdown { margin-top: 20px; }
.breakdown h4 { font-size: 13px; color: var(--muted); margin-bottom: 8px; text-transform: uppercase; }
.breakdown-row { display: flex; justify-content: space-between; padding: 6px 0; border-bottom: 1px solid var(--border); font-size: 13px; }
.generated-at { font-size: 12px; color: var(--muted); margin-top: 16px; }
</style>

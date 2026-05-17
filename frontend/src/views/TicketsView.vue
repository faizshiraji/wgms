<template>
  <div class="layout">
    <Sidebar />
    <main class="main">
      <div class="page-header">
        <div><h2>Tickets</h2><p class="sub">Manage and track all support tickets</p></div>
        <div class="filters">
          <select v-model="statusFilter" @change="loadTickets">
            <option value="">All Status</option>
            <option>OPEN</option><option>IN_PROGRESS</option>
            <option>RESOLVED</option><option>ESCALATED</option>
          </select>
          <select v-model="groupFilter" @change="loadTickets">
            <option value="">All Groups</option>
            <option v-for="g in groups" :key="g.id" :value="g.id">{{ g.name }}</option>
          </select>
        </div>
      </div>

      <div v-if="loading" class="center-loader"><div class="spinner"></div></div>
      <div v-else class="card">
        <table>
          <thead>
            <tr><th>ID</th><th>Client</th><th>Group</th><th>Category</th><th>Priority</th><th>Status</th><th>NLP</th><th>Created</th><th>Action</th></tr>
          </thead>
          <tbody>
            <tr v-for="t in tickets" :key="t.id">
              <td class="id-cell">{{ t.id?.slice(0,8) }}...</td>
              <td class="client-cell">
                <span class="client-primary">{{ t.clientLabel || t.clientPhone || t.clientIdentifier }}</span>
              </td>
              <td>{{ t.groupName || 'N/A' }}</td>
              <td><span class="cat-tag">{{ t.category || 'General' }}</span></td>
              <td><span class="badge" :class="'badge-' + t.priority?.toLowerCase()">{{ t.priority }}</span></td>
              <td>
                <select class="status-select" :value="t.status" @change="updateStatus(t, $event.target.value)">
                  <option>OPEN</option><option>IN_PROGRESS</option>
                  <option>RESOLVED</option><option>ESCALATED</option>
                </select>
              </td>
              <td>
                <span v-if="t.suggestResolve" class="nlp-badge suggest">Resolve?</span>
                <span v-else-if="t.autoResolved" class="nlp-badge auto">Auto</span>
                <span v-else class="nlp-muted">—</span>
              </td>
              <td class="date-cell">{{ formatDate(t.createdAt) }}</td>
              <td><button class="btn btn-ghost btn-sm" @click="openDetail(t)">View</button></td>
            </tr>
          </tbody>
        </table>
        <div class="pagination">
          <button class="btn btn-ghost btn-sm" :disabled="page === 0" @click="page--; loadTickets()">← Prev</button>
          <span>Page {{ page + 1 }}</span>
          <button class="btn btn-ghost btn-sm" :disabled="!hasMore" @click="page++; loadTickets()">Next →</button>
        </div>
      </div>

      <!-- Detail Modal -->
      <div v-if="selected" class="modal-overlay" @click.self="selected = null">
        <div class="modal">
          <div class="modal-header">
            <h3>Ticket Detail</h3>
            <button class="btn btn-ghost btn-sm" @click="selected = null">✕</button>
          </div>
          <div class="modal-body">
            <div class="detail-grid">
              <div class="detail-item client-detail">
                <label>Client</label>
                <span class="client-primary">{{ selected.clientLabel || selected.clientPhone || selected.clientIdentifier }}</span>
                <span v-if="selected.clientPhone && selected.clientDisplayName" class="client-sub">{{ selected.clientPhone }}</span>
                <span v-if="selected.clientWhatsAppLid" class="client-hint">WhatsApp hid the real number — add this contact in Phonebook with their mobile</span>
              </div>
              <div class="detail-item"><label>Status</label><span class="badge" :class="statusClass(selected.status)">{{ selected.status }}</span></div>
              <div class="detail-item"><label>Priority</label><span class="badge" :class="'badge-' + selected.priority?.toLowerCase()">{{ selected.priority }}</span></div>
              <div class="detail-item"><label>Category</label><span>{{ selected.category }}</span></div>
              <div class="detail-item"><label>Response Time</label><span>{{ selected.responseTimeMins ? selected.responseTimeMins + ' mins' : 'N/A' }}</span></div>
              <div class="detail-item"><label>Created</label><span>{{ formatDate(selected.createdAt) }}</span></div>
            </div>
            <div v-if="selected.suggestResolve" class="nlp-panel">
              <strong>AI suggests resolving this ticket</strong>
              <p v-if="selected.resolutionReason">{{ selected.resolutionReason }}</p>
              <p v-if="selected.resolutionConfidence" class="nlp-conf">Confidence: {{ Math.round(selected.resolutionConfidence * 100) }}%</p>
              <button class="btn btn-primary btn-sm" @click="confirmResolve(selected)">Confirm resolve</button>
            </div>
            <div class="excerpt" v-if="selected.conversationExcerpt">
              <label>Conversation Excerpt</label>
              <div class="excerpt-body">{{ selected.conversationExcerpt }}</div>
            </div>
            <div class="feedback-row">
              <label>NLP feedback (improves future scoring)</label>
              <div class="feedback-btns">
                <button class="btn btn-ghost btn-sm" @click="sendFeedback(selected, 'CORRECT')">Correct</button>
                <button class="btn btn-ghost btn-sm" @click="sendFeedback(selected, 'FALSE_POSITIVE_TICKET')">Not a ticket</button>
                <button class="btn btn-ghost btn-sm" @click="sendFeedback(selected, 'MISSED_TICKET')">Missed issue</button>
                <button class="btn btn-ghost btn-sm" @click="sendFeedback(selected, 'WRONG_RESOLVE')">Wrong resolve</button>
              </div>
            </div>
          </div>
        </div>
      </div>
    </main>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import Sidebar from '../components/Sidebar.vue'
import { api } from '../stores/auth.js'

const route = useRoute()
const tickets = ref([])
const groups = ref([])
const loading = ref(true)
const page = ref(0)
const hasMore = ref(false)
const statusFilter = ref('')
const groupFilter = ref('')
const agentFilter = ref(route.query.agentId || '')
const selected = ref(null)

onMounted(async () => {
  const { data } = await api.get('/groups')
  groups.value = data.data || []
  await loadTickets()
})

async function loadTickets() {
  loading.value = true
  try {
    const params = { page: page.value, size: 20 }
    if (statusFilter.value) params.status = statusFilter.value
    if (groupFilter.value) params.groupId = groupFilter.value
    if (agentFilter.value) params.agentId = agentFilter.value
    const { data } = await api.get('/tickets', { params })
    tickets.value = data.data?.content || []
    hasMore.value = !data.data?.last
  } finally { loading.value = false }
}

async function updateStatus(ticket, status) {
  await api.patch(`/tickets/${ticket.id}`, { status })
  await loadTickets()
}

function openDetail(t) { selected.value = t }

async function confirmResolve(ticket) {
  await api.patch(`/tickets/${ticket.id}`, { status: 'RESOLVED' })
  await sendFeedback(ticket, 'GOOD_RESOLVE')
  selected.value = null
  await loadTickets()
}

async function sendFeedback(ticket, feedbackType) {
  await api.post(`/tickets/${ticket.id}/nlp-feedback`, { feedbackType })
  alert('Feedback recorded — thank you')
}

function formatDate(d) { return d ? new Date(d).toLocaleString('en-BD') : 'N/A' }
function statusClass(s) {
  return { OPEN:'badge-open', IN_PROGRESS:'badge-progress', RESOLVED:'badge-resolved', ESCALATED:'badge-escalated' }[s] || 'badge-open'
}
</script>

<style scoped>
.layout { display: flex; min-height: 100vh; }
.main { flex: 1; padding: 32px; overflow: auto; }
.page-header { display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 28px; }
.page-header h2 { font-size: 24px; font-weight: 800; }
.sub { color: var(--muted); font-size: 13px; }
.filters { display: flex; gap: 10px; }
.center-loader { display: flex; justify-content: center; padding: 80px; }
.id-cell { font-family: monospace; font-size: 12px; color: var(--muted); }
.cat-tag { font-size: 11px; color: var(--muted); background: var(--bg3); padding: 2px 6px; border-radius: 4px; }
.date-cell { font-size: 12px; color: var(--muted); }
.status-select { font-size: 12px; padding: 3px 6px; border-radius: 6px; }
.pagination { display: flex; align-items: center; gap: 16px; justify-content: flex-end; margin-top: 20px; padding-top: 16px; border-top: 1px solid var(--border); }
.pagination span { color: var(--muted); font-size: 13px; }
.modal-overlay { position: fixed; inset: 0; background: rgba(0,0,0,0.7); display: flex; align-items: center; justify-content: center; z-index: 100; }
.modal { background: var(--card); border: 1px solid var(--border); border-radius: 16px; width: 560px; max-width: 95vw; }
.modal-header { display: flex; justify-content: space-between; align-items: center; padding: 20px 24px; border-bottom: 1px solid var(--border); }
.modal-header h3 { font-size: 16px; font-weight: 700; }
.modal-body { padding: 24px; }
.detail-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; margin-bottom: 20px; }
.detail-item label { display: block; color: var(--muted); font-size: 11px; text-transform: uppercase; letter-spacing: 0.5px; margin-bottom: 4px; }
.detail-item span { font-size: 14px; font-weight: 500; }
.excerpt label { display: block; color: var(--muted); font-size: 11px; text-transform: uppercase; letter-spacing: 0.5px; margin-bottom: 8px; }
.excerpt-body { background: var(--bg3); border-radius: 8px; padding: 12px; font-size: 13px; line-height: 1.6; color: var(--text); white-space: pre-wrap; }
.nlp-badge { font-size: 10px; font-weight: 700; padding: 3px 8px; border-radius: 10px; text-transform: uppercase; }
.nlp-badge.suggest { background: rgba(251, 191, 36, 0.2); color: #fbbf24; }
.nlp-badge.auto { background: rgba(16, 185, 129, 0.2); color: var(--green); }
.nlp-muted { color: var(--muted); font-size: 12px; }
.nlp-panel { background: rgba(251, 191, 36, 0.1); border: 1px solid rgba(251, 191, 36, 0.35); border-radius: 10px; padding: 14px; margin-bottom: 16px; }
.nlp-panel p { font-size: 13px; color: var(--muted); margin: 8px 0; }
.nlp-conf { font-size: 12px; }
.feedback-row { margin-top: 16px; padding-top: 16px; border-top: 1px solid var(--border); }
.feedback-row label { display: block; font-size: 11px; color: var(--muted); margin-bottom: 8px; text-transform: uppercase; letter-spacing: 0.5px; }
.feedback-btns { display: flex; flex-wrap: wrap; gap: 8px; }
.client-cell, .client-detail { display: flex; flex-direction: column; gap: 2px; }
.client-primary { font-weight: 600; color: var(--text); }
.client-sub { font-size: 12px; color: var(--muted); font-family: monospace; }
.client-hint { font-size: 11px; color: #fbbf24; }
</style>

<template>
  <div class="layout">
    <Sidebar />
    <main class="main">
      <div class="page-header">
        <div>
          <h2>Agents</h2>
          <p class="sub">Monitor agent status, workload, and performance</p>
        </div>
        <button v-if="isManager" class="btn btn-ghost add-btn" @click="openAddModal">+ Add Agent</button>
      </div>

      <div v-if="loading" class="center-loader"><div class="spinner"></div></div>

      <template v-else>
        <div class="stat-grid">
          <div v-for="s in statCards" :key="s.label" class="stat-card">
            <div class="stat-label-top">{{ s.label }}</div>
            <div class="stat-val" :class="s.highlight">{{ s.value }}</div>
          </div>
        </div>

        <div class="agents-grid">
          <div
            v-for="a in agentCards"
            :key="a.id"
            class="agent-card"
            :class="{ offline: !a.online }"
          >
            <div class="card-top">
              <div class="agent-avatar">{{ initials(a.name) }}</div>
              <div class="card-top-right">
                <span class="status-pill" :class="a.online ? 'online' : 'offline'">
                  <span class="status-dot"></span>
                  {{ a.online ? 'Online' : 'Offline' }}
                </span>
                <div v-if="isManager" class="card-admin-actions">
                  <button type="button" class="btn-icon" title="Sync WhatsApp messages" @click="relinkAgent(a)">↻</button>
                  <button type="button" class="btn-icon danger" title="Remove agent" @click="removeAgent(a)">✕</button>
                </div>
              </div>
            </div>
            <div class="agent-name">{{ a.name }}</div>
            <div class="agent-role">{{ a.title || 'Support Agent' }}</div>
            <div class="agent-groups">
              <template v-if="a.assignedGroups?.length">{{ formatGroups(a.assignedGroups) }}</template>
              <span v-else class="muted-inline">No groups assigned</span>
            </div>

            <div class="mini-stats">
              <div class="mini-stat">
                <span class="mini-val">{{ a.openTickets }}</span>
                <span class="mini-label">Open tickets</span>
              </div>
              <div class="mini-stat">
                <span class="mini-val" :class="{ resolved: a.messagesToday > 0 }">{{ a.messagesToday ?? 0 }}</span>
                <span class="mini-label">Msgs today</span>
              </div>
              <div class="mini-stat">
                <span class="mini-val">{{ formatResponse(a.avgResponseMins) }}</span>
                <span class="mini-label">Avg response</span>
              </div>
            </div>

            <div class="resolution-block">
              <div class="resolution-header">
                <span>Resolution rate</span>
                <span>{{ Math.round(a.resolutionRate || 0) }}%</span>
              </div>
              <div class="resolution-bar-wrap">
                <div
                  class="resolution-bar"
                  :style="{ width: (a.resolutionRate || 0) + '%', background: rateColor(a.resolutionRate) }"
                ></div>
              </div>
            </div>

            <div class="card-actions">
              <router-link :to="`/tickets?agentId=${a.id}`" class="btn btn-card">View tickets</router-link>
              <button class="btn btn-card" @click="openMessageLog(a)">Message log</button>
            </div>
          </div>
        </div>

        <p v-if="!agentCards.length" class="empty-hint">No agents yet. Add an agent and map their WhatsApp mobile number to group members.</p>

        <div class="leaderboard-card card">
          <h3 class="leaderboard-heading">Performance leaderboard — today</h3>
          <table class="lb-table">
            <thead>
              <tr>
                <th>Rank</th>
                <th>Agent</th>
                <th>Tickets</th>
                <th>Resolved</th>
                <th>Avg resp.</th>
                <th>Rate</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in leaderboard" :key="row.agentId">
                <td><span class="rank-badge" :class="rankClass(row.rank)">{{ row.rank }}</span></td>
                <td class="lb-agent">{{ row.agentName }}</td>
                <td>{{ row.totalTickets }}</td>
                <td class="resolved-cell">{{ row.resolvedTickets }}</td>
                <td>{{ formatResponse(row.avgResponseMins) }}</td>
                <td>
                  <div class="rate-cell">
                    <div class="rate-bar-wrap">
                      <div
                        class="rate-bar"
                        :style="{ width: (row.resolutionRate || 0) + '%', background: rateColor(row.resolutionRate) }"
                      ></div>
                    </div>
                    <span class="rate-pct">{{ Math.round(row.resolutionRate || 0) }}%</span>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
          <p v-if="!leaderboard.length" class="empty-table">No leaderboard data yet.</p>
        </div>
      </template>

      <!-- Add Agent modal -->
      <div v-if="addModal" class="modal-overlay" @click.self="closeAddModal">
        <div class="modal">
          <div class="modal-header">
            <h3>Add Agent</h3>
            <button class="btn btn-ghost btn-sm" @click="closeAddModal">✕</button>
          </div>
          <form class="modal-body" @submit.prevent="submitAgent">
            <p class="form-hint">Map the agent's WhatsApp mobile number to identify them in group chats. Stats and reports are generated from matched messages and assigned groups.</p>
            <div class="field">
              <label>Full name</label>
              <input v-model="form.name" required placeholder="Rahim Ahmed" />
            </div>
            <div class="field">
              <label>Mobile number (WhatsApp)</label>
              <input v-model="form.phoneNumber" required placeholder="+8801711000001" />
            </div>
            <div class="field">
              <label>Role / department</label>
              <select v-model="form.title">
                <option v-for="t in titleOptions" :key="t" :value="t">{{ t }}</option>
              </select>
            </div>
            <div class="field">
              <label>Assigned groups</label>
              <div v-if="!groupOptions.length" class="muted-inline">No monitored groups. Enable monitoring on the Groups page first.</div>
              <div v-else class="group-checks">
                <label v-for="g in groupOptions" :key="g.id" class="check-row">
                  <input type="checkbox" :value="g.id" v-model="form.groupIds" />
                  {{ g.name }}
                </label>
              </div>
            </div>
            <p v-if="formError" class="form-error">{{ formError }}</p>
            <div class="form-actions">
              <button type="button" class="btn btn-ghost" @click="closeAddModal">Cancel</button>
              <button type="submit" class="btn btn-primary" :disabled="saving">{{ saving ? 'Saving…' : 'Create Agent' }}</button>
            </div>
          </form>
        </div>
      </div>

      <!-- Message log modal -->
      <div v-if="messageModal" class="modal-overlay" @click.self="closeMessageLog">
        <div class="modal modal-wide">
          <div class="modal-header">
            <h3>Message log — {{ messageModal.name }}</h3>
            <button class="btn btn-ghost btn-sm" @click="closeMessageLog">✕</button>
          </div>
          <div class="modal-body">
            <p v-if="messageModal.phoneNumber" class="phone-hint">
              Mapped number: {{ messageModal.phoneNumber }}
              <span v-if="messageModal.assignedGroups?.length"> · Groups: {{ formatGroups(messageModal.assignedGroups) }}</span>
            </p>
            <div v-if="messagesLoading" class="center-loader modal-loader"><div class="spinner"></div></div>
            <p v-else-if="!messages.length" class="empty-modal">
              No messages in this agent's assigned groups yet. Assign groups when creating the agent, then sync on the Groups page.
            </p>
            <div v-else class="msg-table-wrap">
              <table class="msg-table">
                <thead>
                  <tr>
                    <th>Time</th>
                    <th>Group</th>
                    <th>Sender</th>
                    <th>Type</th>
                    <th>Message</th>
                    <th>Sentiment</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-for="m in messages" :key="m.id" :class="{ 'row-agent': m.isAgent }">
                    <td class="col-time">{{ formatDate(m.sentAt) }}</td>
                    <td class="col-group">{{ m.groupName || '—' }}</td>
                    <td class="col-sender">{{ m.senderRaw }}</td>
                    <td><span class="type-pill" :class="m.isAgent ? 'agent' : 'client'">{{ m.isAgent ? 'Agent' : 'Client' }}</span></td>
                    <td class="col-body">{{ m.messageBody }}</td>
                    <td class="col-sentiment">{{ m.sentiment || '—' }}</td>
                  </tr>
                </tbody>
              </table>
            </div>
          </div>
        </div>
      </div>
    </main>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import Sidebar from '../components/Sidebar.vue'
import { api } from '../stores/auth.js'
import { useAuthStore } from '../stores/auth.js'

const auth = useAuthStore()
const isManager = computed(() => auth.isManager)

const loading = ref(true)
const summary = ref(null)
const agentCards = ref([])
const leaderboard = ref([])
const messageModal = ref(null)
const messages = ref([])
const messagesLoading = ref(false)

const addModal = ref(false)
const saving = ref(false)
const formError = ref('')
const groupOptions = ref([])
const titleOptions = ref(['Technical Support', 'Billing', 'Sales', 'Customer Success'])
const form = ref({ name: '', phoneNumber: '', title: 'Technical Support', groupIds: [] })

const statCards = computed(() => {
  const s = summary.value || {}
  return [
    { label: 'Total agents', value: s.totalAgents ?? 0 },
    { label: 'Online now', value: s.onlineNow ?? 0, highlight: 'val-green' },
    { label: 'Avg response time', value: s.avgResponseMins != null ? Math.round(s.avgResponseMins) + ' min' : 'N/A' },
    { label: 'Avg resolution rate', value: s.avgResolutionRate != null ? Math.round(s.avgResolutionRate) + '%' : '0%' },
  ]
})

async function loadData() {
  loading.value = true
  try {
    const [overviewRes, boardRes] = await Promise.all([
      api.get('/agents'),
      api.get('/agents/leaderboard'),
    ])
    const overview = overviewRes.data?.data
    summary.value = overview?.summary || null
    agentCards.value = overview?.agents || []
    leaderboard.value = boardRes.data?.data || []
  } catch (e) {
    console.error('Failed to load agents', e)
  } finally {
    loading.value = false
  }
}

let refreshTimer
onMounted(() => {
  loadData()
  refreshTimer = setInterval(loadData, 30000)
})
onUnmounted(() => {
  if (refreshTimer) clearInterval(refreshTimer)
})

async function openAddModal() {
  formError.value = ''
  form.value = { name: '', phoneNumber: '', title: 'Technical Support', groupIds: [] }
  try {
    const { data } = await api.get('/agents/form-options')
    const opts = data.data
    groupOptions.value = opts?.groups || []
    if (opts?.titleSuggestions?.length) titleOptions.value = opts.titleSuggestions
    addModal.value = true
  } catch (e) {
    const status = e.response?.status
    if (status === 403 || status === 405) {
      formError.value = 'Backend is outdated. Stop the old server on port 8080, run scripts/migrate-agent-mapping.sql, then ./scripts/run-backend.sh and reload this page.'
    }
    groupOptions.value = []
    addModal.value = true
  }
}

function closeAddModal() {
  addModal.value = false
}

async function removeAgent(agent) {
  if (!confirm(`Remove agent "${agent.name}"? They will disappear from this page.`)) return
  try {
    await api.delete(`/agents/${agent.id}`)
    await loadData()
  } catch (e) {
    alert(e.response?.data?.message || e.message || 'Failed to remove agent')
  }
}

async function relinkAgent(agent) {
  try {
    await api.post(`/agents/${agent.id}/relink-messages`)
    await loadData()
  } catch (e) {
    alert(e.response?.data?.message || e.message || 'Failed to sync messages')
  }
}

async function submitAgent() {
  formError.value = ''
  saving.value = true
  try {
    await api.post('/agents', form.value)
    addModal.value = false
    await loadData()
  } catch (e) {
    const status = e.response?.status
    const msg = e.response?.data?.message || e.message
    if (status === 403 || status === 405) {
      formError.value = msg?.includes('manager')
        ? msg
        : 'Backend needs a restart with the latest code. Stop port 8080, run ./scripts/run-backend.sh, log in as admin, then try again.'
    } else {
      formError.value = msg || 'Failed to create agent'
    }
  } finally {
    saving.value = false
  }
}

async function openMessageLog(agent) {
  messageModal.value = agent
  messages.value = []
  messagesLoading.value = true
  try {
    if (isManager.value) {
      await api.post(`/agents/${agent.id}/relink-messages`).catch(() => {})
    }
    const { data } = await api.get(`/agents/${agent.id}/messages`, { params: { page: 0, size: 100 } })
    messages.value = data.data?.content || []
  } catch (e) {
    console.error(e)
  } finally {
    messagesLoading.value = false
  }
}

function closeMessageLog() {
  messageModal.value = null
  messages.value = []
}

function initials(name) {
  if (!name) return '?'
  return name.split(' ').map(w => w[0]).join('').slice(0, 2).toUpperCase()
}

function formatGroups(groups) {
  if (!groups?.length) return ''
  return groups.map((g, i) => (groups.length > 1 && i === groups.length - 1 ? g : g)).join(', ')
}

function rateColor(rate) {
  if (rate >= 75) return 'var(--green)'
  if (rate >= 50) return 'var(--yellow)'
  return 'var(--red)'
}

function rankClass(rank) {
  if (rank === 1) return 'rank-gold'
  if (rank >= 2 && rank <= 4) return 'rank-grey'
  return 'rank-default'
}

function formatResponse(mins) {
  if (mins == null) return 'N/A'
  return Math.round(mins) + ' min'
}

function formatDate(d) {
  return d ? new Date(d).toLocaleString('en-BD') : ''
}
</script>

<style scoped>
.layout { display: flex; min-height: 100vh; }
.main { flex: 1; padding: 32px; overflow: auto; }
.page-header { display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 28px; gap: 16px; }
.page-header h2 { font-size: 24px; font-weight: 800; }
.sub { color: var(--muted); font-size: 13px; margin-top: 4px; max-width: 420px; }
.add-btn { flex-shrink: 0; white-space: nowrap; }
.center-loader { display: flex; justify-content: center; padding: 80px; }
.modal-loader { padding: 40px; }

.stat-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 16px; margin-bottom: 28px; }
.stat-card { background: var(--card); border: 1px solid var(--border); border-radius: 12px; padding: 18px 20px; }
.stat-label-top { font-size: 12px; color: var(--muted); margin-bottom: 8px; }
.stat-val { font-size: 28px; font-weight: 800; font-family: 'Syne', sans-serif; }
.stat-val.val-green { color: var(--green); }

.agents-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 20px; margin-bottom: 28px; }
.agent-card { background: var(--card); border: 1px solid var(--border); border-radius: 14px; padding: 20px; transition: opacity 0.2s; }
.agent-card.offline { opacity: 0.7; }
.card-top { display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 12px; }
.card-top-right { display: flex; flex-direction: column; align-items: flex-end; gap: 8px; }
.card-admin-actions { display: flex; gap: 6px; }
.btn-icon { width: 28px; height: 28px; border-radius: 8px; border: 1px solid var(--border); background: var(--bg3); color: var(--muted); cursor: pointer; font-size: 14px; line-height: 1; }
.btn-icon:hover { border-color: var(--accent); color: var(--accent); }
.btn-icon.danger:hover { border-color: var(--red); color: var(--red); }
.agent-avatar { width: 44px; height: 44px; background: linear-gradient(135deg, var(--accent), var(--accent2)); border-radius: 50%; display: flex; align-items: center; justify-content: center; font-size: 14px; font-weight: 700; }
.status-pill { display: inline-flex; align-items: center; gap: 6px; font-size: 11px; font-weight: 600; padding: 4px 10px; border-radius: 20px; }
.status-pill.online { background: rgba(16,185,129,0.15); color: var(--green); }
.status-pill.offline { background: rgba(100,116,139,0.2); color: var(--muted); }
.status-pill .status-dot { width: 6px; height: 6px; border-radius: 50%; background: currentColor; }
.agent-name { font-size: 16px; font-weight: 700; margin-bottom: 2px; }
.agent-role { font-size: 12px; color: var(--muted); margin-bottom: 4px; }
.agent-groups { font-size: 12px; color: var(--text); margin-bottom: 16px; }
.muted-inline { color: var(--muted); font-size: 13px; }

.mini-stats { display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px; margin-bottom: 16px; padding: 14px 0; border-top: 1px solid var(--border); border-bottom: 1px solid var(--border); }
.mini-stat { text-align: center; }
.mini-val { display: block; font-size: 20px; font-weight: 800; font-family: 'Syne', sans-serif; }
.mini-val.resolved { color: var(--green); }
.mini-label { font-size: 10px; color: var(--muted); text-transform: lowercase; margin-top: 2px; }

.resolution-block { margin-bottom: 16px; }
.resolution-header { display: flex; justify-content: space-between; font-size: 12px; color: var(--muted); margin-bottom: 6px; text-transform: lowercase; }
.resolution-bar-wrap { height: 6px; background: var(--bg3); border-radius: 3px; overflow: hidden; }
.resolution-bar { height: 100%; border-radius: 3px; transition: width 0.8s ease; }

.card-actions { display: flex; gap: 10px; }
.btn-card { flex: 1; justify-content: center; text-decoration: none; background: var(--bg3); border: 1px solid var(--border); color: var(--text); font-size: 12px; padding: 8px 12px; border-radius: 8px; cursor: pointer; font-family: inherit; }
.btn-card:hover { border-color: var(--accent); color: var(--accent); }

.leaderboard-card { padding: 0; overflow: hidden; }
.leaderboard-heading { font-size: 11px; font-weight: 700; letter-spacing: 0.08em; text-transform: uppercase; color: var(--muted); padding: 16px 20px; border-bottom: 1px solid var(--border); margin: 0; }
.lb-table { margin: 0; }
.lb-table th { padding: 12px 16px; }
.lb-table td { padding: 14px 16px; }
.lb-agent { font-weight: 600; }
.resolved-cell { color: var(--green); font-weight: 600; }
.rank-badge { display: inline-flex; align-items: center; justify-content: center; width: 26px; height: 26px; border-radius: 50%; font-size: 12px; font-weight: 800; }
.rank-gold { background: rgba(251,191,36,0.25); color: #fbbf24; }
.rank-grey { background: rgba(148,163,184,0.25); color: #94a3b8; }
.rank-default { background: var(--bg3); color: var(--muted); }
.rate-cell { display: flex; align-items: center; gap: 10px; }
.rate-bar-wrap { width: 72px; height: 6px; background: var(--bg3); border-radius: 3px; overflow: hidden; }
.rate-bar { height: 100%; border-radius: 3px; transition: width 0.8s ease; }
.rate-pct { font-size: 12px; color: var(--muted); min-width: 32px; }

.empty-hint, .empty-table, .empty-modal { text-align: center; color: var(--muted); padding: 24px; font-size: 13px; }

.modal-overlay { position: fixed; inset: 0; background: rgba(0,0,0,0.75); display: flex; align-items: center; justify-content: center; z-index: 100; padding: 16px; }
.modal { background: var(--card); border: 1px solid var(--border); border-radius: 16px; width: 480px; max-width: 100%; max-height: 90vh; overflow: auto; }
.modal-header { display: flex; justify-content: space-between; align-items: center; padding: 20px 24px; border-bottom: 1px solid var(--border); }
.modal-header h3 { font-size: 16px; font-weight: 700; }
.modal-body { padding: 24px; }
.form-hint { font-size: 13px; color: var(--muted); line-height: 1.5; margin-bottom: 20px; }
.field { margin-bottom: 16px; }
.field label { display: block; font-size: 12px; color: var(--muted); margin-bottom: 6px; font-weight: 600; }
.group-checks { display: flex; flex-direction: column; gap: 8px; max-height: 160px; overflow-y: auto; padding: 8px; background: var(--bg3); border-radius: 8px; }
.check-row { display: flex; align-items: center; gap: 8px; font-size: 13px; cursor: pointer; }
.form-error { color: var(--red); font-size: 13px; margin-bottom: 12px; }
.form-actions { display: flex; justify-content: flex-end; gap: 10px; margin-top: 8px; }
.phone-hint { font-size: 12px; color: var(--muted); margin-bottom: 12px; }
.modal-wide { width: min(920px, 96vw); }
.msg-table-wrap { overflow-x: auto; max-height: 60vh; overflow-y: auto; border: 1px solid var(--border); border-radius: 10px; }
.msg-table { width: 100%; border-collapse: collapse; font-size: 12px; }
.msg-table th { text-align: left; padding: 10px 12px; background: var(--bg3); color: var(--muted); font-weight: 600; position: sticky; top: 0; z-index: 1; }
.msg-table td { padding: 10px 12px; border-top: 1px solid var(--border); vertical-align: top; }
.msg-table tr.row-agent { background: rgba(99, 102, 241, 0.08); }
.col-time { white-space: nowrap; color: var(--muted); font-size: 11px; }
.col-group { white-space: nowrap; max-width: 120px; }
.col-sender { max-width: 140px; word-break: break-all; font-family: monospace; font-size: 11px; }
.col-body { max-width: 320px; line-height: 1.45; }
.col-sentiment { white-space: nowrap; font-size: 11px; color: var(--muted); }
.type-pill { display: inline-block; padding: 2px 8px; border-radius: 10px; font-size: 10px; font-weight: 700; text-transform: uppercase; }
.type-pill.agent { background: rgba(99, 102, 241, 0.2); color: var(--accent); }
.type-pill.client { background: rgba(100, 116, 139, 0.2); color: var(--muted); }

@media (max-width: 1100px) {
  .stat-grid { grid-template-columns: repeat(2, 1fr); }
  .agents-grid { grid-template-columns: 1fr; }
}
</style>

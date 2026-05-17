<template>
  <div class="layout">
    <Sidebar />
    <main class="main">
      <div class="page-header">
        <div>
          <h2>Phonebook</h2>
          <p class="sub">Map WhatsApp numbers to agents, internal staff, or clients — internal senders are excluded from ticket NLP</p>
        </div>
        <div v-if="isManager" class="header-actions">
          <button class="btn btn-ghost btn-sm" @click="discover" :disabled="busy">Scan messages</button>
          <button class="btn btn-ghost btn-sm" @click="syncAgents" :disabled="busy">Sync agents</button>
          <button class="btn btn-ghost btn-sm" @click="relabelTickets" :disabled="busy">Fix ticket phones</button>
          <button class="btn btn-primary btn-sm" @click="openCreate">+ Add contact</button>
        </div>
      </div>

      <div class="filter-row">
        <button
          v-for="f in filters"
          :key="f.id"
          class="filter-chip"
          :class="{ active: typeFilter === f.id }"
          @click="typeFilter = f.id; load()"
        >{{ f.label }}</button>
      </div>

      <div v-if="loading" class="center-loader"><div class="spinner"></div></div>

      <div v-else class="card table-wrap">
        <table class="pb-table">
          <thead>
            <tr>
              <th>Name / phone</th>
              <th>Type</th>
              <th>Linked agent</th>
              <th>Groups</th>
              <th>Messages</th>
              <th>Last seen</th>
              <th v-if="isManager"></th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="c in contacts" :key="c.id">
              <td>
                <div class="name-cell">
                  <strong>{{ c.displayName || c.phoneNumber }}</strong>
                  <span class="phone-sub">{{ c.phoneNumber }}</span>
                  <span v-if="c.autoDiscovered" class="auto-tag">auto</span>
                </div>
              </td>
              <td><span class="type-tag" :class="'t-' + (c.contactType || '').toLowerCase()">{{ typeLabel(c.contactType) }}</span></td>
              <td>{{ c.agentName || '—' }}</td>
              <td class="groups-cell">
                <span v-for="g in (c.groups || []).slice(0, 2)" :key="g.groupId" class="group-chip">{{ g.groupName }}</span>
                <span v-if="(c.groups?.length || 0) > 2" class="muted">+{{ c.groups.length - 2 }}</span>
                <span v-if="!c.groups?.length" class="muted">—</span>
              </td>
              <td>{{ c.messageCount }}</td>
              <td class="muted">{{ formatDate(c.lastSeenAt) }}</td>
              <td v-if="isManager" class="actions">
                <button class="btn btn-ghost btn-sm" @click="openEdit(c)">Edit</button>
              </td>
            </tr>
          </tbody>
        </table>
        <p v-if="!contacts.length" class="empty-hint">No contacts yet. Run <strong>Scan messages</strong> to import numbers from group chats.</p>
      </div>

      <div v-if="showModal" class="modal-overlay" @click.self="closeModal">
        <div class="card modal">
          <h3>{{ editingId ? 'Edit contact' : 'Add contact' }}</h3>
          <div class="field">
            <label>Phone number</label>
            <input v-model="form.phoneNumber" placeholder="+8801711000001" :disabled="!!editingId" />
          </div>
          <div class="field">
            <label>Display name</label>
            <input v-model="form.displayName" placeholder="e.g. Rahim Support" />
          </div>
          <div class="field">
            <label>Contact type</label>
            <select v-model="form.contactType" class="wa-select">
              <option value="UNKNOWN">Unknown — external until classified</option>
              <option value="CLIENT">Client — external customer</option>
              <option value="INTERNAL">Internal — staff (skip tickets / NLP)</option>
              <option value="AGENT">Agent — portal support agent</option>
            </select>
          </div>
          <div v-if="form.contactType === 'AGENT'" class="field">
            <label>Link to portal agent</label>
            <select v-model="form.agentId" class="wa-select">
              <option value="">— Select agent —</option>
              <option v-for="a in agentOptions" :key="a.id" :value="a.id">{{ a.name }} ({{ a.phoneNumber }})</option>
            </select>
          </div>
          <div class="field">
            <label>Notes</label>
            <textarea v-model="form.notes" rows="2" placeholder="Optional" />
          </div>
          <p v-if="formError" class="error-msg">{{ formError }}</p>
          <div class="modal-actions">
            <button v-if="editingId" class="btn btn-ghost danger" @click="removeContact">Delete</button>
            <span style="flex:1" />
            <button class="btn btn-ghost" @click="closeModal">Cancel</button>
            <button class="btn btn-primary" @click="save" :disabled="saving">{{ saving ? 'Saving…' : 'Save' }}</button>
          </div>
        </div>
      </div>
    </main>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import Sidebar from '../components/Sidebar.vue'
import { api, useAuthStore } from '../stores/auth.js'

const auth = useAuthStore()
const isManager = computed(() => auth.isManager)

const contacts = ref([])
const agentOptions = ref([])
const loading = ref(true)
const busy = ref(false)
const typeFilter = ref('ALL')
const showModal = ref(false)
const editingId = ref(null)
const form = ref({ phoneNumber: '', displayName: '', contactType: 'UNKNOWN', agentId: '', notes: '' })
const formError = ref('')
const saving = ref(false)

const filters = [
  { id: 'ALL', label: 'All' },
  { id: 'AGENT', label: 'Agents' },
  { id: 'INTERNAL', label: 'Internal' },
  { id: 'CLIENT', label: 'Clients' },
  { id: 'UNKNOWN', label: 'Unknown' },
]

onMounted(async () => {
  await load()
  if (isManager.value) await loadAgents()
})

async function load() {
  loading.value = true
  try {
    const params = typeFilter.value === 'ALL' ? {} : { type: typeFilter.value }
    const { data } = await api.get('/phonebook', { params })
    contacts.value = data.data || []
  } finally {
    loading.value = false
  }
}

async function loadAgents() {
  try {
    const { data } = await api.get('/agents')
    agentOptions.value = (data.data?.cards || []).map(a => ({
      id: a.id,
      name: a.name,
      phoneNumber: a.phoneNumber,
    }))
  } catch { /* ignore */ }
}

async function discover() {
  busy.value = true
  try {
    const { data } = await api.post('/phonebook/discover')
    const r = data.data
    alert(`Scanned ${r.scanned} senders — ${r.created} new, ${r.updated} updated`)
    await load()
  } catch (e) {
    alert(e.response?.data?.message || 'Scan failed')
  } finally {
    busy.value = false
  }
}

async function relabelTickets() {
  busy.value = true
  try {
    const { data } = await api.post('/phonebook/relabel-tickets')
    alert(`Updated ${data.data?.updated ?? 0} tickets with phone numbers`)
    await load()
  } catch (e) {
    alert(e.response?.data?.message || 'Relabel failed')
  } finally {
    busy.value = false
  }
}

async function syncAgents() {
  busy.value = true
  try {
    const { data } = await api.post('/phonebook/sync-agents')
    alert(`Synced ${data.data?.synced ?? 0} agents to phonebook`)
    await load()
  } catch (e) {
    alert(e.response?.data?.message || 'Sync failed')
  } finally {
    busy.value = false
  }
}

function openCreate() {
  editingId.value = null
  form.value = { phoneNumber: '', displayName: '', contactType: 'UNKNOWN', agentId: '', notes: '' }
  formError.value = ''
  showModal.value = true
}

function openEdit(c) {
  editingId.value = c.id
  form.value = {
    phoneNumber: c.phoneNumber,
    displayName: c.displayName || '',
    contactType: c.contactType || 'UNKNOWN',
    agentId: c.agentId || '',
    notes: c.notes || '',
  }
  formError.value = ''
  showModal.value = true
}

function closeModal() {
  showModal.value = false
}

async function save() {
  formError.value = ''
  saving.value = true
  try {
    const payload = { ...form.value }
    if (payload.contactType !== 'AGENT') payload.agentId = null
    if (editingId.value) {
      await api.patch(`/phonebook/${editingId.value}`, payload)
    } else {
      await api.post('/phonebook', payload)
    }
    closeModal()
    await load()
  } catch (e) {
    formError.value = e.response?.data?.message || 'Could not save'
  } finally {
    saving.value = false
  }
}

async function removeContact() {
  if (!confirm('Remove this contact from the phonebook?')) return
  await api.delete(`/phonebook/${editingId.value}`)
  closeModal()
  await load()
}

function typeLabel(t) {
  return { AGENT: 'Agent', INTERNAL: 'Internal', CLIENT: 'Client', UNKNOWN: 'Unknown' }[t] || t
}

function formatDate(d) {
  return d ? new Date(d).toLocaleString('en-BD') : '—'
}
</script>

<style scoped>
.layout { display: flex; min-height: 100vh; }
.main { flex: 1; padding: 32px; overflow: auto; }
.page-header { display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 20px; gap: 16px; flex-wrap: wrap; }
.page-header h2 { font-size: 24px; font-weight: 800; }
.sub { color: var(--muted); font-size: 13px; max-width: 520px; margin-top: 4px; }
.header-actions { display: flex; gap: 8px; flex-wrap: wrap; }
.filter-row { display: flex; gap: 8px; margin-bottom: 16px; flex-wrap: wrap; }
.filter-chip { padding: 6px 14px; border-radius: 100px; border: 1px solid var(--border); background: var(--bg3); color: var(--muted); font-size: 12px; font-weight: 600; cursor: pointer; }
.filter-chip.active { background: rgba(59,130,246,0.15); color: #60a5fa; border-color: rgba(59,130,246,0.35); }
.table-wrap { overflow-x: auto; }
.pb-table { width: 100%; border-collapse: collapse; font-size: 13px; }
.pb-table th { text-align: left; padding: 10px 12px; color: var(--muted); font-weight: 600; border-bottom: 1px solid var(--border); }
.pb-table td { padding: 12px; border-bottom: 1px solid var(--border); vertical-align: top; }
.name-cell strong { display: block; }
.phone-sub { font-size: 11px; color: var(--muted); font-family: monospace; }
.auto-tag { font-size: 9px; color: var(--muted); margin-left: 6px; }
.type-tag { font-size: 10px; font-weight: 700; padding: 2px 8px; border-radius: 100px; }
.t-agent { background: rgba(59,130,246,0.2); color: #60a5fa; }
.t-internal { background: rgba(168,85,247,0.2); color: #c084fc; }
.t-client { background: rgba(16,185,129,0.2); color: #34d399; }
.t-unknown { background: rgba(100,116,139,0.2); color: var(--muted); }
.group-chip { font-size: 10px; padding: 2px 6px; border-radius: 6px; background: var(--bg3); margin-right: 4px; }
.groups-cell { max-width: 200px; }
.muted { color: var(--muted); font-size: 12px; }
.actions { white-space: nowrap; }
.center-loader { display: flex; justify-content: center; padding: 48px; }
.empty-hint { text-align: center; padding: 24px; color: var(--muted); }
.modal-overlay { position: fixed; inset: 0; background: rgba(0,0,0,0.6); display: flex; align-items: center; justify-content: center; z-index: 100; }
.modal { width: 100%; max-width: 440px; }
.modal h3 { margin-bottom: 16px; }
.field { margin-bottom: 12px; }
.field label { display: block; font-size: 12px; color: var(--muted); margin-bottom: 6px; }
.field input, .field textarea, .wa-select { width: 100%; padding: 10px; border-radius: 8px; background: var(--bg3); border: 1px solid var(--border); color: var(--text); }
.modal-actions { display: flex; align-items: center; gap: 8px; margin-top: 16px; }
.error-msg { color: var(--red); font-size: 13px; }
.danger { color: var(--red) !important; }
</style>

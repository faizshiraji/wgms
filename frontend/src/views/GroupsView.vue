<template>
  <div class="layout">
    <Sidebar />
    <main class="main">
      <div class="page-header">
        <div>
          <h2>Monitoring cards</h2>
          <p class="sub">Create a card, map it to a WhatsApp group, and monitor its conversations</p>
        </div>
        <button class="btn btn-primary" @click="openCreate" :disabled="!wa.canSync">
          + Create card
        </button>
      </div>

      <div class="card wa-panel">
        <div class="wa-panel-head">
          <h3>WhatsApp Connection</h3>
          <span class="wa-status" :class="waStatusClass">{{ waStatusLabel }}</span>
        </div>
        <p class="wa-hint" v-if="wa.status === 'qr' || wa.status === 'initializing'">
          Scan the QR code with WhatsApp → Linked devices → Link a device.
        </p>
        <p class="wa-hint setup-steps" v-else-if="wa.canSync">
          Create a card → pick a WhatsApp group → monitoring starts automatically. Use <strong>Sync now</strong> to pull messages immediately.
        </p>
        <div v-if="wa.qrDataUrl" class="qr-wrap">
          <img :src="wa.qrDataUrl" alt="WhatsApp QR" class="qr-img" />
        </div>
        <div class="wa-actions">
          <button class="btn btn-ghost btn-sm" @click="refreshWa" :disabled="waLoading">Refresh</button>
          <button class="btn btn-ghost btn-sm" @click="syncNow" :disabled="!wa.canSync || wa.syncing">Sync now</button>
          <button
            class="btn btn-ghost btn-sm danger"
            @click="disconnectWa"
            :disabled="waLoading || wa.status === 'disconnected' || wa.status === 'offline'"
          >Disconnect</button>
          <button
            v-if="isManager"
            class="btn btn-ghost btn-sm"
            @click="restartBridge"
            :disabled="waLoading"
          >Restart bridge</button>
          <span v-if="wa.lastSyncAt" class="sync-meta">Last sync: {{ formatDate(wa.lastSyncAt) }}</span>
        </div>
        <p v-if="wa.lastSyncError" class="error-msg">{{ wa.lastSyncError }}</p>
      </div>

      <div v-if="cards.length === 0" class="card empty-state">
        <p>No monitoring cards yet.</p>
        <p class="muted">Click <strong>Create card</strong> to add a name and map a WhatsApp group from your account.</p>
        <button class="btn btn-primary" @click="openCreate" :disabled="!wa.canSync">+ Create card</button>
      </div>

      <div v-else class="groups-grid">
        <div
          class="card group-card"
          v-for="c in cards"
          :key="c.id"
          :class="{ active: activeCard?.id === c.id }"
          @click="selectCard(c)"
        >
          <div class="group-header">
            <div class="group-icon">💬</div>
            <label class="monitor-toggle" @click.stop>
              <input type="checkbox" :checked="c.monitorEnabled" @change="toggleMonitor(c, $event)" />
              <span>{{ c.monitorEnabled ? 'Monitoring' : 'Paused' }}</span>
            </label>
          </div>
          <div class="group-name">{{ c.name }}</div>
          <div class="wa-linked">📱 {{ waChatName(c.waGroupId) }}</div>
          <div class="group-stats">
            <span>{{ c.messageCount }} messages</span>
            <span>{{ c.openTicketCount }} open tickets</span>
          </div>
          <div v-if="c.watchNumbers?.length" class="watch-chips">
            <span class="watch-label">Monitoring numbers:</span>
            <span v-for="w in c.watchNumbers" :key="w.id" class="watch-chip">{{ w.phoneNumber }}</span>
          </div>
          <div class="group-meta">
            <span v-if="c.lastSyncedAt">Synced {{ formatDate(c.lastSyncedAt) }}</span>
            <span v-else class="warn">Not synced yet — turn on monitor &amp; sync</span>
          </div>
          <div class="group-actions" @click.stop>
            <button class="btn btn-ghost btn-sm" @click="selectCard(c)">View data</button>
            <button class="btn btn-ghost btn-sm" @click="openEdit(c)">Edit</button>
            <button class="btn btn-ghost btn-sm danger" @click="removeCard(c)">Remove</button>
          </div>
        </div>
      </div>

      <!-- Create / edit modal -->
      <div v-if="showModal" class="modal-overlay" @click.self="closeModal">
        <div class="card modal">
          <h3>{{ editingId ? 'Edit card' : 'Create monitoring card' }}</h3>
          <div class="field">
            <label>Card name (your label)</label>
            <input v-model="form.name" placeholder="e.g. MIME Support" />
          </div>
          <div class="field">
            <label>WhatsApp group</label>
            <select v-model="form.waGroupId" class="wa-select">
              <option value="">— Select group —</option>
              <option
                v-for="wc in availableWaChats"
                :key="wc.id"
                :value="wc.id"
                :disabled="wc.mapped"
              >
                {{ wc.name }}{{ wc.mapped ? ' (already mapped)' : '' }}
              </option>
            </select>
          </div>
          <label class="monitor-toggle modal-monitor">
            <input type="checkbox" v-model="form.monitorEnabled" />
            <span>Enable monitoring (sync every 2 min)</span>
          </label>
          <div class="field">
            <label>Phone numbers to monitor (optional)</label>
            <p class="field-hint">Add WhatsApp numbers to track in this group. Messages from these senders are highlighted.</p>
            <div v-for="(num, idx) in form.watchPhoneNumbers" :key="idx" class="phone-row">
              <input v-model="form.watchPhoneNumbers[idx]" placeholder="+8801711000001" />
              <button type="button" class="btn btn-ghost btn-sm danger" @click="removePhoneRow(idx)" :disabled="form.watchPhoneNumbers.length <= 1">✕</button>
            </div>
            <button type="button" class="btn btn-ghost btn-sm add-phone-btn" @click="addPhoneRow">+ Add number</button>
          </div>
          <p v-if="formError" class="error-msg">{{ formError }}</p>
          <div class="modal-actions">
            <button class="btn btn-ghost" @click="closeModal">Cancel</button>
            <button class="btn btn-primary" @click="saveCard" :disabled="saving">
              {{ saving ? 'Saving…' : (editingId ? 'Save' : 'Create & monitor') }}
            </button>
          </div>
        </div>
      </div>

      <!-- Per-card data panel -->
      <div v-if="activeCard" class="card messages-panel">
        <div class="messages-header">
          <div>
            <h3>{{ activeCard.name }}</h3>
            <p class="panel-sub">{{ waChatName(activeCard.waGroupId) }}</p>
          </div>
          <button class="btn btn-ghost btn-sm" @click="activeCard = null">✕ Close</button>
        </div>
        <div class="panel-stats">
          <div class="stat"><strong>{{ activeCard.messageCount }}</strong> messages</div>
          <div class="stat"><strong>{{ activeCard.openTicketCount }}</strong> open tickets</div>
        </div>
        <div class="messages-list">
          <div v-if="loadingMsg" class="center-loader"><div class="spinner"></div></div>
          <div v-else-if="messages.length === 0" class="empty">
            No messages for this card yet.
            <button class="btn btn-ghost btn-sm" style="margin-top:12px" @click="syncNow" :disabled="!wa.canSync">Sync now</button>
          </div>
          <div v-else class="message-item" v-for="m in messages" :key="m.id" :class="{ agent: m.isAgent, watched: m.watched }">
            <div class="msg-sender">
              <span class="sender-line">{{ m.senderLabel || m.senderPhone || m.senderDisplayName || m.senderRaw }}</span>
              <span v-if="m.senderContactType" class="contact-type-tag" :class="'ct-' + m.senderContactType.toLowerCase()">{{ m.senderContactType }}</span>
            </div>
            <div v-if="m.hasMedia && mediaUrls[m.id]" class="msg-media">
              <img v-if="isImageType(m)" :src="mediaUrls[m.id]" alt="" class="media-preview" loading="lazy" />
              <video v-else-if="isVideoType(m)" :src="mediaUrls[m.id]" class="media-preview" controls preload="metadata" />
              <a v-else :href="mediaUrls[m.id]" :download="m.mediaFilename || 'attachment'" class="media-download">Download {{ m.mediaFilename || mediaTypeLabel(m) }}</a>
            </div>
            <div v-if="m.messageBody && (!m.hasMedia || !isMediaPlaceholder(m))" class="msg-body">{{ m.messageBody }}</div>
            <div v-else-if="m.hasMedia && !mediaUrls[m.id]" class="msg-body msg-media-missing">{{ mediaTypeLabel(m) }} (file not available — sync again)</div>
            <div v-if="m.reactions?.length" class="msg-reactions">
              <span
                v-for="chip in reactionChips(m.reactions)"
                :key="chip.emoji"
                class="reaction-chip"
                :title="chip.reactors.join(', ')"
              >{{ chip.emoji }}<span v-if="chip.count > 1" class="reaction-count">{{ chip.count }}</span></span>
            </div>
            <div class="msg-meta">
              <span v-if="m.watched" class="sentiment-tag s-watched">Watched</span>
              <span v-if="m.sentiment" class="sentiment-tag" :class="'s-' + m.sentiment?.toLowerCase()">{{ m.sentiment }}</span>
              <span class="msg-time">{{ formatDate(m.sentAt) }}</span>
            </div>
          </div>
        </div>
      </div>
    </main>
  </div>
</template>

<script setup>
import { ref, computed, reactive, onMounted, onUnmounted } from 'vue'
import Sidebar from '../components/Sidebar.vue'
import { api, useAuthStore } from '../stores/auth.js'

const auth = useAuthStore()
const isManager = computed(() => auth.isManager)

/** WhatsApp bridge proxied through Spring Boot (/api/bridge/wa/*). */
const bridge = {
  get: (path) => api.get(`/bridge/wa${path}`),
  post: (path) => api.post(`/bridge/wa${path}`),
}

const cards = ref([])
const waChats = ref([])
const wa = ref({ status: 'unknown', canSync: false })
const waLoading = ref(false)
const showModal = ref(false)
const editingId = ref(null)
const form = ref({ name: '', waGroupId: '', monitorEnabled: true, watchPhoneNumbers: [''] })
const formError = ref('')
const saving = ref(false)
const activeCard = ref(null)
const messages = ref([])
const mediaUrls = reactive({})
const loadingMsg = ref(false)
let pollTimer = null

const mappedWaIds = computed(() => new Set(cards.value.map(c => c.waGroupId).filter(Boolean)))

const availableWaChats = computed(() =>
  waChats.value.map(wc => ({
    ...wc,
    mapped: mappedWaIds.value.has(wc.id) && wc.id !== form.value.waGroupId,
  }))
)

const waStatusLabel = computed(() => ({
  ready: 'Connected', qr: 'Scan QR', authenticated: 'Loading…', loading: 'Loading…',
  initializing: 'Starting…', disconnected: 'Disconnected', auth_failure: 'Auth failed', offline: 'Offline',
}[wa.value.status] || wa.value.status))

const waStatusClass = computed(() =>
  ['ready', 'authenticated', 'loading'].includes(wa.value.status) ? 'active' : 'inactive')

onMounted(async () => {
  await refreshWa()
  await loadCards()
  pollTimer = setInterval(async () => {
    await refreshWa()
    await loadCards()
    if (activeCard.value) await loadMessages(activeCard.value.id)
  }, 8000)
})

onUnmounted(() => {
  clearInterval(pollTimer)
  revokeMediaUrls()
})

function waChatName(waGroupId) {
  return waChats.value.find(w => w.id === waGroupId)?.name || 'WhatsApp group'
}

async function loadCards() {
  const { data } = await api.get('/groups', { params: { configured: true } })
  cards.value = data.data || []
  if (activeCard.value) {
    activeCard.value = cards.value.find(c => c.id === activeCard.value.id) || null
  }
}

async function refreshWa() {
  waLoading.value = true
  try {
    const { data: status } = await bridge.get('/status')
    wa.value = status
    if (status.canSync || ['ready', 'authenticated', 'loading'].includes(status.status)) {
      const { data: chats } = await bridge.get('/chats')
      waChats.value = chats.groups || []
    }
  } catch {
    wa.value = { status: 'offline', canSync: false, lastSyncError: 'WhatsApp bridge unavailable — ensure the backend is running' }
    waChats.value = []
  } finally { waLoading.value = false }
}

async function syncNow() {
  await bridge.post('/sync-now')
  await refreshWa()
  await loadCards()
  if (activeCard.value) await loadMessages(activeCard.value.id)
}

async function disconnectWa() {
  if (!confirm('Disconnect WhatsApp? You will need to scan the QR code again to reconnect.')) return
  waLoading.value = true
  try {
    await bridge.post('/disconnect')
    await refreshWa()
  } catch (e) {
    alert(e.response?.data?.error || e.message || 'Could not disconnect')
  } finally {
    waLoading.value = false
  }
}

async function restartBridge() {
  if (!confirm('Restart the WhatsApp bridge process? Connection may drop briefly.')) return
  waLoading.value = true
  try {
    await api.post('/bridge/restart')
    await new Promise(r => setTimeout(r, 3000))
    await refreshWa()
  } catch (e) {
    alert(e.response?.data?.message || e.message || 'Could not restart bridge')
  } finally {
    waLoading.value = false
  }
}

function normalizedWatchList() {
  return form.value.watchPhoneNumbers
    .map(n => (n || '').trim())
    .filter(Boolean)
}

function addPhoneRow() {
  form.value.watchPhoneNumbers.push('')
}

function removePhoneRow(idx) {
  if (form.value.watchPhoneNumbers.length <= 1) {
    form.value.watchPhoneNumbers[0] = ''
    return
  }
  form.value.watchPhoneNumbers.splice(idx, 1)
}

function openCreate() {
  editingId.value = null
  form.value = { name: '', waGroupId: '', monitorEnabled: true, watchPhoneNumbers: [''] }
  formError.value = ''
  showModal.value = true
}

function openEdit(c) {
  editingId.value = c.id
  const nums = c.watchNumbers?.length ? c.watchNumbers.map(w => w.phoneNumber) : ['']
  form.value = {
    name: c.name,
    waGroupId: c.waGroupId || '',
    monitorEnabled: c.monitorEnabled !== false,
    watchPhoneNumbers: [...nums],
  }
  formError.value = ''
  showModal.value = true
}

function closeModal() {
  showModal.value = false
  formError.value = ''
}

async function saveCard() {
  formError.value = ''
  if (!form.value.name.trim()) { formError.value = 'Enter a card name'; return }
  if (!form.value.waGroupId) { formError.value = 'Select a WhatsApp group'; return }
  saving.value = true
  try {
    const payload = {
      name: form.value.name.trim(),
      waGroupId: form.value.waGroupId,
      monitorEnabled: form.value.monitorEnabled,
      watchPhoneNumbers: normalizedWatchList(),
    }
    if (editingId.value) {
      await api.patch(`/groups/${editingId.value}`, payload)
    } else {
      await api.post('/groups', payload)
    }
    closeModal()
    await loadCards()
    if (wa.value.canSync && form.value.monitorEnabled) {
      try { await bridge.post('/sync-now') } catch { /* ignore */ }
      await refreshWa()
      await loadCards()
    }
  } catch (e) {
    formError.value = e.response?.data?.message || 'Could not save card'
  } finally { saving.value = false }
}

async function toggleMonitor(c, e) {
  const monitorEnabled = e.target.checked
  try {
    await api.patch(`/groups/${c.id}`, { monitorEnabled })
    await loadCards()
  } catch (err) {
    e.target.checked = !monitorEnabled
    alert(err.response?.data?.message || 'Enable monitoring requires a linked group')
  }
}

async function removeCard(c) {
  if (!confirm(`Remove monitoring card "${c.name}"?`)) return
  await api.delete(`/groups/${c.id}`)
  if (activeCard.value?.id === c.id) activeCard.value = null
  await loadCards()
}

async function selectCard(c) {
  activeCard.value = c
  await loadMessages(c.id)
}

function revokeMediaUrls() {
  for (const url of Object.values(mediaUrls)) {
    if (url) URL.revokeObjectURL(url)
  }
  for (const key of Object.keys(mediaUrls)) delete mediaUrls[key]
}

function isImageType(m) {
  const t = (m.mediaType || '').toLowerCase()
  return t === 'image' || t === 'sticker' || (m.mediaMime || '').startsWith('image/')
}

function isVideoType(m) {
  const t = (m.mediaType || '').toLowerCase()
  return t === 'video' || t === 'gif' || t === 'ptv' || (m.mediaMime || '').startsWith('video/')
}

function mediaTypeLabel(m) {
  const labels = { image: 'Image', video: 'Video', audio: 'Audio', ptt: 'Voice message', document: 'Document', sticker: 'Sticker' }
  return labels[(m.mediaType || '').toLowerCase()] || m.mediaType || 'Attachment'
}

function isMediaPlaceholder(m) {
  const body = (m.messageBody || '').trim()
  return /^\[[^\]]+\]$/.test(body)
}

function reactionChips(reactions) {
  const map = {}
  for (const r of reactions) {
    if (!map[r.emoji]) {
      map[r.emoji] = { emoji: r.emoji, count: 0, reactors: [] }
    }
    map[r.emoji].count++
    const name = r.reactorLabel || r.reactorRaw
    if (name && !map[r.emoji].reactors.includes(name)) {
      map[r.emoji].reactors.push(name)
    }
  }
  return Object.values(map)
}

async function loadMessageMedia(list) {
  for (const m of list) {
    if (!m.hasMedia) continue
    try {
      const { data } = await api.get(`/messages/${m.id}/media`, { responseType: 'blob' })
      mediaUrls[m.id] = URL.createObjectURL(data)
    } catch {
      mediaUrls[m.id] = null
    }
  }
}

async function loadMessages(groupId) {
  loadingMsg.value = true
  revokeMediaUrls()
  try {
    const { data } = await api.get(`/groups/${groupId}/messages`, { params: { page: 0, size: 50 } })
    const list = data.data?.content || []
    messages.value = list
    await loadMessageMedia(list)
  } finally { loadingMsg.value = false }
}

function formatDate(d) { return d ? new Date(d).toLocaleString('en-BD') : 'N/A' }
</script>

<style scoped>
.layout { display: flex; min-height: 100vh; }
.main { flex: 1; padding: 32px; overflow: auto; }
.page-header { display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 24px; }
.page-header h2 { font-size: 24px; font-weight: 800; }
.sub { color: var(--muted); font-size: 13px; }
.wa-panel { margin-bottom: 24px; }
.wa-panel-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px; }
.wa-panel h3 { font-size: 16px; font-weight: 700; }
.wa-status { font-size: 11px; font-weight: 600; padding: 3px 10px; border-radius: 100px; }
.wa-status.active { background: rgba(16,185,129,0.2); color: #34d399; }
.wa-status.inactive { background: rgba(100,116,139,0.2); color: var(--muted); }
.wa-hint { font-size: 13px; color: var(--muted); margin-bottom: 12px; }
.setup-steps { background: rgba(59,130,246,0.08); border: 1px solid rgba(59,130,246,0.25); border-radius: 8px; padding: 10px 12px; }
.qr-wrap { display: flex; justify-content: center; margin: 16px 0; }
.qr-img { width: 220px; border-radius: 12px; background: #fff; padding: 8px; }
.wa-actions { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; }
.sync-meta { font-size: 12px; color: var(--muted); }
.error-msg { color: var(--red); font-size: 13px; margin-top: 8px; }
.empty-state { text-align: center; padding: 48px; margin-bottom: 24px; }
.empty-state .muted { color: var(--muted); font-size: 14px; margin: 8px 0 20px; }
.groups-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(300px, 1fr)); gap: 16px; margin-bottom: 24px; }
.group-card { cursor: pointer; transition: border-color 0.2s, box-shadow 0.2s; }
.group-card:hover { border-color: var(--accent); }
.group-card.active { border-color: var(--accent); box-shadow: 0 0 0 1px var(--accent); }
.group-header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px; }
.group-icon { font-size: 28px; }
.monitor-toggle { display: flex; align-items: center; gap: 6px; font-size: 12px; font-weight: 600; color: var(--muted); cursor: pointer; }
.group-name { font-size: 18px; font-weight: 800; margin-bottom: 4px; }
.wa-linked { font-size: 13px; color: var(--accent); margin-bottom: 10px; }
.group-stats { display: flex; gap: 16px; font-size: 12px; color: var(--muted); margin-bottom: 6px; }
.group-meta { font-size: 12px; color: var(--muted); margin-bottom: 12px; }
.group-meta .warn { color: #fbbf24; }
.group-actions { display: flex; gap: 8px; }
.danger { color: var(--red) !important; }
.modal-overlay { position: fixed; inset: 0; background: rgba(0,0,0,0.6); display: flex; align-items: center; justify-content: center; z-index: 100; }
.modal { width: 100%; max-width: 440px; }
.modal h3 { margin-bottom: 16px; }
.field { margin-bottom: 14px; }
.field label { display: block; font-size: 12px; color: var(--muted); margin-bottom: 6px; }
.field input, .wa-select { width: 100%; padding: 10px; border-radius: 8px; background: var(--bg3); border: 1px solid var(--border); color: var(--text); }
.modal-monitor { margin: 12px 0; }
.modal-actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 16px; }
.messages-panel { margin-top: 8px; }
.messages-header { display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 12px; }
.messages-header h3 { font-size: 18px; font-weight: 800; }
.panel-sub { font-size: 13px; color: var(--accent); margin-top: 4px; }
.panel-stats { display: flex; gap: 24px; margin-bottom: 16px; font-size: 14px; }
.panel-stats .stat strong { font-size: 20px; display: block; }
.messages-list { display: flex; flex-direction: column; gap: 10px; max-height: 480px; overflow-y: auto; }
.center-loader { display: flex; justify-content: center; padding: 40px; }
.empty { text-align: center; color: var(--muted); padding: 32px; }
.message-item { background: var(--bg3); border-radius: 10px; padding: 12px; border-left: 3px solid transparent; }
.message-item.agent { border-left-color: var(--accent); }
.message-item.watched { border-left-color: #fbbf24; background: rgba(251, 191, 36, 0.08); }
.msg-media { margin-bottom: 8px; }
.media-preview { max-width: 100%; max-height: 280px; border-radius: 8px; display: block; }
.media-download { font-size: 13px; color: var(--accent); }
.msg-media-missing { color: var(--muted); font-style: italic; }
.msg-reactions { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 6px; }
.reaction-chip {
  display: inline-flex; align-items: center; gap: 2px;
  background: var(--bg2); border: 1px solid var(--border);
  border-radius: 12px; padding: 2px 8px; font-size: 14px; line-height: 1.2;
}
.reaction-count { font-size: 11px; color: var(--muted); margin-left: 2px; }
.watch-chips { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; margin-bottom: 10px; }
.watch-label { font-size: 11px; color: var(--muted); width: 100%; }
.watch-chip { font-size: 11px; font-family: monospace; padding: 2px 8px; border-radius: 10px; background: rgba(251, 191, 36, 0.15); color: #fbbf24; }
.field-hint { font-size: 12px; color: var(--muted); margin: 4px 0 10px; }
.phone-row { display: flex; gap: 8px; margin-bottom: 8px; }
.phone-row input { flex: 1; }
.add-phone-btn { margin-top: 4px; }
.modal { max-width: 480px; }
.msg-sender { font-size: 12px; font-weight: 700; color: var(--accent); margin-bottom: 4px; display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
.sender-line { flex: 1; min-width: 0; word-break: break-word; }
.contact-type-tag { font-size: 9px; font-weight: 700; padding: 1px 6px; border-radius: 100px; background: var(--bg3); color: var(--muted); }
.ct-agent { color: #60a5fa; }
.ct-internal { color: #c084fc; }
.ct-client { color: #34d399; }
.msg-body { font-size: 13px; line-height: 1.5; }
.msg-meta { display: flex; align-items: center; gap: 8px; margin-top: 6px; }
.sentiment-tag { font-size: 10px; font-weight: 700; padding: 1px 6px; border-radius: 100px; }
.s-positive { background: rgba(16,185,129,0.2); color: #34d399; }
.s-negative { background: rgba(239,68,68,0.2); color: #f87171; }
.s-frustrated { background: rgba(239,68,68,0.3); color: #f87171; }
.s-neutral { background: rgba(100,116,139,0.2); color: var(--muted); }
.s-watched { background: rgba(251, 191, 36, 0.25); color: #fbbf24; }
.msg-time { font-size: 11px; color: var(--muted); margin-left: auto; }
</style>

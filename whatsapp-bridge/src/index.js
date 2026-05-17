/**
 * WGMS WhatsApp Bridge — whatsapp-web.js
 * Polls monitored groups every 2 minutes and pushes messages to the Spring Boot API.
 */
const express = require('express')
const cors = require('cors')
const axios = require('axios')
const crypto = require('crypto')
const fs = require('fs')
const path = require('path')
const QRCode = require('qrcode')
const { Client, LocalAuth } = require('whatsapp-web.js')
const { analyzeSentiment, categorize } = require('./nlp')

const PORT = parseInt(process.env.BRIDGE_PORT || '3001', 10)
const BACKEND_URL = process.env.BACKEND_URL || 'http://localhost:8080'
const INGEST_KEY = process.env.INGEST_API_KEY || 'wgms-ingest-dev-key'
const SYNC_INTERVAL_MS = parseInt(process.env.SYNC_INTERVAL_SEC || '120', 10) * 1000
const MEDIA_DIR = process.env.MEDIA_DIR || path.join(path.resolve(__dirname, '..', '..'), '.run', 'media')

const api = axios.create({
  baseURL: BACKEND_URL,
  headers: { 'X-Ingest-Key': INGEST_KEY },
  timeout: 60000,
})

const state = {
  status: 'initializing',
  qrDataUrl: null,
  lastSyncAt: null,
  lastSyncError: null,
  lastSyncStats: null,
  syncing: false,
  loadingMessage: null,
}

function findChrome() {
  const paths = [
    process.env.CHROME_PATH,
    '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome',
    '/Applications/Chromium.app/Contents/MacOS/Chromium',
    '/usr/bin/google-chrome',
    '/usr/bin/chromium',
  ].filter(Boolean)
  return paths.find(p => fs.existsSync(p))
}

const chromePath = findChrome()
const puppeteerConfig = {
  headless: true,
  args: [
    '--no-sandbox',
    '--disable-setuid-sandbox',
    '--disable-dev-shm-usage',
    '--disable-gpu',
  ],
}
if (chromePath) {
  puppeteerConfig.executablePath = chromePath
  console.log('[wa-bridge] Using Chrome:', chromePath)
} else {
  console.warn('[wa-bridge] Chrome not found — install Google Chrome or set CHROME_PATH')
}

const client = new Client({
  authStrategy: new LocalAuth({ dataPath: process.env.WWEBJS_DATA_PATH || './.wwebjs_auth' }),
  puppeteer: puppeteerConfig,
  webVersionCache: {
    type: 'remote',
    remotePath:
      'https://raw.githubusercontent.com/wppconnect-team/wa-version/main/html/2.2412.54.html',
  },
})

function isClientUsable() {
  return state.status === 'ready' || state.status === 'authenticated'
}

client.on('qr', async (qr) => {
  state.status = 'qr'
  state.qrDataUrl = await QRCode.toDataURL(qr)
  console.log('[wa-bridge] Scan QR code in the portal (Groups → WhatsApp Connection)')
})

client.on('loading_screen', (percent, message) => {
  state.status = 'loading'
  state.loadingMessage = `${percent}% — ${message}`
  console.log(`[wa-bridge] Loading ${percent}%: ${message}`)
})

client.on('authenticated', () => {
  state.status = 'authenticated'
  state.qrDataUrl = null
  console.log('[wa-bridge] Authenticated — waiting for WhatsApp to finish loading…')
  // Fallback: some sessions never emit 'ready'; promote after load delay
  setTimeout(() => promoteToReady('authenticated-timeout'), 90000)
})

client.on('ready', () => {
  promoteToReady('ready-event')
})

client.on('change_state', (waState) => {
  console.log('[wa-bridge] WA state:', waState)
  if (waState === 'CONNECTED') {
    promoteToReady('change_state')
  }
})

function promoteToReady(source) {
  if (state.status === 'ready') return
  state.status = 'ready'
  state.qrDataUrl = null
  state.loadingMessage = null
  console.log(`[wa-bridge] WhatsApp client ready (${source})`)
  syncAll().catch(err => console.error('[wa-bridge] Initial sync failed:', err.message))
}

client.on('auth_failure', (msg) => {
  state.status = 'auth_failure'
  state.lastSyncError = String(msg)
  console.error('[wa-bridge] Auth failure:', msg)
})

client.on('disconnected', (reason) => {
  state.status = 'disconnected'
  console.warn('[wa-bridge] Disconnected:', reason)
})

client.on('message_reaction', async (reaction) => {
  if (!isClientUsable()) return
  const emoji = reaction.reaction
  if (!emoji) return

  try {
    const parentId =
      reaction.msgId?._serialized ||
      (typeof reaction.msgId === 'string' ? reaction.msgId : null)
    if (!parentId) return

    const parentMsg = await client.getMessageById(parentId).catch(() => null)
    if (!parentMsg) return

    const chat = await parentMsg.getChat()
    if (!chat?.isGroup) return

    const { data } = await api.get('/api/ingest/monitored-groups')
    const group = (data.data || []).find((g) => g.waGroupId === chat.id._serialized)
    if (!group) return

    const parentHash = messageHash(group.waGroupId, parentId)
    const reactedAt = new Date((reaction.timestamp || Math.floor(Date.now() / 1000)) * 1000).toISOString()

    await ingestReactions([
      {
        groupId: group.id,
        parentMessageHash: parentHash,
        reactorRaw: formatReactor(reaction.senderId),
        emoji,
        reactedAt,
        reactionHash: reactionHash(group.waGroupId, parentId, reaction.senderId, emoji),
      },
    ])
    console.log(`[wa-bridge] Reaction ${emoji} on message in ${group.name}`)
  } catch (err) {
    console.warn('[wa-bridge] reaction ingest failed:', err.message)
  }
})

function messageHash(waGroupId, waMessageId) {
  return crypto.createHash('sha256').update(`${waGroupId}:${waMessageId}`).digest('hex')
}

function reactionHash(waGroupId, parentWaMsgId, senderId, emoji) {
  return crypto
    .createHash('sha256')
    .update(`${waGroupId}|${parentWaMsgId}|${senderId || ''}|${emoji}`)
    .digest('hex')
}

function formatReactor(senderId) {
  if (!senderId) return 'Unknown'
  const bare = String(senderId).replace(/@.*/, '')
  const digits = bare.replace(/\D/g, '')
  if (digits.length >= 10 && digits.length <= 15) return digits
  return bare || senderId
}

async function collectReactionsForMessages(group, messages) {
  const reactions = []
  for (const m of messages) {
    if (!m.hasReaction) continue
    const parentHash = messageHash(group.waGroupId, m.id._serialized)
    try {
      const groups = await m.getReactions()
      if (!groups?.length) continue
      for (const rg of groups) {
        for (const sender of rg.senders || []) {
          const emoji = sender.reaction || rg.aggregateEmoji || rg.id
          if (!emoji) continue
          reactions.push({
            groupId: group.id,
            parentMessageHash: parentHash,
            reactorRaw: formatReactor(sender.senderId),
            emoji,
            reactedAt: new Date((sender.timestamp || m.timestamp) * 1000).toISOString(),
            reactionHash: reactionHash(
              group.waGroupId,
              m.id._serialized,
              sender.senderId,
              emoji,
            ),
          })
        }
      }
    } catch (err) {
      console.warn('[wa-bridge] getReactions failed:', err.message)
    }
  }
  return reactions
}

async function ingestReactions(reactions) {
  if (!reactions.length) return { ingested: 0, skipped: 0, orphaned: 0 }
  const { data } = await api.post('/api/ingest/reactions', { reactions })
  return data.data || { ingested: 0, skipped: 0, orphaned: 0 }
}

function senderLabel(msg) {
  if (msg.author) return msg.author.replace(/@.*/, '')
  if (msg.from) return msg.from.replace(/@.*/, '')
  return 'Unknown'
}

function isPhoneJid(jid) {
  return jid && (jid.endsWith('@c.us') || jid.endsWith('@s.whatsapp.net'))
}

function isLidJid(jid) {
  return jid && jid.includes('@lid')
}

/** Resolve participant to mobile digits when WhatsApp exposes them (not @lid internal ids). */
async function resolveSenderRaw(msg) {
  try {
    const contact = await msg.getContact()
    if (contact?.number) {
      const digits = contact.number.replace(/\D/g, '')
      if (digits.length >= 10 && digits.length <= 13) return digits
    }
    const serialized = contact?.id?._serialized || msg.author || msg.from || ''
    if (isPhoneJid(serialized)) {
      const digits = serialized.replace(/@.*/, '').replace(/\D/g, '')
      if (digits.length >= 10 && digits.length <= 13) return digits
    }
    if (isLidJid(serialized)) {
      const lidDigits = serialized.replace(/@.*/, '').replace(/\D/g, '')
      return lidDigits || serialized.replace(/@.*/, '')
    }
  } catch (_) {
    /* getContact may fail for some participants */
  }
  const author = msg.author || msg.from || ''
  if (isPhoneJid(author)) {
    const digits = author.replace(/@.*/, '').replace(/\D/g, '')
    if (digits.length >= 10 && digits.length <= 13) return digits
  }
  const fallback = senderLabel(msg).replace(/\D/g, '')
  if (fallback.length >= 10 && fallback.length <= 13) return fallback
  return senderLabel(msg)
}

function mediaLabel(type) {
  const labels = {
    image: 'Image',
    video: 'Video',
    audio: 'Audio',
    ptt: 'Voice message',
    document: 'Document',
    sticker: 'Sticker',
    gif: 'GIF',
  }
  return labels[type] || (type ? type.charAt(0).toUpperCase() + type.slice(1) : 'Attachment')
}

function extFromMime(mime) {
  if (!mime) return 'bin'
  if (mime.includes('jpeg') || mime.includes('jpg')) return 'jpg'
  if (mime.includes('png')) return 'png'
  if (mime.includes('webp')) return 'webp'
  if (mime.includes('gif')) return 'gif'
  if (mime.includes('mp4')) return 'mp4'
  if (mime.includes('ogg')) return 'ogg'
  if (mime.includes('mpeg') || mime.includes('mp3')) return 'mp3'
  if (mime.includes('pdf')) return 'pdf'
  return mime.split('/').pop()?.replace(/[^a-z0-9]/gi, '') || 'bin'
}

async function persistMedia(msg, messageHash) {
  if (!msg.hasMedia) return null
  try {
    const media = await msg.downloadMedia()
    if (!media?.data) {
      return { hasMedia: true, mediaType: msg.type }
    }
    const ext = extFromMime(media.mimetype)
    const storedAs = `${messageHash}.${ext}`
    fs.mkdirSync(MEDIA_DIR, { recursive: true })
    fs.writeFileSync(path.join(MEDIA_DIR, storedAs), Buffer.from(media.data, 'base64'))
    return {
      hasMedia: true,
      mediaType: msg.type,
      mediaMime: media.mimetype,
      mediaFilename: media.filename || storedAs,
      mediaStoredAs: storedAs,
    }
  } catch (err) {
    console.warn('[wa-bridge] media download failed:', err.message)
    return { hasMedia: true, mediaType: msg.type }
  }
}

function messageBodyFor(msg, mediaInfo) {
  const caption = msg.body && msg.body.trim()
  if (caption) return caption
  if (mediaInfo?.hasMedia || msg.hasMedia) return `[${mediaLabel(msg.type)}]`
  return ''
}

async function syncGroup(group) {
  const chat = await client.getChatById(group.waGroupId)
  const messages = await chat.fetchMessages({ limit: 100 })
  const sinceMs = group.lastSyncedAt
    ? new Date(group.lastSyncedAt).getTime()
    : Date.now() - 24 * 60 * 60 * 1000

  const relevant = messages.filter((m) => (m.body && m.body.trim()) || m.hasMedia)
  const batch = []
  for (let i = 0; i < relevant.length; i++) {
    const m = relevant[i]
    const sentMs = m.timestamp * 1000
    const refreshTail = i < 25
    if (sentMs <= sinceMs && !refreshTail) continue

    const hash = messageHash(group.waGroupId, m.id._serialized)
    const mediaInfo = m.hasMedia ? await persistMedia(m, hash) : null
    const body = messageBodyFor(m, mediaInfo)
    if (!body) continue

    const senderRaw = await resolveSenderRaw(m)
    const payload = {
      groupId: group.id,
      senderRaw,
      isAgent: false,
      messageBody: body,
      sentAt: new Date(sentMs).toISOString(),
      messageHash: hash,
      sentiment: analyzeSentiment(body),
      category: categorize(body),
    }
    if (mediaInfo?.hasMedia) {
      payload.hasMedia = true
      payload.mediaType = mediaInfo.mediaType
      payload.mediaMime = mediaInfo.mediaMime
      payload.mediaFilename = mediaInfo.mediaFilename
      payload.mediaStoredAs = mediaInfo.mediaStoredAs
    }
    batch.push(payload)
  }

  let msgStats = { ingested: 0, skipped: 0, ticketsCreated: 0 }
  if (batch.length > 0) {
    const { data } = await api.post('/api/ingest/messages', { messages: batch })
    msgStats = data.data || msgStats
  }

  const reactionBatch = await collectReactionsForMessages(group, messages)
  const reactionStats = await ingestReactions(reactionBatch)

  return {
    ...msgStats,
    batchSize: batch.length,
    reactionsIngested: reactionStats.ingested || 0,
    reactionsOrphaned: reactionStats.orphaned || 0,
    fetched: messages.length,
  }
}

async function syncAll() {
  if (!isClientUsable() || state.syncing) return
  state.syncing = true
  state.lastSyncError = null

  try {
    const { data } = await api.get('/api/ingest/monitored-groups')
    const groups = data.data || []
    if (groups.length === 0) {
      console.log('[wa-bridge] No monitored groups configured in portal')
      return
    }

    const syncUpdates = []
    let totalIngested = 0
    let totalSkipped = 0

    for (const group of groups) {
      try {
        const stats = await syncGroup(group)
        totalIngested += stats.ingested || 0
        totalSkipped += stats.skipped || 0
        syncUpdates.push({
          groupId: group.id,
          lastSyncedAt: new Date().toISOString(),
        })
        console.log(`[wa-bridge] ${group.name}: +${stats.ingested || 0} msgs (${stats.skipped || 0} skipped)`)
      } catch (err) {
        console.error(`[wa-bridge] Sync failed for ${group.name}:`, err.message)
      }
    }

    if (syncUpdates.length > 0) {
      await api.post('/api/ingest/sync-complete', { groups: syncUpdates })
    }

    state.lastSyncAt = new Date().toISOString()
    state.lastSyncStats = { groups: groups.length, ingested: totalIngested, skipped: totalSkipped }
  } catch (err) {
    state.lastSyncError = err.message
    console.error('[wa-bridge] Sync cycle failed:', err.message)
  } finally {
    state.syncing = false
  }
}

async function listWhatsAppGroups() {
  const chats = await client.getChats()
  return chats
    .filter(c => c.isGroup)
    .map(c => ({
      id: c.id._serialized,
      name: c.name,
      participantCount: c.participants?.length || 0,
    }))
    .sort((a, b) => a.name.localeCompare(b.name))
}

const app = express()
app.use(cors())
app.use(express.json())

app.get('/status', (_req, res) => {
  res.json({
    status: state.status,
    qrDataUrl: state.qrDataUrl,
    loadingMessage: state.loadingMessage,
    lastSyncAt: state.lastSyncAt,
    lastSyncError: state.lastSyncError,
    lastSyncStats: state.lastSyncStats,
    syncing: state.syncing,
    syncIntervalSec: SYNC_INTERVAL_MS / 1000,
    canSync: isClientUsable(),
  })
})

app.get('/chats', async (_req, res) => {
  if (!isClientUsable()) {
    return res.status(503).json({ error: 'WhatsApp not connected', status: state.status })
  }
  try {
    const groups = await listWhatsAppGroups()
    if (state.status !== 'ready') promoteToReady('chats-request')
    res.json({ groups })
  } catch (err) {
    res.status(500).json({ error: err.message, status: state.status })
  }
})

app.post('/sync-now', async (_req, res) => {
  if (!isClientUsable()) {
    return res.status(503).json({ error: 'WhatsApp not connected', status: state.status })
  }
  if (state.status !== 'ready') promoteToReady('sync-now')
  await syncAll()
  res.json({ ok: true, lastSyncAt: state.lastSyncAt, stats: state.lastSyncStats })
})

app.post('/disconnect', async (_req, res) => {
  state.syncing = false
  state.qrDataUrl = null
  state.lastSyncError = null
  state.lastSyncStats = null
  try {
    await client.logout()
  } catch (err) {
    console.warn('[wa-bridge] logout:', err.message)
  }
  state.status = 'initializing'
  console.log('[wa-bridge] Disconnected — re-initializing for new QR')
  res.json({ ok: true, status: state.status, message: 'Disconnected. Refresh to scan a new QR code.' })
  setImmediate(() => {
    client.initialize().catch(err => {
      state.status = 'disconnected'
      state.lastSyncError = err.message
      console.error('[wa-bridge] Re-init failed:', err.message)
    })
  })
})

app.listen(PORT, () => {
  console.log(`[wa-bridge] HTTP API on http://localhost:${PORT}`)
  console.log(`[wa-bridge] Backend: ${BACKEND_URL} | Sync every ${SYNC_INTERVAL_MS / 1000}s`)
})

setInterval(() => {
  syncAll().catch(() => {})
}, SYNC_INTERVAL_MS)

console.log('[wa-bridge] Starting WhatsApp client…')
client.initialize()

const TICKET_KEYWORDS = ['not working', 'down', 'broken', 'issue', 'problem', 'help', 'error', 'fail', 'urgent', 'slow', "can't", 'cannot']

function analyzeSentiment(text) {
  if (!text) return 'NEUTRAL'
  const lower = text.toLowerCase()
  if (/(terrible|horrible|worst|angry|furious|unacceptable)/.test(lower)) return 'FRUSTRATED'
  if (/(bad|slow|broken|not working|disappointed|frustrated)/.test(lower)) return 'NEGATIVE'
  if (/(thanks|thank you|great|good|resolved|fixed)/.test(lower)) return 'POSITIVE'
  return 'NEUTRAL'
}

function categorize(text) {
  if (!text) return 'GENERAL_QUERY'
  const lower = text.toLowerCase()
  if (/(invoice|bill|payment)/.test(lower)) return 'BILLING'
  if (/(not working|error|down)/.test(lower)) return 'TECHNICAL_ISSUE'
  if (/(urgent|asap|escalate)/.test(lower)) return 'ESCALATION'
  if (/(complaint|terrible)/.test(lower)) return 'COMPLAINT'
  return 'GENERAL_QUERY'
}

module.exports = { analyzeSentiment, categorize, TICKET_KEYWORDS }

"""
NLP Engine for WGMS - Sentiment Analysis & Message Categorization
Uses NLTK VADER for sentiment, keyword-based categorization
"""
import re
import hashlib
from nltk.sentiment.vader import SentimentIntensityAnalyzer

# Initialize once
try:
    sia = SentimentIntensityAnalyzer()
except Exception:
    sia = None

CATEGORY_KEYWORDS = {
    'TECHNICAL_ISSUE': ['not working', 'down', 'error', 'broken', 'crash', 'fail', 'issue', 'problem', 'bug', 'slow', 'timeout', 'disconnect', 'offline'],
    'BILLING': ['invoice', 'bill', 'payment', 'charge', 'refund', 'money', 'cost', 'price', 'pay', 'balance', 'due'],
    'COMPLAINT': ['complaint', 'terrible', 'horrible', 'worst', 'unacceptable', 'disappointed', 'frustrated', 'angry', 'upset'],
    'GENERAL_QUERY': ['how', 'what', 'when', 'where', 'can you', 'please help', 'info', 'information', 'update'],
    'ESCALATION': ['urgent', 'asap', 'emergency', 'critical', 'immediately', 'manager', 'escalate', 'legal', 'sue'],
}

ESCALATION_KEYWORDS = ['urgent', 'asap', 'emergency', 'critical', 'immediately', 'not working again', 'still not fixed']
TICKET_TRIGGER_KEYWORDS = ['not working', 'down', 'broken', 'issue', 'problem', 'help', 'error', 'fail', 'urgent', 'slow', 'cannot', "can't", 'unable']


def analyze_sentiment(text: str) -> str:
    if not sia or not text:
        return 'NEUTRAL'
    scores = sia.polarity_scores(text)
    compound = scores['compound']
    if compound <= -0.5:
        return 'FRUSTRATED'
    elif compound <= -0.1:
        return 'NEGATIVE'
    elif compound >= 0.1:
        return 'POSITIVE'
    return 'NEUTRAL'


def categorize_message(text: str) -> str:
    text_lower = text.lower()
    for category, keywords in CATEGORY_KEYWORDS.items():
        if any(kw in text_lower for kw in keywords):
            return category
    return 'GENERAL_QUERY'


def should_create_ticket(text: str, sentiment: str, response_time_mins: int = None) -> bool:
    text_lower = text.lower()
    if any(kw in text_lower for kw in TICKET_TRIGGER_KEYWORDS):
        return True
    if sentiment in ('NEGATIVE', 'FRUSTRATED'):
        return True
    if response_time_mins and response_time_mins > 15:
        return True
    return False


def get_priority(text: str, sentiment: str) -> str:
    text_lower = text.lower()
    if any(kw in text_lower for kw in ESCALATION_KEYWORDS) or sentiment == 'FRUSTRATED':
        return 'HIGH'
    if sentiment == 'NEGATIVE':
        return 'MEDIUM'
    return 'LOW'


def compute_hash(group_id: str, sent_at: str, sender: str, body: str) -> str:
    raw = f"{group_id}|{sent_at}|{sender}|{body[:100]}"
    return hashlib.sha256(raw.encode()).hexdigest()[:64]


def parse_whatsapp_export(content: str) -> list:
    """
    Parse WhatsApp exported chat text format:
    [DD/MM/YYYY, HH:MM:SS] Sender: Message
    """
    messages = []
    pattern = r'\[(\d{1,2}/\d{1,2}/\d{4}),\s*(\d{1,2}:\d{2}:\d{2})\]\s*([^:]+):\s*(.+)'
    for line in content.splitlines():
        match = re.match(pattern, line.strip())
        if match:
            date_str, time_str, sender, body = match.groups()
            try:
                from datetime import datetime
                dt = datetime.strptime(f"{date_str} {time_str}", "%d/%m/%Y %H:%M:%S")
                messages.append({
                    'sent_at': dt,
                    'sender_raw': sender.strip(),
                    'message_body': body.strip()
                })
            except ValueError:
                continue
    return messages

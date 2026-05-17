"""
WGMS - WhatsApp Chat Export Ingestion Service
MIME BD / ThinkerHouse

Monitors an export directory for new WhatsApp chat files,
parses them, and sends to the Spring Boot API for processing.
"""

import os
import re
import json
import time
import hashlib
import logging
import requests
from datetime import datetime
from pathlib import Path

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s [%(levelname)s] %(message)s",
    datefmt="%Y-%m-%d %H:%M:%S"
)
log = logging.getLogger("wgms-ingestion")

# ─── CONFIG ───
API_BASE = os.getenv("API_BASE", "http://spring-api:8080/api")
API_TOKEN = os.getenv("API_TOKEN", "")
EXPORT_PATH = Path(os.getenv("CHAT_EXPORT_PATH", "/app/exports"))
INTERVAL_MINS = int(os.getenv("EXPORT_INTERVAL_MINUTES", "5"))
PROCESSED_DIR = EXPORT_PATH / ".processed"

# WhatsApp export format: [DD/MM/YYYY, HH:MM:SS] Sender: Message
WA_LINE_RE = re.compile(
    r"^\[?(\d{1,2}[\/\-]\d{1,2}[\/\-]\d{2,4}),?\s+(\d{1,2}:\d{2}(?::\d{2})?(?:\s?[AP]M)?)\]?\s[-–]\s(.+?):\s(.+)$"
)

# Known agent phone numbers or names (loaded from API)
AGENT_IDENTIFIERS = set()

def get_headers():
    h = {"Content-Type": "application/json"}
    if API_TOKEN:
        h["Authorization"] = f"Bearer {API_TOKEN}"
    return h

def load_agent_identifiers():
    """Fetch known agent names/phones from API"""
    global AGENT_IDENTIFIERS
    try:
        r = requests.get(f"{API_BASE}/agents", headers=get_headers(), timeout=5)
        if r.ok:
            agents = r.json().get("data", [])
            AGENT_IDENTIFIERS = {
                a.get("name", "").lower() for a in agents
            } | {
                a.get("phoneNumber", "").replace("+", "").replace(" ", "")
                for a in agents if a.get("phoneNumber")
            }
            log.info(f"Loaded {len(AGENT_IDENTIFIERS)} agent identifiers")
    except Exception as e:
        log.warning(f"Could not load agents: {e}")

def is_agent_message(sender: str) -> bool:
    sender_clean = sender.lower().strip()
    return any(agent in sender_clean for agent in AGENT_IDENTIFIERS if agent)

def parse_datetime(date_str: str, time_str: str) -> str:
    """Parse WhatsApp datetime into ISO format"""
    formats = [
        "%d/%m/%Y %H:%M:%S", "%d/%m/%Y %H:%M",
        "%m/%d/%Y %H:%M:%S", "%m/%d/%Y %H:%M",
        "%d-%m-%Y %H:%M:%S", "%d-%m-%Y %H:%M",
    ]
    combined = f"{date_str} {time_str}".strip()
    # Remove AM/PM and normalize
    combined = re.sub(r'\s+', ' ', combined)
    for fmt in formats:
        try:
            return datetime.strptime(combined, fmt).isoformat()
        except ValueError:
            continue
    return datetime.now().isoformat()

def compute_hash(group_id: str, sender: str, body: str, ts: str) -> str:
    raw = f"{group_id}|{sender}|{body}|{ts}"
    return hashlib.sha256(raw.encode()).hexdigest()[:64]

def parse_chat_file(filepath: Path, group_id: str) -> list:
    """Parse a WhatsApp exported chat file into message records"""
    messages = []
    current_msg = None

    try:
        with open(filepath, "r", encoding="utf-8", errors="replace") as f:
            for line in f:
                line = line.rstrip()
                if not line:
                    continue

                match = WA_LINE_RE.match(line)
                if match:
                    if current_msg:
                        messages.append(current_msg)

                    date_str, time_str, sender, body = match.groups()
                    ts = parse_datetime(date_str, time_str)
                    is_agent = is_agent_message(sender)
                    msg_hash = compute_hash(group_id, sender, body, ts)

                    current_msg = {
                        "groupId": group_id,
                        "senderRaw": sender.strip(),
                        "isAgent": is_agent,
                        "agentId": None,
                        "messageBody": body.strip(),
                        "sentAt": ts,
                        "messageHash": msg_hash
                    }
                elif current_msg:
                    # Multi-line message continuation
                    current_msg["messageBody"] += "\n" + line

        if current_msg:
            messages.append(current_msg)

    except Exception as e:
        log.error(f"Error parsing {filepath}: {e}")

    return messages

def get_group_id_from_filename(filename: str) -> str | None:
    """
    Map export filenames to group IDs.
    Convention: dhakacolo_export.txt → grp-001
    Or use a mapping file export_groups.json in the export directory.
    """
    mapping_file = EXPORT_PATH / "export_groups.json"
    if mapping_file.exists():
        with open(mapping_file) as f:
            mapping = json.load(f)
        return mapping.get(filename)

    # Default fallback: first active group
    try:
        r = requests.get(f"{API_BASE}/groups", headers=get_headers(), timeout=5)
        if r.ok:
            groups = r.json().get("data", [])
            if groups:
                return groups[0]["id"]
    except Exception:
        pass
    return None

def send_batch(messages: list) -> int:
    """Send parsed messages to Spring Boot batch ingest endpoint"""
    if not messages:
        return 0
    try:
        r = requests.post(
            f"{API_BASE}/messages/ingest/batch",
            headers=get_headers(),
            json=messages,
            timeout=30
        )
        if r.ok:
            result = r.json()
            count = result.get("message", "0 messages").split()[0]
            return int(count) if count.isdigit() else len(messages)
        else:
            log.warning(f"Batch ingest failed: {r.status_code} - {r.text[:200]}")
            return 0
    except Exception as e:
        log.error(f"Failed to send batch: {e}")
        return 0

def process_exports():
    """Scan export directory and process new chat files"""
    PROCESSED_DIR.mkdir(parents=True, exist_ok=True)
    EXPORT_PATH.mkdir(parents=True, exist_ok=True)

    export_files = list(EXPORT_PATH.glob("*.txt")) + list(EXPORT_PATH.glob("*.log"))

    if not export_files:
        log.debug("No export files found.")
        return

    for filepath in export_files:
        processed_marker = PROCESSED_DIR / f"{filepath.name}.done"

        # Skip recently processed (within 5 mins)
        if processed_marker.exists():
            age = time.time() - processed_marker.stat().st_mtime
            if age < (INTERVAL_MINS * 60):
                continue

        group_id = get_group_id_from_filename(filepath.name)
        if not group_id:
            log.warning(f"No group mapping for {filepath.name}, skipping.")
            continue

        log.info(f"Processing: {filepath.name} → group {group_id}")
        messages = parse_chat_file(filepath, group_id)

        if messages:
            processed = send_batch(messages)
            log.info(f"  Sent {len(messages)} messages → {processed} new ingested")
        else:
            log.info(f"  No messages parsed from {filepath.name}")

        # Mark as processed
        processed_marker.touch()

def main():
    log.info("=" * 50)
    log.info("WGMS Ingestion Service Starting")
    log.info(f"API: {API_BASE}")
    log.info(f"Export path: {EXPORT_PATH}")
    log.info(f"Interval: {INTERVAL_MINS} minutes")
    log.info("=" * 50)

    # Wait for API to be ready
    for i in range(30):
        try:
            r = requests.get(f"{API_BASE}/actuator/health", timeout=3)
            if r.ok:
                log.info("API is ready.")
                break
        except Exception:
            pass
        log.info(f"Waiting for API... ({i+1}/30)")
        time.sleep(10)

    load_agent_identifiers()

    while True:
        try:
            process_exports()
        except Exception as e:
            log.error(f"Ingestion cycle error: {e}")
        time.sleep(INTERVAL_MINS * 60)

if __name__ == "__main__":
    main()

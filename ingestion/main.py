"""
WGMS Ingestion Pipeline - Main Entry Point
Watches the exports directory and processes WhatsApp chat exports on schedule
"""
import os
import time
import json
import logging
import schedule
from pathlib import Path
from datetime import datetime
from dotenv import load_dotenv

from nlp_engine import (
    analyze_sentiment, categorize_message, should_create_ticket,
    get_priority, compute_hash, parse_whatsapp_export
)
from db_handler import (
    get_connection, get_agents, get_groups, message_exists,
    insert_message, insert_ticket
)

load_dotenv()

logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s [%(levelname)s] %(message)s'
)
log = logging.getLogger(__name__)

EXPORT_DIR = Path(os.getenv('EXPORT_DIR', '/app/exports'))
SCHEDULE_INTERVAL = int(os.getenv('SCHEDULE_INTERVAL', 300))

processed_files = set()


def process_export_file(filepath: Path, group_id: str, agents: dict):
    """Process a single WhatsApp export file"""
    log.info(f"Processing: {filepath.name} for group {group_id}")
    
    try:
        content = filepath.read_text(encoding='utf-8', errors='ignore')
    except Exception as e:
        log.error(f"Cannot read {filepath}: {e}")
        return 0

    messages = parse_whatsapp_export(content)
    if not messages:
        # Try JSON format
        try:
            data = json.loads(content)
            messages = data if isinstance(data, list) else data.get('messages', [])
        except Exception:
            log.warning(f"No parseable messages in {filepath.name}")
            return 0

    conn = get_connection()
    agent_phones = set(agents.keys())
    inserted = 0
    tickets_created = 0
    prev_agent_time = None

    for msg in messages:
        try:
            sender = msg.get('sender_raw', msg.get('sender', 'Unknown'))
            body = msg.get('message_body', msg.get('message', ''))
            sent_at = msg.get('sent_at') or msg.get('timestamp')
            
            if not body or not sent_at:
                continue

            is_agent = any(phone in sender for phone in agent_phones) or \
                       any(name.lower() in sender.lower() for name in ['rahim', 'karim', 'nusrat', 'sabbir', 'agent'])
            
            msg_hash = compute_hash(group_id, str(sent_at), sender, body)
            
            if message_exists(conn, msg_hash):
                continue

            sentiment = analyze_sentiment(body) if not is_agent else None
            category = categorize_message(body)

            response_time = None
            if is_agent and prev_agent_time is None:
                if isinstance(sent_at, datetime):
                    prev_agent_time = sent_at
            
            sender_id = None
            for phone, aid in agents.items():
                if phone in sender:
                    sender_id = aid
                    break

            record = {
                'group_id': group_id,
                'sender_id': sender_id,
                'sender_raw': sender[:100],
                'is_agent': is_agent,
                'message_body': body,
                'sent_at': sent_at,
                'sentiment': sentiment,
                'category': category,
                'message_hash': msg_hash,
            }

            msg_id = insert_message(conn, record)
            inserted += 1

            # Auto-create ticket for client messages
            if not is_agent and should_create_ticket(body, sentiment or 'NEUTRAL'):
                ticket = {
                    'group_id': group_id,
                    'assigned_agent_id': sender_id,
                    'client_identifier': sender,
                    'priority': get_priority(body, sentiment or 'NEUTRAL'),
                    'category': category,
                    'conversation_excerpt': body[:500],
                    'response_time_mins': response_time,
                }
                insert_ticket(conn, ticket)
                tickets_created += 1

        except Exception as e:
            log.error(f"Error processing message: {e}")
            continue

    conn.close()
    log.info(f"Processed {inserted} messages, created {tickets_created} tickets from {filepath.name}")
    return inserted


def run_ingestion():
    """Main ingestion cycle"""
    log.info("Starting ingestion cycle...")
    
    if not EXPORT_DIR.exists():
        EXPORT_DIR.mkdir(parents=True, exist_ok=True)
        log.info(f"Created export directory: {EXPORT_DIR}")
        return

    try:
        conn = get_connection()
        agents = get_agents(conn)
        groups = get_groups(conn)
        conn.close()
    except Exception as e:
        log.error(f"DB connection failed: {e}")
        return

    # Map group names to IDs
    group_map = {g['name'].lower(): g['id'] for g in groups}
    group_map.update({g['wa_group_id']: g['id'] for g in groups if g['wa_group_id']})
    default_group_id = groups[0]['id'] if groups else None

    export_files = list(EXPORT_DIR.glob('*.txt')) + list(EXPORT_DIR.glob('*.json'))
    
    if not export_files:
        log.info("No export files found. Drop .txt or .json WhatsApp exports into /exports/")
        # Create a sample export for demo
        create_sample_export()
        return

    for filepath in export_files:
        if str(filepath) in processed_files:
            continue

        # Try to match group from filename
        fname = filepath.stem.lower()
        group_id = next((gid for key, gid in group_map.items() if key in fname), default_group_id)

        if group_id:
            process_export_file(filepath, group_id, agents)
            processed_files.add(str(filepath))
        else:
            log.warning(f"Could not determine group for {filepath.name}")


def create_sample_export():
    """Create a sample WhatsApp export for demo purposes"""
    sample = """[15/05/2024, 09:00:01] Client Farhan: Hello, our internet connection is down since morning
[15/05/2024, 09:05:32] +8801711000001: Good morning! We're looking into this right away
[15/05/2024, 09:06:10] Client Farhan: This is urgent, we have clients coming in!
[15/05/2024, 09:20:45] +8801711000001: Our team has identified the issue, it should be resolved in 30 mins
[15/05/2024, 10:00:00] Client Sultana: We also can't access our billing portal, getting error 503
[15/05/2024, 10:15:22] +8801711000002: I'm checking the billing system now
[15/05/2024, 10:30:00] Client Sultana: Still not working, this is unacceptable
[15/05/2024, 10:35:00] +8801711000002: Sincerest apologies, the server is being restarted now
[15/05/2024, 11:00:00] Client Rahman: Can someone help with our VPN configuration?
[15/05/2024, 11:10:00] +8801711000003: Sure! Please share your current setup details
"""
    sample_file = EXPORT_DIR / 'sample_export_technical_support.txt'
    if not sample_file.exists():
        sample_file.write_text(sample)
        log.info(f"Created sample export: {sample_file}")


if __name__ == '__main__':
    log.info("WGMS Ingestion Pipeline starting...")
    log.info(f"Export directory: {EXPORT_DIR}")
    log.info(f"Schedule interval: {SCHEDULE_INTERVAL}s")
    
    # Run once immediately
    run_ingestion()
    
    # Schedule recurring runs
    schedule.every(SCHEDULE_INTERVAL).seconds.do(run_ingestion)
    
    log.info(f"Scheduled to run every {SCHEDULE_INTERVAL} seconds")
    while True:
        schedule.run_pending()
        time.sleep(10)

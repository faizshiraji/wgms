"""
Database handler for WGMS ingestion pipeline
"""
import mysql.connector
import os
import uuid
from datetime import datetime
from typing import Optional, Dict, List


def get_connection():
    return mysql.connector.connect(
        host=os.getenv('DB_HOST', 'localhost'),
        port=int(os.getenv('DB_PORT', 3306)),
        database=os.getenv('DB_NAME', 'wgms_db'),
        user=os.getenv('DB_USER', 'wgms_user'),
        password=os.getenv('DB_PASSWORD', 'wgms_pass_2024'),
        autocommit=False
    )


def get_agents(conn) -> Dict[str, str]:
    """Returns dict of phone_number -> agent_id"""
    cursor = conn.cursor(dictionary=True)
    cursor.execute("SELECT id, name, phone_number FROM agents WHERE is_active = TRUE AND role = 'agent'")
    agents = {row['phone_number']: row['id'] for row in cursor.fetchall() if row['phone_number']}
    cursor.close()
    return agents


def get_groups(conn) -> List[Dict]:
    cursor = conn.cursor(dictionary=True)
    cursor.execute("SELECT id, name, wa_group_id FROM groups_tbl WHERE is_active = TRUE")
    groups = cursor.fetchall()
    cursor.close()
    return groups


def message_exists(conn, hash_val: str) -> bool:
    cursor = conn.cursor()
    cursor.execute("SELECT 1 FROM messages WHERE message_hash = %s LIMIT 1", (hash_val,))
    exists = cursor.fetchone() is not None
    cursor.close()
    return exists


def insert_message(conn, msg: Dict) -> str:
    mid = str(uuid.uuid4())
    cursor = conn.cursor()
    cursor.execute("""
        INSERT INTO messages (id, group_id, sender_id, sender_raw, is_agent, message_body, 
                              sent_at, sentiment, category, message_hash, processed_at, created_at)
        VALUES (%s, %s, %s, %s, %s, %s, %s, %s, %s, %s, NOW(), NOW())
    """, (
        mid,
        msg.get('group_id'),
        msg.get('sender_id'),
        msg.get('sender_raw', ''),
        msg.get('is_agent', False),
        msg.get('message_body', ''),
        msg.get('sent_at'),
        msg.get('sentiment'),
        msg.get('category'),
        msg.get('message_hash')
    ))
    conn.commit()
    cursor.close()
    return mid


def insert_ticket(conn, ticket: Dict) -> str:
    tid = str(uuid.uuid4())
    cursor = conn.cursor()
    cursor.execute("""
        INSERT INTO tickets (id, group_id, assigned_agent_id, client_identifier, status, priority,
                             category, conversation_excerpt, response_time_mins, created_at, updated_at)
        VALUES (%s, %s, %s, %s, %s, %s, %s, %s, %s, NOW(), NOW())
    """, (
        tid,
        ticket.get('group_id'),
        ticket.get('assigned_agent_id'),
        ticket.get('client_identifier', 'Unknown'),
        'OPEN',
        ticket.get('priority', 'MEDIUM'),
        ticket.get('category'),
        ticket.get('conversation_excerpt', '')[:500],
        ticket.get('response_time_mins')
    ))
    conn.commit()
    cursor.close()
    return tid

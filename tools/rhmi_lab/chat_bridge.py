#!/usr/bin/env python3
"""Hold one RHMI debug operator session for LAB tab chat (phone ↔ host).

Inbound ``debug_chat_message`` (author ``operator``) is appended to *events* log.
Outbound replies: append JSON lines ``{"text": "..."}`` to *reply_queue*; the bridge
sends them as ``debug_chat_message`` with author ``cursor``.

Used when the human starts in Cursor, opens the debug channel on the phone, then
continues the conversation in the LAB tab while this process keeps TCP open.
"""

from __future__ import annotations

import argparse
import json
import os
import sys
import time
from pathlib import Path

from .client import RhmiDebugClient
from .operator import OperatorSession

DEFAULT_DIR = Path(os.environ.get("LAB_CHAT_BRIDGE_DIR", "~/idrive-lab/tmp/lab-chat-bridge")).expanduser()


def _append_jsonl(path: Path, obj: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("a", encoding="utf-8") as f:
        f.write(json.dumps(obj, ensure_ascii=False) + "\n")


def _read_new_reply_lines(path: Path, offset: int) -> tuple[list[dict], int]:
    if not path.is_file():
        return [], offset
    data = path.read_bytes()
    if offset > len(data):
        offset = 0
    chunk = data[offset:]
    offset = len(data)
    out: list[dict] = []
    for line in chunk.splitlines():
        line = line.strip()
        if not line:
            continue
        try:
            obj = json.loads(line.decode() if isinstance(line, bytes) else line)
        except json.JSONDecodeError:
            continue
        text = obj.get("text")
        if isinstance(text, str) and text.strip():
            out.append(obj)
    return out, offset


def run(host: str, port: int, token: str, bridge_dir: Path, greeting: str, poll_s: float) -> int:
    bridge_dir.mkdir(parents=True, exist_ok=True)
    events = bridge_dir / "events.jsonl"
    reply_queue = bridge_dir / "reply-queue.jsonl"
    state_path = bridge_dir / "state.json"
    pid_path = bridge_dir / "bridge.pid"

    pid_path.write_text(str(os.getpid()), encoding="utf-8")

    client = RhmiDebugClient(host, port, token)
    op = OperatorSession(client)
    op.connect()

    if greeting.strip():
        op.send_chat(greeting.strip())

    state = {
        "host": host,
        "port": port,
        "pid": os.getpid(),
        "debugSessionId": client.debug_session_id,
        "connectedAt": time.time(),
    }
    state_path.write_text(json.dumps(state, indent=2), encoding="utf-8")

    reply_offset = reply_queue.stat().st_size if reply_queue.is_file() else 0
    event_mark = client.event_count()
    last_ping = time.time()

    sys.stderr.write(f"lab-chat-bridge: connected {host}:{port} dir={bridge_dir}\n")

    try:
        while True:
            if time.time() - last_ping >= 45.0:
                client._write_line('{"protocol":1,"type":"debug_ping"}')
                last_ping = time.time()
            for msg in client.drain_events(event_mark):
                event_mark = client.event_count()
                if msg.get("type") != "debug_chat_message":
                    continue
                if msg.get("author") != "operator":
                    continue
                _append_jsonl(events, msg)
                sys.stderr.write(
                    f"lab-chat-bridge: IN  {msg.get('text', '')[:120]!r}\n",
                )

            replies, reply_offset = _read_new_reply_lines(reply_queue, reply_offset)
            for item in replies:
                op.send_chat(item["text"].strip())
                sys.stderr.write(f"lab-chat-bridge: OUT {item['text'][:120]!r}\n")

            time.sleep(poll_s)
    except KeyboardInterrupt:
        return 0
    finally:
        client.close()
        if pid_path.is_file() and pid_path.read_text(encoding="utf-8").strip() == str(os.getpid()):
            pid_path.unlink(missing_ok=True)


def main(argv: list[str] | None = None) -> int:
    p = argparse.ArgumentParser(description="LAB tab chat bridge (holds debug TCP session)")
    p.add_argument("host", nargs="?", default=os.environ.get("RHMI_DEBUG_HOST", "127.0.0.1"))
    p.add_argument("token", nargs="?", default=os.environ.get("RHMI_DEBUG_TOKEN", "-"))
    p.add_argument("--port", type=int, default=int(os.environ.get("RHMI_DEBUG_PORT", "18765")))
    p.add_argument("--dir", type=Path, default=DEFAULT_DIR)
    p.add_argument(
        "--greeting",
        default=os.environ.get(
            "LAB_CHAT_GREETING",
            "cursor ist verbunden — du kannst hier im LAB weiter schreiben.",
        ),
    )
    p.add_argument("--poll", type=float, default=0.15)
    args = p.parse_args(argv)
    return run(args.host, args.port, args.token, args.dir, args.greeting, args.poll)


if __name__ == "__main__":
    raise SystemExit(main())
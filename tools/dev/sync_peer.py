#!/usr/bin/env python3
"""
Development tool: acts as a *second BetterFireTV* speaking the LAN sync protocol, so sync
can be tested against one emulator/TV. Mirrors sync/Household.kt + sync/SyncEngine.kt.

  adb forward tcp:7700 tcp:<port from 'BFTV/Sync: listening on port N'>
  tools/dev/sync_peer.py --code ABCD-EFGH --port 7700 [--favorite pkg] [--title "Test"]
"""
import argparse, hashlib, json, os, socket, struct, sys, time

from cryptography.hazmat.primitives.ciphers.aead import AESGCM

MAGIC = 0x42465456

def key(code: str) -> bytes:
    return hashlib.pbkdf2_hmac("sha1", code.replace("-", "").encode(), b"betterfiretv-household-v1", 20_000, 32)

def seal(k, plain):
    nonce = os.urandom(12)
    return nonce + AESGCM(k).encrypt(nonce, plain, None)

def open_(k, data):
    return AESGCM(k).decrypt(data[:12], data[12:], None)

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--code", required=True)
    ap.add_argument("--host", default="127.0.0.1")
    ap.add_argument("--port", type=int, required=True)
    ap.add_argument("--favorite", action="append", default=[])
    ap.add_argument("--title", help="add a continue-watching entry (test data)")
    ap.add_argument("--background", help="set theme background id")
    a = ap.parse_args()

    now = int(time.time() * 1000) + 60_000  # ahead of the TV so our edits win LWW
    synced = {}
    if a.favorite:
        synced["layout"] = {"value": {"favorites": a.favorite, "hidden": [], "initialized": True}, "ts": now, "origin": "py-peer"}
    if a.background:
        synced["theme"] = {"value": {"background": a.background}, "ts": now, "origin": "py-peer"}
    if a.title:
        eid = "py-" + hashlib.sha1(a.title.encode()).hexdigest()[:10]
        synced["history"] = {eid: {"id": eid, "packageName": "fixture.player", "title": a.title,
                                   "subtitle": "Synced from test peer", "positionMs": 900000, "durationMs": 2400000,
                                   "lastWatched": now, "source": "MEDIA_SESSION", "ts": now, "origin": "py-peer"}}
    msg = json.dumps({"deviceId": "py-peer-0000", "deviceName": "Test peer (sync_peer.py)", "state": synced}).encode()

    k = key(a.code)
    with socket.create_connection((a.host, a.port), timeout=10) as s:
        body = seal(k, msg)
        s.sendall(struct.pack(">ii", MAGIC, len(body)) + body)
        hdr = s.recv(8, socket.MSG_WAITALL)
        magic, n = struct.unpack(">ii", hdr)
        assert magic == MAGIC, "bad magic"
        buf = b""
        while len(buf) < n:
            chunk = s.recv(n - len(buf))
            if not chunk: break
            buf += chunk
    reply = json.loads(open_(k, buf))
    st = reply["state"]
    print("peer:", reply["deviceName"])
    print("favorites:", st["layout"]["value"].get("favorites"))
    print("background:", st["theme"]["value"].get("background"))
    print("history titles:", [e["title"] for e in st.get("history", {}).values() if not e.get("deleted")])

if __name__ == "__main__":
    main()

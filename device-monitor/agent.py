#!/usr/bin/env python3
"""Opt-in companion agent: reports basic device health metadata only."""
import json, os, platform, socket, time, uuid
from urllib.parse import urlparse
from datetime import datetime, timezone
from urllib.request import Request, urlopen
from urllib.error import URLError, HTTPError

SERVER = os.environ.get("SCG_SERVER", "http://127.0.0.1:8787").rstrip("/")
API_KEY = os.environ.get("SCG_API_KEY", "")
INTERVAL = max(10, int(os.environ.get("SCG_INTERVAL", "15")))
AGENT_VERSION = "2.0"

def validate_server_url(url):
    parsed = urlparse(url)
    host = (parsed.hostname or "").lower()
    local = host in ("localhost", "127.0.0.1", "::1")
    if parsed.scheme != "https" and not local:
        raise ValueError("Remote monitoring requires HTTPS. Use https:// for any non-local server; plain HTTP is allowed only for localhost testing.")
    if parsed.scheme not in ("http", "https") or not parsed.netloc:
        raise ValueError("SCG_SERVER must be a valid http://localhost URL or an https:// URL.")

def local_ip():
    try:
        s=socket.socket(socket.AF_INET,socket.SOCK_DGRAM)
        s.connect(("192.0.2.1",80)); ip=s.getsockname()[0]; s.close()
        return ip
    except OSError: return ""

def main():
    print("SHIVAM CYBER GUARD — opt-in device companion")
    print("It sends hostname, OS version, local IP, and timestamps to your configured server.")
    print("It does NOT capture screen, files, passwords, message contents, or arbitrary network traffic.")
    if input("Do you own/administer this device and approve sending this metadata? Type YES: ").strip() != "YES":
        print("Consent not given. Exiting."); return
    if not API_KEY:
        print("Set SCG_API_KEY to the key printed by server.py."); return
    try:
        validate_server_url(SERVER)
    except ValueError as e:
        print("SECURITY CHECK:", e); return
    device_id=str(uuid.uuid5(uuid.NAMESPACE_DNS, socket.gethostname()+"-"+platform.node()))
    payload={"device_id":device_id,"hostname":socket.gethostname(),"system":platform.system(),
      "release":platform.release(),"local_ip":local_ip(),
      "reported_at":datetime.now(timezone.utc).isoformat(timespec="seconds"),"agent_version":AGENT_VERSION}
    print("Reporting only allow-listed health metadata to",SERVER,"every",INTERVAL,"seconds.")
    print("No screen, files, passwords, messages, or packet contents are collected. Press Ctrl+C to stop.")
    while True:
        payload["local_ip"]=local_ip()
        payload["reported_at"]=datetime.now(timezone.utc).isoformat(timespec="seconds")
        req=Request(SERVER+"/api/report",data=json.dumps(payload).encode(),
          headers={"Content-Type":"application/json","X-API-Key":API_KEY},method="POST")
        try:
            with urlopen(req,timeout=8) as response: print("Report accepted:",response.status,payload["reported_at"])
        except (URLError,HTTPError,TimeoutError) as e: print("Report failed:",e)
        time.sleep(INTERVAL)

if __name__=="__main__":
    try: main()
    except KeyboardInterrupt: print("\\nStopped.")

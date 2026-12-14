#!/usr/bin/env python3
"""Consent-based device health dashboard. No packet capture or private payload collection."""
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlparse
import json, os, secrets, threading, re
from datetime import datetime, timezone

API_KEY = os.environ.get("SCG_API_KEY") or secrets.token_urlsafe(24)
HOST = os.environ.get("SCG_HOST", "127.0.0.1")
PORT = int(os.environ.get("SCG_PORT", "8787"))
DEVICES = {}
LOCK = threading.Lock()
MAX_DEVICES = 500
DEVICE_ID_RE = re.compile(r"^[A-Za-z0-9._:-]{1,200}$")

DASHBOARD = r"""<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Shivam Cyber Guard — Device Monitor</title>
<style>
:root{color-scheme:dark;font-family:system-ui,Segoe UI,sans-serif;background:#07111f;color:#e8f1ff}
body{margin:0;padding:24px;max-width:1200px;margin-inline:auto}h1{margin-bottom:4px}
.muted{color:#9fb2cc}.panel{background:#101f33;border:1px solid #233a56;border-radius:14px;padding:18px;margin:18px 0}
input,button{font:inherit;border-radius:8px;padding:10px;border:1px solid #35516f;background:#091727;color:#e8f1ff}
button{background:#176cbe;cursor:pointer}.forget{background:#542026;border-color:#a74646;padding:6px 9px;font-size:12px}.grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(190px,1fr));gap:12px}
.stat{padding:14px;background:#0a192b;border-radius:10px}.stat strong{display:block;font-size:1.4rem;margin-top:4px}
table{width:100%;border-collapse:collapse}th,td{text-align:left;padding:10px;border-bottom:1px solid #233a56;overflow-wrap:anywhere}
.wrap{overflow:auto}.ok{color:#65e6ac}.warn{color:#ffd27a}
</style></head><body>
<h1>🛡️ SHIVAM CYBER GUARD</h1><div class="muted">Consent-based device health monitor</div>
<div class="panel"><b>Dashboard access</b><p class="muted">Enter the shared API key configured on the server. Data is held in server memory only.</p>
<input id="key" type="password" placeholder="SCG API key" autocomplete="off"><button id="save">Connect dashboard</button>
<span id="status" class="muted">Not connected</span></div>
<div class="grid"><div class="stat">Registered devices<strong id="count">0</strong></div><div class="stat">Last update<strong id="last">—</strong></div><div class="stat">Data mode<strong>Health telemetry</strong></div></div>
<div class="panel"><h2>Registered devices</h2><div class="muted">Only devices running the companion agent after local owner approval appear here.</div>
<div class="wrap"><table><thead><tr><th>Device</th><th>Operating system</th><th>Local IP</th><th>Agent time</th><th>Last seen</th><th>Health</th><th>Action</th></tr></thead><tbody id="rows"><tr><td colspan="7">Connect to load data.</td></tr></tbody></table></div></div>
<div class="panel"><h2>Recent reports received by this server</h2><div class="muted">This shows telemetry submitted by the companion agent—not all network traffic from the device.</div><div id="reports">No reports yet.</div></div>
<script>
const $=id=>document.getElementById(id); let apiKey="";
$("save").onclick=()=>{apiKey=$("key").value.trim();if(!apiKey){$("status").textContent=" Enter API key";return;}refresh();};
async function refresh(){try{const r=await fetch("/api/devices",{headers:{"X-API-Key":apiKey}});if(!r.ok)throw Error(r.status===401?"Invalid API key":"Server error "+r.status);
const d=await r.json();$("status").textContent=" Connected • auto-refreshing";$("status").className="ok";$("count").textContent=d.devices.length;
$("last").textContent=d.devices.length?new Date(Math.max(...d.devices.map(x=>Date.parse(x.received_at)))).toLocaleTimeString():"—";
$("rows").innerHTML=d.devices.length?d.devices.map(x=>{const age=Math.max(0,Date.now()-Date.parse(x.received_at));const online=Number.isFinite(age)&&age<45000;return '<tr><td>'+esc(x.hostname)+'<br><span class="muted">'+esc(x.device_id)+'</span></td><td>'+esc(x.system)+' '+esc(x.release)+'</td><td>'+esc(x.local_ip||"not reported")+'</td><td>'+esc(x.reported_at||"—")+'</td><td>'+esc(x.received_at)+'</td><td class="'+(online?"ok":"warn")+'">'+(online?"● Recent":"● Stale")+'</td><td><button class="forget" data-id="'+esc(x.device_id)+'" type="button">Forget</button></td></tr>'}).join(""):'<tr><td colspan="7">No devices have reported yet.</td></tr>';
$("rows").querySelectorAll("button.forget").forEach(b=>b.onclick=async()=>{const id=b.dataset.id;if(!confirm("Remove this device record from server memory? This does not uninstall its agent."))return;b.disabled=true;try{const r=await fetch("/api/devices/"+encodeURIComponent(id),{method:"DELETE",headers:{"X-API-Key":apiKey}});if(!r.ok)throw Error("Could not remove record ("+r.status+")");await refresh()}catch(e){alert(e.message);b.disabled=false}});
$("reports").innerHTML=d.devices.length?d.devices.slice().reverse().map(x=>'<div class="stat" style="margin:8px 0"><b>'+esc(x.hostname)+'</b> <span class="muted">'+esc(x.received_at)+'</span><pre>'+esc(JSON.stringify({system:x.system,release:x.release,local_ip:x.local_ip,agent_version:x.agent_version},null,2))+'</pre></div>').join(""):"No reports yet.";
}catch(e){$("status").textContent=" "+e.message;$("status").className="warn";}}
function esc(v){return String(v??"").replace(/[&<>"']/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]));}
setInterval(()=>{if(apiKey)refresh()},5000);
</script></body></html>"""

class Handler(BaseHTTPRequestHandler):
    def send_security_headers(self):
        self.send_header("X-Content-Type-Options", "nosniff")
        self.send_header("X-Frame-Options", "DENY")
        self.send_header("Referrer-Policy", "no-referrer")
        self.send_header("Content-Security-Policy", "default-src 'self'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; connect-src 'self'; base-uri 'none'; frame-ancestors 'none'")
        self.send_header("Cache-Control", "no-store")

    def send_json(self, status, obj):
        body = json.dumps(obj).encode()
        self.send_response(status); self.send_header("Content-Type","application/json; charset=utf-8")
        self.send_header("Content-Length",str(len(body))); self.send_security_headers()
        self.end_headers(); self.wfile.write(body)
    def authorized(self):
        return secrets.compare_digest(self.headers.get("X-API-Key",""), API_KEY)
    def do_GET(self):
        path=urlparse(self.path).path
        if path == "/":
            body=DASHBOARD.encode()
            self.send_response(200); self.send_header("Content-Type","text/html; charset=utf-8")
            self.send_header("Content-Length",str(len(body))); self.send_security_headers()
            self.end_headers(); self.wfile.write(body); return
        if path == "/api/devices":
            if not self.authorized(): return self.send_json(401,{"error":"Unauthorized"})
            with LOCK: devices=list(DEVICES.values())
            return self.send_json(200,{"devices":devices})
        self.send_json(404,{"error":"Not found"})
    def do_DELETE(self):
        prefix="/api/devices/"
        path=urlparse(self.path).path
        if not path.startswith(prefix): return self.send_json(404,{"error":"Not found"})
        if not self.authorized(): return self.send_json(401,{"error":"Unauthorized"})
        device_id=path[len(prefix):]
        if not DEVICE_ID_RE.fullmatch(device_id): return self.send_json(400,{"error":"Invalid device ID"})
        with LOCK: existed=DEVICES.pop(device_id,None) is not None
        return self.send_json(200,{"ok":True,"removed":existed})
    def do_POST(self):
        if urlparse(self.path).path != "/api/report": return self.send_json(404,{"error":"Not found"})
        if not self.authorized(): return self.send_json(401,{"error":"Unauthorized"})
        try:
            n=int(self.headers.get("Content-Length","0"))
            if n < 2 or n > 16384: return self.send_json(413,{"error":"Invalid report size"})
            if "application/json" not in self.headers.get("Content-Type","").lower():
                return self.send_json(415,{"error":"Content-Type must be application/json"})
            data=json.loads(self.rfile.read(n))
            required=("device_id","hostname","system","release","reported_at")
            if not isinstance(data,dict) or not all(isinstance(data.get(k),str) and data[k].strip() for k in required):
                return self.send_json(400,{"error":"Missing or invalid fields"})
            if not DEVICE_ID_RE.fullmatch(data["device_id"]): return self.send_json(400,{"error":"Invalid device ID"})
            allowed=("device_id","hostname","system","release","local_ip","reported_at","agent_version")
            clean={k:str(data.get(k,""))[:200] for k in allowed}
            clean["received_at"]=datetime.now(timezone.utc).isoformat(timespec="seconds")
            with LOCK:
                if clean["device_id"] not in DEVICES and len(DEVICES)>=MAX_DEVICES:
                    return self.send_json(503,{"error":"Device registry is full; forget stale devices first"})
                DEVICES[clean["device_id"]]=clean
            return self.send_json(200,{"ok":True,"received_at":clean["received_at"]})
        except (ValueError, json.JSONDecodeError): return self.send_json(400,{"error":"Invalid JSON"})
    def log_message(self, fmt, *args): print("%s - %s"%(self.client_address[0],fmt%args))

if __name__=="__main__":
    print("SHIVAM CYBER GUARD monitor")
    print("Dashboard: http://127.0.0.1:%s/"%PORT)
    print("API key (share only with devices you authorize): %s"%API_KEY)
    print("Memory-only storage. Do not expose publicly without HTTPS and access controls.")
    ThreadingHTTPServer((HOST,PORT),Handler).serve_forever()

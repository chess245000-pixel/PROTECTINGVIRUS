# SHIVAM CYBER GUARD — opt-in device monitor

This consent-based starter application includes a dashboard/API server and a companion agent. The owner/admin must approve the agent locally on each device.

## Features
- Shows a device after its companion agent has been run and the owner types YES.
- Reports hostname, OS/release, local IP, agent version, and timestamps every 15 seconds.
- Displays the latest report received by the server.
- Requires a shared API key for reports and dashboard API access.
- Keeps reports in server memory only; restarting the server clears them.

## Limits
It cannot discover every phone/laptop from a browser, inspect all outbound traffic, read private server payloads, or capture a device screen. It does not collect passwords, files, messages, or packet contents. For analytics on a server you own, instrument that server and log only necessary, privacy-safe request metadata.

## Run locally (Python 3.9+; no third-party packages)
1. Open a terminal in this folder.
2. Run: python server.py
3. The server prints an API key and dashboard address.
4. Windows PowerShell, in a second terminal:
   $env:SCG_API_KEY="PASTE_THE_KEY_PRINTED_BY_SERVER"
   $env:SCG_SERVER="http://127.0.0.1:8787"
   python agent.py
5. macOS/Linux:
   export SCG_API_KEY="PASTE_THE_KEY_PRINTED_BY_SERVER"
   export SCG_SERVER="http://127.0.0.1:8787"
   python3 agent.py
6. Open http://127.0.0.1:8787/ on the server computer and enter the same API key.
7. For another authorized device on the same network, run the agent there, set SCG_SERVER to the server computer's LAN address, and configure the same SCG_API_KEY. Allow the server through the local firewall only on the trusted network.

## Remote deployment warning
GitHub Pages serves static files only; it cannot run this Python API. A remote server needs a separate Python-capable host and HTTPS. Do not expose this starter server directly to the public internet as-is; use HTTPS, firewall restrictions, secret management, rate limits, and proper user authentication first. Never put the API key in public HTML or GitHub Pages source.

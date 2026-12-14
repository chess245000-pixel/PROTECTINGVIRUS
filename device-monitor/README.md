# SHIVAM CYBER GUARD — Device Monitor v2

A consent-based health telemetry dashboard for devices you own or administer. It is not a covert scanner, remote-control tool, or packet sniffer.

## What's improved
- Owner must type `YES` on each device before its companion agent sends reports.
- Minimal allow-listed telemetry only: hostname, OS/release, local IP, agent version, and timestamps.
- API key authentication uses constant-time comparison; API responses disable caching.
- Security headers include no-sniff, frame restrictions, no-referrer, and a restrictive Content Security Policy.
- JSON content-type, payload-size, required-field, device-ID, and registry-size validation.
- Dashboard marks recently reporting devices as `Recent` and devices older than 45 seconds as `Stale` (a status estimate, not proof the device is offline).
- Dashboard includes an authenticated `Forget` action after confirmation; it removes only the server's in-memory record and does not stop/uninstall the companion agent.
- Dashboard API supports authenticated removal of a device's in-memory record (`DELETE /api/devices/<device_id>`).
- Server stores telemetry in memory only; restarting it clears the registry.
- Companion agent v2 blocks plain HTTP to non-local hosts; remote telemetry must use HTTPS.
- Device monitor never captures screen, files, passwords, messages, or arbitrary network packet contents.

## Run locally (Python 3.9+; no third-party packages)
1. Open a terminal in this folder.
2. Run `python server.py`.
3. Copy the API key printed by the server.
4. Windows PowerShell, in a second terminal:
   ```powershell
   $env:SCG_API_KEY="PASTE_THE_KEY_PRINTED_BY_SERVER"
   $env:SCG_SERVER="http://127.0.0.1:8787"
   python agent.py
   ```
5. macOS/Linux:
   ```bash
   export SCG_API_KEY="PASTE_THE_KEY_PRINTED_BY_SERVER"
   export SCG_SERVER="http://127.0.0.1:8787"
   python3 agent.py
   ```
6. Open `http://127.0.0.1:8787/` on the server computer and enter the same API key.
7. To register another authorized device, run the agent locally on that device. The owner must type `YES`. For remote/LAN use, deploy behind a properly configured HTTPS reverse proxy and set `SCG_SERVER` to its `https://` URL.

## Security boundaries
- GitHub Pages is static hosting and cannot run this Python API or collect live telemetry by itself.
- The server binds to `127.0.0.1` by default. Keep that default for local testing.
- Do not expose this development server directly to the public internet. For remote access, use a production WSGI/ASGI server or hardened reverse proxy, HTTPS, firewall rules, secret management, rate limiting, and proper user authentication.
- Never put the API key in public HTML, a public repository, or a URL. Use a unique secret and rotate it if exposed.
- Telemetry contains device-identifying information. Only enroll devices with informed permission, collect only what is needed, and protect dashboard access.
- This starter is a local prototype, not a certified security product. It has not undergone a penetration test or production deployment review.

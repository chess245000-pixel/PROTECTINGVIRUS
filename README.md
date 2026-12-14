# Shivam Cyber Guard — Bluetooth Device Picker

A browser-only page with a native Bluetooth device picker, selected-device display, an optional Bluetooth GATT connection request, and a button to share the website link with the device owner.

## Use
1. Publish the page on GitHub Pages or another HTTPS host.
2. Open it in a supported browser/operating system with Bluetooth enabled.
3. Choose **Choose Bluetooth device** and select a device in the browser's picker.
4. If available, choose **Connect to selected device** to request a GATT connection.
5. Use **Share website link** or **Copy website link** to send the site URL to the other device owner. That person must open the page on their own device.

## Limitations and privacy
- The web Bluetooth picker does not enumerate every nearby phone. A device name is only shown if exposed to the browser.
- The site cannot guarantee or enforce a 10-metre radius; real Bluetooth range varies by hardware and environment.
- Bluetooth pairing/connection does not provide screen, messages, photos, contacts, files, or full phone access.
- Remote screen sharing/device management requires a separate supported application or service installed/started with the target owner's explicit consent and operating-system permissions.
- Web Bluetooth support depends on browser and operating system and generally requires HTTPS or localhost. iOS generally does not support Web Bluetooth.
- The page does not upload or collect selected device details. Use only with devices you own or have permission to connect to.

# SHIVAM CYBER GUARD — Bluetooth Name Picker

A browser-only HTML page that lets the user open the browser's Bluetooth device picker and see the name of a device they explicitly select.

## Use it
1. Open the site over HTTPS (GitHub Pages is suitable) in a supported Chromium browser such as Chrome or Edge.
2. Turn on Bluetooth.
3. Click **Choose Bluetooth device** and select a device in the browser's own picker.
4. The page displays the name if the device exposes one. If supported, choose **Connect to selected device** to request a Bluetooth GATT connection.

## Important limitations
- This does not silently scan every nearby phone or produce a complete list of all nearby devices.
- The browser's native picker controls which devices are shown and requires the user to select one.
- Device names may be missing; a displayed name does not prove the exact phone model.
- Web Bluetooth requires a supported browser and secure context (HTTPS or localhost). Support varies by operating system; iOS generally does not support Web Bluetooth.
- The page does not access messages, photos, contacts, or other private phone data, and does not send device details to a server.

Use only with devices you own or have permission to connect to.

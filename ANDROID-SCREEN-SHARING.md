# Shivam Cyber Guard — Android screen sharing

## Current website

The published `index.html` contains a browser Bluetooth device picker and a consent-based screen-sharing interface. It is not a full Android remote-support app.

## Important technical limitation

Bluetooth pairing does not grant access to an Android phone's display. Web Bluetooth can request access to supported Bluetooth GATT devices, but it cannot enumerate every nearby phone or open a phone's screen. Browser `getDisplayMedia()` support on Android is limited and generally cannot be relied on to capture the entire Android device screen from a mobile webpage.

## What is required for reliable Android screen sharing

A separate Android companion app is required. It should:

1. Be installed and opened by the phone owner.
2. Display a clear screen-sharing request and explain what will be shared.
3. Use Android's `MediaProjection` API and the system consent dialog before capturing the display.
4. Stream the approved display to the laptop over an authenticated WebRTC connection, usually using Wi-Fi or the internet rather than Bluetooth for video transport.
5. Show a persistent sharing indicator and provide an obvious Stop button; stop the stream when the owner revokes permission or the app ends.
6. Avoid hidden capture, silent startup, or access to unrelated phone data.

## Permissions and APIs

- Bluetooth permissions depend on Android version and are only needed if the app uses Bluetooth discovery or communication.
- `MediaProjection` requires explicit system approval for each screen-capture session; it is not a normal permission that a website can silently grant.
- Network access is needed for a Wi-Fi/WebRTC stream.
- Camera and microphone permissions are not required for screen-only sharing.

## How to test the current website

1. Open the published GitHub Pages site in a supported desktop Chromium browser over HTTPS.
2. Select a compatible Bluetooth device through the browser picker. A device appearing in the picker does not guarantee it exposes a usable GATT service.
3. For screen sharing, use a browser/device that actually supports `getDisplayMedia()`. On Android, the whole-phone screen capture flow may be unavailable; use a dedicated, trusted screen-sharing app or build the companion app described above.
4. Only share with a person you trust. Use temporary session codes privately and stop sharing when finished.

## Project links

- Website: https://chess245000-pixel.github.io/PROTECTINGVIRUS/
- Repository: https://github.com/chess245000-pixel/PROTECTINGVIRUS

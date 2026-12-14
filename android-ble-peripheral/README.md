# SCG Phone BLE Peripheral (Android companion)

This optional native Android app advertises a small Bluetooth Low Energy (BLE) GATT service so a compatible browser on another device can discover and connect to this phone.

## What it does
- Advertises the service UUID `7c2e0001-8f2a-4c6d-a3b1-5e7d9a0c1000`.
- Exposes one read-only status characteristic (`7c2e0002-8f2a-4c6d-a3b1-5e7d9a0c1000`) that returns `SCG BLE Peripheral Ready`.
- Requests Android Bluetooth permissions and gives the phone owner visible Start/Stop controls.
- Does **not** capture or send the screen, read messages/files, or expose private phone data.

## Build and install
1. Open this `android-ble-peripheral` folder as a project in Android Studio.
2. Use JDK 17 and install Android SDK Platform 35 plus the Android Gradle plugin dependencies when prompted.
3. Build and run the `app` configuration on your own Android phone. The repository includes a GitHub Actions workflow that checks the website's inline JavaScript and attempts to build a debug APK whenever relevant files change. If the workflow passes, download the `scg-phone-ble-debug-apk` artifact from that run's Actions page; the artifact is a test/debug build, not a Play Store release.
4. On the phone, tap **Start BLE Peripheral** and approve the requested Bluetooth permissions.
5. Keep the app open. On another device, open the HTTPS SHIVAM CYBER GUARD website in a Web Bluetooth-compatible browser, open **Bluetooth Discovery**, tap the picker button, and select the phone.
6. Tap **Pair / Connect selected device** on the website. The browser may display the name as the phone's Bluetooth name; it may not include “SCG”.

## Automated checks and device testing
- The automated workflow checks JavaScript syntax and expected BLE UUID wiring, then runs the Android Gradle debug build.
- The workflow uses the current Android SDK setup action and publishes a debug APK artifact only if the Android build succeeds.
- These checks cannot verify radio behavior on a real phone. A physical-device test is still needed to confirm the phone advertises, appears in the browser picker, connects, and returns the status characteristic.

## Important limits
- GitHub Pages cannot run Android native Bluetooth code; this companion app must be installed separately.
- Android manufacturer software and Bluetooth hardware may disable or limit peripheral advertising. If the app reports advertising failure, this phone may not support the needed mode.
- Web Bluetooth requires a supported browser, HTTPS, and a user gesture to open the device chooser. The user must explicitly select the phone and approve the connection.
- This is BLE GATT status communication only, not live screen/video transport. Screen sharing remains a separate, owner-approved feature and uses the website's WebRTC flow where supported.
- Stop advertising when finished. This app does not run a hidden/background monitoring service.

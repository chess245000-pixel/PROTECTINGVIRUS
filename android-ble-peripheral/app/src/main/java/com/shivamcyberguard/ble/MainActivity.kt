package com.shivamcyberguard.ble

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattServer
import android.bluetooth.BluetoothGattServerCallback
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.ParcelUuid
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.nio.charset.StandardCharsets
import java.util.UUID

class MainActivity : Activity() {
    companion object {
        private val SERVICE_UUID: UUID = UUID.fromString("7c2e0001-8f2a-4c6d-a3b1-5e7d9a0c1000")
        private val STATUS_UUID: UUID = UUID.fromString("7c2e0002-8f2a-4c6d-a3b1-5e7d9a0c1000")
        private val PHONE_INFO_UUID: UUID = UUID.fromString("7c2e0003-8f2a-4c6d-a3b1-5e7d9a0c1000")
        private const val PERMISSION_REQUEST = 45
    }

    private lateinit var statusText: TextView
    private lateinit var startButton: Button
    private lateinit var stopButton: Button
    private var gattServer: BluetoothGattServer? = null
    private var advertiseCallback: AdvertiseCallback? = null
    private var isAdvertising = false
    private var isStarting = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        updateStatus("Stopped. Tap Start BLE Peripheral to advertise this phone to a compatible nearby browser.")
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 32, 28, 32)
        }
        statusText = TextView(this).apply {
            textSize = 17f
            gravity = Gravity.CENTER
        }
        startButton = Button(this).apply {
            text = "Start BLE Peripheral"
            setOnClickListener { requestPermissionsThenStart() }
        }
        stopButton = Button(this).apply {
            text = "Stop BLE Peripheral"
            isEnabled = false
            setOnClickListener { stopPeripheral() }
        }
        root.addView(statusText, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(startButton, LinearLayout.LayoutParams(-1, -2))
        root.addView(stopButton, LinearLayout.LayoutParams(-1, -2))
        setContentView(root)
    }

    private fun requiredPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_ADVERTISE, Manifest.permission.BLUETOOTH_CONNECT)
        } else emptyArray()

    private fun hasRequiredPermissions(): Boolean =
        requiredPermissions().all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    private fun requestPermissionsThenStart() {
        val required = requiredPermissions()
        if (required.isNotEmpty() && !hasRequiredPermissions()) {
            requestPermissions(required, PERMISSION_REQUEST)
            return
        }
        startPeripheral()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERMISSION_REQUEST) {
            if (hasRequiredPermissions()) startPeripheral()
            else updateStatus("Bluetooth permission denied. Nothing is being advertised.")
        }
    }

    private fun startPeripheral() {
        if (isAdvertising || isStarting) {
            updateStatus("BLE peripheral is already starting or advertising. Keep this app open while connecting.")
            return
        }

        val manager = getSystemService(BLUETOOTH_SERVICE) as BluetoothManager
        val adapter: BluetoothAdapter? = try {
            manager.adapter
        } catch (error: SecurityException) {
            updateStatus("Android denied Bluetooth access. Grant Nearby devices permissions and retry.")
            return
        }

        if (adapter == null || !adapter.isEnabled) {
            updateStatus("Bluetooth is unavailable or switched off. Turn it on in Android settings, then retry.")
            return
        }

        val advertiser = try {
            adapter.bluetoothLeAdvertiser
        } catch (error: SecurityException) {
            updateStatus("Android denied BLE advertising access. Check Nearby devices permissions.")
            return
        }
        if (advertiser == null) {
            updateStatus("This phone does not expose BLE advertising/peripheral mode. The website cannot enable unsupported hardware.")
            return
        }

        val service = BluetoothGattService(SERVICE_UUID, BluetoothGattService.SERVICE_TYPE_PRIMARY)
        service.addCharacteristic(
            BluetoothGattCharacteristic(
                STATUS_UUID,
                BluetoothGattCharacteristic.PROPERTY_READ,
                BluetoothGattCharacteristic.PERMISSION_READ
            )
        )
        // Public make/model metadata only; no private phone data is exposed.
        service.addCharacteristic(
            BluetoothGattCharacteristic(
                PHONE_INFO_UUID,
                BluetoothGattCharacteristic.PROPERTY_READ,
                BluetoothGattCharacteristic.PERMISSION_READ
            )
        )

        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
            .setConnectable(true)
            .setTimeout(0)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_MEDIUM)
            .build()
        val advertisement = AdvertiseData.Builder()
            .addServiceUuid(ParcelUuid(SERVICE_UUID))
            .setIncludeDeviceName(false)
            .build()
        val scanResponse = AdvertiseData.Builder()
            .setIncludeDeviceName(true)
            .build()

        val callback = object : AdvertiseCallback() {
            override fun onStartSuccess(settingsInEffect: AdvertiseSettings) {
                isStarting = false
                isAdvertising = true
                runOnUiThread {
                    startButton.isEnabled = false
                    stopButton.isEnabled = true
                    updateStatus("ADVERTISING: SCG Phone Peripheral (${Build.MANUFACTURER} ${Build.MODEL}). On another device, open the website and tap Find SCG Phone (BLE). Public make/model and readiness status only.")
                }
            }

            override fun onStartFailure(errorCode: Int) {
                isStarting = false
                isAdvertising = false
                try { gattServer?.close() } catch (_: Exception) {}
                gattServer = null
                runOnUiThread {
                    startButton.isEnabled = true
                    stopButton.isEnabled = false
                    updateStatus("BLE advertising failed (code $errorCode). This phone/OS may not support peripheral advertising, or another app may be using it. No connection is active.")
                }
            }
        }
        advertiseCallback = callback

        try {
            gattServer = manager.openGattServer(this, object : BluetoothGattServerCallback() {
                override fun onServiceAdded(status: Int, addedService: BluetoothGattService) {
                    if (addedService.uuid != SERVICE_UUID) return
                    if (!isStarting) {
                        // The user may have stopped or left the app while Android was registering the service.
                        try { gattServer?.close() } catch (_: Exception) {}
                        gattServer = null
                        return
                    }
                    if (status != BluetoothGatt.GATT_SUCCESS) {
                        isStarting = false
                        try { gattServer?.close() } catch (_: Exception) {}
                        gattServer = null
                        runOnUiThread {
                            startButton.isEnabled = true
                            stopButton.isEnabled = false
                            updateStatus("Android could not register the SCG GATT service (status $status). Restart the app and retry.")
                        }
                        return
                    }

                    // Android adds GATT services asynchronously. Start advertising only after registration succeeds.
                    try {
                        advertiser.startAdvertising(settings, advertisement, scanResponse, callback)
                    } catch (error: SecurityException) {
                        isStarting = false
                        try { gattServer?.close() } catch (_: Exception) {}
                        gattServer = null
                        runOnUiThread {
                            startButton.isEnabled = true
                            stopButton.isEnabled = false
                            updateStatus("Android blocked BLE advertising. Check Nearby devices permissions and retry.")
                        }
                    } catch (error: Exception) {
                        isStarting = false
                        try { gattServer?.close() } catch (_: Exception) {}
                        gattServer = null
                        runOnUiThread {
                            startButton.isEnabled = true
                            stopButton.isEnabled = false
                            updateStatus("Could not start BLE advertising: ${error.message ?: "unknown error"}")
                        }
                    }
                }

                override fun onConnectionStateChange(
                    device: android.bluetooth.BluetoothDevice,
                    status: Int,
                    newState: Int
                ) {
                    runOnUiThread {
                        if (newState == BluetoothGatt.STATE_CONNECTED) {
                            updateStatus("Connected to a browser/device. Only the public SCG readiness status is exposed.")
                        } else if (isAdvertising) {
                            updateStatus("Advertising SCG Phone Peripheral. No screen, files, messages, or private data are exposed.")
                        }
                    }
                }

                override fun onCharacteristicReadRequest(
                    device: android.bluetooth.BluetoothDevice,
                    requestId: Int,
                    offset: Int,
                    characteristic: BluetoothGattCharacteristic
                ) {
                    val textValue = when (characteristic.uuid) {
                        STATUS_UUID -> "SCG BLE Peripheral Ready"
                        PHONE_INFO_UUID -> "${Build.MANUFACTURER} ${Build.MODEL}".trim()
                        else -> {
                            gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_REQUEST_NOT_SUPPORTED, offset, null)
                            return
                        }
                    }
                    val value = textValue.toByteArray(StandardCharsets.UTF_8)
                    val response = if (offset in 0..value.size) value.copyOfRange(offset, value.size) else null
                    val result = if (response == null) BluetoothGatt.GATT_INVALID_OFFSET else BluetoothGatt.GATT_SUCCESS
                    gattServer?.sendResponse(device, requestId, result, offset, response)
                }
            })

            if (gattServer == null) {
                isStarting = false
                updateStatus("Android could not open a BLE GATT server. Try another device or Android version.")
                return
            }

            isStarting = true
            startButton.isEnabled = false
            updateStatus("Registering SCG BLE service… Advertising will begin only after Android confirms service registration.")
            val queued = gattServer?.addService(service) == true
            if (!queued) {
                isStarting = false
                try { gattServer?.close() } catch (_: Exception) {}
                gattServer = null
                startButton.isEnabled = true
                updateStatus("Android rejected the SCG GATT service. Restart the app and retry.")
            }
        } catch (error: SecurityException) {
            isStarting = false
            try { gattServer?.close() } catch (_: Exception) {}
            gattServer = null
            startButton.isEnabled = true
            updateStatus("Android denied BLE server access. Grant Bluetooth permissions and retry.")
        } catch (error: Exception) {
            isStarting = false
            try { gattServer?.close() } catch (_: Exception) {}
            gattServer = null
            startButton.isEnabled = true
            updateStatus("Could not initialize BLE service: ${error.message ?: "unknown error"}")
        }
    }

    private fun stopPeripheral() {
        try {
            if (hasRequiredPermissions()) {
                val adapter = (getSystemService(BLUETOOTH_SERVICE) as BluetoothManager).adapter
                advertiseCallback?.let { adapter?.bluetoothLeAdvertiser?.stopAdvertising(it) }
            }
        } catch (_: Exception) {
            // Continue cleanup even if Bluetooth was disabled or permission was revoked.
        }
        advertiseCallback = null
        isAdvertising = false
        isStarting = false
        try { gattServer?.close() } catch (_: Exception) {}
        gattServer = null
        if (::startButton.isInitialized) startButton.isEnabled = true
        if (::stopButton.isInitialized) stopButton.isEnabled = false
        if (::statusText.isInitialized) updateStatus("Stopped. This phone is no longer advertising the SCG BLE service.")
    }

    private fun updateStatus(message: String) {
        statusText.text = message
    }

    override fun onDestroy() {
        stopPeripheral()
        super.onDestroy()
    }
}

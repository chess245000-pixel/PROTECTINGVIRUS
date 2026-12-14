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
        // Must match the optional service UUID requested by index.html.
        private val SERVICE_UUID: UUID = UUID.fromString("7c2e0001-8f2a-4c6d-a3b1-5e7d9a0c1000")
        private val STATUS_UUID: UUID = UUID.fromString("7c2e0002-8f2a-4c6d-a3b1-5e7d9a0c1000")
        private const val PERMISSION_REQUEST = 45
    }

    private lateinit var statusText: TextView
    private lateinit var startButton: Button
    private lateinit var stopButton: Button
    private var gattServer: BluetoothGattServer? = null
    private var advertiseCallback: AdvertiseCallback? = null
    private var isAdvertising = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        updateStatus("Stopped. Tap Start BLE Peripheral to advertise this phone to nearby compatible BLE browsers.")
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

    private fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_ADVERTISE, Manifest.permission.BLUETOOTH_CONNECT)
        } else emptyArray()
    }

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
            else updateStatus("Bluetooth permission was denied. Nothing is being advertised.")
        }
    }

    private fun startPeripheral() {
        if (isAdvertising) {
            updateStatus("Already advertising. Keep this app open, then use the website's Bluetooth picker.")
            return
        }
        val manager = getSystemService(BLUETOOTH_SERVICE) as BluetoothManager
        val adapter: BluetoothAdapter? = manager.adapter
        if (adapter == null || !adapter.isEnabled) {
            updateStatus("Bluetooth is unavailable or switched off. Turn Bluetooth on in Android settings, then retry.")
            return
        }
        val advertiser = adapter.bluetoothLeAdvertiser
        if (advertiser == null) {
            updateStatus("This phone does not expose BLE advertising. This app cannot enable peripheral mode on unsupported hardware.")
            return
        }

        val service = BluetoothGattService(SERVICE_UUID, BluetoothGattService.SERVICE_TYPE_PRIMARY)
        val statusCharacteristic = BluetoothGattCharacteristic(
            STATUS_UUID,
            BluetoothGattCharacteristic.PROPERTY_READ,
            BluetoothGattCharacteristic.PERMISSION_READ
        )
        service.addCharacteristic(statusCharacteristic)

        gattServer = manager.openGattServer(this, object : BluetoothGattServerCallback() {
            override fun onConnectionStateChange(device: android.bluetooth.BluetoothDevice, status: Int, newState: Int) {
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
                if (characteristic.uuid != STATUS_UUID) {
                    gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_REQUEST_NOT_SUPPORTED, offset, null)
                    return
                }
                val value = "SCG BLE Peripheral Ready".toByteArray(StandardCharsets.UTF_8)
                val response = if (offset in 0..value.size) value.copyOfRange(offset, value.size) else null
                val result = if (response == null) BluetoothGatt.GATT_INVALID_OFFSET else BluetoothGatt.GATT_SUCCESS
                gattServer?.sendResponse(device, requestId, result, offset, response)
            }
        })

        if (gattServer == null || gattServer?.addService(service) != true) {
            gattServer?.close()
            gattServer = null
            updateStatus("Could not create the BLE GATT service on this phone.")
            return
        }

        val callback = object : AdvertiseCallback() {
            override fun onStartSuccess(settingsInEffect: AdvertiseSettings) {
                isAdvertising = true
                runOnUiThread {
                    startButton.isEnabled = false
                    stopButton.isEnabled = true
                    updateStatus("ADVERTISING: SCG Phone Peripheral. Now open the SHIVAM CYBER GUARD website on another device and choose this phone in the BLE picker. Keep this app open.")
                }
            }

            override fun onStartFailure(errorCode: Int) {
                isAdvertising = false
                gattServer?.close()
                gattServer = null
                runOnUiThread {
                    startButton.isEnabled = true
                    stopButton.isEnabled = false
                    updateStatus("BLE advertising failed (code $errorCode). Try turning Bluetooth off/on, close other BLE apps, and retry.")
                }
            }
        }
        advertiseCallback = callback
        try {
            val settings = AdvertiseSettings.Builder()
                .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
                .setConnectable(true)
                .setTimeout(0)
                .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_MEDIUM)
                .build()
            val data = AdvertiseData.Builder()
                .addServiceUuid(ParcelUuid(SERVICE_UUID))
                .setIncludeDeviceName(false)
                .build()
            val scanResponse = AdvertiseData.Builder()
                .setIncludeDeviceName(true)
                .build()
            advertiser.startAdvertising(settings, data, scanResponse, callback)
        } catch (security: SecurityException) {
            gattServer?.close()
            gattServer = null
            updateStatus("Android blocked Bluetooth advertising. Check nearby-device permissions and retry.")
        } catch (error: Exception) {
            gattServer?.close()
            gattServer = null
            updateStatus("Could not start BLE advertising: ${error.message ?: "unknown error"}")
        }
    }

    private fun stopPeripheral() {
        val adapter = (getSystemService(BLUETOOTH_SERVICE) as BluetoothManager).adapter
        try {
            if (hasRequiredPermissions()) {
                advertiseCallback?.let { adapter?.bluetoothLeAdvertiser?.stopAdvertising(it) }
            }
        } catch (_: Exception) {
            // Cleanup continues even if the OS has already stopped advertising.
        }
        advertiseCallback = null
        isAdvertising = false
        try { gattServer?.close() } catch (_: Exception) {}
        gattServer = null
        startButton.isEnabled = true
        stopButton.isEnabled = false
        updateStatus("Stopped. This phone is no longer advertising the SCG BLE service.")
    }

    private fun updateStatus(message: String) {
        statusText.text = message
    }

    override fun onDestroy() {
        stopPeripheral()
        super.onDestroy()
    }
}

package com.example.concure.bluetooth

import android.Manifest
import android.bluetooth.*
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.util.*

class BluetoothManager(private val context: Context) : ScanCallback() {
    private val TAG = "BluetoothManager"

    companion object {
        // ESP32 BLE Service and Characteristic UUIDs
        val SERVICE_UUID = UUID.fromString("4fafc201-1fb5-459e-8fcc-c5c9c331914b")
        val CHARACTERISTIC_UUID = UUID.fromString("beb5483e-36e1-4688-b7f5-ea07361b26a8")
        private const val REQUEST_ENABLE_BT = 1
        private const val PERMISSION_REQUEST_CODE = 2
        
        // Required permissions for different Android versions
        val REQUIRED_PERMISSIONS = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.ACCESS_FINE_LOCATION // Still needed for Android 12 for legacy scanning
            )
        } else {
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN
            )
        }
    }

    private var bluetoothAdapter: BluetoothAdapter? = null
    private var bluetoothLeScanner = BluetoothAdapter.getDefaultAdapter()?.bluetoothLeScanner
    private var gatt: BluetoothGatt? = null
    private var isScanning = false
    private var txCharacteristic: BluetoothGattCharacteristic? = null
    private val handler = Handler(Looper.getMainLooper())
    private val scanTimeoutRunnable = Runnable { stopScan() }

    // Callbacks
    var onDeviceConnected: ((String) -> Unit)? = null
    var onDeviceDisconnected: (() -> Unit)? = null
    var onDataReceived: ((String) -> Unit)? = null
    var onError: ((String) -> Unit)? = null

    // GATT callback
    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            super.onConnectionStateChange(gatt, status, newState)
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    if (!gatt.discoverServices()) {
                        onError?.invoke("Failed to start service discovery")
                    }
                    handler.post {
                        onDeviceConnected?.invoke(gatt.device.name ?: "Unknown Device")
                    }
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    handler.post {
                        onDeviceDisconnected?.invoke()
                    }
                    gatt.close()
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            super.onServicesDiscovered(gatt, status)
            if (status == BluetoothGatt.GATT_SUCCESS) {
                val service = gatt.getService(SERVICE_UUID)
                if (service != null) {
                    txCharacteristic = service.getCharacteristic(CHARACTERISTIC_UUID)
                    if (txCharacteristic != null) {
                        // Enable notifications
                        val descriptor = txCharacteristic?.getDescriptor(
                            UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
                        )
                        descriptor?.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                        gatt.writeDescriptor(descriptor)
                        gatt.setCharacteristicNotification(txCharacteristic, true)
                    } else {
                        onError?.invoke("TX characteristic not found")
                    }
                } else {
                    onError?.invoke("Service not found")
                }
            } else {
                onError?.invoke("Service discovery failed: $status")
            }
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            super.onCharacteristicChanged(gatt, characteristic)
            val bytes = characteristic.value ?: return
            val value = String(bytes, Charsets.UTF_8)
            handler.post {
                onDataReceived?.invoke(value)
            }
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            super.onCharacteristicWrite(gatt, characteristic, status)
            if (status != BluetoothGatt.GATT_SUCCESS) {
                onError?.invoke("Failed to write characteristic: $status")
            }
        }
    }

    init {
        initializeBluetooth()
    }

    private fun initializeBluetooth() {
        try {
            val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? android.bluetooth.BluetoothManager
            bluetoothAdapter = bluetoothManager?.adapter
            bluetoothLeScanner = bluetoothAdapter?.bluetoothLeScanner
        } catch (e: Exception) {
            onError?.invoke("Error initializing Bluetooth: ${e.message}")
        }
    }

    fun connectToDevice(deviceAddress: String) {
        if (!hasPermissions()) {
            onError?.invoke("Bluetooth permissions not granted")
            return
        }

        stopScan()

        try {
            val device = bluetoothAdapter?.getRemoteDevice(deviceAddress)
            if (device == null) {
                onError?.invoke("Device not found")
                return
            }

            // Close any existing connection
            gatt?.close()

            gatt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
            } else {
                device.connectGatt(context, false, gattCallback)
            }

        } catch (e: SecurityException) {
            onError?.invoke("Bluetooth permission denied: ${e.message}")
        } catch (e: Exception) {
            onError?.invoke("Error connecting to device: ${e.message}")
        }
    }

    @Synchronized
    fun startScan() {
        if (isScanning) return

        if (!hasPermissions()) {
            onError?.invoke("Bluetooth permissions not granted")
            return
        }

        if (bluetoothAdapter == null || !bluetoothAdapter!!.isEnabled) {
            onError?.invoke("Bluetooth is not enabled")
            return
        }

        try {
            isScanning = true
            handler.post {
                onDataReceived?.invoke("Scanning for BLE devices...")
            }

            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .build()

            bluetoothLeScanner?.startScan(null, settings, this)

            // Stop scan after 10 seconds
            handler.postDelayed(scanTimeoutRunnable, 10000)

        } catch (e: SecurityException) {
            isScanning = false
            onError?.invoke("Bluetooth scan permission denied: ${e.message}")
        } catch (e: Exception) {
            isScanning = false
            onError?.invoke("Error starting scan: ${e.message}")
        }
    }

    @Synchronized
    fun stopScan() {
        if (!isScanning) return

        try {
            bluetoothLeScanner?.stopScan(this)
            handler.removeCallbacks(scanTimeoutRunnable)
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping scan: ${e.message}")
        } finally {
            isScanning = false
            handler.post {
                onDataReceived?.invoke("Scan stopped")
            }
        }
    }

    fun sendData(data: String): Boolean {
        if (gatt == null || txCharacteristic == null) {
            onError?.invoke("Not connected to any device")
            return false
        }

        return try {
            val bytes = data.toByteArray(Charsets.UTF_8)
            txCharacteristic?.value = bytes
            gatt?.writeCharacteristic(txCharacteristic) ?: false
        } catch (e: Exception) {
            handler.post {
                onError?.invoke("Error sending data: ${e.message}")
            }
            false
        }
    }

    fun disconnect() {
        try {
            gatt?.disconnect()
            gatt?.close()
            gatt = null
            txCharacteristic = null
            handler.post {
                onDeviceDisconnected?.invoke()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error disconnecting: ${e.message}")
        }
    }

    private fun hasPermissions(): Boolean {
        return REQUIRED_PERMISSIONS.all { permission ->
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        } && (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || 
              ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED)
    }

    fun requestPermissions() {
        val activity = context as? android.app.Activity ?: return
        val permissionsToRequest = REQUIRED_PERMISSIONS.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }.toTypedArray()
        
        if (permissionsToRequest.isNotEmpty()) {
            ActivityCompat.requestPermissions(
                activity,
                permissionsToRequest,
                PERMISSION_REQUEST_CODE
            )
        } else {
            // All permissions already granted
            initializeBluetooth()
        }
    }

    fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                // Permissions granted, reinitialize Bluetooth
                initializeBluetooth()
            } else {
                onError?.invoke("Bluetooth permissions not granted")
            }
        }
    }

    // ScanCallback overrides
    override fun onScanResult(callbackType: Int, result: ScanResult) {
        val device = result.device
        val deviceName = device.name ?: "Unknown Device"
        val deviceAddress = device.address

        handler.post {
            onDataReceived?.invoke("Found device: $deviceName ($deviceAddress)")
            // Instead of auto-connecting, let the activity decide when to connect
            // This gives the user control over which device to connect to
        }
    }

    override fun onScanFailed(errorCode: Int) {
        isScanning = false
        val errorMessage = when (errorCode) {
            SCAN_FAILED_ALREADY_STARTED -> "Scan already started"
            SCAN_FAILED_APPLICATION_REGISTRATION_FAILED -> "App registration failed"
            SCAN_FAILED_INTERNAL_ERROR -> "Internal error"
            SCAN_FAILED_FEATURE_UNSUPPORTED -> "Feature not supported"
            else -> "Unknown error: $errorCode"
        }
        onError?.invoke("Scan failed: $errorMessage")
    }

    fun cleanup() {
        stopScan()
        disconnect()
        handler.removeCallbacksAndMessages(null)
    }
}
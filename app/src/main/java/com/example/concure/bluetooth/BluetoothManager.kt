package com.example.concure.bluetooth

import android.Manifest
import android.bluetooth.*
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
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
    private var bluetoothLeScanner: BluetoothLeScanner? = null
    private var gatt: BluetoothGatt? = null
    private var isScanning = false
    private var txCharacteristic: BluetoothGattCharacteristic? = null
    private val handler = Handler(Looper.getMainLooper())
    private val scanTimeoutRunnable = Runnable { stopScan() }
    private val discoveredDevices = mutableListOf<BluetoothDevice>()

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
                    if (status == BluetoothGatt.GATT_SUCCESS) {
                        if (hasBluetoothConnectPermission()) {
                            if (!gatt.discoverServices()) {
                                onError?.invoke("Failed to start service discovery")
                            } else {
                                handler.post {
                                    val deviceName = getDeviceName(gatt.device)
                                    onDeviceConnected?.invoke(deviceName)
                                }
                            }
                        } else {
                            onError?.invoke("Bluetooth connect permission required for service discovery")
                        }
                    } else {
                        onError?.invoke("Connection failed with status: $status")
                    }
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    handler.post {
                        onDeviceDisconnected?.invoke()
                    }
                    if (hasBluetoothConnectPermission()) {
                        gatt.close()
                    }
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
                        // Enable notifications for data reading
                        val descriptor = txCharacteristic?.getDescriptor(
                            UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
                        )
                        if (descriptor != null) {
                            @Suppress("DEPRECATION")
                            descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) {
                                    @Suppress("DEPRECATION")
                                    gatt.writeDescriptor(descriptor)
                                }
                            } else {
                                @Suppress("DEPRECATION")
                                gatt.writeDescriptor(descriptor)
                            }
                        }
                        
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) {
                                gatt.setCharacteristicNotification(txCharacteristic, true)
                            }
                        } else {
                            gatt.setCharacteristicNotification(txCharacteristic, true)
                        }
                        
                        handler.post {
                            onDataReceived?.invoke("Connected to ESP32 - Ready to receive data")
                        }
                    } else {
                        onError?.invoke("TX characteristic not found")
                    }
                } else {
                    onError?.invoke("ESP32 service not found - check device compatibility")
                }
            } else {
                onError?.invoke("Service discovery failed: $status")
            }
        }

        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            super.onCharacteristicChanged(gatt, characteristic)
            @Suppress("DEPRECATION")
            val bytes = characteristic.value ?: return
            val value = String(bytes, Charsets.UTF_8).trim()
            
            if (value.isNotEmpty()) {
                handler.post {
                    onDataReceived?.invoke(value)
                }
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

            // Close any existing connection with permission check
            if (hasBluetoothConnectPermission()) {
                gatt?.close()
            }

            handler.post {
                onDataReceived?.invoke("Connecting to device: $deviceAddress")
            }

            // Connect with permission check
            if (hasBluetoothConnectPermission()) {
                gatt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
                } else {
                    device.connectGatt(context, false, gattCallback)
                }
            } else {
                onError?.invoke("Bluetooth connect permission required")
                return
            }

            // Set connection timeout with permission check
            handler.postDelayed({
                if (hasBluetoothConnectPermission()) {
                    @Suppress("DEPRECATION")
                    if (gatt?.getConnectionState(device) != BluetoothProfile.STATE_CONNECTED) {
                        onError?.invoke("Connection timeout - device may not be responding")
                        gatt?.close()
                    }
                }
            }, 10000) // 10 second timeout

        } catch (e: SecurityException) {
            onError?.invoke("Bluetooth permission denied: ${e.message}")
        } catch (e: Exception) {
            onError?.invoke("Error connecting to device: ${e.message}")
        }
    }

    fun connectToDevice(device: BluetoothDevice) {
        connectToDevice(device.address)
    }

    @Synchronized
    fun startScan() {
        if (isScanning) {
            onDataReceived?.invoke("Scan already in progress...")
            return
        }

        if (!hasPermissions()) {
            onError?.invoke("Bluetooth permissions not granted")
            return
        }

        if (bluetoothAdapter == null) {
            onError?.invoke("Bluetooth adapter is null")
            return
        }

        if (!bluetoothAdapter!!.isEnabled) {
            onError?.invoke("Bluetooth is not enabled")
            return
        }

        if (bluetoothLeScanner == null) {
            onError?.invoke("BLE scanner is null")
            return
        }

        try {
            isScanning = true
            discoveredDevices.clear() // Clear previous scan results
            
            handler.post {
                onDataReceived?.invoke("Starting BLE scan...")
                onDataReceived?.invoke("Looking for ESP32 devices...")
            }

            // Create scan settings for better device discovery
            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .setReportDelay(0) // Report results immediately
                .setLegacy(false) // Use extended advertising
                .build()

            // Try with filter first, then fallback to no filter
            val filters = mutableListOf<ScanFilter>()
            val scanFilter = ScanFilter.Builder()
                .setDeviceName("ESP32-TEST")  // Try the simple test name first
                .build()
            filters.add(scanFilter)
            
            // Also try the original name
            val scanFilter2 = ScanFilter.Builder()
                .setDeviceName("ConCure-ESP32")
                .build()
            filters.add(scanFilter2)

            Log.d(TAG, "Starting BLE scan with filters")
            Log.d(TAG, "Bluetooth adapter enabled: ${bluetoothAdapter?.isEnabled}")
            Log.d(TAG, "BLE scanner available: ${bluetoothLeScanner != null}")
            if (hasBluetoothScanPermission()) {
                bluetoothLeScanner?.startScan(filters, settings, this)
            }
            
            // Fallback: if no devices found in 5 seconds, scan without filters
            handler.postDelayed({
                if (discoveredDevices.isEmpty() && isScanning) {
                    Log.d(TAG, "No devices found with filter, trying without filter")
                    handler.post {
                        onDataReceived?.invoke("No ESP32 found with name filter, scanning all devices...")
                    }
                    if (hasBluetoothScanPermission()) {
                        bluetoothLeScanner?.startScan(null, settings, this)
                    }
                }
            }, 5000)

            // Stop scan after 15 seconds (increased from 10)
            handler.postDelayed(scanTimeoutRunnable, 15000)

        } catch (e: SecurityException) {
            isScanning = false
            onError?.invoke("Bluetooth scan permission denied: ${e.message}")
            Log.e(TAG, "Security exception during scan", e)
        } catch (e: Exception) {
            isScanning = false
            onError?.invoke("Error starting scan: ${e.message}")
            Log.e(TAG, "Exception during scan", e)
        }
    }

    @Synchronized
    fun stopScan() {
        if (!isScanning) return

        try {
            if (hasBluetoothScanPermission()) {
                bluetoothLeScanner?.stopScan(this)
            }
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
            @Suppress("DEPRECATION")
            txCharacteristic?.value = bytes
            
            if (hasBluetoothConnectPermission()) {
                @Suppress("DEPRECATION")
                gatt?.writeCharacteristic(txCharacteristic) ?: false
            } else {
                onError?.invoke("Bluetooth connect permission required to send data")
                false
            }
        } catch (e: Exception) {
            handler.post {
                onError?.invoke("Error sending data: ${e.message}")
            }
            false
        }
    }

    fun sendTestCommand(): Boolean {
        return sendData("TEST")
    }

    fun disconnect() {
        try {
            if (hasBluetoothConnectPermission()) {
                gatt?.disconnect()
                gatt?.close()
            }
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
        }
    }
    
    private fun hasBluetoothConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            true // No BLUETOOTH_CONNECT permission needed on older versions
        }
    }
    
    private fun hasBluetoothScanPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
        } else {
            true // No BLUETOOTH_SCAN permission needed on older versions
        }
    }
    
    private fun getDeviceName(device: BluetoothDevice): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (hasBluetoothConnectPermission()) {
                try {
                    device.name ?: "Unknown Device"
                } catch (e: SecurityException) {
                    "Unknown Device"
                }
            } else {
                "Unknown Device"
            }
        } else {
            try {
                device.name ?: "Unknown Device"
            } catch (e: SecurityException) {
                "Unknown Device"
            }
        }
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
        val deviceAddress = device.address
        val rssi = result.rssi
        val deviceName = getDeviceName(device)

        Log.d(TAG, "Scan result: $deviceName ($deviceAddress) RSSI: $rssi")

        // Add device to discovered list if not already present
        if (!discoveredDevices.any { it.address == deviceAddress }) {
            discoveredDevices.add(device)
        }

        handler.post {
            onDataReceived?.invoke("Found device: $deviceName ($deviceAddress) RSSI: $rssi")
            
            // Auto-connect to ESP32 devices (look for common ESP32 device names or patterns)
            if (deviceName.contains("ESP32", ignoreCase = true) || 
                deviceName.contains("ESP", ignoreCase = true) ||
                deviceName.contains("ConCure", ignoreCase = true) ||
                deviceName.equals("ESP32-TEST", ignoreCase = true) ||
                deviceName.isBlank() || deviceName == "Unknown Device") {
                
                onDataReceived?.invoke("ESP32 device detected! Attempting to connect...")
                stopScan()
                connectToDevice(deviceAddress)
            }
        }
    }

    override fun onScanFailed(errorCode: Int) {
        isScanning = false
        val errorMessage = when (errorCode) {
            SCAN_FAILED_ALREADY_STARTED -> "Scan already started"
            SCAN_FAILED_APPLICATION_REGISTRATION_FAILED -> "App registration failed - check permissions"
            SCAN_FAILED_INTERNAL_ERROR -> "Internal error - try restarting Bluetooth"
            SCAN_FAILED_FEATURE_UNSUPPORTED -> "Feature not supported on this device"
            else -> "Unknown error: $errorCode"
        }
        onError?.invoke("Scan failed: $errorMessage")
    }

    fun getDiscoveredDevices(): List<BluetoothDevice> {
        return discoveredDevices.toList()
    }

    fun forceScanWithoutFilters() {
        if (isScanning) {
            stopScan()
        }
        
        if (!hasPermissions()) {
            onError?.invoke("Bluetooth permissions not granted")
            return
        }

        try {
            isScanning = true
            discoveredDevices.clear()
            
            handler.post {
                onDataReceived?.invoke("Force scanning all BLE devices...")
            }

            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .setReportDelay(0)
                .build()

            Log.d(TAG, "Force scanning without filters")
            if (hasBluetoothScanPermission()) {
                bluetoothLeScanner?.startScan(null, settings, this)
            }

            // Stop scan after 15 seconds
            handler.postDelayed(scanTimeoutRunnable, 15000)

        } catch (e: Exception) {
            isScanning = false
            onError?.invoke("Error in force scan: ${e.message}")
            Log.e(TAG, "Exception during force scan", e)
        }
    }

    fun cleanup() {
        stopScan()
        disconnect()
        handler.removeCallbacksAndMessages(null)
    }
}
package com.example.concure.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.BluetoothLeScanner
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

class BluetoothLeManager(private val context: Context) : ScanCallback() {
    private val TAG = "BluetoothLeManager"

    companion object {
        // ESP32 BLE Service and Characteristic UUIDs
        val SERVICE_UUID = UUID.fromString("4fafc201-1fb5-459e-8fcc-c5c9c331914b")
        val CHARACTERISTIC_UUID = UUID.fromString("beb5483e-36e1-4688-b7f5-ea07361b26a8")
        private const val REQUEST_ENABLE_BT = 1
        private const val SCAN_PERIOD: Long = 10000 // 10 seconds

        // Required permissions for different Android versions
        val REQUIRED_PERMISSIONS = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.ACCESS_FINE_LOCATION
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

    // Callbacks
    var onDeviceConnected: ((String) -> Unit)? = null
    var onDeviceDisconnected: (() -> Unit)? = null
    var onDataReceived: ((String) -> Unit)? = null
    var onError: ((String) -> Unit)? = null
    var onScanResult: ((BluetoothDevice, Int, ByteArray) -> Unit)? = null
    var onScanFailed: ((Int) -> Unit)? = null

    init {
        val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? android.bluetooth.BluetoothManager
        bluetoothAdapter = bluetoothManager?.adapter
        bluetoothLeScanner = bluetoothAdapter?.bluetoothLeScanner
    }

    @SuppressLint("MissingPermission")
    fun connectToDevice(device: BluetoothDevice) {
        // Implementation for connecting to a BLE device
        // This is a placeholder - you'll need to implement the actual BLE connection logic
        val deviceName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // On Android 12+, we need BLUETOOTH_CONNECT permission to access device name
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) {
                device.name ?: "Unknown Device"
            } else {
                // If we don't have permission, use the device address as an identifier
                device.address
            }
        } else {
            // On older versions, we can access the name directly
            device.name ?: "Unknown Device"
        }
        onDeviceConnected?.invoke(deviceName)
    }

    fun disconnect() {
        // Implementation for disconnecting from the BLE device
        // This is a placeholder - you'll need to implement the actual disconnection logic
        onDeviceDisconnected?.invoke()
    }

    fun sendData(data: String) {
        // Implementation for sending data to the BLE device
        // This is a placeholder - you'll need to implement the actual data sending logic
        Log.d(TAG, "Sending data: $data")
    }

    fun startScan() {
        // Implementation for starting BLE scan
        // This is a placeholder - you'll need to implement the actual scan logic
        Log.d(TAG, "Starting BLE scan")
    }

    fun stopScan() {
        // Implementation for stopping BLE scan
        // This is a placeholder - you'll need to implement the actual stop scan logic
        Log.d(TAG, "Stopping BLE scan")
    }

    // Override ScanCallback methods
    override fun onScanResult(callbackType: Int, result: ScanResult) {
        super.onScanResult(callbackType, result)
        // Handle scan result
        result.device?.let { device ->
            onScanResult?.invoke(device, result.rssi, result.scanRecord?.bytes ?: byteArrayOf())
        }
    }

    override fun onBatchScanResults(results: MutableList<ScanResult>?) {
        super.onBatchScanResults(results)
        // Handle batch scan results
        results?.forEach { result ->
            result.device?.let { device ->
                onScanResult?.invoke(device, result.rssi, result.scanRecord?.bytes ?: byteArrayOf())
            }
        }
    }

    override fun onScanFailed(errorCode: Int) {
        super.onScanFailed(errorCode)
        // Handle scan failure
        onScanFailed?.invoke(errorCode)
        val errorMessage = when (errorCode) {
            ScanCallback.SCAN_FAILED_ALREADY_STARTED -> "Scan already started"
            ScanCallback.SCAN_FAILED_APPLICATION_REGISTRATION_FAILED -> "App registration failed"
            ScanCallback.SCAN_FAILED_INTERNAL_ERROR -> "Internal error"
            ScanCallback.SCAN_FAILED_FEATURE_UNSUPPORTED -> "Feature not supported"
            else -> "Unknown error"
        }
        onError?.invoke("BLE Scan failed: $errorMessage")
    }

    /**
     * Handle permission request results
     * @param requestCode The request code passed to requestPermissions
     * @param permissions The requested permissions
     * @param grantResults The grant results for the corresponding permissions
     */
    fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        // Check if all required permissions are granted
        val allGranted = grantResults.all { it == PackageManager.PERMISSION_GRANTED }
        
        if (allGranted) {
            // All permissions granted, you can proceed with BLE operations
            Log.d(TAG, "All required permissions granted")
            // You might want to start scanning or perform other BLE operations here
            startScan()
        } else {
            // Some permissions were denied
            val deniedPermissions = permissions.zip(grantResults.toList())
                .filter { it.second != PackageManager.PERMISSION_GRANTED }
                .map { it.first }
                
            Log.w(TAG, "The following permissions were denied: ${deniedPermissions.joinToString()}")
            onError?.invoke("Required permissions not granted: ${deniedPermissions.joinToString()}")
        }
    }
    
    // Add other necessary BLE related methods here
    // For example:
    // - connectToDevice(device: BluetoothDevice)
    // - disconnect()
    // - sendData(data: String)
    // - etc.
}

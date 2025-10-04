# ESP32 Integration Guide for ConCure

This guide will help you integrate ESP32 Bluetooth/Wi-Fi connectivity with the ConCure Android app.

## Overview

The ConCure app UI is fully ready. You now need to implement the communication layer between the Android app and your ESP32 device.

## Option 1: Bluetooth Low Energy (BLE) - Recommended

### ESP32 Side (Arduino/ESP-IDF)

```cpp
#include <BLEDevice.h>
#include <BLEServer.h>
#include <BLEUtils.h>
#include <BLE2902.h>

// UUIDs for BLE Service and Characteristics
#define SERVICE_UUID        "4fafc201-1fb5-459e-8fcc-c5c9c331914b"
#define TEMP_CHAR_UUID      "beb5483e-36e1-4688-b7f5-ea07361b26a8"
#define MOISTURE_CHAR_UUID  "1c95d5e3-d8f7-413a-bf3d-7a2e5d7be87e"

BLECharacteristic *tempCharacteristic;
BLECharacteristic *moistureCharacteristic;

void setup() {
  Serial.begin(115200);
  
  // Initialize BLE
  BLEDevice::init("ConCure-ESP32");
  BLEServer *pServer = BLEDevice::createServer();
  BLEService *pService = pServer->createService(SERVICE_UUID);
  
  // Temperature characteristic
  tempCharacteristic = pService->createCharacteristic(
    TEMP_CHAR_UUID,
    BLECharacteristic::PROPERTY_READ | BLECharacteristic::PROPERTY_NOTIFY
  );
  tempCharacteristic->addDescriptor(new BLE2902());
  
  // Moisture characteristic
  moistureCharacteristic = pService->createCharacteristic(
    MOISTURE_CHAR_UUID,
    BLECharacteristic::PROPERTY_READ | BLECharacteristic::PROPERTY_NOTIFY
  );
  moistureCharacteristic->addDescriptor(new BLE2902());
  
  pService->start();
  
  BLEAdvertising *pAdvertising = BLEDevice::getAdvertising();
  pAdvertising->addServiceUUID(SERVICE_UUID);
  pAdvertising->start();
  
  Serial.println("BLE Server started, waiting for connections...");
}

void loop() {
  // Read sensors (replace with actual sensor code)
  float temperature = readTemperatureSensor();
  float moisture = readMoistureSensor();
  
  // Update characteristics
  tempCharacteristic->setValue(temperature);
  tempCharacteristic->notify();
  
  moistureCharacteristic->setValue(moisture);
  moistureCharacteristic->notify();
  
  delay(2000); // Update every 2 seconds
}

float readTemperatureSensor() {
  // TODO: Implement actual sensor reading (e.g., DHT22, DS18B20)
  return 25.5; // Dummy value
}

float readMoistureSensor() {
  // TODO: Implement actual sensor reading (e.g., capacitive soil moisture)
  return 65.2; // Dummy value
}
```

### Android Side - BLE Implementation

Create a new file: `BluetoothManager.kt`

```kotlin
// Complete file: app/src/main/java/com/example/concure/BluetoothManager.kt
package com.example.concure

import android.Manifest
import android.bluetooth.*
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.ActivityCompat
import java.util.*

class BluetoothManager(private val context: Context) {
    
    companion object {
        private const val TAG = "BluetoothManager"
        
        // Match these UUIDs with your ESP32
        val SERVICE_UUID: UUID = UUID.fromString("4fafc201-1fb5-459e-8fcc-c5c9c331914b")
        val TEMP_CHAR_UUID: UUID = UUID.fromString("beb5483e-36e1-4688-b7f5-ea07361b26a8")
        val MOISTURE_CHAR_UUID: UUID = UUID.fromString("1c95d5e3-d8f7-413a-bf3d-7a2e5d7be87e")
    }
    
    private val bluetoothAdapter: BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()
    private var bluetoothGatt: BluetoothGatt? = null
    private var onDataReceived: ((temp: Float, moisture: Float) -> Unit)? = null
    private var onConnectionStatusChanged: ((connected: Boolean, message: String) -> Unit)? = null
    
    fun setDataCallback(callback: (temp: Float, moisture: Float) -> Unit) {
        onDataReceived = callback
    }
    
    fun setConnectionCallback(callback: (connected: Boolean, message: String) -> Unit) {
        onConnectionStatusChanged = callback
    }
    
    fun scanForDevices(onDeviceFound: (BluetoothDevice) -> Unit) {
        if (!hasPermissions()) {
            onConnectionStatusChanged?.invoke(false, "Bluetooth permissions not granted")
            return
        }
        
        val scanner = bluetoothAdapter?.bluetoothLeScanner
        val scanCallback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult?) {
                result?.device?.let { device ->
                    if (device.name?.contains("ConCure") == true) {
                        onDeviceFound(device)
                        scanner?.stopScan(this)
                    }
                }
            }
            
            override fun onScanFailed(errorCode: Int) {
                onConnectionStatusChanged?.invoke(false, "Scan failed: $errorCode")
            }
        }
        
        scanner?.startScan(scanCallback)
        onConnectionStatusChanged?.invoke(false, "Scanning for devices...")
    }
    
    fun connectToDevice(device: BluetoothDevice) {
        if (!hasPermissions()) return
        
        bluetoothGatt = device.connectGatt(context, false, gattCallback)
        onConnectionStatusChanged?.invoke(false, "Connecting to ${device.name}...")
    }
    
    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt?, status: Int, newState: Int) {
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    onConnectionStatusChanged?.invoke(true, "Connected to ESP32")
                    gatt?.discoverServices()
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    onConnectionStatusChanged?.invoke(false, "Disconnected from ESP32")
                }
            }
        }
        
        override fun onServicesDiscovered(gatt: BluetoothGatt?, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                val service = gatt?.getService(SERVICE_UUID)
                
                // Enable notifications for temperature
                service?.getCharacteristic(TEMP_CHAR_UUID)?.let { char ->
                    gatt.setCharacteristicNotification(char, true)
                    val descriptor = char.getDescriptor(UUID.fromString("00002902-0000-1000-8000-00805f9b34fb"))
                    descriptor?.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    gatt.writeDescriptor(descriptor)
                }
                
                // Enable notifications for moisture
                service?.getCharacteristic(MOISTURE_CHAR_UUID)?.let { char ->
                    gatt.setCharacteristicNotification(char, true)
                }
            }
        }
        
        override fun onCharacteristicChanged(gatt: BluetoothGatt?, characteristic: BluetoothGattCharacteristic?) {
            characteristic?.let {
                when (it.uuid) {
                    TEMP_CHAR_UUID -> {
                        val temp = it.getFloatValue(BluetoothGattCharacteristic.FORMAT_FLOAT, 0)
                        // Store and trigger callback when both values are ready
                    }
                    MOISTURE_CHAR_UUID -> {
                        val moisture = it.getFloatValue(BluetoothGattCharacteristic.FORMAT_FLOAT, 0)
                        // Trigger callback with both values
                    }
                }
            }
        }
    }
    
    private fun hasPermissions(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return ActivityCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        }
        return true
    }
    
    fun disconnect() {
        bluetoothGatt?.disconnect()
        bluetoothGatt?.close()
        bluetoothGatt = null
    }
}
```

### Update DashboardFragment.kt

Add this to `DashboardFragment.kt`:

```kotlin
private lateinit var bluetoothManager: BluetoothManager

override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
    super.onViewCreated(view, savedInstanceState)
    
    setupChart()
    setupBluetooth()
    setupConnectButton()
}

private fun setupBluetooth() {
    bluetoothManager = BluetoothManager(requireContext())
    
    bluetoothManager.setDataCallback { temp, moisture ->
        requireActivity().runOnUiThread {
            updateTemperature(temp)
            updateMoisture(moisture)
            addDataToChart(temp, moisture)
        }
    }
    
    bluetoothManager.setConnectionCallback { connected, message ->
        requireActivity().runOnUiThread {
            updateLog(message)
        }
    }
}

private fun setupConnectButton() {
    binding.btnConnect.setOnClickListener {
        requestBluetoothPermissions()
        bluetoothManager.scanForDevices { device ->
            bluetoothManager.connectToDevice(device)
        }
    }
}

private fun requestBluetoothPermissions() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        requestPermissions(
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.ACCESS_FINE_LOCATION
            ),
            REQUEST_BLUETOOTH_PERMISSIONS
        )
    }
}
```

## Option 2: Wi-Fi (HTTP/WebSocket)

### ESP32 Side

```cpp
#include <WiFi.h>
#include <WebServer.h>
#include <ArduinoJson.h>

const char* ssid = "YOUR_WIFI_SSID";
const char* password = "YOUR_WIFI_PASSWORD";

WebServer server(80);

void setup() {
  Serial.begin(115200);
  
  WiFi.begin(ssid, password);
  while (WiFi.status() != WL_CONNECTED) {
    delay(1000);
    Serial.println("Connecting to WiFi...");
  }
  
  Serial.println("Connected! IP: " + WiFi.localIP().toString());
  
  server.on("/data", HTTP_GET, handleDataRequest);
  server.begin();
}

void handleDataRequest() {
  StaticJsonDocument<200> doc;
  doc["temperature"] = readTemperatureSensor();
  doc["moisture"] = readMoistureSensor();
  doc["timestamp"] = millis();
  
  String response;
  serializeJson(doc, response);
  
  server.send(200, "application/json", response);
}

void loop() {
  server.handleClient();
}
```

### Android Side - HTTP Implementation

Add dependency to `build.gradle.kts`:
```kotlin
implementation("com.squareup.retrofit2:retrofit:2.9.0")
implementation("com.squareup.retrofit2:converter-gson:2.9.0")
```

Create API interface:
```kotlin
interface ESP32Api {
    @GET("/data")
    suspend fun getSensorData(): SensorData
}

data class SensorData(
    val temperature: Float,
    val moisture: Float,
    val timestamp: Long
)
```

## Testing Checklist

- [ ] Sync Gradle files in Android Studio
- [ ] Build the project successfully
- [ ] Run on emulator/device to verify UI
- [ ] Upload ESP32 code to your device
- [ ] Test Bluetooth scanning
- [ ] Test connection to ESP32
- [ ] Verify data updates in real-time
- [ ] Test chart updates
- [ ] Test logs functionality
- [ ] Test settings toggles

## Troubleshooting

**Issue: Bluetooth permissions denied**
- Ensure all permissions are granted in Settings → Apps → ConCure

**Issue: Cannot find ESP32 device**
- Check ESP32 is powered on and BLE is advertising
- Verify device name matches "ConCure-ESP32"
- Check location services are enabled (required for BLE scanning)

**Issue: Connection drops frequently**
- Reduce distance between phone and ESP32
- Check power supply to ESP32
- Implement reconnection logic

**Issue: Chart not updating**
- Verify data callback is being triggered
- Check data format matches expected Float values
- Ensure UI updates are on main thread

## Next Development Steps

1. **Implement BluetoothManager class** (provided above)
2. **Request runtime permissions** in MainActivity
3. **Test with ESP32** hardware
4. **Add data persistence** (Room database)
5. **Implement notifications** for alerts
6. **Add export functionality** (CSV/PDF reports)
7. **Implement reconnection logic**
8. **Add calibration settings**

## Resources

- [Android BLE Guide](https://developer.android.com/guide/topics/connectivity/bluetooth-le)
- [ESP32 BLE Documentation](https://docs.espressif.com/projects/esp-idf/en/latest/esp32/api-reference/bluetooth/index.html)
- [MPAndroidChart Documentation](https://github.com/PhilJay/MPAndroidChart)

---

**Your UI is complete and ready!** Focus on implementing the ESP32 communication layer next.

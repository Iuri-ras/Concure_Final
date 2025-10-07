/******************************************************
 *  ConCure ESP32 BLE Server - Complete Working Version
 *  Service UUID:        4fafc201-1fb5-459e-8fcc-c5c9c331914b
 *  Characteristic UUID: beb5483e-36e1-4688-b7f5-ea07361b26a8
 *  Device Name: ConCure-ESP32
 *  Works with Android BLE client
 ******************************************************/
#include <Arduino.h>
#include <BLEDevice.h>
#include <BLEUtils.h>
#include <BLEServer.h>
#include <BLE2902.h>

#define LED_PIN 2    // Built-in LED
#define SERVICE_UUID        "4fafc201-1fb5-459e-8fcc-c5c9c331914b"
#define CHARACTERISTIC_UUID "beb5483e-36e1-4688-b7f5-ea07361b26a8"

BLEServer* pServer = nullptr;
BLECharacteristic* pCharacteristic = nullptr;
bool deviceConnected = false;
bool oldDeviceConnected = false;
unsigned long lastNotify = 0;
const unsigned long notifyInterval = 3000;  // Send data every 3 seconds

// ---------- Function declarations ----------
float readTemperature();
String getBatteryLevel();

// ---------- Server callbacks ----------
class MyServerCallbacks : public BLEServerCallbacks {
  void onConnect(BLEServer* pServer) override {
    deviceConnected = true;
    Serial.println("*** ANDROID APP CONNECTED! ***");
    Serial.println("*** READY TO SEND DATA ***");
    digitalWrite(LED_PIN, HIGH);
  }
  
  void onDisconnect(BLEServer* pServer) override {
    deviceConnected = false;
    Serial.println("*** ANDROID APP DISCONNECTED ***");
    digitalWrite(LED_PIN, LOW);
  }
};

// ---------- Characteristic callbacks ----------
class MyCallbacks : public BLECharacteristicCallbacks {
  void onWrite(BLECharacteristic* characteristic) override {
    String value = characteristic->getValue().c_str();
    if (value.length() == 0) return;

    Serial.print("*** RECEIVED FROM ANDROID: ");
    Serial.println(value);

    if (value.equalsIgnoreCase("LED_ON")) {
      digitalWrite(LED_PIN, HIGH);
      Serial.println("*** LED TURNED ON ***");
      characteristic->setValue("LED ON");
    } else if (value.equalsIgnoreCase("LED_OFF")) {
      digitalWrite(LED_PIN, LOW);
      Serial.println("*** LED TURNED OFF ***");
      characteristic->setValue("LED OFF");
    } else if (value.equalsIgnoreCase("TEST")) {
      Serial.println("*** RECEIVED TEST COMMAND ***");
      characteristic->setValue("Echo: TEST - ESP32 is working!");
    } else if (value.equalsIgnoreCase("GET_TEMP")) {
      float temp = readTemperature();
      String tempMsg = "TEMP:" + String(temp, 1);
      Serial.println("*** SENDING TEMPERATURE: " + tempMsg + " ***");
      characteristic->setValue(tempMsg.c_str());
    } else if (value.equalsIgnoreCase("GET_BATT")) {
      String battMsg = getBatteryLevel();
      Serial.println("*** SENDING BATTERY: " + battMsg + " ***");
      characteristic->setValue(battMsg.c_str());
    } else {
      // Echo anything else
      characteristic->setValue("Echo: " + value);
    }
    characteristic->notify();  // Send response to Android
  }

  void onRead(BLECharacteristic* characteristic) override {
    characteristic->setValue("Hello from ConCure ESP32!");
    Serial.println("*** READ REQUEST FROM ANDROID ***");
  }
};

// ---------- Sensor simulation functions ----------
float readTemperature() {
  // Simulate temperature reading (25-35°C)
  return 25.0 + (random(0, 100) / 10.0);
}

String getBatteryLevel() {
  // Simulate battery level (20-100%)
  return "BATT:" + String(random(20, 100));
}

// ---------- Setup function ----------
void setup() {
  Serial.begin(115200);
  pinMode(LED_PIN, OUTPUT);
  digitalWrite(LED_PIN, LOW);

  Serial.println("\n==========================================");
  Serial.println("    ConCure ESP32 BLE Server Starting");
  Serial.println("==========================================");
  
  // Initialize BLE device
  BLEDevice::init("ConCure-ESP32");
  Serial.println("*** BLE Device initialized as 'ConCure-ESP32' ***");

  // Create BLE server
  pServer = BLEDevice::createServer();
  pServer->setCallbacks(new MyServerCallbacks());
  Serial.println("*** BLE Server created with callbacks ***");

  // Create BLE service
  BLEService* pService = pServer->createService(SERVICE_UUID);
  Serial.println("*** BLE Service created ***");
  Serial.println("Service UUID: " + String(SERVICE_UUID));

  // Create BLE characteristic
  pCharacteristic = pService->createCharacteristic(
      CHARACTERISTIC_UUID,
      BLECharacteristic::PROPERTY_READ |
      BLECharacteristic::PROPERTY_WRITE |
      BLECharacteristic::PROPERTY_NOTIFY
  );
  Serial.println("*** BLE Characteristic created ***");
  Serial.println("Characteristic UUID: " + String(CHARACTERISTIC_UUID));
  Serial.println("Properties: READ, WRITE, NOTIFY");

  // Set characteristic callbacks
  pCharacteristic->setCallbacks(new MyCallbacks());
  pCharacteristic->addDescriptor(new BLE2902());  // Enable notifications
  Serial.println("*** Characteristic callbacks set ***");

  // Start the service
  pService->start();
  Serial.println("*** BLE Service started ***");

  // Start advertising
  BLEAdvertising* adv = pServer->getAdvertising();
  adv->addServiceUUID(SERVICE_UUID);
  adv->setScanResponse(true);
  adv->setMinPreferred(0x06);
  adv->setMinPreferred(0x12);
  BLEDevice::startAdvertising();
  
  Serial.println("*** BLE ADVERTISING STARTED ***");
  Serial.println("*** Device is discoverable as 'ConCure-ESP32' ***");
  Serial.println("*** Waiting for Android app to connect... ***");
  Serial.println("==========================================");
}

// ---------- Main loop ----------
void loop() {
  // Send data when connected
  if (deviceConnected) {
    unsigned long now = millis();
    if (now - lastNotify > notifyInterval) {
      lastNotify = now;
      
      // Send temperature data
      float temp = readTemperature();
      String tempMsg = "TEMP:" + String(temp, 1);
      Serial.println("*** SENDING TEMPERATURE: " + tempMsg + " ***");
      pCharacteristic->setValue(tempMsg.c_str());
      pCharacteristic->notify();

      // Send battery data (every other notification)
      static bool sendBattery = false;
      if (sendBattery) {
        String battMsg = getBatteryLevel();
        Serial.println("*** SENDING BATTERY: " + battMsg + " ***");
        pCharacteristic->setValue(battMsg.c_str());
        pCharacteristic->notify();
      }
      sendBattery = !sendBattery;
    }
  }

  // Handle reconnection
  if (!deviceConnected && oldDeviceConnected) {
    delay(500); // Give the bluetooth stack the chance to get things ready
    pServer->startAdvertising(); // Restart advertising
    Serial.println("*** RESTARTING ADVERTISING ***");
    oldDeviceConnected = deviceConnected;
  }
  
  // Handle new connection
  if (deviceConnected && !oldDeviceConnected) {
    // Send welcome message
    pCharacteristic->setValue("Hello from ConCure ESP32!");
    pCharacteristic->notify();
    Serial.println("*** SENT WELCOME MESSAGE TO ANDROID ***");
    oldDeviceConnected = deviceConnected;
  }
  
  delay(100); // Small delay to prevent overwhelming the system
}

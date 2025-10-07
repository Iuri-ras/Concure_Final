/******************************************************
 *  ESP32 Serial Communication Test
 *  This is the simplest possible test to verify
 *  serial communication is working
 ******************************************************/
#include <Arduino.h>

void setup() {
  // Initialize serial communication
  Serial.begin(115200);
  
  // Wait for serial port to connect (needed for some boards)
  while (!Serial) {
    delay(10);
  }
  
  Serial.println("\n==========================================");
  Serial.println("    ESP32 SERIAL TEST STARTING");
  Serial.println("==========================================");
  Serial.println("If you can see this message, serial is working!");
  Serial.println("ESP32 is running and communicating properly.");
  Serial.println("==========================================");
}

void loop() {
  // Print a message every 2 seconds
  Serial.println("ESP32 is alive! Time: " + String(millis()) + " ms");
  delay(2000);
}

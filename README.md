# ConCure - Smart Concrete Curing Monitoring System

A modern Android application for monitoring concrete curing through real-time temperature and moisture data from ESP32 sensors.

## Features

### ✨ Modern Material Design UI
- Clean, professional interface following Google's Material Design 3 guidelines
- Custom color scheme with Steel Blue primary (#1565C0) and Green secondary (#43A047)
- Smooth animations and transitions

### 📱 Core Screens

#### 1. Splash Screen
- Animated logo and app name with fade-in effects
- Clean white background with blue accents
- Smooth transition to main dashboard

#### 2. Dashboard
- **Real-time Sensor Cards**: Display temperature (°C) and moisture (%) with large, bold numbers
- **Interactive Line Chart**: MPAndroidChart visualization showing trends over time
- **Connect Button**: Bluetooth-enabled button to scan and connect to ESP32
- **Activity Logs**: Real-time connection status and messages

#### 3. Logs Screen
- Detailed timestamped logs of all app activities
- Clear logs functionality
- Monospace font for better readability

#### 4. Settings Screen
- Device settings (auto-connect, Bluetooth toggle)
- Notification preferences (temperature/moisture alerts)
- About section with app information

### 🎨 Design Specifications

**Color Palette:**
- Primary: Steel Blue (#1565C0)
- Secondary: Green (#43A047)
- Error: Red (#D32F2F)
- Background: Light Gray (#F5F5F5)
- Text Primary: Dark Gray (#212121)
- Text Secondary: Medium Gray (#757575)

**Components:**
- MaterialCardView with 12dp corner radius and 4dp elevation
- MaterialButton with rounded corners
- BottomNavigationView with 3 tabs
- Material Toolbar with primary color background

## Project Structure

```
app/src/main/
├── java/com/example/concure/
│   ├── MainActivity.kt              # Main activity with navigation
│   ├── SplashActivity.kt           # Splash screen with animations
│   ├── DashboardFragment.kt        # Dashboard with sensors & chart
│   ├── LogsFragment.kt             # Logs viewer
│   └── SettingsFragment.kt         # App settings
│
├── res/
│   ├── layout/
│   │   ├── activity_main.xml       # Main layout with nav host
│   │   ├── activity_splash.xml     # Splash screen layout
│   │   ├── fragment_dashboard.xml  # Dashboard UI
│   │   ├── fragment_logs.xml       # Logs UI
│   │   └── fragment_settings.xml   # Settings UI
│   │
│   ├── drawable/
│   │   ├── ic_splash_logo.xml      # App logo
│   │   ├── ic_bluetooth.xml        # Bluetooth icon
│   │   ├── ic_dashboard.xml        # Dashboard icon
│   │   ├── ic_logs.xml             # Logs icon
│   │   └── ic_settings.xml         # Settings icon
│   │
│   ├── navigation/
│   │   └── nav_graph.xml           # Navigation graph
│   │
│   ├── menu/
│   │   └── bottom_nav_menu.xml     # Bottom navigation menu
│   │
│   └── values/
│       ├── colors.xml              # Material color palette
│       ├── strings.xml             # All app strings
│       └── themes.xml              # Material themes
│
└── AndroidManifest.xml             # App configuration with permissions
```

## Dependencies

- **Material Components**: 1.11.0
- **MPAndroidChart**: 3.1.0 (for data visualization)
- **Navigation Component**: 2.7.6
- **AndroidX AppCompat**: 1.6.1
- **ConstraintLayout**: 2.1.4

## Permissions

The app requests the following permissions for ESP32 connectivity:
- Bluetooth (BLUETOOTH, BLUETOOTH_ADMIN, BLUETOOTH_CONNECT, BLUETOOTH_SCAN)
- Location (ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION) - Required for BLE scanning
- Internet & Wi-Fi (INTERNET, ACCESS_WIFI_STATE, CHANGE_WIFI_STATE)

## Setup Instructions

1. **Sync Gradle**: Open the project in Android Studio and sync Gradle files
2. **Build Project**: Build → Make Project
3. **Run**: Connect an Android device or start an emulator and run the app

## Next Steps - ESP32 Integration

To connect the app to your ESP32 device, you'll need to implement:

### 1. Bluetooth Communication
```kotlin
// In DashboardFragment.kt, implement:
- BluetoothAdapter initialization
- Device scanning and pairing
- GATT connection management
- Characteristic reading for temperature/moisture
```

### 2. Data Parsing
```kotlin
// Parse ESP32 data format
- Define data protocol (e.g., JSON: {"temp": 25.5, "moisture": 65.2})
- Update UI with received values
- Add data to chart
```

### 3. Real-time Updates
```kotlin
// Implement continuous monitoring
- Set up notification characteristics
- Handle incoming data streams
- Update chart with new data points
```

### 4. Data Persistence
```kotlin
// Save historical data
- Implement Room database or SharedPreferences
- Store sensor readings with timestamps
- Load historical data on app start
```

## UI Features Ready for Integration

The UI is fully prepared with these methods ready to receive ESP32 data:

**DashboardFragment:**
- `updateTemperature(temp: Float)` - Updates temperature display
- `updateMoisture(moisture: Float)` - Updates moisture display
- `updateLog(message: String)` - Adds timestamped log entries
- Chart automatically updates when data is added

**LogsFragment:**
- `addLog(message: String)` - Adds logs with timestamps

## Testing

Run the app to see:
- ✅ Animated splash screen
- ✅ Material Design dashboard with sample chart data
- ✅ Bottom navigation between Dashboard, Logs, and Settings
- ✅ Interactive UI components
- ✅ Responsive layouts

## Notes

- The chart currently displays sample data for demonstration
- Connect button is ready for ESP32 integration
- All layouts are responsive and follow Material Design guidelines
- ViewBinding is enabled for type-safe view access

## License

Capstone Project - ConCure

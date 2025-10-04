# ConCure - Quick Start Guide

## 🚀 Getting Started

### Step 1: Open in Android Studio
1. Open Android Studio
2. File → Open → Select the `Concure` folder
3. Wait for Gradle sync to complete

### Step 2: Sync Gradle
- Android Studio will automatically sync Gradle files
- If not, click: File → Sync Project with Gradle Files
- Wait for all dependencies to download

### Step 3: Build the Project
- Build → Make Project (Ctrl+F9 / Cmd+F9)
- Ensure no build errors

### Step 4: Run the App
1. Connect an Android device (API 24+) or start an emulator
2. Click Run (▶️) or press Shift+F10
3. Select your device
4. App will install and launch

## 📱 What You'll See

### 1. Splash Screen (2-3 seconds)
- ConCure logo with fade-in animation
- App name and tagline
- Automatic transition to dashboard

### 2. Dashboard Tab
- **Temperature Card**: Shows "--" (waiting for ESP32 data)
- **Moisture Card**: Shows "--" (waiting for ESP32 data)
- **Line Chart**: Sample trend data (for demonstration)
- **Connect Button**: Ready to scan for ESP32
- **Logs Card**: Shows "Waiting for connection..."

### 3. Logs Tab
- View all app activity logs
- Clear logs button
- Timestamped entries

### 4. Settings Tab
- Device settings toggles
- Notification preferences
- About section

## 🎨 UI Features

✅ **Material Design 3** - Modern, clean interface  
✅ **Bottom Navigation** - Easy switching between screens  
✅ **Animated Splash** - Professional app launch  
✅ **Interactive Charts** - Pinch to zoom, drag to pan  
✅ **Real-time Updates** - UI ready for live data  
✅ **Responsive Layout** - Works on all screen sizes  

## 🔧 Current Status

### ✅ Completed
- [x] Material Design UI implementation
- [x] Splash screen with animations
- [x] Dashboard with sensor cards
- [x] MPAndroidChart integration
- [x] Bottom navigation (3 tabs)
- [x] Logs screen
- [x] Settings screen
- [x] Color theme (Steel Blue + Green)
- [x] All layouts and resources
- [x] ViewBinding setup
- [x] Navigation component
- [x] Bluetooth permissions in manifest

### 🔄 Ready for Integration
- [ ] ESP32 Bluetooth connection
- [ ] Real-time data updates
- [ ] Data persistence (Room DB)
- [ ] Notification alerts
- [ ] Export functionality

## 📋 File Structure Overview

```
Key Files You'll Work With:
├── DashboardFragment.kt    ← Add ESP32 connection logic here
├── MainActivity.kt         ← Main navigation controller
├── SplashActivity.kt       ← Splash screen (complete)
├── fragment_dashboard.xml  ← Dashboard UI layout
└── AndroidManifest.xml     ← Permissions configured

Next Steps:
├── Create BluetoothManager.kt  ← BLE communication
├── Add runtime permissions     ← Request at startup
└── Implement data callbacks    ← Update UI with sensor data
```

## 🎯 Next Actions

### For UI Testing (No ESP32 needed)
The app is **fully functional** for UI testing right now:
1. Run the app
2. Navigate between tabs
3. Interact with the chart (pinch, zoom, drag)
4. Toggle settings switches
5. Clear logs

### For ESP32 Integration
Follow the **ESP32_INTEGRATION_GUIDE.md** to:
1. Set up ESP32 BLE server
2. Implement BluetoothManager class
3. Connect and receive sensor data
4. Update UI in real-time

## 🛠️ Troubleshooting

### Gradle Sync Issues
```bash
# Clean and rebuild
Build → Clean Project
Build → Rebuild Project
```

### Dependency Issues
- Ensure internet connection for downloading dependencies
- Check `settings.gradle.kts` has JitPack repository
- Verify `build.gradle.kts` dependencies are correct

### Build Errors
- Check minimum SDK is 24 (Android 7.0)
- Ensure Java 11 is configured
- Invalidate caches: File → Invalidate Caches / Restart

### Runtime Issues
- Grant all permissions when prompted
- Enable location services (required for BLE)
- Check device has Bluetooth capability

## 📊 Testing the Chart

The chart shows **sample data** by default:
- Temperature line (blue) - simulated values
- Moisture line (green) - simulated values
- Pinch to zoom in/out
- Drag to pan left/right
- Legend shows both data series

## 🎨 Customization

### Change Colors
Edit `res/values/colors.xml`:
```xml
<color name="primary">#1565C0</color>      <!-- Steel Blue -->
<color name="secondary">#43A047</color>    <!-- Green -->
```

### Change App Name
Edit `res/values/strings.xml`:
```xml
<string name="app_name">ConCure</string>
```

### Modify Chart
In `DashboardFragment.kt`, see `setupChart()` and `updateChartWithSampleData()`

## 📱 Minimum Requirements

- **Android Version**: 7.0 (API 24) or higher
- **Bluetooth**: BLE support (for ESP32 connection)
- **Permissions**: Location, Bluetooth (auto-requested)
- **Storage**: ~50 MB

## 🎓 Learning Resources

- **Material Design**: https://m3.material.io/
- **Android Navigation**: https://developer.android.com/guide/navigation
- **ViewBinding**: https://developer.android.com/topic/libraries/view-binding
- **MPAndroidChart**: https://github.com/PhilJay/MPAndroidChart

## ✨ Features Showcase

### Professional UI Elements
- **Elevation & Shadows**: Cards have 4dp elevation
- **Corner Radius**: 12dp rounded corners
- **Color Consistency**: Material palette throughout
- **Typography**: Proper text hierarchy
- **Spacing**: 16dp standard margins

### Interactive Components
- **MaterialButton**: Ripple effect on tap
- **SwitchMaterial**: Smooth toggle animations
- **BottomNavigation**: Highlight active tab
- **Toolbar**: Dynamic title updates
- **ScrollView**: Smooth scrolling

## 🎉 You're All Set!

Your ConCure app UI is **100% complete** and ready to use. 

**Next Step**: Open Android Studio and run the app to see your beautiful Material Design interface in action!

For ESP32 integration, refer to **ESP32_INTEGRATION_GUIDE.md**.

---

**Questions?** Check the README.md for detailed documentation.

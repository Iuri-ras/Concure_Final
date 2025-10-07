package com.example.concure

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.example.concure.bluetooth.BluetoothManager
import com.example.concure.databinding.FragmentDashboardBinding
import com.example.concure.notifications.NotificationHelper
import com.example.concure.ui.applyGradientText
import com.example.concure.utils.PredictionHelper
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.github.mikephil.charting.utils.ColorTemplate
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.example.concure.ConCureApp
import com.example.concure.R
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToInt

class DashboardFragment : Fragment() {
    
    private lateinit var _binding: FragmentDashboardBinding
    private val binding get() = _binding
    private lateinit var predictionCard: View
    private var lastTempAlertAt: Long = 0L
    private var lastMoistureAlertAt: Long = 0L
    
    // Battery status
    private var batteryLevel: Int = -1
    private var lastBatteryUpdate: Long = 0L
    private val BATTERY_UPDATE_THRESHOLD = 30000 // 30 seconds
    
    // Prediction related properties
    private val predictionHelper by lazy { (requireActivity().application as ConCureApp).predictionHelper }
    private val temperatureHistory = mutableListOf<Double>()
    private val timestampHistory = mutableListOf<Long>()
    private var curingStartTime: Long = 0L
    
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }
    
    private lateinit var bluetoothManager: BluetoothManager
    private var isConnected = false
    private val deviceList = mutableListOf<BluetoothDevice>()
    
    // Register the permissions callback for Android 12+
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.entries.all { it.value }
        if (allGranted) {
            // Permissions granted, start scanning
            bluetoothManager.startScan()
        } else {
            updateLog("Bluetooth permissions are required to connect to ESP32")
            binding.btnConnect.text = getString(R.string.connect)
            binding.btnConnect.isEnabled = true
        }
    }
    
    private fun updateLog(message: String) {
        if (::_binding.isInitialized) {
            _binding.logView?.apply {
                val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                append("\n${timeFormat.format(Date())}: $message")
                // Auto-scroll to bottom
                _binding.logScrollView?.post { 
                    _binding.logScrollView.fullScroll(View.FOCUS_DOWN)
                }
            } ?: Log.d("DashboardFragment", message)
        } else {
            Log.d("DashboardFragment", message)
        }
    }
    
    private fun setupConnectButton() {
        
        binding.btnTest.setOnClickListener {
            if (isConnected) {
                updateLog("Sending test command to ESP32...")
                bluetoothManager.sendTestCommand()
            }
        }
        
        binding.btnLedOn.setOnClickListener {
            if (isConnected) {
                updateLog("Sending LED ON command to ESP32...")
                bluetoothManager.sendData("LED_ON")
            }
        }
        
        binding.btnPermissions.setOnClickListener {
            updateLog("=== PERMISSION DIAGNOSTIC ===")
            updateLog("Android version: ${Build.VERSION.SDK_INT}")
            updateLog("Checking current permission status...")
            
            // Check and log current permissions
            val requiredPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                arrayOf(
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            } else {
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.BLUETOOTH,
                    Manifest.permission.BLUETOOTH_ADMIN
                )
            }
            
            var allGranted = true
            requiredPermissions.forEach { permission ->
                val granted = ContextCompat.checkSelfPermission(requireContext(), permission) == PackageManager.PERMISSION_GRANTED
                updateLog("$permission: ${if (granted) "GRANTED" else "DENIED"}")
                if (!granted) allGranted = false
            }
            
            if (allGranted) {
                updateLog("✅ All permissions granted! Try scanning now.")
            } else {
                updateLog("❌ Some permissions missing. Requesting permissions...")
                updateLog("If permission dialog doesn't appear, try:")
                updateLog("1. Settings → Privacy & security → Permission manager")
                updateLog("2. Look for 'Bluetooth' or 'BLE'")
                updateLog("3. Find 'ConCure' and set to 'Allow'")
            }
            
            // Force permission request
            updateLog("Requesting permissions now...")
            requestPermissionLauncher.launch(requiredPermissions)
        }
        
        // Add long press on connect button to show device list
        binding.btnConnect.setOnLongClickListener {
            if (!isConnected) {
                showDeviceList()
                true
            } else {
                false
            }
        }
        
        // Add double tap to force scan without filters
        var lastTapTime = 0L
        binding.btnConnect.setOnClickListener {
            val currentTime = System.currentTimeMillis()
            if (currentTime - lastTapTime < 500) {
                // Double tap - force scan without filters
                if (!isConnected) {
                    updateLog("Double tap detected - forcing scan without filters...")
                    bluetoothManager.forceScanWithoutFilters()
                }
            } else {
                // Single tap - normal behavior
                if (isConnected) {
                    // Disconnect
                    bluetoothManager.disconnect()
                    binding.btnConnect.text = getString(R.string.connect)
                    binding.textDeviceStatus.text = getString(R.string.status_disconnected)
                    binding.btnTest.isEnabled = false
                    binding.btnLedOn.isEnabled = false
                    isConnected = false
                } else {
                    // Connect
                    binding.btnConnect.text = getString(R.string.connecting)
                    binding.btnConnect.isEnabled = false
                    binding.textDeviceStatus.text = getString(R.string.connecting)
                    
                    // Check permissions first
                    if (checkBluetoothPermissions()) {
                        bluetoothManager.startScan()
                    }
                }
            }
            lastTapTime = currentTime
        }
    }
    
    private fun checkBluetoothPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val permissions = arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
            
            val allGranted = permissions.all {
                ContextCompat.checkSelfPermission(requireContext(), it) == PackageManager.PERMISSION_GRANTED
            }
            
            if (!allGranted) {
                updateLog("Requesting BLE permissions for Android ${Build.VERSION.SDK_INT}...")
                requestPermissionLauncher.launch(permissions)
                false
            } else {
                updateLog("All BLE permissions granted!")
                true
            }
        } else {
            // For Android 11 and below
            val permissions = arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN
            )
            
            val allGranted = permissions.all {
                ContextCompat.checkSelfPermission(requireContext(), it) == PackageManager.PERMISSION_GRANTED
            }
            
            if (!allGranted) {
                updateLog("Requesting Bluetooth permissions for Android ${Build.VERSION.SDK_INT}...")
                requestPermissionLauncher.launch(permissions)
                false
            } else {
                updateLog("All Bluetooth permissions granted!")
                true
            }
        }
    }
    
    private fun setupBluetoothManager() {
        bluetoothManager = BluetoothManager(requireContext())
        
        // Set up callbacks
        bluetoothManager.onDeviceConnected = { deviceName ->
            activity?.runOnUiThread {
                binding.btnConnect.text = getString(R.string.disconnect)
                binding.textDeviceStatus.text = "Connected to $deviceName"
                binding.btnConnect.isEnabled = true
                binding.btnTest.isEnabled = true
                binding.btnLedOn.isEnabled = true
                isConnected = true
                // Reset battery UI on new connection
                batteryLevel = -1
                updateBatteryUI()
            }
        }
        
        bluetoothManager.onDeviceDisconnected = {
            activity?.runOnUiThread {
                binding.btnConnect.text = getString(R.string.connect)
                binding.textDeviceStatus.text = getString(R.string.status_disconnected)
                binding.btnConnect.isEnabled = true
                binding.btnTest.isEnabled = false
                binding.btnLedOn.isEnabled = false
                isConnected = false
            }
        }
        
        bluetoothManager.onDataReceived = { message ->
            activity?.runOnUiThread {
                updateLog(message)
                
                // Parse sensor data or battery level
                when {
                    message.startsWith("TEMP:") || message.startsWith("HUMIDITY:") -> {
                        parseSensorData(message)
                    }
                    message.startsWith("BATT:") -> {
                        updateBatteryLevel(message.removePrefix("BATT:").trim().toIntOrNull() ?: -1)
                    }
                    message.startsWith("Temp:") -> {
                        // Handle ESP32 format: "Temp: 25.5°C"
                        parseESP32Temperature(message)
                    }
                    message.contains("TEST") || message.contains("Echo:") -> {
                        updateLog("ESP32 responded to test command: $message")
                    }
                    message.contains("LED") -> {
                        updateLog("ESP32 LED command: $message")
                    }
                    message.contains("Hello from ESP32") -> {
                        updateLog("ESP32 connection confirmed: $message")
                    }
                }
            }
        }
        
        bluetoothManager.onError = { error ->
            activity?.runOnUiThread {
                updateLog("Error: $error")
                binding.btnConnect.text = getString(R.string.connect)
                binding.btnConnect.isEnabled = true
                binding.btnTest.isEnabled = false
                binding.btnLedOn.isEnabled = false
                isConnected = false
            }
        }
    }
    
    private fun showDeviceList() {
        val devices = bluetoothManager.getDiscoveredDevices()
        if (devices.isEmpty()) {
            updateLog("No devices found. Start scanning first.")
            return
        }
        
        val deviceNames = devices.map { device ->
            val name = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) {
                    try {
                        device.name ?: "Unknown Device"
                    } catch (e: SecurityException) {
                        "Device ${device.address.takeLast(4)}"
                    }
                } else {
                    "Device ${device.address.takeLast(4)}"
                }
            } else {
                try {
                    device.name ?: "Unknown Device"
                } catch (e: SecurityException) {
                    "Device ${device.address.takeLast(4)}"
                }
            }
            "$name (${device.address})"
        }
        
        val builder = androidx.appcompat.app.AlertDialog.Builder(requireContext())
        builder.setTitle("Select ESP32 Device")
        builder.setItems(deviceNames.toTypedArray()) { _, which ->
            val selectedDevice = devices[which]
            updateLog("Connecting to ${deviceNames[which]}...")
            bluetoothManager.connectToDevice(selectedDevice)
        }
        builder.setNegativeButton("Cancel", null)
        builder.show()
    }
    
    private fun parseESP32Temperature(data: String) {
        try {
            // Handle ESP32 format: "Temp: 25.5°C"
            val tempMatch = Regex("Temp:\\s*(\\d+\\.?\\d*)\\s*°C").find(data)
            tempMatch?.let { match ->
                val tempValue = match.groupValues[1].toFloatOrNull()
                tempValue?.let { updateTemperature(it) }
            }
        } catch (e: Exception) {
            updateLog("Error parsing ESP32 temperature: ${e.message}")
        }
    }
    
    private fun parseSensorData(data: String) {
        try {
            when {
                data.startsWith("TEMP:") -> {
                    val temp = data.removePrefix("TEMP:").trim().toFloatOrNull()
                    temp?.let { updateTemperature(it) }
                }
                data.startsWith("HUMIDITY:") -> {
                    val humidity = data.removePrefix("HUMIDITY:").trim().toFloatOrNull()
                    humidity?.let { updateMoisture(it) }
                }
            }
        } catch (e: Exception) {
            updateLog("Error parsing sensor data: ${e.message}")
        }
    }
    
    private fun updateTemperature(temperature: Float) {
        // Update UI with temperature
        binding.temperatureValue.text = String.format("%.1f", temperature)
        
        // Update prediction data
        temperatureHistory.add(temperature.toDouble())
        timestampHistory.add(System.currentTimeMillis())
        
        // Keep only the last 1000 readings
        if (temperatureHistory.size > 1000) {
            temperatureHistory.removeAt(0)
            timestampHistory.removeAt(0)
        }
        
        // Update prediction if we have enough data
        if (temperatureHistory.size >= 2) {
            updatePrediction()
        }
    }
    
    private fun updateBatteryLevel(level: Int) {
        if (level in 0..100) {
            val now = System.currentTimeMillis()
            // Only update if level changed significantly or after threshold
            if (level != batteryLevel || now - lastBatteryUpdate > BATTERY_UPDATE_THRESHOLD) {
                batteryLevel = level
                lastBatteryUpdate = now
                updateBatteryUI()
                updateLog("Battery: $level%")
            }
        }
    }
    
    private fun updateBatteryUI() {
        if (!::_binding.isInitialized) return
        
        with(binding) {
            if (batteryLevel < 0) {
                // No battery data available
                tvBatteryLevel.text = getString(R.string.not_available)
                ivBatteryIcon.setImageResource(R.drawable.ic_battery_unknown)
                batteryProgress.visibility = View.INVISIBLE
            } else {
                // Update battery level text
                tvBatteryLevel.text = getString(R.string.battery_percent, batteryLevel)
                
                // Update battery icon based on level
                ivBatteryIcon.setImageResource(
                    when {
                        batteryLevel < 10 -> R.drawable.ic_battery_alert
                        batteryLevel < 40 -> R.drawable.ic_battery_alert
                        batteryLevel < 80 -> R.drawable.ic_battery_50
                        else -> R.drawable.ic_battery_full
                    }
                )
                
                // Set icon tint based on battery level
                val tintColor = when {
                    batteryLevel < 10 -> ContextCompat.getColor(requireContext(), R.color.error)
                    batteryLevel < 40 -> ContextCompat.getColor(requireContext(), R.color.warning)
                    else -> ContextCompat.getColor(requireContext(), R.color.success)
                }
                
                ivBatteryIcon.setColorFilter(tintColor)
                batteryProgress.visibility = View.INVISIBLE
            }
        }
    }

    private fun updateMoisture(moisture: Float) {
        // Update UI with moisture
        binding.moistureValue.text = String.format("%.1f", moisture)
        
        // Apply gradient to moisture value using theme colors
        binding.moistureValue.applyGradientText(
            ContextCompat.getColor(requireContext(), R.color.teal_600),
            ContextCompat.getColor(requireContext(), R.color.secondary)
        )
        
        // Update log
        updateLog("Moisture: $moisture%")
        
        // Check if we need to show a notification (e.g., if moisture is too low)
        // Notify if moisture below threshold (< 50%), rate-limited to 60s
        val now = System.currentTimeMillis()
        if (moisture < 50f && now - lastMoistureAlertAt > 60_000) {
            NotificationHelper.notifyLowMoisture(requireContext(), moisture)
            lastMoistureAlertAt = now
        }
    }
    
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        // Inflate prediction card
        predictionCard = layoutInflater.inflate(R.layout.card_prediction, binding.root as ViewGroup, false)
        
        setupChart()
        setupBluetoothManager()
        setupConnectButton()
        
        // Initialize with current time as curing start time if not set
        if (curingStartTime == 0L) {
            curingStartTime = System.currentTimeMillis()
        }
        
        // Set up prediction UI after initializing the start time
        setupPredictionUI()
        
        // Initial log message
        updateLog("Application started")
        updateLog("Ready to connect to ESP32")
        
        // Check permissions on startup
        if (!checkBluetoothPermissions()) {
            updateLog("Bluetooth permissions not granted - please grant permissions to use the app")
        } else {
            updateLog("Bluetooth permissions are granted")
        }
    }
    
    private fun setupChart() {
        val lineChart = binding.lineChart
        
        // Configure chart appearance
        lineChart.description.isEnabled = false
        lineChart.setTouchEnabled(true)
        lineChart.isDragEnabled = true
        lineChart.setScaleEnabled(true)
        lineChart.setPinchZoom(true)
        lineChart.setDrawGridBackground(false)
        
        // Configure x-axis
        val xAxis = lineChart.xAxis
        xAxis.position = XAxis.XAxisPosition.BOTTOM
        xAxis.setDrawGridLines(false)
        xAxis.granularity = 1f
        xAxis.labelCount = 5
        
        // Configure y-axis (left)
        val yAxisLeft = lineChart.axisLeft
        yAxisLeft.setDrawGridLines(true)
        yAxisLeft.axisMinimum = 0f
        yAxisLeft.axisMaximum = 100f
        yAxisLeft.axisLineWidth = 2f
        
        // Disable right y-axis
        val yAxisRight = lineChart.axisRight
        yAxisRight.isEnabled = false
        
        // Configure legend
        val legend = lineChart.legend
        legend.isEnabled = true
        legend.formSize = 10f
        legend.textSize = 12f
        
        // Add sample data
        updateChartWithSampleData()
    }
    
    private fun updateChartWithSampleData() {
        val lineChart = binding.lineChart
        
        // Create sample data for temperature and moisture
        val tempEntries = ArrayList<Entry>()
        val moistureEntries = ArrayList<Entry>()
        
        for (i in 0..10) {
            tempEntries.add(Entry(i.toFloat(), (20 + Math.random() * 10).toFloat()))
            moistureEntries.add(Entry(i.toFloat(), (60 + Math.random() * 20).toFloat()))
        }
        
        // Create datasets
        val tempDataSet = LineDataSet(tempEntries, "Temperature (°C)").apply {
            color = Color.parseColor("#1565C0")
            setCircleColor(Color.parseColor("#1565C0"))
            lineWidth = 2f
            circleRadius = 4f
            setDrawCircleHole(false)
            valueTextSize = 9f
            setDrawFilled(false)
            mode = LineDataSet.Mode.CUBIC_BEZIER
        }
        
        val moistureDataSet = LineDataSet(moistureEntries, "Moisture (%)").apply {
            color = Color.parseColor("#2E7D32")
            setCircleColor(Color.parseColor("#2E7D32"))
            lineWidth = 2f
            circleRadius = 4f
            setDrawCircleHole(false)
            valueTextSize = 9f
            setDrawFilled(false)
            mode = LineDataSet.Mode.CUBIC_BEZIER
        }
        
        // Set x-axis labels (time or date)
        val xAxis = lineChart.xAxis
        val xValues = (0..10).map { "${it}h" }.toTypedArray()
        xAxis.valueFormatter = IndexAxisValueFormatter(xValues)
        
        // Combine datasets and set to chart
        val lineData = LineData(tempDataSet, moistureDataSet)
        lineChart.data = lineData
        lineChart.invalidate() // Refresh the chart
    }

    
    private fun updatePrediction() {
        if (temperatureHistory.size < 2) return
        
        try {
            val prediction = predictionHelper.predictCuringProgress(
                temperatures = temperatureHistory,
                timestamps = timestampHistory
            )
            updatePredictionUI(prediction)
        } catch (e: Exception) {
            Log.e("DashboardFragment", "Error updating prediction", e)
        }
    }
    
    private fun updatePredictionUI(prediction: PredictionHelper.PredictionResult) {
        val context = context ?: return
        
        // Update prediction card views
        predictionCard.findViewById<TextView>(R.id.text_maturity_index)?.text = 
            context.getString(R.string.maturity_index, prediction.maturityIndex)
            
        predictionCard.findViewById<TextView>(R.id.text_completion_date)?.text = 
            DateFormat.getDateInstance(DateFormat.MEDIUM).format(prediction.estimatedCompletionDate)
            
        // Update progress and estimated strength if available
        prediction.estimatedStrength?.let { strength ->
            val progress = (strength * 100).toInt().coerceIn(0, 100)
            predictionCard.findViewById<com.google.android.material.progressindicator.CircularProgressIndicator>(R.id.progress_cured)?.progress = progress
            predictionCard.findViewById<TextView>(R.id.text_percent_cured)?.text = "$progress%"
            predictionCard.findViewById<TextView>(R.id.text_estimated_strength)?.text = 
                getString(R.string.estimated_strength, progress)
        }
    }
    
    private fun applyValueGradients() {
        binding.temperatureValue.applyGradientText(
            ContextCompat.getColor(requireContext(), R.color.primary),
            ContextCompat.getColor(requireContext(), R.color.error)
        )
        binding.moistureValue.applyGradientText(
            ContextCompat.getColor(requireContext(), R.color.teal_600),
            ContextCompat.getColor(requireContext(), R.color.secondary)
        )
    }
    
    private fun setupPredictionUI() {
        // Add prediction card to the layout
        val container = binding.root.getChildAt(0) as? ViewGroup
        container?.addView(predictionCard, 1)
        
        // Set up click listeners
        predictionCard.findViewById<View>(R.id.btn_calendar)?.setOnClickListener {
            showCalendarDialog()
        }
        
        // Initialize progress indicator
        predictionCard.findViewById<com.google.android.material.progressindicator.CircularProgressIndicator>(R.id.progress_cured)?.apply {
            max = 100
            progress = 0
        }
        
        // Initial prediction update
        updatePrediction()
    }
    
    private fun updateTemperatureHistory(temperature: Double) {
        val now = System.currentTimeMillis()
        temperatureHistory.add(temperature)
        timestampHistory.add(now)
        
        // Keep only the last 1000 readings to prevent memory issues
        if (temperatureHistory.size > 1000) {
            temperatureHistory.removeAt(0)
            timestampHistory.removeAt(0)
        }
        
        // Update prediction when we have enough data
        if (temperatureHistory.size >= 2) {
            updatePrediction()
        }
    }
    
    private fun showCalendarDialog() {
        val today = MaterialDatePicker.todayInUtcMilliseconds()
        
        // Create date picker for start date
        val datePicker = MaterialDatePicker.Builder.datePicker()
            .setTitleText("Select Curing Start Date")
            .setSelection(today)
            .build()

        datePicker.addOnPositiveButtonClickListener { selectedDate ->
            // When a date is selected, predict the curing end date
            predictCuringEndDate(selectedDate)
        }
        
        datePicker.show(parentFragmentManager, "DATE_PICKER")
    }
    
    private fun predictCuringEndDate(startDate: Long) {
        try {
            val prediction = predictionHelper.predictCuringProgress(
                temperatures = temperatureHistory,
                timestamps = timestampHistory
            )
            
            // Calculate estimated curing duration in days based on temperature data
            val avgTemp = temperatureHistory.average()
            // Simple formula: Higher temperature = faster curing
            val baseCuringDays = 28 // Standard curing period at 20°C
            val tempFactor = 20.0 / avgTemp.coerceAtLeast(5.0) // Prevent division by zero
            val estimatedCuringDays = (baseCuringDays * tempFactor).toInt().coerceIn(7, 60) // 1-2 months range
            
            // Calculate end date
            val calendar = Calendar.getInstance().apply {
                timeInMillis = startDate
                add(Calendar.DAY_OF_YEAR, estimatedCuringDays)
            }
            val endDate = calendar.timeInMillis
            
            // Format dates
            val dateFormat = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
            val startDateStr = dateFormat.format(Date(startDate))
            val endDateStr = dateFormat.format(Date(endDate))
            
            // Create updated prediction with end date
            val updatedPrediction = prediction.copy(estimatedCompletionDate = Date(endDate))
            
            // Update UI with the prediction
            updatePredictionUI(updatedPrediction)
            
            // Show prediction details
            val message = """
                Curing Start: $startDateStr
                Predicted Completion: $endDateStr
                estimated Duration: $estimatedCuringDays days
                
                Based on current conditions, the concrete should reach ${(updatedPrediction.estimatedStrength * 100).toInt()}% of target strength by the completion date.
            """.trimIndent()
            
            // Show details in a dialog
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Curing Prediction")
                .setMessage(message)
                .setPositiveButton("OK", null)
                .show()
            
            updateLog("New prediction: $message")
            
        } catch (e: Exception) {
            Log.e("DashboardFragment", "Error predicting curing end date", e)
            Toast.makeText(context, "Error predicting curing end date: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
    
    override fun onDestroyView() {
        super.onDestroyView()
        // Clean up Bluetooth resources
        if (::bluetoothManager.isInitialized) {
            bluetoothManager.cleanup()
        }
        // No need to set _binding to null with lateinit
    }
    
    @Deprecated("Deprecated in Java")
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        @Suppress("DEPRECATION")
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (::bluetoothManager.isInitialized) {
            bluetoothManager.onRequestPermissionsResult(requestCode, permissions, grantResults)
        }
    }
}

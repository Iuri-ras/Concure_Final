package com.example.concure

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.example.concure.databinding.ActivityMainBinding
import com.example.concure.DashboardFragment
import com.example.concure.R
import com.google.android.material.bottomnavigation.BottomNavigationView

class MainActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityMainBinding
    private val requestNotifPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* granted -> no-op, alerts will work once granted */ }
    
    // Bluetooth permissions launcher
    private val requestBluetoothPermissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        Log.d("MainActivity", "Permission request result: $permissions")
        val allGranted = permissions.entries.all { it.value }
        if (allGranted) {
            Log.d("MainActivity", "All Bluetooth permissions granted")
            android.widget.Toast.makeText(this, "Bluetooth permissions granted!", android.widget.Toast.LENGTH_SHORT).show()
        } else {
            Log.w("MainActivity", "Some Bluetooth permissions denied")
            val deniedPermissions = permissions.entries.filter { !it.value }.map { it.key }
            Log.w("MainActivity", "Denied permissions: $deniedPermissions")
            android.widget.Toast.makeText(this, "Bluetooth permissions denied. App may not work properly.", android.widget.Toast.LENGTH_LONG).show()
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        // Add debug logging
        Log.d("MainActivity", "App starting - Android version: ${Build.VERSION.SDK_INT}")
        Log.d("MainActivity", "Checking current permissions...")
        
        checkAndLogPermissions()
        requestNotificationPermissionIfNeeded()
        requestBluetoothPermissionsIfNeeded()
        setupNavigation()

        // Menu click: open NotificationsActivity
        binding.toolbar.setOnMenuItemClickListener { item ->
            if (item.itemId == R.id.action_notifications) {
                startActivity(Intent(this, NotificationsActivity::class.java))
                true
            } else false
        }
    }
    
    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                requestNotifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
    
    private fun requestBluetoothPermissionsIfNeeded() {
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
        
        val permissionsToRequest = requiredPermissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }.toTypedArray()
        
        if (permissionsToRequest.isNotEmpty()) {
            Log.d("MainActivity", "Requesting Bluetooth permissions: ${permissionsToRequest.joinToString()}")
            Log.d("MainActivity", "Android version: ${Build.VERSION.SDK_INT}")
            Log.d("MainActivity", "Required permissions: ${requiredPermissions.joinToString()}")
            Log.d("MainActivity", "Missing permissions: ${permissionsToRequest.joinToString()}")
            
            // Show a toast to make it visible to user
            android.widget.Toast.makeText(this, "Requesting Bluetooth permissions...", android.widget.Toast.LENGTH_LONG).show()
            
            requestBluetoothPermissions.launch(permissionsToRequest)
        } else {
            Log.d("MainActivity", "All Bluetooth permissions already granted")
            android.widget.Toast.makeText(this, "Bluetooth permissions already granted", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    
    fun hasBluetoothPermissions(): Boolean {
        val requiredPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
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
        
        return requiredPermissions.all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }
    }
    
    fun checkAndLogPermissions() {
        val requiredPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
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
        
        Log.d("MainActivity", "=== PERMISSION STATUS ===")
        requiredPermissions.forEach { permission ->
            val granted = ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
            Log.d("MainActivity", "$permission: ${if (granted) "GRANTED" else "DENIED"}")
        }
        Log.d("MainActivity", "=== END PERMISSION STATUS ===")
    }
    
    private fun setupNavigation() {
        try {
            val navHostFragment = supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as? NavHostFragment
                ?: throw IllegalStateException("NavHostFragment not found")
                
            val navController = navHostFragment.navController
            
            // Set up bottom navigation
            binding.bottomNavigation.setupWithNavController(navController)
            
            // Set up the toolbar with the navigation controller
            setSupportActionBar(binding.toolbar)
            
            // Update toolbar title based on current destination
            navController.addOnDestinationChangedListener { _, destination, _ ->
                binding.toolbar.title = when (destination.id) {
                    R.id.navigation_dashboard -> getString(R.string.title_dashboard)
                    R.id.navigation_logs -> getString(R.string.logs_title)
                    R.id.navigation_settings -> getString(R.string.settings_title)
                    else -> getString(R.string.app_name)
                }
            }
        } catch (e: Exception) {
            Log.e("MainActivity", "Error setting up navigation", e)
            // Fallback to default behavior if navigation fails
            supportFragmentManager.beginTransaction()
                .replace(R.id.nav_host_fragment, DashboardFragment())
                .commitNow()
        }
    }
}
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
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        requestNotificationPermissionIfNeeded()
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
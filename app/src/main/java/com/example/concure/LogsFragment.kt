package com.example.concure

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.example.concure.databinding.FragmentLogsBinding

class LogsFragment : Fragment() {
    
    private var _binding: FragmentLogsBinding? = null
    private val binding get() = _binding!!
    
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLogsBinding.inflate(inflater, container, false)
        return binding.root
    }
    
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        setupClearButton()
        loadLogs()
    }
    
    private fun setupClearButton() {
        binding.btnClearLogs.setOnClickListener {
            binding.logsContent.text = getString(R.string.default_log)
        }
    }
    
    private fun loadLogs() {
        // TODO: Load logs from persistent storage or shared ViewModel
        val sampleLogs = buildString {
            appendLine("2025-10-03 15:30:00: App started")
            appendLine("2025-10-03 15:30:05: Bluetooth initialized")
            appendLine("2025-10-03 15:30:10: Scanning for devices...")
            appendLine("2025-10-03 15:30:15: No devices found")
            appendLine("2025-10-03 15:30:20: Scan completed")
        }
        binding.logsContent.text = sampleLogs
    }
    
    fun addLog(message: String) {
        val timestamp = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault())
            .format(java.util.Date())
        val currentLogs = binding.logsContent.text.toString()
        binding.logsContent.text = "$timestamp: $message\n$currentLogs"
    }
    
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

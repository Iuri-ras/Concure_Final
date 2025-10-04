package com.example.concure

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.example.concure.databinding.FragmentSettingsBinding

class SettingsFragment : Fragment() {
    
    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!
    
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }
    
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        setupSwitches()
    }
    
    private fun setupSwitches() {
        // Auto-connect switch
        binding.switchAutoConnect.setOnCheckedChangeListener { _, isChecked ->
            Toast.makeText(
                requireContext(),
                "Auto-connect ${if (isChecked) "enabled" else "disabled"}",
                Toast.LENGTH_SHORT
            ).show()
            // TODO: Save preference
        }
        
        // Bluetooth switch
        binding.switchBluetooth.setOnCheckedChangeListener { _, isChecked ->
            Toast.makeText(
                requireContext(),
                "Bluetooth ${if (isChecked) "enabled" else "disabled"}",
                Toast.LENGTH_SHORT
            ).show()
            // TODO: Enable/disable Bluetooth
        }
        
        // Temperature alerts switch
        binding.switchTempAlerts.setOnCheckedChangeListener { _, isChecked ->
            Toast.makeText(
                requireContext(),
                "Temperature alerts ${if (isChecked) "enabled" else "disabled"}",
                Toast.LENGTH_SHORT
            ).show()
            // TODO: Save preference
        }
        
        // Moisture alerts switch
        binding.switchMoistureAlerts.setOnCheckedChangeListener { _, isChecked ->
            Toast.makeText(
                requireContext(),
                "Moisture alerts ${if (isChecked) "enabled" else "disabled"}",
                Toast.LENGTH_SHORT
            ).show()
            // TODO: Save preference
        }
    }
    
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

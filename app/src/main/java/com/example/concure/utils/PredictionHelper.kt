package com.example.concure.utils

import android.content.Context
import android.util.Log
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow

/**
 * Helper class for predicting concrete curing progress using the Nurse-Saul maturity function.
 * Implements ASTM C1074 (Maturity Method) for concrete strength prediction.
 */
class PredictionHelper(private val context: Context) {
    
    // Constants for Nurse-Saul equation (typical values, can be adjusted)
    companion object {
        private const val TAG = "PredictionHelper"
        private const val REFERENCE_TEMPERATURE = -10.0 // °C, reference temperature for maturity calculation
        private const val MATURITY_CONSTANT = 0.5 // Typical value for normal concrete (1/day)
        private const val STRENGTH_CONSTANT_A = 20.0 // MPa, typical 28-day strength
        private const val STRENGTH_CONSTANT_B = 0.8 // Dimensionless constant
        
        // Curing milestones (in days)
        private const val INITIAL_SET = 1
        private const val FINAL_SET = 2
        private const val SEVEN_DAY_STRENGTH = 7
        private const val TWENTY_EIGHT_DAY_STRENGTH = 28
    }
    
    /**
     * Data class to hold prediction results
     */
    data class PredictionResult(
        val maturityIndex: Double,           // Maturity index in °C·hours
        val estimatedStrength: Double,        // Estimated strength in MPa
        val percentCured: Int,               // Percentage of target strength achieved (0-100)
        val estimatedCompletionDate: Date,    // Predicted date to reach target strength
        val milestones: List<Milestone>      // Key curing milestones
    )
    
    /**
     * Data class for curing milestones
     */
    data class Milestone(
        val name: String,        // Name of the milestone
        val date: Date,          // Estimated date
        val description: String,  // Description of the milestone
        val isCompleted: Boolean // Whether this milestone has been reached
    )
    
    /**
     * Calculate the maturity index using the Nurse-Saul equation
     * @param temperatures List of temperature measurements in °C
     * @param timeIntervals Time intervals between measurements in hours
     * @return Maturity index in °C·hours
     */
    fun calculateMaturityIndex(temperatures: List<Double>, timeIntervals: List<Long>): Double {
        if (temperatures.size != timeIntervals.size || temperatures.isEmpty()) {
            throw IllegalArgumentException("Temperature and time intervals must be non-empty and of equal size")
        }
        
        var maturity = 0.0
        for (i in temperatures.indices) {
            val temp = temperatures[i]
            val time = timeIntervals[i]
            // Nurse-Saul equation: M = Σ(T - T0) * Δt
            maturity += (temp - REFERENCE_TEMPERATURE) * time
        }
        
        return maturity
    }
    
    /**
     * Estimate compressive strength using the maturity-strength relationship
     * @param maturity Maturity index in °C·hours
     * @return Estimated compressive strength in MPa
     */
    private fun estimateStrength(maturity: Double): Double {
        // Using a simple exponential relationship: S = A * (1 - e^(-B * M))
        return STRENGTH_CONSTANT_A * (1 - exp(-STRENGTH_CONSTANT_B * (maturity / 1000))) // Scale maturity for better numerical stability
    }
    
    /**
     * Predict the curing progress based on temperature history
     * @param temperatures List of temperature measurements in °C
     * @param timestamps List of timestamps for the measurements (in milliseconds since epoch)
     * @return PredictionResult containing all prediction data
     */
    fun predictCuringProgress(temperatures: List<Double>, timestamps: List<Long>): PredictionResult {
        if (temperatures.size != timestamps.size || temperatures.size < 2) {
            throw IllegalArgumentException("Temperature and timestamp lists must be of equal size and contain at least 2 measurements")
        }
        
        // Calculate time intervals in hours
        val timeIntervals = mutableListOf<Long>()
        for (i in 1 until timestamps.size) {
            val intervalHours = (timestamps[i] - timestamps[i - 1]) / (1000 * 60 * 60.0)
            timeIntervals.add(intervalHours.toLong())
        }
        
        // Calculate maturity index
        val maturityIndex = calculateMaturityIndex(temperatures, timeIntervals)
        
        // Estimate current strength
        val currentStrength = estimateStrength(maturityIndex)
        
        // Calculate percentage of target strength (28-day strength)
        val targetMaturity = calculateMaturityForDays(TWENTY_EIGHT_DAY_STRENGTH.toDouble())
        val percentCured = (maturityIndex / targetMaturity * 100).toInt().coerceIn(0, 100)
        
        // Estimate completion date
        val lastTimestamp = timestamps.last()
        val daysRemaining = ((targetMaturity - maturityIndex) / (24 * (temperatures.average() - REFERENCE_TEMPERATURE))).toLong()
        val calendar = Calendar.getInstance().apply {
            timeInMillis = lastTimestamp
            add(Calendar.DAY_OF_YEAR, daysRemaining.toInt())
        }
        val estimatedCompletionDate = calendar.time
        
        // Generate milestones
        val milestones = generateMilestones(timestamps.first(), maturityIndex, targetMaturity)
        
        return PredictionResult(
            maturityIndex = maturityIndex,
            estimatedStrength = currentStrength,
            percentCured = percentCured,
            estimatedCompletionDate = estimatedCompletionDate,
            milestones = milestones
        )
    }
    
    /**
     * Generate curing milestones
     */
    private fun generateMilestones(startTime: Long, currentMaturity: Double, targetMaturity: Double): List<Milestone> {
        val calendar = Calendar.getInstance()
        val dateFormat = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
        
        val milestones = mutableListOf<Milestone>()
        
        // Initial set milestone (1 day)
        val initialSetDate = Date(startTime + INITIAL_SET * 24 * 60 * 60 * 1000L)
        val initialSetMaturity = calculateMaturityForDays(INITIAL_SET.toDouble())
        milestones.add(
            Milestone(
                name = "Initial Set",
                date = initialSetDate,
                description = "Concrete begins to harden",
                isCompleted = currentMaturity >= initialSetMaturity
            )
        )
        
        // Final set milestone (2 days)
        val finalSetDate = Date(startTime + FINAL_SET * 24 * 60 * 60 * 1000L)
        val finalSetMaturity = calculateMaturityForDays(FINAL_SET.toDouble())
        milestones.add(
            Milestone(
                name = "Final Set",
                date = finalSetDate,
                description = "Concrete hardens enough for finishing",
                isCompleted = currentMaturity >= finalSetMaturity
            )
        )
        
        // 7-day strength milestone
        val sevenDayDate = Date(startTime + SEVEN_DAY_STRENGTH * 24 * 60 * 60 * 1000L)
        val sevenDayMaturity = calculateMaturityForDays(SEVEN_DAY_STRENGTH.toDouble())
        milestones.add(
            Milestone(
                name = "7-Day Strength",
                date = sevenDayDate,
                description = "~65% of 28-day strength typically achieved",
                isCompleted = currentMaturity >= sevenDayMaturity
            )
        )
        
        // 28-day strength milestone (target)
        val twentyEightDayDate = Date(startTime + TWENTY_EIGHT_DAY_STRENGTH * 24 * 60 * 60 * 1000L)
        milestones.add(
            Milestone(
                name = "28-Day Strength",
                date = twentyEightDayDate,
                description = "Target design strength",
                isCompleted = currentMaturity >= targetMaturity
            )
        )
        
        return milestones
    }
    
    /**
     * Helper to calculate maturity for a given number of days at 20°C
     */
    private fun calculateMaturityForDays(days: Double, temperature: Double = 20.0): Double {
        return (temperature - REFERENCE_TEMPERATURE) * days * 24 // °C·hours
    }
    
    /**
     * Format a date for display
     */
    fun formatDate(date: Date): String {
        return SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(date)
    }
}

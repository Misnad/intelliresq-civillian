package com.cusat.intelliresq

import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.widget.Toast
import com.cusat.intelliresq.databinding.ActivitySettingsBinding

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private val prefsName = "AppPreferences"
    private val keyName = "Name"
    private val keyCarNumber = "CarNumber" // Will be used as LicensePlate
    private val keyBloodGroup = "BloodGroup"
    private val keyPassengerCount = "PassengerCount"
    private val keyBaseUrl = "BaseUrl" // New key for Base URL

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        loadSettings()

        binding.buttonSaveSettings.setOnClickListener {
            val name = binding.editTextDetail1.text.toString()
            val carNumber = binding.editTextDetail2.text.toString()
            val bloodGroup = binding.editTextDetail3.text.toString()
            val passengerCountStr = binding.editTextPassengerCount.text.toString()
            val baseUrl = binding.editTextBaseUrl.text.toString() // Get Base URL

            if (name.isBlank() || carNumber.isBlank() || bloodGroup.isBlank() || passengerCountStr.isBlank() || baseUrl.isBlank()) { // Added baseUrl to check
                Toast.makeText(this, "Please fill all details, including Base URL", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            
            try {
                val passengerCount = passengerCountStr.toInt()
                if (passengerCount < 0) {
                    Toast.makeText(this, "Passenger count cannot be negative", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                // Consider adding URL validation for baseUrl if needed
                saveSettings(name, carNumber, bloodGroup, passengerCount, baseUrl) // Pass baseUrl
                Toast.makeText(this, "Details Saved!", Toast.LENGTH_SHORT).show()
                finish() 
            } catch (e: NumberFormatException) {
                Toast.makeText(this, "Please enter a valid number for passenger count", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun loadSettings() {
        val sharedPref = getSharedPreferences(prefsName, MODE_PRIVATE)
        binding.editTextDetail1.setText(sharedPref.getString(keyName, ""))
        binding.editTextDetail2.setText(sharedPref.getString(keyCarNumber, ""))
        binding.editTextDetail3.setText(sharedPref.getString(keyBloodGroup, ""))
        
        val passengerCount = sharedPref.getInt(keyPassengerCount, 1)
        binding.editTextPassengerCount.setText(passengerCount.toString())
        
        // Load Base URL, use default from strings.xml if not found
        val defaultBaseUrl = getString(R.string.preference_base_url_default)
        binding.editTextBaseUrl.setText(sharedPref.getString(keyBaseUrl, defaultBaseUrl))
    }

    private fun saveSettings(name: String, carNumber: String, bloodGroup: String, passengerCount: Int, baseUrl: String) { // Added baseUrl parameter
        val sharedPref = getSharedPreferences(prefsName, MODE_PRIVATE) ?: return
        with (sharedPref.edit()) {
            putString(keyName, name)
            putString(keyCarNumber, carNumber)
            putString(keyBloodGroup, bloodGroup)
            putInt(keyPassengerCount, passengerCount)
            putString(keyBaseUrl, baseUrl) // Save Base URL
            apply()
        }
    }
}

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

            if (name.isBlank() || carNumber.isBlank() || bloodGroup.isBlank() || passengerCountStr.isBlank()) {
                Toast.makeText(this, "Please fill all details", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            
            try {
                val passengerCount = passengerCountStr.toInt()
                if (passengerCount < 0) {
                    Toast.makeText(this, "Passenger count cannot be negative", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                saveSettings(name, carNumber, bloodGroup, passengerCount)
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
        // Load passenger count, default to 1 if not set or invalid
        val passengerCount = sharedPref.getInt(keyPassengerCount, 1)
        binding.editTextPassengerCount.setText(passengerCount.toString())
    }

    private fun saveSettings(name: String, carNumber: String, bloodGroup: String, passengerCount: Int) {
        val sharedPref = getSharedPreferences(prefsName, MODE_PRIVATE) ?: return
        with (sharedPref.edit()) {
            putString(keyName, name)
            putString(keyCarNumber, carNumber) // This is our license_plate
            putString(keyBloodGroup, bloodGroup)
            putInt(keyPassengerCount, passengerCount)
            apply()
        }
    }
}

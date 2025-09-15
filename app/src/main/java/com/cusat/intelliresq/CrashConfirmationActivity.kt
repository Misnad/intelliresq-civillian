package com.cusat.intelliresq

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.os.Bundle
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.lifecycle.lifecycleScope
import com.cusat.intelliresq.databinding.ActivityCrashConfirmationBinding
import com.cusat.intelliresq.model.crash.CrashDetails
import com.cusat.intelliresq.service.crash.CrashApiService
import com.cusat.intelliresq.service.crash.CrashRetrofitClient
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.launch

class CrashConfirmationActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCrashConfirmationBinding
    private var countDownTimer: CountDownTimer? = null
    private val countdownDurationSeconds = 10
    private lateinit var crashApiService: CrashApiService
    private lateinit var fusedLocationClient: FusedLocationProviderClient

    private var initialCrashDetails: CrashDetails? = null
    private var finalCrashDetails: CrashDetails? = null // Will hold details with updated location

    private var isLocationFetched = false
    private var isCountdownOver = false
    private var isProcessCompleted = false // To prevent multiple actions

    private var locationCancellationTokenSource: CancellationTokenSource? = null

    companion object {
        private const val TAG = "CrashConfirmActivity"
        const val EXTRA_CRASH_DETAILS = "com.cusat.intelliresq.EXTRA_CRASH_DETAILS"
        // LOCATION_NOT_FETCHED is defined in CrashDetectionService, use it for checking
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCrashConfirmationBinding.inflate(layoutInflater)
        setContentView(binding.root)

        crashApiService = CrashRetrofitClient.getApiService(this) // Changed here
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        window.setLayout(
            (resources.displayMetrics.widthPixels * 0.85).toInt(),
            android.view.WindowManager.LayoutParams.WRAP_CONTENT
        )
        this.setFinishOnTouchOutside(false)

        initialCrashDetails = intent.getParcelableExtra(EXTRA_CRASH_DETAILS)
        if (initialCrashDetails == null) {
            Toast.makeText(this, "Error: Critical crash data missing.", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        finalCrashDetails = initialCrashDetails?.copy() // Start with a copy

        binding.textviewConfirmTitle.text = "Crash Detected!"
        binding.textviewConfirmMessage.text = "Attempting to get your location..."

        binding.buttonCancelReport.setOnClickListener {
            if (!isProcessCompleted) {
                isProcessCompleted = true
                locationCancellationTokenSource?.cancel()
                countDownTimer?.cancel()
                Toast.makeText(this, "Crash report cancelled by user.", Toast.LENGTH_SHORT).show()
                finish()
            }
        }

        startLocationFetch()
        startCountdownDisplay()
    }

    private fun startLocationFetch() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            Log.w(TAG, "Location permission not granted at time of confirmation. Using placeholder.")
            updateDetailsWithLocation(null) // Proceeds with placeholder location
            return
        }

        locationCancellationTokenSource = CancellationTokenSource()
        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, locationCancellationTokenSource!!.token)
            .addOnSuccessListener { location: Location? ->
                if (location != null) {
                    Log.i(TAG, "Location fetched successfully: Lat=${location.latitude}, Lon=${location.longitude}")
                    binding.textviewConfirmMessage.text = "Location acquired. Preparing report..."
                    updateDetailsWithLocation(location)
                } else {
                    Log.w(TAG, "Fetched location is null. Using placeholder.")
                    binding.textviewConfirmMessage.text = "Could not determine precise location. Using last known or default."
                    updateDetailsWithLocation(null)
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Failed to fetch location: ${e.message}. Using placeholder.")
                binding.textviewConfirmMessage.text = "Location fetch failed. Using last known or default."
                updateDetailsWithLocation(null)
            }
    }

    private fun updateDetailsWithLocation(location: Location?) {
        finalCrashDetails = finalCrashDetails?.copy(
            latitude = location?.latitude ?: 0.0, // Fallback to 0.0 if null
            longitude = location?.longitude ?: 0.0  // Fallback to 0.0 if null
        )
        isLocationFetched = true
        attemptSendReport()
    }

    private fun startCountdownDisplay() {
        binding.textviewCountdown.text = "Sending in ${countdownDurationSeconds}s..."
        countDownTimer = object : CountDownTimer((countdownDurationSeconds * 1000).toLong(), 1000) {
            override fun onTick(millisUntilFinished: Long) {
                if (!isProcessCompleted) {
                    val secondsRemaining = millisUntilFinished / 1000
                    binding.textviewCountdown.text = "Sending in ${secondsRemaining}s..."
                }
            }

            override fun onFinish() {
                if (!isProcessCompleted) {
                    isCountdownOver = true
                    attemptSendReport()
                }
            }
        }.start()
    }

    private fun attemptSendReport() {
        if (isProcessCompleted) return

        if (isLocationFetched && isCountdownOver) {
            finalCrashDetails?.let {
                sendActualCrashReport(it)
            } ?: run {
                Log.e(TAG, "Error: Final crash details are null before sending.")
                Toast.makeText(this, "Internal error preparing report data.", Toast.LENGTH_LONG).show()
                isProcessCompleted = true // Prevent further actions
                finish()
            }
        } else if (!isLocationFetched && isCountdownOver) {
            binding.textviewCountdown.text = "Waiting for location..."
            binding.textviewConfirmMessage.text = "Location is still being determined to send the report."
        } else {
            // Either countdown is still active, or location not yet fetched, or both.
            // UI messages are updated by their respective callbacks.
        }
    }

    private fun sendActualCrashReport(detailsToSend: CrashDetails) {
        if (isProcessCompleted) return // Should be redundant due to the call in attemptSendReport
        isProcessCompleted = true

        binding.textviewCountdown.text = "Sending report..."
        binding.buttonCancelReport.isEnabled = false
        binding.buttonCancelReport.alpha = 0.5f

        lifecycleScope.launch {
            try {
                Log.d(TAG, "Reporting crash with details: $detailsToSend")
                val response = crashApiService.reportCrash(detailsToSend)
                if (response.isSuccessful && response.body() != null) {
                    val crashResponse = response.body()!!
                    Log.i(TAG, "Crash reported successfully. ID: ${crashResponse.crashId}")
                    binding.textviewConfirmTitle.text = "Report Sent Successfully"
                    binding.textviewConfirmMessage.text = "Crash ID: ${crashResponse.crashId}. Authorities will be notified if necessary."
                    binding.textviewCountdown.visibility = View.GONE // Hide countdown text view
                    Toast.makeText(this@CrashConfirmationActivity, "Crash reported! ID: ${crashResponse.crashId}", Toast.LENGTH_LONG).show()
                    Handler(Looper.getMainLooper()).postDelayed({ finish() }, 5000) // Auto-close after 5s
                } else {
                    val errorBody = response.errorBody()?.string() ?: "Unknown error"
                    Log.e(TAG, "Failed to report crash. Code: ${response.code()}, Error: $errorBody")
                    binding.textviewConfirmTitle.text = "Report Failed"
                    binding.textviewConfirmMessage.text = "Could not send report: ${response.code()}. Please try again manually or check connection."
                    binding.textviewCountdown.visibility = View.GONE
                    Toast.makeText(this@CrashConfirmationActivity, "Failed to report crash: $errorBody", Toast.LENGTH_LONG).show()
                    Handler(Looper.getMainLooper()).postDelayed({ finish() }, 8000) // Auto-close after 8s
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception while reporting crash: ${e.message}", e)
                binding.textviewConfirmTitle.text = "Report Failed"
                binding.textviewConfirmMessage.text = "Network error: ${e.message}. Please try again manually."
                binding.textviewCountdown.visibility = View.GONE
                Toast.makeText(this@CrashConfirmationActivity, "Network error: ${e.message}", Toast.LENGTH_LONG).show()
                Handler(Looper.getMainLooper()).postDelayed({ finish() }, 8000) // Auto-close after 8s
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        countDownTimer?.cancel()
        locationCancellationTokenSource?.cancel()
    }

    override fun onBackPressed() {
        // Allow back press to cancel if process not completed, similar to cancel button
        if (!isProcessCompleted) {
            isProcessCompleted = true
            locationCancellationTokenSource?.cancel()
            countDownTimer?.cancel()
            Toast.makeText(this, "Crash report cancelled.", Toast.LENGTH_SHORT).show()
            finish()
        } else {
            // If report sent/failed, normal back press (or it will auto-close)
            super.onBackPressed()
        }
    }
}

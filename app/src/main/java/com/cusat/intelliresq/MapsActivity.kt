package com.cusat.intelliresq

import android.Manifest
import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.os.Build
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.util.Log
import android.widget.TextView
import android.widget.Toast
import android.widget.ToggleButton
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.SearchView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.cusat.intelliresq.databinding.ActivityMapsBinding
import com.cusat.intelliresq.model.crash.CrashDetails
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.tasks.CancellationTokenSource
import java.io.IOException
import java.util.Locale

class MapsActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var mMap: GoogleMap
    private lateinit var binding: ActivityMapsBinding
    private lateinit var sharedPreferences: SharedPreferences
    private lateinit var fusedLocationClient: FusedLocationProviderClient

    private lateinit var accelerometerDataTextView: TextView
    private lateinit var crashDetectionToggle: ToggleButton

    private lateinit var appPermissionsLauncher: ActivityResultLauncher<Array<String>>
    private lateinit var crashConfirmLauncher: ActivityResultLauncher<Intent>

    private val requiredPermissions = mutableListOf<String>().apply {
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            add(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }.toTypedArray()

    private val sensorDataReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == CrashDetectionService.ACTION_SENSOR_DATA) {
                val x = intent.getFloatExtra(CrashDetectionService.EXTRA_SENSOR_X, 0f)
                val y = intent.getFloatExtra(CrashDetectionService.EXTRA_SENSOR_Y, 0f)
                val z = intent.getFloatExtra(CrashDetectionService.EXTRA_SENSOR_Z, 0f)
                val mag = intent.getDoubleExtra(CrashDetectionService.EXTRA_SENSOR_MAGNITUDE, 0.0)
                accelerometerDataTextView.text = String.format(Locale.US, "Accel: X:%.1f Y:%.1f Z:%.1f M:%.1f", x, y, z, mag)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMapsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        sharedPreferences = getSharedPreferences("AppPreferences", MODE_PRIVATE)
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        accelerometerDataTextView = binding.textviewAccelerometerData
        crashDetectionToggle = binding.toggleCrashDetection

        initializePermissionLauncher()
        initializeCrashConfirmLauncher()

        val mapFragment = supportFragmentManager.findFragmentById(R.id.map) as SupportMapFragment
        mapFragment.getMapAsync(this)

        setupSearchView()
        setupSettingsButton()
        setupReportCrashButton()
        setupCrashDetectionToggle()

        requestAppPermissions() // This might call enableMyLocationOnMap if permissions are already granted
    }

    override fun onResume() {
        super.onResume()
        loadAndDisplayUserDetails()
        LocalBroadcastManager.getInstance(this).registerReceiver(sensorDataReceiver, IntentFilter(CrashDetectionService.ACTION_SENSOR_DATA))
        crashDetectionToggle.isChecked = isServiceRunning(CrashDetectionService::class.java)
        // If map is ready and permissions are granted, ensure location layer is active
        if (::mMap.isInitialized && areAllPermissionsGranted()) {
            enableMyLocationOnMap()
        }
    }

    override fun onPause() {
        super.onPause()
        LocalBroadcastManager.getInstance(this).unregisterReceiver(sensorDataReceiver)
    }

    private fun initializePermissionLauncher() {
        appPermissionsLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
            var allGranted = true
            permissions.entries.forEach { 
                if (!it.value) allGranted = false
            }
            if (allGranted) {
                Toast.makeText(this, "All permissions granted.", Toast.LENGTH_SHORT).show()
                enableMyLocationOnMap() // Called after permissions are granted
            } else {
                Toast.makeText(this, "Some permissions were denied. Features may be limited.", Toast.LENGTH_LONG).show()
                crashDetectionToggle.isChecked = false 
            }
        }
    }

    private fun initializeCrashConfirmLauncher() {
        crashConfirmLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            Log.d("MapsActivity", "CrashConfirmationActivity finished with result: ${result.resultCode}")
        }
    }

    private fun requestAppPermissions() {
        val permissionsToRequest = requiredPermissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (permissionsToRequest.isNotEmpty()) {
            appPermissionsLauncher.launch(permissionsToRequest.toTypedArray())
        } else {
            // All permissions already granted
            if (::mMap.isInitialized) { // Check if map is ready before enabling location layer
                enableMyLocationOnMap()
            }
        }
    }

    private fun areAllPermissionsGranted(): Boolean {
        return requiredPermissions.all { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }
    }

    private fun loadAndDisplayUserDetails() {
        binding.textViewName.text = sharedPreferences.getString("Name", "N/A")
        binding.textViewCarNumber.text = sharedPreferences.getString("CarNumber", "N/A")
        binding.textViewBloodGroup.text = sharedPreferences.getString("BloodGroup", "N/A")
        binding.textViewPassengerCount.text = sharedPreferences.getInt("PassengerCount", 1).toString()
    }

    private fun setupSearchView() {
        binding.mapSearchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                if (!query.isNullOrBlank()) {
                    searchLocation(query)
                    binding.mapSearchView.clearFocus()
                }
                return true
            }
            override fun onQueryTextChange(newText: String?) = false
        })
    }

    private fun setupSettingsButton() {
        binding.buttonSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
    }

    private fun setupReportCrashButton() {
        binding.buttonReportCrash.setOnClickListener {
            triggerManualCrashReport()
        }
    }

    private fun setupCrashDetectionToggle() {
        crashDetectionToggle.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                if (areAllPermissionsGranted()) {
                    startCrashService()
                } else {
                    Toast.makeText(this, "Permissions required to start crash detection.", Toast.LENGTH_LONG).show()
                    requestAppPermissions()
                    crashDetectionToggle.isChecked = false 
                }
            } else {
                stopCrashService()
            }
        }
    }

    private fun triggerManualCrashReport() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Location permission needed to report crash.", Toast.LENGTH_LONG).show()
            requestAppPermissions()
            return
        }

        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, CancellationTokenSource().token)
            .addOnSuccessListener { location: Location? ->
                val name = sharedPreferences.getString("Name", "N/A") ?: "N/A"
                val licensePlate = sharedPreferences.getString("CarNumber", "N/A") ?: "N/A"
                val bloodGroup = sharedPreferences.getString("BloodGroup", "N/A") ?: "N/A"
                val passengerCount = sharedPreferences.getInt("PassengerCount", 1)

                val crashDetails = CrashDetails(
                    latitude = location?.latitude ?: 0.0,
                    longitude = location?.longitude ?: 0.0,
                    name = name,
                    bloodGroup = bloodGroup,
                    licensePlate = licensePlate,
                    passengerCount = passengerCount
                )

                if (location == null) {
                    Toast.makeText(this, "Could not get current location for report. Using 0,0.", Toast.LENGTH_SHORT).show()
                }

                val intent = Intent(this, CrashConfirmationActivity::class.java).apply {
                    putExtra(CrashConfirmationActivity.EXTRA_CRASH_DETAILS, crashDetails)
                }
                crashConfirmLauncher.launch(intent)
            }
            .addOnFailureListener { e ->
                Log.e("MapsActivity", "Manual report: Error getting location", e)
                Toast.makeText(this, "Failed to get location for manual report. Try again.", Toast.LENGTH_LONG).show()
            }
    }

    private fun startCrashService() {
        if (!isServiceRunning(CrashDetectionService::class.java)) {
            val serviceIntent = Intent(this, CrashDetectionService::class.java).apply {
                action = CrashDetectionService.ACTION_START_SERVICE
            }
            ContextCompat.startForegroundService(this, serviceIntent)
            Toast.makeText(this, "Crash Detection Service Started", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "Crash Detection Service Already Running", Toast.LENGTH_SHORT).show()
        }
    }

    private fun stopCrashService() {
        if (isServiceRunning(CrashDetectionService::class.java)) {
            val serviceIntent = Intent(this, CrashDetectionService::class.java).apply {
                action = CrashDetectionService.ACTION_STOP_SERVICE
            }
            stopService(serviceIntent) 
            Toast.makeText(this, "Crash Detection Service Stopped", Toast.LENGTH_SHORT).show()
        }
        accelerometerDataTextView.text = "Accel: Service OFF"
    }

    @Suppress("DEPRECATION") 
    private fun isServiceRunning(serviceClass: Class<*>): Boolean {
        val manager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        for (service in manager.getRunningServices(Integer.MAX_VALUE)) {
            if (serviceClass.name == service.service.className) {
                return true
            }
        }
        return false
    }

    private fun searchLocation(locationName: String) {
        if (!::mMap.isInitialized) return // Guard against uninitialized map
        val geocoder = Geocoder(this)
        try {
            val addressList = geocoder.getFromLocationName(locationName, 1)
            if (addressList != null && addressList.isNotEmpty()) {
                val address = addressList[0]
                val latLng = LatLng(address.latitude, address.longitude)
                mMap.addMarker(MarkerOptions().position(latLng).title(locationName))
                mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, 15f))
            } else {
                Toast.makeText(this, "Location not found", Toast.LENGTH_SHORT).show()
            }
        } catch (e: IOException) {
            e.printStackTrace()
            Toast.makeText(this, "Error searching location: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onMapReady(googleMap: GoogleMap) {
        mMap = googleMap // mMap is now initialized
        Log.d("MapsActivity", "GoogleMap is ready.")
        if (areAllPermissionsGranted()) {
            enableMyLocationOnMap()
        } else {
            // Permissions are not yet granted, requestAppPermissions would have been called
            // Or will be called on next attempt to enable service.
            // Optionally, move camera to a default location if no permissions
            val cusat = LatLng(10.043, 76.327)
            mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(cusat, 10f))
        }
    }

    private fun enableMyLocationOnMap() {
        if (!::mMap.isInitialized) { // Check if map is initialized
            Log.d("MapsActivity", "Map not ready for enableMyLocationOnMap. Will try again when map is ready.")
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            mMap.isMyLocationEnabled = true
            mMap.uiSettings.isMyLocationButtonEnabled = true
            updateLocationUI() 
            Log.d("MapsActivity", "My location layer enabled.")
        } else {
            Log.d("MapsActivity", "Fine location permission not granted for enableMyLocationOnMap.")
             binding.textViewLatitude.text = "N/A (Perm. Denied)"
             binding.textViewLongitude.text = "N/A (Perm. Denied)"
        }
    }

    private fun updateLocationUI() {
         if (!::mMap.isInitialized) { // Check if map is initialized
            Log.d("MapsActivity", "Map not ready for updateLocationUI.")
            return
        }
         if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
             Log.d("MapsActivity", "Fine location permission not granted for updateLocationUI.")
             return
         }

        fusedLocationClient.lastLocation
            .addOnSuccessListener { location ->
                if (location != null) {
                    val currentLatLng = LatLng(location.latitude, location.longitude)
                    // Only zoom if map is not already focused by user or previous animation
                    if (mMap.cameraPosition.zoom < 10f || mMap.cameraPosition.target.latitude == 0.0) { 
                         mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(currentLatLng, 15f))
                    }
                    binding.textViewLatitude.text = String.format(Locale.getDefault(), "%.6f", location.latitude)
                    binding.textViewLongitude.text = String.format(Locale.getDefault(), "%.6f", location.longitude)
                } else {
                    binding.textViewLatitude.text = "N/A (Not Found)"
                    binding.textViewLongitude.text = "N/A (Not Found)"
                }
            }
            .addOnFailureListener { e ->
                Log.e("MapsActivity", "Error getting last location", e)
                binding.textViewLatitude.text = "N/A (Error)"
                binding.textViewLongitude.text = "N/A (Error)"
            }
    }
}

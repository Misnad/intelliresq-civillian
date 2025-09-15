package com.cusat.intelliresq

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.cusat.intelliresq.model.crash.CrashDetails
import kotlin.math.sqrt

class CrashDetectionService : Service(), SensorEventListener {

    private lateinit var sensorManager: SensorManager
    private var accelerometer: Sensor? = null
    private lateinit var sharedPreferences: SharedPreferences

    private var lastCrashReportTime: Long = 0
    private val crashCooldownMillis: Long = 10000 // 10 seconds

    // Using the 11.0 threshold from your provided file context
    private val crashThreshold = 15.0

    companion object {
        private const val TAG = "CrashDetectionService"
        private const val NOTIFICATION_CHANNEL_ID = "CrashDetectionChannel"
        private const val NOTIFICATION_ID = 1
        const val ACTION_START_SERVICE = "ACTION_START_SERVICE"
        const val ACTION_STOP_SERVICE = "ACTION_STOP_SERVICE"
        const val ACTION_SENSOR_DATA = "com.cusat.intelliresq.ACTION_SENSOR_DATA"
        const val EXTRA_SENSOR_X = "EXTRA_SENSOR_X"
        const val EXTRA_SENSOR_Y = "EXTRA_SENSOR_Y"
        const val EXTRA_SENSOR_Z = "EXTRA_SENSOR_Z"
        const val EXTRA_SENSOR_MAGNITUDE = "EXTRA_SENSOR_MAGNITUDE"
        // Constant to indicate that location is not yet determined by the service
        const val LOCATION_NOT_FETCHED = -999.0 
    }

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "onCreate")
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        sharedPreferences = getSharedPreferences("AppPreferences", MODE_PRIVATE)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "onStartCommand action: ${intent?.action}")
        when (intent?.action) {
            ACTION_START_SERVICE -> {
                startForeground(NOTIFICATION_ID, createNotification())
                registerSensorListener()
                Log.i(TAG, "Crash detection service started")
            }
            ACTION_STOP_SERVICE -> {
                Log.i(TAG, "Stopping crash detection service")
                stopSelf()
                return START_NOT_STICKY
            }
        }
        return START_STICKY
    }

    private fun registerSensorListener() {
        if (accelerometer != null) {
            val registered = sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI)
            if (registered) {
                Log.d(TAG, "Accelerometer listener registered")
            } else {
                Log.e(TAG, "Failed to register accelerometer listener")
                stopSelf()
            }
        } else {
            Log.e(TAG, "Accelerometer not available, stopping service.")
            stopSelf()
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type == Sensor.TYPE_ACCELEROMETER) {
            val x = event.values[0]
            val y = event.values[1]
            val z = event.values[2]
            val magnitude = sqrt((x * x + y * y + z * z).toDouble())
            broadcastSensorData(x, y, z, magnitude)
            if (magnitude > crashThreshold) {
                Log.i(TAG, "High acceleration detected: $magnitude m/s^2")
                handlePotentialCrash()
            }
        }
    }

    private fun broadcastSensorData(x: Float, y: Float, z: Float, magnitude: Double) {
        val intent = Intent(ACTION_SENSOR_DATA).apply {
            putExtra(EXTRA_SENSOR_X, x)
            putExtra(EXTRA_SENSOR_Y, y)
            putExtra(EXTRA_SENSOR_Z, z)
            putExtra(EXTRA_SENSOR_MAGNITUDE, magnitude)
        }
        LocalBroadcastManager.getInstance(this).sendBroadcast(intent)
    }

    private fun handlePotentialCrash() {
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastCrashReportTime < crashCooldownMillis) {
            Log.i(TAG, "Crash detection in cooldown period. Ignoring.")
            return
        }
        Log.i(TAG, "Potential crash detected! Launching confirmation immediately.")
        // Launch confirmation activity without fetching location here.
        // Location fetching will be handled by CrashConfirmationActivity.
        prepareAndLaunchConfirmation()
    }

    private fun prepareAndLaunchConfirmation() {
        val name = sharedPreferences.getString("Name", "N/A") ?: "N/A"
        val licensePlate = sharedPreferences.getString("CarNumber", "N/A") ?: "N/A"
        val bloodGroup = sharedPreferences.getString("BloodGroup", "N/A") ?: "N/A"
        val passengerCount = sharedPreferences.getInt("PassengerCount", 1)

        // Location will be fetched by CrashConfirmationActivity.
        // Pass placeholder values or specific constants.
        val crashDetails = CrashDetails(
            latitude = LOCATION_NOT_FETCHED, 
            longitude = LOCATION_NOT_FETCHED,
            name = name,
            bloodGroup = bloodGroup,
            licensePlate = licensePlate,
            passengerCount = passengerCount
        )

        Log.d(TAG, "Launching CrashConfirmationActivity with initial details: $crashDetails")
        val intent = Intent(this, CrashConfirmationActivity::class.java).apply {
            putExtra(CrashConfirmationActivity.EXTRA_CRASH_DETAILS, crashDetails)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        startActivity(intent)
        lastCrashReportTime = System.currentTimeMillis()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(NOTIFICATION_CHANNEL_ID, "Crash Detection Service", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Notification channel for the crash detection foreground service."
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
            Log.d(TAG, "Notification channel created.")
        }
    }

    private fun createNotification(): Notification {
        val notificationIntent = Intent(this, MapsActivity::class.java)
        val pendingIntentFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pendingIntent = PendingIntent.getActivity(this, 0, notificationIntent, pendingIntentFlags)
        return NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setContentTitle("IntelliresQ Active")
            .setContentText("Crash detection is running.")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "onDestroy")
        sensorManager.unregisterListener(this)
        Log.d(TAG, "Accelerometer listener unregistered.")
        Log.i(TAG, "Crash detection service destroyed.")
    }
}

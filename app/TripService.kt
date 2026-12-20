package com.nightwalk

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.max

/**
 * Background Service for WATCH ME Mode.
 * Manages periodic location updates and keeps a clean status notification.
 */
class TripService : Service() {

    private var lm: LocationManager? = null
    private var tripId: String = ""
    private var registered = false
    private val handler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val notifListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            val id = tripId
            if (id.isNotEmpty()) {
                serviceScope.launch {
                    runCatching { ApiClient.location(id, location.latitude, location.longitude) }
                }
            }
            updateNotification()
        }
    }

    private val minuteTicker = object : Runnable {
        override fun run() {
            updateNotification()
            handler.postDelayed(this, 60_000)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        tripId = intent?.getStringExtra("tripId")
            ?: getSharedPreferences("nw", Context.MODE_PRIVATE).getString("tripId", "")
            ?: ""
        if (tripId.isEmpty()) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                3002,
                buildNotification("WATCH ME Mode Active"),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } else {
            startForeground(3002, buildNotification("WATCH ME Mode Active"))
        }

        if (!registered) {
            lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val prov = when {
                lm?.allProviders?.contains(LocationManager.GPS_PROVIDER) == true ->
                    LocationManager.GPS_PROVIDER
                else -> LocationManager.NETWORK_PROVIDER
            }
            try {
                val fineOk = ContextCompat.checkSelfPermission(
                    this, Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
                val coarseOk = ContextCompat.checkSelfPermission(
                    this, Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
                if (fineOk || coarseOk) {
                    lm?.getLastKnownLocation(prov)?.let { loc ->
                        serviceScope.launch {
                            runCatching { ApiClient.location(tripId, loc.latitude, loc.longitude) }
                        }
                    }
                }
            } catch (_: Exception) {
            }
            try {
                lm?.requestLocationUpdates(prov, 180_000L, 50f, notifListener, Looper.getMainLooper())
                registered = true
            } catch (_: Exception) {
            }
            handler.post(minuteTicker)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        serviceScope.cancel()
        try {
            lm?.removeUpdates(notifListener)
        } catch (_: Exception) {
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancelAll()
        super.onDestroy()
    }

    private fun createChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val ch = NotificationChannel(
            "nightwalk_trip", "WATCH ME Mode", NotificationManager.IMPORTANCE_LOW
        ).apply { description = "Status notification for active WATCH ME mode" }
        nm.createNotificationChannel(ch)
    }

    private fun buildNotification(text: String) =
        NotificationCompat.Builder(this, "nightwalk_trip")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("WATCH ME — Active")
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    this, 0,
                    Intent(this, TripActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            .build()

    private fun updateNotification() {
        val prefs = getSharedPreferences("nw", Context.MODE_PRIVATE)
        val deadline = prefs.getLong("deadline", 0L)
        val remainMs = max(0L, deadline - System.currentTimeMillis())
        val mins = remainMs / 60_000
        val text = if (remainMs == 0L) "Safety check pending"
        else "Active ($mins min left)"
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(3002, buildNotification(text))
    }
}

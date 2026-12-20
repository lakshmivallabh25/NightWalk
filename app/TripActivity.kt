package com.nightwalk

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.nightwalk.ui.theme.NightWalkTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Active WATCH ME Mode Screen.
 * Features a circular timer, Swipe-to-End slider, quick actions,
 * and robust notification cancellation.
 */
class TripActivity : ComponentActivity() {

    private lateinit var prefs: SharedPreferences
    private var tripId: String = ""
    private val deadlineState = mutableLongStateOf(0L)
    private val totalDurationState = mutableLongStateOf(0L)
    private val safeState = mutableStateOf(false)
    private val msgState = mutableStateOf<String?>(null)
    private val uiScope = CoroutineScope(Dispatchers.Main)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("nw", MODE_PRIVATE)
        tripId = prefs.getString("tripId", "") ?: ""
        val deadline = prefs.getLong("deadline", 0L)
        val startedAt = prefs.getLong("startedAt", System.currentTimeMillis())

        if (!prefs.getBoolean("active", false) || tripId.isEmpty() || deadline == 0L) {
            finish()
            return
        }
        deadlineState.longValue = deadline
        totalDurationState.longValue = (deadline - startedAt).coerceAtLeast(1000L)

        scheduleAlarm(tripId, deadline)

        ContextCompat.startForegroundService(
            this,
            Intent(this, TripService::class.java).putExtra("tripId", tripId)
        )

        setContent {
            NightWalkTheme {
                TripScreen(
                    deadline = deadlineState.longValue,
                    totalDuration = totalDurationState.longValue,
                    safe = safeState.value,
                    msg = msgState.value,
                    onHome = { confirmTrip() },
                    onExtend = { extendTrip() },
                    onCancelTrip = { cancelTrip() },
                    onShare = { shareLocation() },
                    onCall112 = { startActivity(Intent(Intent.ACTION_DIAL, "tel:112".toUri())) },
                    onDone = { finish() }
                )
            }
        }
    }

    private fun scheduleAlarm(id: String, at: Long) {
        val am = getSystemService(ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            this, 1001,
            Intent(this, AlarmReceiver::class.java).putExtra("tripId", id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) {
                am.setAlarmClock(AlarmManager.AlarmClockInfo(at, pi), pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (_: SecurityException) {
            am.set(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    private fun cancelAlarm() {
        val am = getSystemService(ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            this, 1001,
            Intent(this, AlarmReceiver::class.java).putExtra("tripId", tripId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.cancel(pi)
    }

    private fun confirmTrip() {
        uiScope.launch {
            val r = runCatching { ApiClient.confirm(tripId) }
            r.onSuccess {
                cleanup()
                safeState.value = true
            }.onFailure {
                msgState.value = "Couldn't reach server — try again (${it.message})"
            }
        }
    }

    private fun extendTrip() {
        uiScope.launch {
            val r = runCatching { ApiClient.extend(tripId, 15) }
            r.onSuccess { res ->
                val d = res.getLong("deadline")
                deadlineState.longValue = d
                totalDurationState.longValue += 15 * 60 * 1000L
                prefs.edit().putLong("deadline", d).apply()
                scheduleAlarm(tripId, d)
                msgState.value = "+15 min added"
            }.onFailure {
                msgState.value = "Extend failed: ${it.message}"
            }
        }
    }

    private fun cancelTrip() {
        val id = tripId
        if (!id.isNullOrEmpty()) {
            CoroutineScope(Dispatchers.IO).launch {
                ApiClient.confirmWithOfflineSync(applicationContext, id)
            }
        }
        cleanup()
        finish()
    }

    private fun cleanup() {
        cancelAlarm()
        stopService(Intent(this, TripService::class.java))
        prefs.edit().putBoolean("active", false).apply()
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).cancelAll()
    }

    private fun shareLocation() {
        val lm = getSystemService(LOCATION_SERVICE) as LocationManager
        val loc = try {
            val fineOk = ContextCompat.checkSelfPermission(
                this, Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            val coarseOk = ContextCompat.checkSelfPermission(
                this, Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            if (fineOk || coarseOk) {
                lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                    ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            } else null
        } catch (_: Exception) {
            null
        }
        val url = if (loc != null)
            "https://maps.google.com/?q=${loc.latitude},${loc.longitude}"
        else
            "https://maps.google.com/"
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "Live location: $url")
        }
        startActivity(Intent.createChooser(send, "Share location"))
    }
}

private fun fmt(ms: Long): String {
    val s = ms / 1000
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) String.format(Locale.getDefault(), "%d:%02d:%02d", h, m, sec)
    else String.format(Locale.getDefault(), "%02d:%02d", m, sec)
}

@Composable
fun TripScreen(
    deadline: Long,
    totalDuration: Long,
    safe: Boolean,
    msg: String?,
    onHome: () -> Unit,
    onExtend: () -> Unit,
    onCancelTrip: () -> Unit,
    onShare: () -> Unit,
    onCall112: () -> Unit,
    onDone: () -> Unit
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(deadline) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }

    LaunchedEffect(msg) {
        if (msg != null) {
            delay(4000)
        }
    }

    if (safe) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Safely Arrived", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(
                "WATCH ME mode ended.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(32.dp))
            Button(
                onClick = onDone,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Done", style = MaterialTheme.typography.titleMedium)
            }
        }
        return
    }

    val remain = (deadline - now).coerceAtLeast(0)
    val passed = remain == 0L
    val targetProgress = if (totalDuration > 0) (remain.toFloat() / totalDuration.toFloat()).coerceIn(0f, 1f) else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 800),
        label = "TimerProgress"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("WATCH ME — Active", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            "Safety check active",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(32.dp))

        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(220.dp)) {
            CircularProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier.fillMaxSize(),
                color = if (passed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                strokeWidth = 12.dp,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (passed) "EXPIRED" else fmt(remain),
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFD31225)
                )
                Text(
                    text = if (passed) "SAFETY CHECK PENDING" else "REMAINING",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        msg?.let {
            Spacer(Modifier.height(16.dp))
            Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }

        Spacer(Modifier.height(32.dp))

        Button(
            onClick = onHome,
            modifier = Modifier.fillMaxWidth().height(60.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A))
        ) {
            Text("I'M HOME SAFE", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(14.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onExtend,
                modifier = Modifier.weight(1f).height(52.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("+15 Min", fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = onShare,
                modifier = Modifier.weight(1f).height(52.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Share Location", fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(Modifier.height(16.dp))

        // Swipe to End Slider
        SwipeToEndSlider(
            text = "SLIDE TO END WATCH ME",
            onSwipeComplete = onCancelTrip
        )

        Spacer(Modifier.height(12.dp))

        OutlinedButton(
            onClick = onCall112,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(10.dp)
        ) {
            Text("Emergency Call 112")
        }
    }
}

@Composable
fun SwipeToEndSlider(
    text: String,
    onSwipeComplete: () -> Unit,
    modifier: Modifier = Modifier
) {
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var maxPx by remember { mutableFloatStateOf(1f) }
    val density = androidx.compose.ui.platform.LocalDensity.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(70.dp)
            .background(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(35.dp)
            )
            .onGloballyPositioned { layoutCoordinates ->
                val handleSizePx = with(density) { 70.dp.toPx() }
                maxPx = (layoutCoordinates.size.width - handleSizePx).coerceAtLeast(1f)
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = text,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Box(
            modifier = Modifier
                .offset { IntOffset(dragOffset.roundToInt(), 0) }
                .size(70.dp)
                .background(
                    color = MaterialTheme.colorScheme.error,
                    shape = RoundedCornerShape(35.dp)
                )
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (dragOffset >= maxPx * 0.85f) {
                                dragOffset = maxPx
                                onSwipeComplete()
                            } else {
                                dragOffset = 0f
                            }
                        },
                        onDragCancel = { dragOffset = 0f },
                        onHorizontalDrag = { _, dragAmount ->
                            dragOffset = (dragOffset + dragAmount).coerceIn(0f, maxPx)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "→",
                color = MaterialTheme.colorScheme.onError,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge
            )
        }
    }
}

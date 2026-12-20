package com.nightwalk

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri

/**
 * Main activity: checks all necessary permissions (exact alarms, notifications, full screen intent)
 * and lets the user schedule a test alarm.
 */
class MainActivity : ComponentActivity() {

    private val alarmManager: AlarmManager
        get() = getSystemService(ALARM_SERVICE) as AlarmManager

    // Bumped in onResume so the UI re-reads permission state after returning from Settings.
    private val refreshTick = mutableIntStateOf(0)

    private val notifLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refreshTick.intValue++ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                key(refreshTick.intValue) {
                    PrototypeScreen(
                        canScheduleExact = canScheduleExactAlarms(),
                        notifGranted = notificationsGranted(),
                        fullScreenGranted = canUseFullScreenIntent(),
                        onRequestExactAlarm = { requestExactAlarmAccess() },
                        onRequestNotif = { requestNotificationPermission() },
                        onRequestFullScreen = { requestFullScreenIntentAccess() },
                        onScheduleTest = { scheduleTestAlarm() },
                        onCancel = { cancelTestAlarm() }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshTick.intValue++
    }

    private fun canScheduleExactAlarms(): Boolean =
        Build.VERSION.SDK_INT < 31 || alarmManager.canScheduleExactAlarms()

    private fun notificationsGranted(): Boolean =
        Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(
                    this, Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED

    private fun canUseFullScreenIntent(): Boolean =
        if (Build.VERSION.SDK_INT >= 34) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.canUseFullScreenIntent()
        } else {
            true
        }

    private fun requestExactAlarmAccess() {
        if (Build.VERSION.SDK_INT >= 31) {
            startActivity(
                Intent(
                    "android.app.action.REQUEST_SCHEDULE_EXACT_ALARM",
                    "package:$packageName".toUri()
                )
            )
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun requestFullScreenIntentAccess() {
        if (Build.VERSION.SDK_INT >= 34) {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                    "package:$packageName".toUri()
                )
            )
        }
    }

    private fun scheduleTestAlarm() {
        val pi = alarmPendingIntent()
        val triggerAt = System.currentTimeMillis() + 10_000
        // setAlarmClock = highest priority; fires even in Doze; shows lock-screen alarm.
        alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAt, pi), pi)
    }

    private fun cancelTestAlarm() {
        alarmManager.cancel(alarmPendingIntent())
    }

    private fun alarmPendingIntent(): PendingIntent =
        PendingIntent.getBroadcast(
            this, 1001,
            Intent(this, AlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
}

@Composable
fun PrototypeScreen(
    canScheduleExact: Boolean,
    notifGranted: Boolean,
    fullScreenGranted: Boolean,
    onRequestExactAlarm: () -> Unit,
    onRequestNotif: () -> Unit,
    onRequestFullScreen: () -> Unit,
    onScheduleTest: () -> Unit,
    onCancel: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("Night Walk — alarm prototype", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(24.dp))
        Text(if (canScheduleExact) "✅ Exact alarms: granted" else "❌ Exact alarms: NOT granted")
        Spacer(Modifier.height(8.dp))
        Text(if (notifGranted) "✅ Notifications: granted" else "❌ Notifications: NOT granted")
        Spacer(Modifier.height(8.dp))
        Text(if (fullScreenGranted) "✅ Full-screen intent: granted" else "❌ Full-screen intent: NOT granted")
        Spacer(Modifier.height(24.dp))

        if (!canScheduleExact) {
            Button(onClick = onRequestExactAlarm, modifier = Modifier.fillMaxWidth()) {
                Text("Grant exact-alarm access")
            }
            Spacer(Modifier.height(12.dp))
        }
        if (!notifGranted) {
            Button(onClick = onRequestNotif, modifier = Modifier.fillMaxWidth()) {
                Text("Grant notifications")
            }
            Spacer(Modifier.height(12.dp))
        }
        if (!fullScreenGranted) {
            Button(onClick = onRequestFullScreen, modifier = Modifier.fillMaxWidth()) {
                Text("Grant full-screen intent access")
            }
            Spacer(Modifier.height(12.dp))
        }

        Button(
            onClick = onScheduleTest,
            enabled = canScheduleExact && notifGranted && fullScreenGranted,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Schedule test alarm (10 sec)")
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
            Text("Cancel test alarm")
        }
        Spacer(Modifier.height(24.dp))
        Text("Test: tap the button, lock your phone, wait 10 seconds. The alarm screen should appear over the lock screen.")
        Spacer(Modifier.height(12.dp))
        Text(
            "Note for Xiaomi/Vivo/OPPO/Samsung: If alarm still doesn't pop up over lock screen, open App Info -> Special/Other Permissions -> Enable 'Display pop-up windows in background' / 'Show on Lock Screen'.",
            style = MaterialTheme.typography.bodySmall
        )
    }
}

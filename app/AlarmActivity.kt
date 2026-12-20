package com.nightwalk

import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.core.net.toUri
import com.nightwalk.ui.theme.NightWalkTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Single instance lock-screen alarm activity.
 * Requires TWO consecutive confirmation attempts to expire before escalating to emergency contacts.
 * Sound managed strictly via AlarmSoundManager. High contrast #D31225 timer and slide-to-cancel.
 */
class AlarmActivity : ComponentActivity() {

    private var tripId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val km = getSystemService(KEYGUARD_SERVICE) as KeyguardManager
            km.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                        WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                        WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        tripId = intent?.getStringExtra("tripId")
        val settingsPrefs = getSharedPreferences("nw_settings", MODE_PRIVATE)
        val attempt1Secs = settingsPrefs.getInt("attempt1Secs", 60)
        val attempt2Secs = settingsPrefs.getInt("attempt2Secs", 60)
        val escalationGapSec = settingsPrefs.getInt("escalationGapSec", 30)
        val testVolumePercent = settingsPrefs.getInt("testVolumePercent", 15)
        val c1Name = settingsPrefs.getString("c1name", "")?.ifBlank { "Contact 1" } ?: "Contact 1"
        val c2Name = settingsPrefs.getString("c2name", "")?.ifBlank { "Contact 2" } ?: "Contact 2"
        val c2Phone = settingsPrefs.getString("c2phone", "") ?: ""

        onBackPressedDispatcher.addCallback(this) {
            moveTaskToBack(true)
        }

        AlarmSoundManager.startSound(this, testVolumePercent)

        setContent {
            NightWalkTheme {
                AlarmScreen(
                    attempt1Secs = attempt1Secs,
                    attempt2Secs = attempt2Secs,
                    escalationGapSec = escalationGapSec,
                    c1Name = c1Name,
                    c2Name = c2Name,
                    hasC2 = c2Phone.isNotBlank(),
                    onDismiss = { dismiss() },
                    onAttempt1Expired = {
                        val id = tripId
                        if (!id.isNullOrEmpty()) {
                            CoroutineScope(Dispatchers.IO).launch {
                                runCatching { ApiClient.extend(id, 2) }
                            }
                        }
                    },
                    onEscalate = { autoEscalate() },
                    onCall112 = {
                        startActivity(Intent(Intent.ACTION_DIAL, "tel:112".toUri()))
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val settingsPrefs = getSharedPreferences("nw_settings", MODE_PRIVATE)
        val testVolumePercent = settingsPrefs.getInt("testVolumePercent", 15)
        AlarmSoundManager.startSound(this, testVolumePercent)
    }

    private fun dismiss() {
        AlarmSoundManager.stopSound(this)
        val id = tripId
        if (!id.isNullOrEmpty()) {
            CoroutineScope(Dispatchers.IO).launch {
                ApiClient.confirmWithOfflineSync(applicationContext, id)
            }
        }
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).cancelAll()
        finish()
    }

    private fun autoEscalate() {
        val id = tripId
        if (!id.isNullOrEmpty()) {
            CoroutineScope(Dispatchers.IO).launch {
                runCatching { ApiClient.help(id) }
            }
        }
    }

    override fun onDestroy() {
        if (isFinishing) {
            AlarmSoundManager.stopSound(this)
        }
        super.onDestroy()
    }
}

@Composable
fun AlarmScreen(
    attempt1Secs: Int,
    attempt2Secs: Int,
    escalationGapSec: Int,
    c1Name: String,
    c2Name: String,
    hasC2: Boolean,
    onDismiss: () -> Unit,
    onAttempt1Expired: () -> Unit,
    onEscalate: () -> Unit,
    onCall112: () -> Unit
) {
    var attempt by remember { mutableIntStateOf(1) }
    var secondsLeft by remember { mutableIntStateOf(attempt1Secs) }
    var isEscalated by remember { mutableStateOf(false) }
    var escalationStep by remember { mutableIntStateOf(1) }
    var contactResponded by remember { mutableStateOf(false) }

    LaunchedEffect(attempt) {
        if (contactResponded) return@LaunchedEffect
        secondsLeft = if (attempt == 1) attempt1Secs else attempt2Secs
        while (secondsLeft > 0) {
            delay(1000)
            secondsLeft--
        }
        if (attempt == 1) {
            attempt = 2
            onAttempt1Expired()
        } else {
            isEscalated = true
            onEscalate()
        }
    }

    LaunchedEffect(isEscalated, contactResponded) {
        if (isEscalated && !contactResponded) {
            delay(escalationGapSec * 1000L)
            if (!contactResponded) escalationStep = 2
            delay(escalationGapSec * 1000L)
            if (!contactResponded) {
                escalationStep = 3
                delay(5000)
                onCall112()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (contactResponded) "CONTACT RESPONDED" else "ARE YOU HOME SAFE?",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = if (contactResponded) Color(0xFF22C55E) else Color.White,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(12.dp))

        if (contactResponded) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF14532D)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "You are safe! A trusted contact has responded.",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else if (!isEscalated) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (attempt == 1) "Safety Check — Attempt 1 of 2" else "Final Safety Check — Attempt 2 of 2",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFD31225)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "0:${secondsLeft.toString().padStart(2, '0')}",
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFD31225)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (attempt == 1) "If unconfirmed, a second final check will be given." else "If unconfirmed, emergency calls will trigger immediately.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF94A3B8),
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            AnimatedVisibility(
                visible = true,
                enter = fadeIn() + slideInVertically()
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Emergency Escalation Active",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Spacer(Modifier.height(8.dp))
                        when (escalationStep) {
                            1 -> Text("Calling $c1Name...", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = Color.White)
                            2 -> {
                                if (hasC2) {
                                    Text("$c1Name did not answer. Calling $c2Name...", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = Color.White)
                                } else {
                                    Text("$c1Name did not answer. (No second contact configured).", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = Color.White)
                                }
                            }
                            else -> Text("No response. Opening 112 emergency dialer...", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(32.dp))

        Button(
            onClick = {
                contactResponded = true
                onDismiss()
            },
            modifier = Modifier.fillMaxWidth().height(64.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A))
        ) {
            Text("I'M HOME SAFE", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
        }

        Spacer(Modifier.height(16.dp))

        AlarmSwipeSlider(
            text = "SLIDE TO CANCEL ALARM",
            onSwipeComplete = onDismiss
        )

        Spacer(Modifier.height(16.dp))

        OutlinedButton(
            onClick = onCall112,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Call Emergency 112", style = MaterialTheme.typography.titleMedium, color = Color.White)
        }
    }
}

@Composable
fun AlarmSwipeSlider(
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
                    color = Color(0xFFD31225),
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
                color = Color.White,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge
            )
        }
    }
}

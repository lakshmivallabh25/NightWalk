package com.nightwalk

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.nightwalk.ui.theme.NightWalkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Modern Launcher Screen: WATCH ME Mode
 * Customizable Settings for Attempt 1 & 2 timers, escalation gaps, volume, and SMS.
 */
class HomeActivity : ComponentActivity() {

    private val permLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("nw", Context.MODE_PRIVATE)
        val active = prefs.getBoolean("active", false)
        val deadline = prefs.getLong("deadline", 0L)
        if (active && deadline > System.currentTimeMillis() - 60_000L) {
            startActivity(Intent(this, TripActivity::class.java))
            finish()
            return
        }

        val need = arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ).filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (need.isNotEmpty()) permLauncher.launch(need.toTypedArray())

        setContent {
            NightWalkTheme {
                HomeScreen()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen() {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val settingsPrefs = remember { context.getSharedPreferences("nw_settings", Context.MODE_PRIVATE) }

    // Settings State
    var c1name by remember { mutableStateOf(settingsPrefs.getString("c1name", "") ?: "") }
    var c1phone by remember { mutableStateOf(settingsPrefs.getString("c1phone", "") ?: "") }
    var c2name by remember { mutableStateOf(settingsPrefs.getString("c2name", "") ?: "") }
    var c2phone by remember { mutableStateOf(settingsPrefs.getString("c2phone", "") ?: "") }
    var enableSms by remember { mutableStateOf(settingsPrefs.getBoolean("enableSms", false)) } // Strictly OFF
    var attempt1Secs by remember { mutableIntStateOf(settingsPrefs.getInt("attempt1Secs", 60)) }
    var attempt2Secs by remember { mutableIntStateOf(settingsPrefs.getInt("attempt2Secs", 60)) }
    var escalationGapSec by remember { mutableIntStateOf(settingsPrefs.getInt("escalationGapSec", 30)) }
    var testVolumePercent by remember { mutableIntStateOf(settingsPrefs.getInt("testVolumePercent", 15)) }

    var showSettingsDialog by remember { mutableStateOf(c1phone.isBlank()) }

    // Session State
    var homeAddr by remember { mutableStateOf(settingsPrefs.getString("lastHomeAddr", "") ?: "") }
    var durationSecs by remember { mutableIntStateOf(15 * 60) } // Default 15 mins
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun startSession() {
        if (busy) return
        scope.launch {
            busy = true
            error = null
            try {
                if (homeAddr.isBlank()) throw Exception("Please enter your destination address")
                if (c1phone.isBlank()) {
                    showSettingsDialog = true
                    throw Exception("Please configure trusted contacts in Settings")
                }
                val p1 = ApiClient.normPhone(c1phone)
                    ?: throw Exception("Invalid Contact 1 phone number")
                val contacts = JSONArray().put(
                    JSONObject().put("name", c1name.ifBlank { "Contact 1" }).put("phone", p1)
                )
                if (c2phone.isNotBlank()) {
                    val p2 = ApiClient.normPhone(c2phone)
                        ?: throw Exception("Invalid Contact 2 phone number")
                    contacts.put(
                        JSONObject().put("name", c2name.ifBlank { "Contact 2" }).put("phone", p2)
                    )
                }

                settingsPrefs.edit().putString("lastHomeAddr", homeAddr).apply()

                var lat: Double? = null
                var lng: Double? = null
                withContext(Dispatchers.IO) {
                    try {
                        if (Geocoder.isPresent()) {
                            @Suppress("DEPRECATION")
                            val addrs = Geocoder(context, Locale.getDefault())
                                .getFromLocationName(homeAddr, 1)
                            val a = addrs?.firstOrNull()
                            if (a != null && a.hasLatitude()) {
                                lat = a.latitude
                                lng = a.longitude
                            }
                        }
                    } catch (_: Exception) {
                    }
                }

                val durationMins = (durationSecs / 60).coerceAtLeast(1)
                val battery = DeviceStateUtils.getBatteryLevel(context)
                val netStatus = DeviceStateUtils.getNetworkStatus(context)

                val res = ApiClient.create(
                    contacts = contacts,
                    homeAddress = homeAddr,
                    homeLat = lat,
                    homeLng = lng,
                    durationMin = durationMins,
                    enableSms = enableSms,
                    escalationGapSec = escalationGapSec,
                    batteryLevel = battery,
                    networkStatus = netStatus
                )
                val tripId = res.getString("tripId")

                val deadline = if (durationSecs == 30) {
                    System.currentTimeMillis() + 30_000L
                } else {
                    res.getLong("deadline")
                }

                context.getSharedPreferences("nw", Context.MODE_PRIVATE).edit()
                    .putBoolean("active", true)
                    .putString("tripId", tripId)
                    .putLong("deadline", deadline)
                    .putLong("startedAt", System.currentTimeMillis())
                    .apply()

                ContextCompat.startForegroundService(
                    context,
                    Intent(context, TripService::class.java).putExtra("tripId", tripId)
                )
                context.startActivity(Intent(context, TripActivity::class.java))
                activity?.finish()
            } catch (e: Exception) {
                error = e.message ?: "Could not start WATCH ME mode"
                busy = false
            }
        }
    }

    if (showSettingsDialog) {
        AlertDialog(
            onDismissRequest = { if (c1phone.isNotBlank()) showSettingsDialog = false },
            title = { Text("Settings", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Text("Trusted Contacts", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = c1name,
                        onValueChange = { c1name = it },
                        label = { Text("Contact 1 Name") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = c1phone,
                        onValueChange = { c1phone = it },
                        label = { Text("Contact 1 Phone (10 digits)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = c2name,
                        onValueChange = { c2name = it },
                        label = { Text("Contact 2 Name (Optional)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = c2phone,
                        onValueChange = { c2phone = it },
                        label = { Text("Contact 2 Phone (Optional)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                    )

                    Spacer(Modifier.height(16.dp))
                    Text("Attempt 1 Confirmation Timer", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Text("First check duration before second confirmation attempt.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(30, 45, 60, 90).forEach { secs ->
                            val selected = attempt1Secs == secs
                            Button(
                                onClick = { attempt1Secs = secs },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("${secs}s", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Text("Attempt 2 (Final) Confirmation Timer", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Text("Final check duration before emergency escalation.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(30, 45, 60, 90).forEach { secs ->
                            val selected = attempt2Secs == secs
                            Button(
                                onClick = { attempt2Secs = secs },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("${secs}s", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Text("Contact Escalation Gap", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Text("Delay before calling Contact 2 if Contact 1 doesn't answer.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(15, 30, 45, 60).forEach { secs ->
                            val selected = escalationGapSec == secs
                            Button(
                                onClick = { escalationGapSec = secs },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("${secs}s", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Text("Alarm Volume (Testing)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Text("Keeps alarm volume lower during testing at home.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(15 to "15% Quiet", 50 to "50% Med", 100 to "100% Loud").forEach { (pct, label) ->
                            val selected = testVolumePercent == pct
                            Button(
                                onClick = { testVolumePercent = pct },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(label, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("SMS Alerts", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            Text("Disabled by default. Phone calls remain active.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = enableSms,
                            onCheckedChange = { enableSms = it }
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    settingsPrefs.edit()
                        .putString("c1name", c1name)
                        .putString("c1phone", c1phone)
                        .putString("c2name", c2name)
                        .putString("c2phone", c2phone)
                        .putBoolean("enableSms", enableSms)
                        .putInt("attempt1Secs", attempt1Secs)
                        .putInt("attempt2Secs", attempt2Secs)
                        .putInt("escalationGapSec", escalationGapSec)
                        .putInt("testVolumePercent", testVolumePercent)
                        .apply()
                    showSettingsDialog = false
                }) {
                    Text("Save Settings")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Night Walk", fontWeight = FontWeight.Bold) },
                actions = {
                    TextButton(onClick = { showSettingsDialog = true }) {
                        Text("Settings", fontWeight = FontWeight.SemiBold)
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = homeAddr,
                onValueChange = { homeAddr = it },
                label = { Text("Where are you heading?") },
                placeholder = { Text("Enter destination address") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                singleLine = true
            )

            Spacer(Modifier.height(24.dp))
            Text(
                "WATCH ME FOR",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(12.dp))

            val timeOptions = listOf(
                30 to "30 sec (Test)",
                15 * 60 to "15 min",
                30 * 60 to "30 min",
                45 * 60 to "45 min"
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                timeOptions.take(2).forEach { (secs, label) ->
                    val selected = durationSecs == secs
                    Button(
                        onClick = { durationSecs = secs },
                        modifier = Modifier.weight(1f).height(64.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) { Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                timeOptions.drop(2).forEach { (secs, label) ->
                    val selected = durationSecs == secs
                    Button(
                        onClick = { durationSecs = secs },
                        modifier = Modifier.weight(1f).height(64.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) { Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                }
            }

            Spacer(Modifier.height(24.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Trusted Contacts", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        TextButton(onClick = { showSettingsDialog = true }) {
                            Text("Edit")
                        }
                    }
                    if (c1phone.isNotBlank()) {
                        Text("1. ${c1name.ifBlank { "Contact 1" }} ($c1phone)", style = MaterialTheme.typography.bodyMedium)
                        if (c2phone.isNotBlank()) {
                            Text("2. ${c2name.ifBlank { "Contact 2" }} ($c2phone)", style = MaterialTheme.typography.bodyMedium)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("Attempt 1: ${attempt1Secs}s • Attempt 2: ${attempt2Secs}s", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text("No contacts set yet. Tap Edit to add.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            Spacer(Modifier.height(32.dp))

            Button(
                onClick = { startSession() },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().height(60.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text(
                    if (busy) "Starting WATCH ME…" else "START WATCH ME MODE",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            error?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }

            Spacer(Modifier.height(16.dp))
            OutlinedButton(
                onClick = { context.startActivity(Intent(Intent.ACTION_DIAL, "tel:112".toUri())) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Emergency Call 112") }
        }
    }
}

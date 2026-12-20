package com.nightwalk

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

import android.util.Log

/**
 * Thin HTTP client for the Night Walk backend.
 * Zero external dependencies: HttpURLConnection + org.json (both in Android).
 * All calls are suspend functions — safe to call from any coroutine.
 */
object ApiClient {

    const val BASE = "https://794llrcg1c.execute-api.ap-south-1.amazonaws.com"

    private fun post(action: String, body: JSONObject = JSONObject()): JSONObject {
        body.put("action", action)
        val conn = URL(BASE).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 10_000
            conn.readTimeout = 20_000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.readText() ?: "{}"
            val json = try { JSONObject(text) } catch (e: Exception) { JSONObject() }
            if (code !in 200..299) {
                Log.e("ApiClient", "API $action failed (HTTP $code): $text")
                val errMsg = when {
                    json.has("error") && json.optString("error").isNotBlank() -> json.getString("error")
                    json.has("message") && json.optString("message").isNotBlank() -> json.getString("message")
                    text.isNotBlank() -> text
                    else -> "HTTP $code"
                }
                throw Exception(errMsg)
            }
            return json
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun postSuspend(action: String, body: JSONObject = JSONObject()): JSONObject =
        withContext(Dispatchers.IO) { post(action, body) }

    suspend fun create(
        contacts: JSONArray,
        homeAddress: String,
        homeLat: Double?,
        homeLng: Double?,
        durationMin: Int,
        enableSms: Boolean = false,
        escalationGapSec: Int = 45,
        batteryLevel: Int = -1,
        networkStatus: String = "Unknown"
    ): JSONObject {
        val b = JSONObject()
        b.put("traveler", "Me")
        b.put("contacts", contacts)
        b.put("homeAddress", homeAddress)
        if (homeLat != null) b.put("homeLat", homeLat)
        if (homeLng != null) b.put("homeLng", homeLng)
        b.put("durationMin", durationMin)
        b.put("minutes", durationMin)
        b.put("enableSms", enableSms)
        b.put("sendSms", enableSms)
        b.put("sms", enableSms)
        b.put("disableSms", !enableSms)
        b.put("escalationGapSec", escalationGapSec)
        if (batteryLevel >= 0) b.put("batteryLevel", batteryLevel)
        if (networkStatus.isNotBlank()) b.put("networkStatus", networkStatus)
        return postSuspend("create", b)
    }

    suspend fun extend(tripId: String, minutes: Int): JSONObject =
        postSuspend("extend", JSONObject().put("tripId", tripId).put("minutes", minutes))

    suspend fun confirm(tripId: String): JSONObject =
        postSuspend("confirm", JSONObject().put("tripId", tripId))

    suspend fun confirmWithOfflineSync(context: android.content.Context, tripId: String) {
        val prefs = context.getSharedPreferences("nw", android.content.Context.MODE_PRIVATE)
        try {
            confirm(tripId)
            prefs.edit().remove("pendingConfirmTripId").apply()
        } catch (_: Exception) {
            // Store pending confirmation for automatic retry when network returns
            prefs.edit().putString("pendingConfirmTripId", tripId).apply()
        }
    }

    suspend fun syncPendingConfirmations(context: android.content.Context) {
        val prefs = context.getSharedPreferences("nw", android.content.Context.MODE_PRIVATE)
        val pendingId = prefs.getString("pendingConfirmTripId", "") ?: ""
        if (pendingId.isNotEmpty()) {
            try {
                confirm(pendingId)
                prefs.edit().remove("pendingConfirmTripId").apply()
            } catch (_: Exception) {
            }
        }
    }

    suspend fun location(tripId: String, lat: Double, lng: Double): JSONObject =
        postSuspend("location", JSONObject().put("tripId", tripId).put("lat", lat).put("lng", lng))

    suspend fun help(tripId: String): JSONObject =
        postSuspend("help", JSONObject().put("tripId", tripId))

    suspend fun ack(token: String): JSONObject =
        postSuspend("ack", JSONObject().put("token", token))

    suspend fun status(token: String): JSONObject =
        postSuspend("status", JSONObject().put("token", token))

    /** Normalize Indian / international numbers to E.164. Returns null if invalid. */
    fun normPhone(raw: String): String? {
        var d = raw.filter { it.isDigit() || it == '+' }
        if (d.isEmpty()) return null
        if (!d.startsWith("+")) {
            d = d.trimStart('0')
            return when (d.length) {
                10 -> "+91$d"
                12 -> if (d.startsWith("91")) "+$d" else null
                else -> if (d.length in 8..15) "+$d" else null
            }
        }
        val t = d.drop(1)
        return if (t.length in 8..15 && t[0] != '0') "+$t" else null
    }
}

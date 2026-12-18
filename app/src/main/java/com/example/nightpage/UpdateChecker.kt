package com.example.nightpage

import android.content.Context
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * The version check reads a small update.json committed to the repository
 * itself (raw.githubusercontent.com), because that host is awake around the
 * clock while this project's server sleeps when idle. Nothing about the
 * device, the place or the sky leaves it; the request only fetches that file.
 */
object UpdateChecker {
    const val INDEX_URL = "https://raw.githubusercontent.com/LastHope84/Nightpage/main/update.json"

    data class Release(val versionName: String, val url: String?)

    data class State(
        val checking: Boolean = false,
        val current: String = "",
        val latest: String? = null,
        val url: String? = null,
        val newer: Boolean = false,
        val error: String? = null
    )

    private val mutableState = MutableStateFlow(State())
    val state: StateFlow<State> = mutableState

    fun currentVersion(context: Context): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    }.getOrDefault("")

    suspend fun check(context: Context): State {
        val current = currentVersion(context)
        mutableState.value = mutableState.value.copy(checking = true, current = current, error = null)
        val outcome = fetch()
        val next = outcome.fold(
            onSuccess = { release ->
                State(
                    checking = false,
                    current = current,
                    latest = release.versionName,
                    url = release.url,
                    newer = isNewer(release.versionName, current)
                )
            },
            onFailure = { error ->
                State(
                    checking = false,
                    current = current,
                    error = error.localizedMessage ?: "The update server could not be reached."
                )
            }
        )
        mutableState.value = next
        return next
    }

    /** Splits "v0.3.0" into numbers so 0.3.10 sorts after 0.3.9. */
    fun versionParts(raw: String): List<Int> =
        raw.trim().removePrefix("v").split('.', '-', '+')
            .mapNotNull { part -> part.takeWhile { it.isDigit() }.toIntOrNull() }

    fun isNewer(latest: String, current: String): Boolean {
        val a = versionParts(latest)
        val b = versionParts(current)
        if (a.isEmpty() || b.isEmpty()) return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val left = a.getOrElse(i) { 0 }
            val right = b.getOrElse(i) { 0 }
            if (left != right) return left > right
        }
        return false
    }

    suspend fun fetch(): Result<Release> = withContext(Dispatchers.IO) {
        runCatching {
            val connection = (URL(INDEX_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
            }
            try {
                if (connection.responseCode !in 200..299) {
                    error("The update server answered ${connection.responseCode}.")
                }
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val version = json.optString("versionName", "").trim()
                if (version.isBlank()) error("The update file has no version.")
                Release(version, json.optString("url").takeIf { it.isNotBlank() })
            } finally {
                connection.disconnect()
            }
        }
    }
}

/** The switcher and the once-a-day throttle's memory. */
object UpdatePrefs {
    private const val PREFS = "nightpage_prefs"
    private const val KEY_ENABLED = "update_check_enabled"
    private const val KEY_LAST_CHECK = "last_update_check"

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, true)

    fun saveEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun lastCheck(context: Context): Long =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY_LAST_CHECK, 0L)

    fun saveLastCheck(context: Context, at: Long) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putLong(KEY_LAST_CHECK, at).apply()
    }
}

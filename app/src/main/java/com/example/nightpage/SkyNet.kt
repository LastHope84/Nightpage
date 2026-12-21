package com.example.nightpage

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** A very small HTTP helper for the optional network modules. */
object SkyNet {
    suspend fun getText(url: String, timeoutMs: Int = 12_000): String = withContext(Dispatchers.IO) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Nightpage/1.0 (Android sky almanac)")
            setRequestProperty("Accept", "application/json, text/plain, */*")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw java.io.IOException("HTTP $code")
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    suspend fun getBytes(url: String, timeoutMs: Int = 25_000): ByteArray = withContext(Dispatchers.IO) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Nightpage/1.0 (Android sky almanac)")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw java.io.IOException("HTTP $code")
            connection.inputStream.use { it.readBytes() }
        } finally {
            connection.disconnect()
        }
    }
}

/** Quiet on-disk cache so a failed refresh can fall back to the last data. */
object SkyCache {
    private fun file(context: Context, key: String): File {
        val dir = File(context.filesDir, "sky").apply { mkdirs() }
        return File(dir, key)
    }

    fun read(context: Context, key: String): String? =
        runCatching { file(context, key).takeIf { it.exists() }?.readText() }.getOrNull()

    fun write(context: Context, key: String, text: String) {
        runCatching { file(context, key).writeText(text) }
    }

    fun readBytes(context: Context, key: String): ByteArray? =
        runCatching { file(context, key).takeIf { it.exists() }?.readBytes() }.getOrNull()

    fun writeBytes(context: Context, key: String, bytes: ByteArray) {
        runCatching { file(context, key).writeBytes(bytes) }
    }

    fun modifiedMillis(context: Context, key: String): Long =
        runCatching { file(context, key).takeIf { it.exists() }?.lastModified() ?: 0L }.getOrDefault(0L)
}

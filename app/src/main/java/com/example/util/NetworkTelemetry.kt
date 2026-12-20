package com.example.util

import com.example.domain.ReportMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.NetworkInterface
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

object NetworkTelemetry {

    private val ipPattern = Regex("^[0-9a-fA-F.:]{3,45}$")

    suspend fun resolveIpAddressInfo(): String = withContext(Dispatchers.IO) {
        val localIp = getLocalInterfaceIp()
        val publicIp = withTimeoutOrNull(1800L) { fetchPublicIp() }
        when {
            !publicIp.isNullOrBlank() && !localIp.isNullOrBlank() && publicIp != localIp ->
                "$publicIp (Local: $localIp)"
            !publicIp.isNullOrBlank() ->
                publicIp
            !localIp.isNullOrBlank() ->
                "$localIp (Local Network)"
            else ->
                "127.0.0.1 (Offline / Loopback)"
        }
    }

    private fun getLocalInterfaceIp(): String? {
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            val ipv4 = interfaces
                .asSequence()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.inetAddresses.toList().asSequence() }
                .filterIsInstance<Inet4Address>()
                .mapNotNull { it.hostAddress }
                .firstOrNull { !it.startsWith("127.") }
            if (ipv4 != null) return ipv4

            interfaces
                .asSequence()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.inetAddresses.toList().asSequence() }
                .filterIsInstance<Inet6Address>()
                .mapNotNull { it.hostAddress?.substringBefore('%') }
                .firstOrNull { !it.startsWith("::1") && !it.startsWith("fe80") }
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchPublicIp(): String? {
        val endpoints = listOf(
            "https://api.ipify.org?format=text",
            "https://checkip.amazonaws.com"
        )
        for (endpoint in endpoints) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 1400
                    readTimeout = 1400
                    requestMethod = "GET"
                    setRequestProperty("Accept", "text/plain")
                }
                if (conn.responseCode in 200..299) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }.trim()
                    if (ipPattern.matches(body)) {
                        return body
                    }
                }
            } catch (_: Exception) {
                // Try next fallback endpoint or local interface IP
            } finally {
                conn?.disconnect()
            }
        }
        return null
    }

    fun buildReportMetadata(
        analystName: String,
        analystEmail: String,
        ipAddress: String,
        timestampMillis: Long = System.currentTimeMillis()
    ): ReportMetadata {
        val now = Date(timestampMillis)
        val tz = TimeZone.getDefault()
        val idStamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).apply { timeZone = tz }.format(now)
        val dateStr = SimpleDateFormat("yyyy-MM-dd (EEE, MMM d, yyyy)", Locale.US).apply { timeZone = tz }.format(now)
        val timeStr = SimpleDateFormat("HH:mm:ss", Locale.US).apply { timeZone = tz }.format(now)
        val tzShort = tz.getDisplayName(tz.inDaylightTime(now), TimeZone.SHORT, Locale.US) ?: tz.id
        val offsetMillis = tz.getOffset(timestampMillis)
        val sign = if (offsetMillis >= 0) "+" else "-"
        val absMinutes = kotlin.math.abs(offsetMillis) / 60_000
        val offsetFormatted = String.format(Locale.US, "UTC%s%02d:%02d", sign, absMinutes / 60, absMinutes % 60)
        val suffix = UUID.randomUUID().toString().take(4).uppercase(Locale.US)

        return ReportMetadata(
            reportId = "DSR-$idStamp-$suffix",
            generatedDate = dateStr,
            generatedTime = timeStr,
            timezoneLabel = "$tzShort ($offsetFormatted)",
            ipAddress = ipAddress.ifBlank { "127.0.0.1 (Offline)" },
            analystName = analystName.ifBlank { "Researcher" },
            analystEmail = analystEmail
        )
    }
}

package com.example.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import com.example.data.model.User
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class EntryGeoAndWifiTelemetry(
    val wifiSsid: String = "",
    val networkLabel: String = "",
    val capturedAtEpochMs: Long = 0L
) {
    fun effectiveSessionNetworkLabel(): String {
        val cleanSsid = wifiSsid.trim()
        if (User.isRealWifiSsidName(cleanSsid)) {
            return if (networkLabel.contains("VPN", ignoreCase = true)) {
                "$cleanSsid (VPN)"
            } else {
                cleanSsid
            }
        }
        return networkLabel.ifBlank { cleanSsid }
    }
}

data class LipAccountPair(
    val userA: User,
    val userB: User,
    val sharedWifiSsids: List<String>,
    val sameDeviceModel: Boolean
)

object GeoAndWifiHelper {

    fun findWifiLipAccountPairs(users: List<User>): List<LipAccountPair> {
        val usersWithWifi = users
            .filter { it.knownWifiSsids().isNotEmpty() }
            .sortedBy { it.id }
        if (usersWithWifi.size < 2) return emptyList()

        val result = mutableListOf<LipAccountPair>()
        for (i in usersWithWifi.indices) {
            val a = usersWithWifi[i]
            val wifisA = a.knownWifiSsids().associateBy { it.lowercase() }
            for (j in (i + 1) until usersWithWifi.size) {
                val b = usersWithWifi[j]
                val sharedWifi = b.knownWifiSsids()
                    .mapNotNull { ssid -> wifisA[ssid.lowercase()] }
                    .distinct()
                if (sharedWifi.isNotEmpty()) {
                    val sameModel = a.deviceModel.isNotBlank() &&
                        b.deviceModel.isNotBlank() &&
                        a.deviceModel.trim().equals(b.deviceModel.trim(), ignoreCase = true)
                    result.add(
                        LipAccountPair(
                            userA = a,
                            userB = b,
                            sharedWifiSsids = sharedWifi,
                            sameDeviceModel = sameModel
                        )
                    )
                }
            }
        }
        return result.sortedWith(
            compareByDescending<LipAccountPair> { it.sameDeviceModel }
                .thenByDescending { it.sharedWifiSsids.size }
                .thenBy { it.userA.id }
        )
    }

    fun cleanWifiSsid(raw: String?): String {
        val trimmed = raw?.trim()?.removePrefix("\"")?.removeSuffix("\"").orEmpty()
        return if (User.isRealWifiSsidName(trimmed)) trimmed else ""
    }

    suspend fun collectEntryTelemetry(context: Context): EntryGeoAndWifiTelemetry = withContext(Dispatchers.IO) {
        val (ssid, networkLabel) = collectCurrentWifiSsidAndLabel(context)
        EntryGeoAndWifiTelemetry(
            wifiSsid = ssid,
            networkLabel = networkLabel,
            capturedAtEpochMs = System.currentTimeMillis()
        )
    }

    suspend fun collectCurrentWifiSsidAndLabel(context: Context): Pair<String, String> = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext ?: context
        val cm = try {
            appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        } catch (_: Throwable) {
            null
        }
        val activeNetwork = try {
            cm?.activeNetwork
        } catch (_: Throwable) {
            null
        }
        val caps = try {
            activeNetwork?.let { cm?.getNetworkCapabilities(it) }
        } catch (_: Throwable) {
            null
        }
        val hasVpn = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        val hasWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val hasCell = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true

        var foundSsid = ""
        if (caps != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            foundSsid = cleanWifiSsid((caps.transportInfo as? WifiInfo)?.ssid)
        }

        if (foundSsid.isBlank() && (hasWifi || caps == null)) {
            try {
                val wm = appCtx.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                @Suppress("DEPRECATION")
                val info = wm?.connectionInfo
                foundSsid = cleanWifiSsid(info?.ssid)
            } catch (_: Throwable) {
            }
        }

        val label = when {
            foundSsid.isNotBlank() && hasVpn -> "$foundSsid (VPN)"
            foundSsid.isNotBlank() -> foundSsid
            hasWifi && hasVpn -> "Wi-Fi (VPN)"
            hasWifi -> "Wi-Fi"
            hasCell && hasVpn -> "Мобильная сеть (VPN)"
            hasCell -> "Мобильная сеть"
            hasVpn -> "VPN"
            caps == null -> "Нет сети"
            else -> "Другое подключение"
        }
        foundSsid to label
    }
}

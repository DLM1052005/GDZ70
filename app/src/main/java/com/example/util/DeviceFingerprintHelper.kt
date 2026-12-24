package com.example.util

import android.content.Context
import android.os.Build
import android.provider.Settings
import com.example.data.model.DeviceFingerprint
import java.io.File

object DeviceFingerprintHelper {
    fun collect(context: Context? = null): DeviceFingerprint {
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val modelName = Build.MODEL.orEmpty().trim()
        val combinedModel = if (modelName.startsWith(manufacturer, ignoreCase = true)) {
            modelName
        } else {
            "$manufacturer $modelName".trim()
        }
        val cleanOs = parseCleanOsVersion(Build.VERSION.RELEASE.orEmpty())
        val kernel = resolveKernelVersion()
        val customName = resolveCustomDeviceName(context)
        val cleanShell = resolveCleanShellVersion()
        return DeviceFingerprint(
            model = combinedModel.take(150),
            osVersion = cleanOs.take(110),
            kernelVersion = kernel.take(190),
            customName = customName.take(150),
            shellVersion = cleanShell.take(120)
        )
    }

    internal fun parseCleanOsVersion(rawRelease: String?): String {
        val raw = rawRelease?.trim().orEmpty()
        if (raw.isBlank()) return ""
        val cleaned = raw
            .removePrefix("Android")
            .removePrefix("android")
            .trim()
            .substringBefore(" ")
            .substringBefore("-")
        val versionParts = Regex("^(\\d+(?:\\.\\d+)?)").find(cleaned)?.groupValues?.getOrNull(1) ?: cleaned
        return if (versionParts.isNotBlank()) "Android $versionParts" else ""
    }

    internal fun parseCleanShellVersion(
        miOsVersionName: String? = null,
        miuiVersionName: String? = null,
        buildIncremental: String? = null,
        oneUiProp: String? = null,
        emuiProp: String? = null,
        harmonyProp: String? = null,
        magicOsProp: String? = null,
        colorOsProp: String? = null,
        realmeUiProp: String? = null,
        vivoOsProp: String? = null
    ): String {
        // 1. Xiaomi HyperOS
        val miOs = miOsVersionName?.trim().orEmpty()
        if (miOs.isNotBlank()) {
            val ver = extractNumericVersion(miOs)
            if (ver.isNotBlank()) return "HyperOS $ver"
        }
        val inc = buildIncremental?.trim().orEmpty()
        val incUpper = inc.uppercase()
        if (incUpper.startsWith("OS") && inc.length > 2 && inc[2].isDigit()) {
            val ver = extractNumericVersion(inc)
            if (ver.isNotBlank()) return "HyperOS $ver"
        }
        if (incUpper.startsWith("V816.")) {
            val ver = extractNumericVersion(inc.replaceFirst("V816.", "1.", ignoreCase = true))
            if (ver.isNotBlank()) return "HyperOS $ver"
        }

        // 2. Xiaomi MIUI
        val miui = miuiVersionName?.trim().orEmpty()
        if (miui.isNotBlank() || (incUpper.startsWith("V") && Regex("^V\\d{2}\\.").containsMatchIn(incUpper))) {
            val source = if (miui.isNotBlank() && miui.any { it.isDigit() }) miui else inc
            val ver = extractNumericVersion(source)
            if (ver.isNotBlank()) return "MIUI $ver"
        }

        // 3. Samsung One UI (e.g., ro.build.version.oneui = "60101" -> 6.1, "70000" -> 7.0)
        val oneUiNum = oneUiProp?.trim()?.toIntOrNull()
        if (oneUiNum != null && oneUiNum >= 10000) {
            val major = oneUiNum / 10000
            val minor = (oneUiNum % 10000) / 100
            return "One UI $major.$minor"
        }

        // 4. HarmonyOS / EMUI / MagicOS
        val harmony = harmonyProp?.trim().orEmpty()
        if (harmony.isNotBlank()) {
            val ver = extractNumericVersion(harmony)
            if (ver.isNotBlank()) return "HarmonyOS $ver"
        }
        val magic = magicOsProp?.trim().orEmpty()
        if (magic.isNotBlank()) {
            val ver = extractNumericVersion(magic)
            if (ver.isNotBlank()) return "MagicOS $ver"
        }
        val emui = emuiProp?.trim().orEmpty()
        if (emui.isNotBlank()) {
            val ver = extractNumericVersion(emui)
            if (ver.isNotBlank()) return "EMUI $ver"
        }

        // 5. ColorOS / realme UI / vivo OriginOS / Funtouch OS
        val realme = realmeUiProp?.trim().orEmpty()
        if (realme.isNotBlank()) {
            val ver = extractNumericVersion(realme)
            if (ver.isNotBlank()) return "realme UI $ver"
        }
        val color = colorOsProp?.trim().orEmpty()
        if (color.isNotBlank()) {
            val ver = extractNumericVersion(color)
            if (ver.isNotBlank()) return "ColorOS $ver"
        }
        val vivo = vivoOsProp?.trim().orEmpty()
        if (vivo.isNotBlank()) {
            val ver = extractNumericVersion(vivo)
            return when {
                vivo.contains("origin", ignoreCase = true) && ver.isNotBlank() -> "OriginOS $ver"
                ver.isNotBlank() -> "Funtouch OS $ver"
                else -> ""
            }
        }

        // Pure Android / AOSP / Pixel without custom shell -> empty string ("—" in admin UI)
        return ""
    }

    private fun extractNumericVersion(raw: String): String {
        val m = Regex("(\\d+(?:\\.\\d+){0,3})").find(raw)
        return m?.groupValues?.getOrNull(1).orEmpty()
    }

    private fun resolveCleanShellVersion(): String {
        return parseCleanShellVersion(
            miOsVersionName = getSysProp("ro.mi.os.version.name")
                ?: getSysProp("ro.mi.os.version.incremental"),
            miuiVersionName = getSysProp("ro.miui.ui.version.name"),
            buildIncremental = Build.VERSION.INCREMENTAL,
            oneUiProp = getSysProp("ro.build.version.oneui"),
            emuiProp = getSysProp("ro.build.version.emui"),
            harmonyProp = getSysProp("hw_sc.build.platform.version"),
            magicOsProp = getSysProp("ro.build.version.magic"),
            colorOsProp = getSysProp("ro.build.version.oplusrom")
                ?: getSysProp("ro.build.version.opporom"),
            realmeUiProp = getSysProp("ro.build.version.realmeui"),
            vivoOsProp = getSysProp("ro.vivo.os.build.display.id")
                ?: getSysProp("ro.vivo.os.version")
        )
    }

    private fun getSysProp(key: String): String? {
        return try {
            val cls = Class.forName("android.os.SystemProperties")
            val method = cls.getMethod("get", String::class.java, String::class.java)
            val value = method.invoke(null, key, "") as? String
            value?.trim()?.takeIf { it.isNotBlank() }
        } catch (_: Throwable) {
            null
        }
    }

    private fun resolveCustomDeviceName(context: Context?): String {
        if (context == null) return ""
        val cr = context.contentResolver
        val candidates = listOfNotNull(
            runCatching { Settings.Global.getString(cr, Settings.Global.DEVICE_NAME) }.getOrNull(),
            runCatching { Settings.Global.getString(cr, "device_name") }.getOrNull(),
            runCatching { Settings.System.getString(cr, "device_name") }.getOrNull(),
            runCatching { Settings.Secure.getString(cr, "bluetooth_name") }.getOrNull(),
            getSysProp("persist.sys.device_name")
        )
        return candidates.firstOrNull { it.isNotBlank() }?.trim().orEmpty()
    }

    private fun resolveKernelVersion(): String {
        val prop = System.getProperty("os.version").orEmpty().trim()
        if (prop.isNotBlank()) return prop
        return try {
            val line = File("/proc/version").takeIf { it.exists() }?.readText()?.trim().orEmpty()
            line.split(Regex("\\s+")).take(3).joinToString(" ")
        } catch (_: Throwable) {
            ""
        }
    }

    fun isReferralAllowed(
        inviterDevice: DeviceFingerprint,
        newUserDevice: DeviceFingerprint
    ): Boolean {
        return !inviterDevice.isSuspiciousDuplicateOf(newUserDevice)
    }
}


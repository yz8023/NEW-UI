package com.zeroui.template.data

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.display.DisplayManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.provider.Settings
import com.zeroui.template.R
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/** Whether a row's value is good, suspicious or merely informational. */
enum class InfoStatus { Positive, Warn, Negative }

/** One label/value line inside a [SystemInfoSection]. */
data class InfoRow(
    val label: String,
    val value: String,
    val status: InfoStatus? = null,
)

/** A titled group of info rows (device, security, root, Xposed, …). */
data class SystemInfoSection(
    val key: String,
    val title: String,
    val rows: List<InfoRow>,
)

/**
 * Template extension point: implement this to add a new group to the home
 * page's "System info" card, then append the provider to
 * [SystemInfoRegistry.providers]. [load] runs off the main thread and may
 * touch PackageManager / files / reflection freely; return null to hide the
 * section, or throw to have the section skipped silently.
 */
fun interface SystemInfoProvider {
    fun load(context: Context): SystemInfoSection?
}

/**
 * Ordered registry of every section shown on the home page.
 *
 * Template example — a project focused on root could add its own group:
 * ```
 * object MagiskLogSection : SystemInfoProvider {
 *     override fun load(context: Context): SystemInfoSection? = …
 * }
 * // in Application.onCreate():
 * SystemInfoRegistry.providers += MagiskLogSection
 * ```
 */
object SystemInfoRegistry {
    val providers: MutableList<SystemInfoProvider> = mutableListOf(
        DeviceSectionProvider,
        SecuritySectionProvider,
        RootSectionProvider,
        XposedSectionProvider,
    )
}

// ---------------------------------------------------------------- device ----

/** Basic hardware / platform facts; related facts share one line. */
object DeviceSectionProvider : SystemInfoProvider {
    override fun load(context: Context): SystemInfoSection {
        val am = context.getSystemService(ActivityManager::class.java)
        val mem = ActivityManager.MemoryInfo().also { am?.getMemoryInfo(it) }
        val storage = StatFs(Environment.getDataDirectory().path)
        val totalStorage = storage.totalBytes / (1024L * 1024L)
        val freeStorage = storage.availableBytes / (1024L * 1024L)
        val metrics = context.resources.displayMetrics
        val refresh = context.getSystemService(DisplayManager::class.java)
            ?.getDisplay(0)?.refreshRate?.takeIf { it > 0f }?.roundToInt()
        val screen = buildString {
            append("${metrics.widthPixels}×${metrics.heightPixels}")
            append(" · ${metrics.densityDpi} dpi")
            if (refresh != null) append(" · $refresh Hz")
        }
        val system = buildString {
            append("${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            Build.VERSION.SECURITY_PATCH?.let { append(" · $it") }
        }
        return SystemInfoSection(
            key = "device",
            title = context.getString(R.string.info_section_device),
            rows = listOf(
                InfoRow(context.getString(R.string.info_model), "${Build.MANUFACTURER} ${Build.MODEL}"),
                InfoRow(context.getString(R.string.info_android), system),
                InfoRow(context.getString(R.string.info_screen), screen),
                InfoRow(
                    context.getString(R.string.info_cpu),
                    "${Runtime.getRuntime().availableProcessors()} × ${Build.HARDWARE}" +
                        " · ${Build.SUPPORTED_ABIS.joinToString()}",
                ),
                InfoRow(
                    context.getString(R.string.info_memory),
                    "${mem.availMem / (1024L * 1024L)} / ${mem.totalMem / (1024L * 1024L)} MB",
                ),
                InfoRow(
                    context.getString(R.string.info_storage),
                    "${freeStorage} / ${totalStorage} MB",
                ),
                InfoRow(context.getString(R.string.info_kernel), System.getProperty("os.version") ?: "—"),
                InfoRow(context.getString(R.string.info_battery), batteryValue(context)),
                InfoRow(context.getString(R.string.info_uptime), uptimeValue(context)),
                InfoRow(context.getString(R.string.info_bootloader), bootloaderValue(context)),
                InfoRow(
                    context.getString(R.string.info_adb),
                    if (Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1) {
                        context.getString(R.string.info_yes)
                    } else {
                        context.getString(R.string.info_no)
                    },
                ),
            ),
        )
    }

    /** Level · charge state · temperature, plus a health hint when abnormal. */
    private fun batteryValue(context: Context): String {
        val intent = try {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        } catch (_: Throwable) {
            null
        } ?: return "—"
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val percent = if (level >= 0 && scale > 0) level * 100 / scale else -1
        val status = when (intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)) {
            BatteryManager.BATTERY_STATUS_CHARGING -> context.getString(R.string.info_charging)
            BatteryManager.BATTERY_STATUS_DISCHARGING -> context.getString(R.string.info_discharging)
            BatteryManager.BATTERY_STATUS_FULL -> context.getString(R.string.info_full)
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> context.getString(R.string.info_idle)
            else -> null
        }
        val tenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1)
        val temperature = when {
            tenths <= 0 -> null
            tenths % 10 == 0 -> "${tenths / 10}°C"
            else -> "${tenths / 10}.${tenths % 10}°C"
        }
        val health = when (intent.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)) {
            BatteryManager.BATTERY_HEALTH_OVERHEAT ->
                context.getString(R.string.info_health_overheat)
            BatteryManager.BATTERY_HEALTH_DEAD,
            BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE,
            -> context.getString(R.string.info_health_dead)
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE ->
                context.getString(R.string.info_health_overvoltage)
            BatteryManager.BATTERY_HEALTH_COLD ->
                context.getString(R.string.info_health_cold)
            else -> null
        }
        return listOf(
            if (percent >= 0) "$percent%" else null,
            status,
            temperature,
            health,
        ).filterNotNull().joinToString(" · ")
    }

    private fun uptimeValue(context: Context): String {
        val elapsed = SystemClock.elapsedRealtime()
        val days = elapsed / 86_400_000L
        val hours = (elapsed % 86_400_000L) / 3_600_000L
        val minutes = (elapsed % 3_600_000L) / 60_000L
        return if (days > 0) {
            context.getString(R.string.info_uptime_days, days, hours)
        } else {
            context.getString(R.string.info_uptime_hours, hours, minutes)
        }
    }

    /** Bootloader lock state from the verified-boot flags, best effort. */
    private fun bootloaderValue(context: Context): String = when (
        SystemProperties.get("ro.boot.verifiedbootstate")
    ) {
        "orange", "yellow" -> context.getString(R.string.info_yes)
        "green" -> context.getString(R.string.info_no)
        else -> when (SystemProperties.get("ro.boot.flash.locked")) {
            "0" -> context.getString(R.string.info_yes)
            "1" -> context.getString(R.string.info_no)
            else -> "—"
        }
    }
}

// ------------------------------------------------------------ root shell ----

/**
 * Best-effort `su -c` execution used only when an su binary actually exists.
 *
 * Some readings (SELinux mode, a hidden manager app) are simply not reachable
 * through PackageManager or world-readable files on hardened devices — with a
 * granted root these probes finish in milliseconds, and on devices without
 * root they are never attempted at all.
 */
internal object RootShell {
    fun suPresent(): Boolean = SuSearchPaths.any { File(it).exists() }

    fun exec(command: String, timeoutMs: Long = 2_500): String? {
        if (!suPresent()) return null
        return try {
            val process = ProcessBuilder("su", "-c", command)
                .redirectErrorStream(true)
                .start()
            val finished = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
            } else {
                // Pre-O has no timed waitFor; su probes are milliseconds-fast and
                // this runs on a background dispatcher, so blocking is acceptable.
                process.waitFor()
                true
            }
            if (!finished) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    process.destroyForcibly()
                } else {
                    process.destroy()
                }
                return null
            }
            process.inputStream.bufferedReader().readText().trim().ifEmpty { null }
        } catch (_: Throwable) {
            null
        }
    }
}

/** Parses `magisk -v` output ("28.1:28100" / "MAGISK:28.1") into a version. */
internal fun parseMagiskVersion(output: String?): String? {
    val raw = output?.trim().orEmpty()
    if (raw.isEmpty()) return null
    val head = raw.substringBefore(':').trim()
    if (head.any { it.isDigit() }) return head
    val tail = raw.substringAfter(':', "").trim()
    if (tail.any { it.isDigit() }) {
        return tail.takeWhile { it.isDigit() || it == '.' }.trimEnd('.').ifEmpty { null }
    }
    return raw.takeIf { it.any { c -> c.isDigit() } }
}

/** Maps a `/data/adb` directory probe to a manager name. */
internal fun classifyManagerProbe(output: String?): String? = when {
    output == null -> null
    "KSU" in output -> "KernelSU"
    "APATCH" in output -> "APatch"
    else -> null
}

/** Drops the tool-name prefix some binaries print ("ksud 3.0.0-r1 (uapi: 6)"). */
internal fun tidyVersion(raw: String?): String? {
    val trimmed = raw?.trim().orEmpty().ifEmpty { return null }
    return trimmed
        .removePrefix("vksud")
        .removePrefix("ksud")
        .trim()
        .ifEmpty { trimmed }
}

/** Root framework family for the "solution" row; the manager row keeps the exact name. */
internal fun solutionFrom(managerName: String?): String? = when {
    managerName == null -> null
    "SukiSU" in managerName -> "SukiSU"
    "KazeSU" in managerName -> "KazeSU"
    "YukiSU" in managerName -> "YukiSU"
    "Magisk" in managerName -> "Magisk"
    "APatch" in managerName -> "APatch"
    "KernelSU" in managerName -> "KernelSU"
    "SuperSU" in managerName || "Superuser" in managerName -> "SuperSU"
    else -> managerName
}

// ------------------------------------------------------------- security ----

/** Hardening signals readable without any special permission. */
object SecuritySectionProvider : SystemInfoProvider {
    override fun load(context: Context): SystemInfoSection {
        val selinux = readSelinux()
        val type = Build.TYPE
        val debuggable = SystemProperties.get("ro.debuggable") == "1"
        val secure = SystemProperties.get("ro.secure") != "0"
        val testKeys = Build.TAGS?.contains("test-keys") == true
        return SystemInfoSection(
            key = "security",
            title = context.getString(R.string.info_section_security),
            rows = listOf(
                InfoRow(
                    context.getString(R.string.info_selinux),
                    selinux.first,
                    selinux.second,
                ),
                InfoRow(
                    context.getString(R.string.info_build_type),
                    type,
                    if (type == "user") InfoStatus.Positive else InfoStatus.Warn,
                ),
                InfoRow(
                    context.getString(R.string.info_debuggable),
                    if (debuggable) context.getString(R.string.info_yes) else context.getString(R.string.info_no),
                    if (debuggable) InfoStatus.Warn else InfoStatus.Positive,
                ),
                InfoRow(
                    context.getString(R.string.info_adb_secure),
                    if (secure) context.getString(R.string.info_yes) else context.getString(R.string.info_no),
                    if (secure) InfoStatus.Positive else InfoStatus.Warn,
                ),
                InfoRow(
                    context.getString(R.string.info_test_keys),
                    if (testKeys) context.getString(R.string.info_yes) else context.getString(R.string.info_no),
                    if (testKeys) InfoStatus.Warn else InfoStatus.Positive,
                ),
            ),
        )
    }

    private fun readSelinux(): Pair<String, InfoStatus?> {
        val fromFile = try {
            when (File("/sys/fs/selinux/enforce").takeIf { it.exists() }?.readText()?.trim()) {
                "1" -> "enforcing"
                "0" -> "permissive"
                else -> null
            }
        } catch (_: Throwable) {
            null
        }
        // Hardened builds deny untrusted_app read access to the enforce node;
        // ask the granted root instead of reporting "unknown".
        val mode = fromFile ?: RootShell.exec("getenforce")?.trim()?.lowercase()
        return when (mode) {
            "enforcing" -> "enforcing" to InfoStatus.Positive
            "permissive" -> "permissive" to InfoStatus.Warn
            else -> "unknown" to null
        }
    }
}

// ------------------------------------------------------------------ root ----

/** Locations where su binaries commonly live. */
internal val SuSearchPaths = listOf(
    "/system/bin/su",
    "/system/xbin/su",
    "/system/sbin/su",
    "/vendor/bin/su",
    "/sbin/su",
    "/su/bin/su",
    "/data/local/bin/su",
    "/data/local/xbin/su",
)

/** Pure helper: the subset of [paths] that exists — kept separate for tests. */
internal fun findSuPaths(paths: List<String>, exists: (String) -> Boolean): List<String> =
    paths.filter(exists)

/** Known root-manager packages → display name. */
internal val RootManagers: List<Pair<String, String>> = listOf(
    "com.topjohnwu.magisk" to "Magisk",
    "io.github.huskydg.magisk" to "Magisk (HuskyDG)",
    "io.github.vvb2060.magisk" to "Magisk (Alpha)",
    "io.github.jordan231111.magisk" to "Kitsune Magisk",
    "com.sukisu.nova" to "SukiSU Nova",
    "com.sukisu.nova.pr" to "SukiSU Nova",
    "com.sukisu.ultra" to "SukiSU Ultra",
    "com.sukisu.ultra.pr" to "SukiSU Ultra",
    "com.kazesu.manager" to "KazeSU",
    "org.rouyashiki.yukisu" to "YukiSU",
    "me.weishu.kernelsu" to "KernelSU",
    "com.rifsxd.ksunext" to "KernelSU Next",
    "me.bmax.apatch" to "APatch",
    "eu.chainfire.supersu" to "SuperSU",
    "com.noshufou.android.su" to "Superuser",
    "com.koushikdutta.superuser" to "Superuser",
)

/** Root detection result, assembled by [RootSectionProvider]. */
internal data class RootDetection(
    val suPaths: List<String>,
    val managerName: String?,
    val managerVersion: String?,
)

/** Pure classification shared with the unit tests. */
internal fun rootStatus(suPaths: List<String>, managerName: String?): Boolean =
    suPaths.isNotEmpty() || managerName != null

/** Root environment section: status, solution, su facts and manager app. */
object RootSectionProvider : SystemInfoProvider {
    override fun load(context: Context): SystemInfoSection {
        val pm = context.packageManager
        val suPaths = findSuPaths(SuSearchPaths) { path -> File(path).exists() }
        var managerName: String? = null
        var managerVersion: String? = null
        for ((pkg, name) in RootManagers) {
            val info = runCatching { pm.getPackageInfo(pkg, 0) }.getOrNull() ?: continue
            managerName = name
            managerVersion = tidyVersion(info.versionName)
            break
        }
        if (managerName == null) {
            // The manager may be hidden from PackageManager (Magisk hide /
            // random package name). Ask su directly instead.
            val magisk = RootShell.exec("magisk -v")
            val magiskVersion = parseMagiskVersion(magisk)
            if (magiskVersion != null) {
                managerName = "Magisk"
                managerVersion = magiskVersion
            } else {
                val probe = RootShell.exec(
                    "if [ -d /data/adb/ksu ]; then echo KSU; " +
                        "elif [ -d /data/adb/ap ]; then echo APATCH; fi",
                )
                managerName = classifyManagerProbe(probe)
                if (managerName == "KernelSU") {
                    managerVersion = tidyVersion(RootShell.exec("ksud -V"))
                    // KPM is a SukiSU-family extension; official KernelSU has
                    // no such command, so a working one means a fork.
                    val kpm = RootShell.exec("ksud kpm version")
                    if (kpm?.firstOrNull()?.isDigit() == true) managerName = "SukiSU"
                }
            }
        }
        val suVersion = if (suPaths.isNotEmpty()) {
            tidyVersion(RootShell.exec("su -v") ?: RootShell.exec("su -V"))
        } else {
            null
        }
        val detected = rootStatus(suPaths, managerName)
        return SystemInfoSection(
            key = "root",
            title = context.getString(R.string.info_section_root),
            rows = listOf(
                InfoRow(
                    context.getString(R.string.info_root_status),
                    context.getString(if (detected) R.string.info_root_detected else R.string.info_root_missing),
                    if (detected) InfoStatus.Positive else InfoStatus.Negative,
                ),
                InfoRow(
                    context.getString(R.string.info_root_solution),
                    solutionFrom(managerName) ?: context.getString(R.string.info_none),
                ),
                InfoRow(
                    context.getString(R.string.info_su_path),
                    suPaths.joinToString().ifEmpty { "—" },
                ),
                InfoRow(context.getString(R.string.info_su_version), suVersion ?: "—"),
                InfoRow(
                    context.getString(R.string.info_root_manager),
                    managerName?.let { n ->
                        managerVersion?.let { v ->
                            if (v.firstOrNull()?.isDigit() == true) "$n v$v" else "$n $v"
                        } ?: n
                    } ?: context.getString(R.string.info_none),
                ),
            ),
        )
    }
}

// ---------------------------------------------------------------- xposed ----

/** Known Xposed-family manager packages → framework name. */
internal val XposedManagers: List<Pair<String, String>> = listOf(
    "org.lsposed.manager" to "LSPosed",
    "io.github.lsposed.manager" to "LSPosed",
    "org.meowcat.edxposed.manager" to "EdXposed",
    "com.solohsu.android.edxp.manager" to "EdXposed",
    "org.lsposed.manager.pro" to "LSPosed",
    "de.robv.android.xposed.installer" to "Xposed Installer",
)

/** Whether the Xposed API is injected into this process. */
internal fun isXposedBridgePresent(): Boolean = try {
    Class.forName("de.robv.android.xposed.XposedBridge")
    true
} catch (_: Throwable) {
    false
}

/** Pure classification: framework name from installed managers + bridge state. */
internal fun classifyXposed(managers: List<String>, bridgeActive: Boolean): String? = when {
    managers.isNotEmpty() -> managers.first()
    bridgeActive -> "Xposed"
    else -> null
}

/** Xposed/LSPosed activation state, manager and version. */
object XposedSectionProvider : SystemInfoProvider {
    override fun load(context: Context): SystemInfoSection {
        val pm = context.packageManager
        val active = isXposedBridgePresent()
        val installed = mutableListOf<String>()
        var lsposedVersion: String? = null
        for ((pkg, name) in XposedManagers) {
            val info = runCatching { pm.getPackageInfo(pkg, 0) }.getOrNull() ?: continue
            installed += name
            if (name == "LSPosed" && lsposedVersion == null) {
                lsposedVersion = info.versionName
            }
        }
        val kind = classifyXposed(installed.distinct(), active)
        return SystemInfoSection(
            key = "xposed",
            title = context.getString(R.string.info_section_xposed),
            rows = listOf(
                InfoRow(
                    context.getString(R.string.info_xposed_status),
                    context.getString(if (active) R.string.info_xposed_active else R.string.info_xposed_inactive),
                    if (active) InfoStatus.Positive else InfoStatus.Negative,
                ),
                InfoRow(
                    context.getString(R.string.info_xposed_type),
                    kind ?: context.getString(R.string.info_none),
                ),
                InfoRow(
                    context.getString(R.string.info_xposed_manager),
                    installed.firstOrNull() ?: context.getString(R.string.info_none),
                ),
                InfoRow(
                    context.getString(R.string.info_lsposed_version),
                    lsposedVersion ?: "—",
                ),
            ),
        )
    }
}

/**
 * Minimal reflection wrapper around `android.os.SystemProperties`; the
 * `get(String)` entry point is on the light-greylist and works app-side.
 */
internal object SystemProperties {
    fun get(key: String): String? = try {
        val clazz = Class.forName("android.os.SystemProperties")
        clazz.getMethod("get", String::class.java).invoke(null, key) as? String
    } catch (_: Throwable) {
        null
    }
}

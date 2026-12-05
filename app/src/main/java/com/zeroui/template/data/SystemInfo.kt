package com.zeroui.template.data

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import com.zeroui.template.R
import java.io.File
import java.util.concurrent.TimeUnit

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

/** Basic hardware / platform facts. */
object DeviceSectionProvider : SystemInfoProvider {
    override fun load(context: Context): SystemInfoSection {
        val am = context.getSystemService(ActivityManager::class.java)
        val mem = ActivityManager.MemoryInfo().also { am?.getMemoryInfo(it) }
        val storage = StatFs(Environment.getDataDirectory().path)
        val totalStorage = storage.totalBytes / (1024L * 1024L)
        val freeStorage = storage.availableBytes / (1024L * 1024L)
        val metrics = context.resources.displayMetrics
        return SystemInfoSection(
            key = "device",
            title = context.getString(R.string.info_section_device),
            rows = listOf(
                InfoRow(context.getString(R.string.info_model), "${Build.MANUFACTURER} ${Build.MODEL}"),
                InfoRow(
                    context.getString(R.string.info_android),
                    "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                ),
                InfoRow(context.getString(R.string.info_patch), Build.VERSION.SECURITY_PATCH ?: "—"),
                InfoRow(context.getString(R.string.info_abi), Build.SUPPORTED_ABIS.joinToString()),
                InfoRow(
                    context.getString(R.string.info_cpu),
                    "${Runtime.getRuntime().availableProcessors()} × ${Build.HARDWARE}",
                ),
                InfoRow(
                    context.getString(R.string.info_memory),
                    "${mem.totalMem / (1024L * 1024L)} MB",
                ),
                InfoRow(
                    context.getString(R.string.info_storage),
                    "${freeStorage} / ${totalStorage} MB",
                ),
                InfoRow(context.getString(R.string.info_kernel), System.getProperty("os.version") ?: "—"),
                InfoRow(context.getString(R.string.info_dpi), "${metrics.densityDpi} dpi"),
            ),
        )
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
            val finished = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
            if (!finished) {
                process.destroyForcibly()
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

/** Root environment section: su presence + manager app. */
object RootSectionProvider : SystemInfoProvider {
    override fun load(context: Context): SystemInfoSection {
        val pm = context.packageManager
        val suPaths = findSuPaths(SuSearchPaths) { path -> File(path).exists() }
        var managerName: String? = null
        var managerVersion: String? = null
        for ((pkg, name) in RootManagers) {
            val info = runCatching { pm.getPackageInfo(pkg, 0) }.getOrNull() ?: continue
            managerName = name
            managerVersion = info.versionName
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
                    managerVersion = RootShell.exec("ksud -V")?.trim()?.ifEmpty { null }
                }
            }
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
                    context.getString(R.string.info_su_path),
                    suPaths.joinToString().ifEmpty { "—" },
                ),
                InfoRow(
                    context.getString(R.string.info_root_manager),
                    managerName?.let { n ->
                        managerVersion?.let { v -> "$n v$v" } ?: n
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

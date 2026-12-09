package com.zeroui.template.feature.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zeroui.kit.components.Badge
import com.zeroui.kit.components.ButtonVariant
import com.zeroui.kit.components.Card
import com.zeroui.kit.components.SectionTitle
import com.zeroui.kit.components.TextButton
import com.zeroui.kit.components.TextField
import com.zeroui.template.R
import com.zeroui.template.data.AppLog
import com.zeroui.template.data.CrashStats
import com.zeroui.template.data.OpLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Developer log page: crash statistics with the last operation trail, repro
 * recording (start → reproduce → stop → export), the live runtime log with
 * level rendering, and a configurable export directory.
 */
@Composable
fun LogViewerPage(pad: PaddingValues) {
    val context = LocalContext.current
    val controller = LocalAppController.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var filter by remember { mutableStateOf(AppLog.Level.entries.toSet()) }
    var status by remember { mutableStateOf<String?>(null) }
    var reproActive by remember { mutableStateOf(OpLog.reproActive) }
    var exportDirText by remember { mutableStateOf(controller.settings.logExportDir) }

    // SAF tree picker: lets the user pick any visible folder (Downloads, Drive,
    // a USB mount) for exports and keeps the persistable permission across runs.
    val safPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
        exportDirText = uri.toString()
        controller.setLogExportDir(uri.toString())
        status = uri.toString()
    }

    val logs by AppLog.flow.collectAsState()
    val crash by produceState(initialValue = null as CrashStats.Summary?, context) {
        value = withContext(Dispatchers.IO) { CrashStats.summary(context) }
    }
    // Full crash report for the scrollable detail box (head alone hides the
    // interesting frames far too often).
    val crashBody by produceState(initialValue = "", crash?.lastFile) {
        value = withContext(Dispatchers.IO) {
            val file = crash?.lastFile ?: return@withContext ""
            runCatching { file.readText() }.getOrDefault("")
        }
    }

    val timeFormat = remember { SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US) }
    val statusText = status
    val defaultDirHint = stringResource(R.string.log_export_dir_sub)
    val logFailed = stringResource(R.string.log_failed)

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = pad) {
        item { Spacer(Modifier.height(8.dp)) }

        item { SectionTitle(stringResource(R.string.log_crash_stats)) }
        item {
            Card(modifier = Modifier.padding(horizontal = 12.dp), contentPadding = PaddingValues(0.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.log_crash_count),
                            fontSize = 15.sp,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.width(8.dp))
                        Badge(text = "${crash?.count ?: 0}", accent = (crash?.count ?: 0) > 0)
                        Spacer(Modifier.weight(1f))
                        if ((crash?.count ?: 0) > 0) {
                            TextButton(
                                text = stringResource(R.string.log_clear),
                                onClick = {
                                    scope.launch(Dispatchers.IO) {
                                        CrashStats.clear(context)
                                        OpLog.clear()
                                        AppLog.clear()
                                    }
                                },
                            )
                        }
                    }
                    val summary = crash
                    if (summary?.lastFile == null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.log_no_crash),
                            fontSize = 13.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    } else {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.log_last_crash) + " · " +
                                timeFormat.format(Date(summary.lastTime)),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFFE53935),
                        )
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MiuixTheme.colorScheme.surface.copy(alpha = 0.55f)),
                        ) {
                            Text(
                                text = crashBody.ifEmpty { summary.lastHead.orEmpty() }
                                    .let { if (it.length > 16000) it.take(16000) + "\n…" else it },
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(10.dp),
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        TextButton(
                            text = stringResource(R.string.log_export),
                            onClick = {
                                scope.launch(Dispatchers.IO) {
                                    val file = summary.lastFile
                                    val result = AppLog.exportToConfigured(
                                        context,
                                        controller.settings.logExportDir,
                                        file?.name ?: "crash.txt",
                                        file?.readText().orEmpty(),
                                    )
                                    status = result ?: logFailed
                                }
                            },
                        )
                    }
                }
            }
        }

        item { SectionTitle(stringResource(R.string.log_repro)) }
        item {
            Card(modifier = Modifier.padding(horizontal = 12.dp), contentPadding = PaddingValues(0.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.log_repro_hint),
                            fontSize = 13.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.weight(1f),
                        )
                        if (reproActive) {
                            Spacer(Modifier.width(8.dp))
                            Badge(text = stringResource(R.string.log_repro_active), accent = true)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!reproActive) {
                            TextButton(
                                text = stringResource(R.string.log_repro_start),
                                variant = ButtonVariant.Primary,
                                onClick = {
                                    scope.launch(Dispatchers.IO) { OpLog.startRepro(context) }
                                    reproActive = true
                                    status = null
                                },
                            )
                        } else {
                            TextButton(
                                text = stringResource(R.string.log_repro_stop),
                                variant = ButtonVariant.Primary,
                                onClick = {
                                    scope.launch {
                                        val file = withContext(Dispatchers.IO) { OpLog.stopRepro() }
                                        reproActive = OpLog.reproActive
                                        status = file?.absolutePath
                                            ?: logFailed
                                    }
                                },
                            )
                        }
                        TextButton(
                            text = stringResource(R.string.log_export),
                            onClick = {
                                scope.launch(Dispatchers.IO) {
                                    val result = AppLog.exportToConfigured(
                                        context,
                                        controller.settings.logExportDir,
                                        AppLog.exportFileName(),
                                        AppLog.exportText(),
                                    )
                                    status = result ?: logFailed
                                }
                            },
                        )
                    }
                }
            }
        }

        item { SectionTitle(stringResource(R.string.log_export_dir)) }
        item {
            Card(modifier = Modifier.padding(horizontal = 12.dp), contentPadding = PaddingValues(0.dp)) {
                Column(Modifier.padding(bottom = 12.dp)) {
                    TextField(
                        value = exportDirText,
                        onValueChange = { exportDirText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        label = defaultDirHint,
                        useLabelAsPlaceholder = true,
                        singleLine = true,
                    )
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            text = stringResource(R.string.log_export_pick_dir),
                            onClick = { safPicker.launch(null) },
                        )
                        TextButton(
                            text = stringResource(R.string.log_save),
                            onClick = {
                                controller.setLogExportDir(exportDirText.trim())
                                status = exportDirText.trim().ifEmpty { defaultDirHint }
                            },
                        )
                        Text(
                            text = statusText ?: "",
                            fontSize = 12.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 2,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        item { SectionTitle(stringResource(R.string.log_runtime)) }
        item {
            Card(modifier = Modifier.padding(horizontal = 12.dp), contentPadding = PaddingValues(0.dp)) {
                Column(Modifier.padding(16.dp)) {
                    val all = AppLog.Level.entries.toSet()
                    val options = listOf(
                        stringResource(R.string.log_all) to all,
                        "D" to setOf(AppLog.Level.DEBUG),
                        "I" to setOf(AppLog.Level.INFO),
                        "W" to setOf(AppLog.Level.WARN),
                        "E" to setOf(AppLog.Level.ERROR),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        options.forEach { (label, levels) ->
                            val selected = levels == filter
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) {
                                    MiuixTheme.colorScheme.primary
                                } else {
                                    MiuixTheme.colorScheme.onSurfaceVariantSummary
                                },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (selected) {
                                            MiuixTheme.colorScheme.primary.copy(alpha = 0.12f)
                                        } else {
                                            Color.Transparent
                                        },
                                    )
                                    .clickable { filter = levels }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(
                            text = stringResource(R.string.log_clear),
                            onClick = { AppLog.clear() },
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "${logs.size} / 1000",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.7f),
                        modifier = Modifier.align(Alignment.End),
                    )
                    Spacer(Modifier.height(4.dp))
                    val visible = logs.filter { it.level in filter }.asReversed()
                    if (visible.isEmpty()) {
                        Text(
                            text = stringResource(R.string.log_empty),
                            fontSize = 13.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    } else {
                        // Fixed-height window with its own scroll: the page
                        // must NOT stretch with the log, the window scrolls
                        // up/down inside the card.
                        Box(Modifier.fillMaxWidth().height(340.dp)) {
                            LazyColumn(Modifier.fillMaxSize()) {
                                items(visible.size) { index -> LogRow(visible[index], timeFormat) }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(32.dp)) }
    }
}

@Composable
private fun LogRow(entry: AppLog.Entry, format: SimpleDateFormat) {
    val levelColor = when (entry.level) {
        AppLog.Level.DEBUG -> MiuixTheme.colorScheme.onSurfaceVariantSummary
        AppLog.Level.INFO -> Color(0xFF1976D2)
        AppLog.Level.WARN -> Color(0xFFFFA000)
        AppLog.Level.ERROR -> Color(0xFFE53935)
    }
    SelectionContainer {
        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = format.format(Date(entry.time)),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.7f),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = entry.level.label,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = levelColor,
                    modifier = Modifier.width(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = entry.tag,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                text = entry.message,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = MiuixTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth(),
            )
            val meta = listOfNotNull(
                entry.thread.takeIf { it.isNotBlank() },
                entry.where?.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            if (meta.isNotEmpty()) {
                Text(
                    text = meta,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.55f),
                    maxLines = 1,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

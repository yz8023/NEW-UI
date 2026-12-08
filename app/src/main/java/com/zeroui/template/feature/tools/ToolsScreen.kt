package com.zeroui.template.feature.tools

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zeroui.kit.components.ArrowPreference
import com.zeroui.kit.components.DropdownPreference
import com.zeroui.kit.components.ListCard
import com.zeroui.kit.components.PreferenceIcon
import com.zeroui.kit.components.SectionTitle
import com.zeroui.kit.components.SettingIcons
import com.zeroui.kit.components.SwitchPreference
import com.zeroui.kit.components.Text
import com.zeroui.kit.components.ZeroPageFrame
import com.zeroui.kit.theme.KitVersion
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.zeroui.template.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private val CardModifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)

/** Recursive size of a directory in MiB (one decimal). */
private suspend fun dirSizeMib(dir: File): Double = withContext(Dispatchers.IO) {
    val bytes = dir.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
    (bytes / (1024.0 * 1024.0) * 10).let { (it.toInt()).toDouble() } / 10
}

/** Compact overview tile used by the sample settings tab. */
@Composable
private fun StatTile(modifier: Modifier, value: String, label: String) {
    ListCard(modifier.heightIn(min = 76.dp)) {
        Column(
            modifier = Modifier.fillMaxSize().padding(vertical = 4.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MiuixTheme.colorScheme.primary,
                maxLines = 1,
            )
            Text(
                text = label,
                fontSize = 11.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
            )
        }
    }
}

/** Sample tab for app-specific settings. */
@Composable
fun ToolsScreen(bottomPadding: Dp) {
    val context = LocalContext.current
    var enabled by rememberSaveable { mutableStateOf(true) }
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var cacheCleared by remember { mutableStateOf(false) }

    val cacheMib by produceState(0.0, cacheCleared) {
        value = runCatching { dirSizeMib(context.cacheDir) }.getOrDefault(0.0)
    }
    val appVersion = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
        }.getOrDefault("")
    }
    val modeLabel = stringResource(
        if (mode == 0) R.string.tools_mode_standard else R.string.tools_mode_fast
    )
    val stateLabel = stringResource(if (enabled) R.string.tools_on else R.string.tools_off)
    val clearedMsg = stringResource(R.string.tools_cache_cleared)

    ZeroPageFrame(
        title = stringResource(R.string.tab_settings),
        bottomInset = bottomPadding,
    ) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = padding) {
            item { SectionTitle(stringResource(R.string.tools_section_overview)) }
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatTile(Modifier.weight(1f), stateLabel, stringResource(R.string.tools_stat_state))
                    StatTile(Modifier.weight(1f), modeLabel, stringResource(R.string.tools_stat_mode))
                    StatTile(Modifier.weight(1f), if (cacheMib > 0) "$cacheMib MB" else "0 MB", stringResource(R.string.tools_stat_cache))
                }
            }

            item { SectionTitle(stringResource(R.string.tools_section_general)) }
            item {
                ListCard(CardModifier) {
                    SwitchPreference(
                        title = stringResource(R.string.tools_enable),
                        summary = stringResource(R.string.tools_enable_sub),
                        startAction = { PreferenceIcon(SettingIcons.tune) },
                        checked = enabled,
                        onCheckedChange = { enabled = it },
                    )
                    DropdownPreference(
                        title = stringResource(R.string.tools_mode),
                        summary = stringResource(R.string.tools_mode_sub),
                        startAction = { PreferenceIcon(SettingIcons.layers) },
                        items = listOf(
                            stringResource(R.string.tools_mode_standard),
                            stringResource(R.string.tools_mode_fast),
                        ),
                        selectedIndex = mode,
                        onSelectedIndexChange = { mode = it },
                    )
                }
            }

            item { SectionTitle(stringResource(R.string.tools_section_data)) }
            item {
                ListCard(CardModifier) {
                    ArrowPreference(
                        title = stringResource(R.string.tools_cache_clear),
                        summary = stringResource(R.string.tools_cache_sub),
                        startAction = { PreferenceIcon(SettingIcons.reset) },
                        onClick = {
                            cacheCleared = !cacheCleared
                            Thread {
                                runCatching { context.cacheDir.deleteRecursively() }
                                android.os.Handler(context.mainLooper).post {
                                    Toast.makeText(context, clearedMsg, Toast.LENGTH_SHORT).show()
                                }
                            }.start()
                        },
                    )
                }
            }

            item { SectionTitle(stringResource(R.string.tools_section_about)) }
            item {
                ListCard(CardModifier) {
                    ArrowPreference(
                        title = stringResource(R.string.tools_app_version),
                        summary = appVersion,
                        startAction = { PreferenceIcon(SettingIcons.about) },
                        onClick = {},
                    )
                    ArrowPreference(
                        title = stringResource(R.string.tools_engine_version),
                        summary = "Kit ${KitVersion.VERSION}",
                        startAction = { PreferenceIcon(SettingIcons.monet) },
                        onClick = {},
                    )
                }
            }
        }
    }
}

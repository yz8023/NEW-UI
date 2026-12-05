package com.zeroui.template.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zeroui.kit.components.ListCard
import com.zeroui.kit.components.ListRow
import com.zeroui.template.R
import com.zeroui.template.data.InfoStatus
import com.zeroui.template.data.SystemInfoRegistry
import com.zeroui.template.feature.settings.LocalAppController
import com.zeroui.template.feature.settings.observe
import com.zeroui.template.data.SystemInfoSection
import com.zeroui.kit.theme.ZeroTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Home card that renders every section registered in [SystemInfoRegistry]
 * (device facts, security posture, root environment, Xposed/LSPosed state,
 * …). Providers run off the main thread; the card is purely presentational,
 * so new template sections appear here without any UI change.
 */
@Composable
internal fun SystemInfoCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    // Which groups show is a template decision (homeInfoSections CSV); the
    // registry stays the extension point, this list is the per-project filter.
    val enabled = LocalAppController.current.observe { it.homeInfoSections }
        .split(',')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toSet()
    val sections by produceState(
        initialValue = emptyList<SystemInfoSection>(),
        context,
        enabled,
    ) {
        value = withContext(Dispatchers.IO) {
            SystemInfoRegistry.providers.mapNotNull { provider ->
                runCatching { provider.load(context) }.getOrNull()
            }.filter { it.key in enabled }
        }
    }
    ListCard(modifier = modifier) {
        if (sections.isEmpty()) {
            ListRow(title = stringResource(R.string.info_loading))
        }
        sections.forEach { section ->
            Text(
                text = section.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                color = ZeroTheme.colors.contentMuted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            )
            section.rows.forEach { row ->
                ListRow(
                    title = row.label,
                    summary = row.value,
                    endActions = { row.status?.let { StatusDot(it) } },
                )
            }
        }
    }
}

@Composable
private fun StatusDot(status: InfoStatus) {
    val color = when (status) {
        InfoStatus.Positive -> Color(0xFF27AE60)
        InfoStatus.Warn -> Color(0xFFFFA000)
        InfoStatus.Negative -> ZeroTheme.colors.contentMuted
    }
    Box(
        modifier = Modifier
            .size(8.dp)
            .background(color = color, shape = CircleShape),
    )
}

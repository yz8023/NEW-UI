package com.zeroui.template.feature.main

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.zeroui.kit.components.ConfirmDialog
import com.zeroui.kit.components.Icon
import com.zeroui.kit.glass.LiquidBottomTab
import com.zeroui.kit.glass.LiquidDockFab
import com.zeroui.kit.glass.LiquidOrbitFab
import com.zeroui.kit.glass.LiquidBottomTabs
import com.zeroui.kit.glass.LocalLiquidBottomTabActive
import com.zeroui.kit.glass.LocalLiquidIntensity
import com.zeroui.kit.glass.LocalCardGlass
import com.zeroui.kit.glass.LocalBottomBarBlur
import com.zeroui.kit.glass.LocalPageBackground
import com.zeroui.kit.glass.LocalShellBackground
import com.zeroui.kit.glass.frostedGlass
import com.zeroui.kit.glass.isLiquidGlassSupported
import com.zeroui.kit.glass.liquidSource
import com.zeroui.kit.glass.plus
import com.zeroui.kit.glass.rememberChromeBackdrop
import com.zeroui.kit.glass.rememberLiquidBackdrop
import com.zeroui.kit.glass.rememberSquircleShape
import com.zeroui.kit.motion.LocalReducedMotion
import com.zeroui.kit.theme.GlassMode
import com.zeroui.kit.theme.LocalGlassMode
import com.zeroui.kit.theme.isMaterial
import com.zeroui.template.BuildConfig
import com.zeroui.template.R
import com.zeroui.template.data.AvailableUpdate
import com.zeroui.template.data.GithubReleaseChecker
import com.zeroui.template.data.UpdateResult
import com.zeroui.template.feature.gallery.GalleryScreen
import com.zeroui.template.feature.home.HomeScreen
import com.zeroui.template.feature.home.rememberPageBackground
import com.zeroui.template.feature.settings.AppRepository
import com.zeroui.template.feature.settings.BackgroundScope
import com.zeroui.template.feature.settings.LocalAppController
import com.zeroui.template.feature.settings.LocalAppearanceExtras
import com.zeroui.template.feature.settings.NavLabelMode
import com.zeroui.template.feature.settings.observe
import com.zeroui.template.feature.settings.WideNav
import com.zeroui.template.feature.tools.ToolsScreen
import com.zeroui.template.feature.update.UpdateDialog
import com.zeroui.template.feature.update.openDownload
import com.zeroui.template.navigation.AppRoute
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Badge
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.FloatingToolbarDefaults
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarDefaults
import top.yukonga.miuix.kmp.basic.NavigationBarDisplayMode
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailItem
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.nav.core.LocalNavTransitionScope
import top.yukonga.miuix.kmp.nav.transition.NavTransitionScope
import com.zeroui.kit.glass.blurSource
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.springAnimateToPage
import androidx.compose.material3.Badge as MaterialBadge
import androidx.compose.material3.BadgedBox as MaterialBadgedBox
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.Icon as MaterialIcon
import androidx.compose.material3.MaterialTheme as Material
import androidx.compose.material3.NavigationBar as MaterialNavigationBar
import androidx.compose.material3.NavigationBarItem as MaterialNavigationBarItem
import androidx.compose.material3.NavigationRail as MaterialNavigationRail
import androidx.compose.material3.NavigationRailItem as MaterialNavigationRailItem
import androidx.compose.material3.Text as MaterialText

private val NavBottomPadding = 96.dp
private val UpdateDot: @Composable () -> Unit = { Badge() }
private val DockedNavBottomPadding = NavigationBarDefaults.ItemHeight
private val MaterialNavBottomPadding = 80.dp
private val RailMinWidth = 600.dp
private val BottomProgressiveBlurHeight = 150.dp
private val NavGlassWidth = 236.dp
private val NavGlassHeight = 56.dp
private val LiquidNavBottomGap = 28.dp
private const val AutoCheckIntervalMs = 6 * 60 * 60 * 1000L
private const val NavRetreatSpan = 0.6f

/** Navigation bar placement, used to pick the retreat direction. */
private enum class NavEdge { Bottom, Start }

/**
 * Moves a navigation bar off its edge and fades it as this page gets covered.
 *
 * @param extraDistance Gap between the bar and the screen edge, added to the travel distance.
 */
private fun Modifier.retreatWhenCovered(
    transition: NavTransitionScope,
    edge: NavEdge,
    reduced: Boolean,
    extraDistance: Dp = 0.dp,
): Modifier = graphicsLayer {
    val covered = (transition.relativeDepth / NavRetreatSpan).coerceIn(0f, 1f)
    val eased = covered * covered * (3f - 2f * covered)
    alpha = 1f - eased
    if (!reduced) {
        when (edge) {
            NavEdge.Bottom -> translationY = eased * (size.height + extraDistance.toPx())
            NavEdge.Start -> {
                val direction = if (transition.layoutDirection == LayoutDirection.Rtl) 1f else -1f
                translationX = direction * eased * size.width
            }
        }
    }
}

/**
 * Main frame: tab pager with a docked bar, floating bar, Liquid Glass bar or side rail.
 *
 * @param isActive True while this page is the top of the navigation stack.
 */
@Composable
fun MainScreen(
    isActive: Boolean,
    onNavigate: (AppRoute) -> Unit,
) {
    val context = LocalContext.current
    val controller = LocalAppController.current
    val visibleTabs = controller.observe { it.navLayout().order }
    val pagerState = rememberPagerState(
        initialPage = visibleTabs.indexOf(MainTab.Home).coerceAtLeast(0),
        pageCount = { visibleTabs.size },
    )
    val pagerScope = rememberCoroutineScope()
    val tab = visibleTabs.getOrElse(pagerState.targetPage) { MainTab.Home }

    var activeTab by rememberSaveable { mutableStateOf(MainTab.Home) }
    val visibleTabsState = rememberUpdatedState(visibleTabs)
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            visibleTabsState.value.getOrNull(page)?.let { activeTab = it }
        }
    }
    LaunchedEffect(visibleTabs) {
        val index = visibleTabs.indexOf(activeTab).let { if (it >= 0) it else 0 }
        if (index != pagerState.currentPage) pagerState.scrollToPage(index)
    }
    var neighborsReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        neighborsReady = true
    }
    val goToTab: (Int) -> Unit = { index ->
        if (index != pagerState.targetPage) pagerScope.launch { pagerState.springAnimateToPage(index) }
    }

    var showExit by remember { mutableStateOf(false) }
    var availableUpdate by remember { mutableStateOf<AvailableUpdate?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val settings = controller.settings
        if (!settings.autoCheckUpdate) return@LaunchedEffect
        val now = System.currentTimeMillis()
        if (now - settings.lastUpdateCheck < AutoCheckIntervalMs) return@LaunchedEffect
        when (val result = GithubReleaseChecker(AppRepository).check(BuildConfig.VERSION_NAME)) {
            is UpdateResult.Available -> {
                availableUpdate = result.update
                showUpdateDialog = true
                controller.setLastUpdateCheck(now)
            }
            UpdateResult.UpToDate -> {
                availableUpdate = null
                controller.setLastUpdateCheck(now)
            }
            UpdateResult.Failed -> Unit
        }
    }

    val glassMode = LocalGlassMode.current
    val liquid = glassMode == GlassMode.Liquid && isLiquidGlassSupported()
    val docked = glassMode == GlassMode.Off
    // Liquid draws its own glass over the sampled backdrop; without one (device
    // without liquid support) fall back to the chrome backdrop so the bars still
    // float transparently over the wallpaper instead of dropping to opaque.
    val liquidBackdrop = rememberLiquidBackdrop()
    // Chrome backdrop = base + page wallpaper + content: keeps the dock and
    // top bar transparent over a wallpaper instead of opaque white sheets.
    val backdrop = rememberChromeBackdrop()
    val bottomBlur = LocalBottomBarBlur.current
    val intensity = LocalLiquidIntensity.current
    val selectedTabProvider = remember(pagerState) { { pagerState.targetPage } }
    val navShape = rememberSquircleShape(FloatingToolbarDefaults.CornerRadius)

    BackHandler(enabled = isActive) {
        if (tab != MainTab.Home) goToTab(visibleTabs.indexOf(MainTab.Home)) else showExit = true
    }

    val material = isMaterial()
    val background = if (material) Material.colorScheme.surfaceContainer else MiuixTheme.colorScheme.background

    val tabs: @Composable (bottomPadding: Dp) -> Unit = { padding ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = if (neighborsReady) 1 else 0,
            flingBehavior = PagerDefaults.flingBehavior(
                state = pagerState,
                snapAnimationSpec = PagerNavigationSpringSpec,
            ),
            key = { visibleTabs.getOrNull(it)?.name ?: "page-$it" },
        ) { index ->
            when (visibleTabs.getOrNull(index)) {
                MainTab.Home -> HomeScreen(
                    bottomPadding = padding,
                    hasUpdate = availableUpdate != null,
                    onUpdateClick = { if (availableUpdate != null) showUpdateDialog = true },
                    onNavigate = onNavigate,
                )
                MainTab.Components -> GalleryScreen(bottomInset = padding, onNavigate = onNavigate)
                MainTab.Settings -> ToolsScreen(bottomPadding = padding)
                null -> Unit
            }
        }
    }

    val tabBadge: (MainTab) -> (@Composable () -> Unit)? = { entry ->
        if (entry == MainTab.Home && availableUpdate != null) UpdateDot else null
    }
    val navLabels = LocalAppearanceExtras.current.navLabels
    val railAllowed = LocalAppearanceExtras.current.wideNav == WideNav.Rail

    val floatingBar: @Composable () -> Unit = {
        FloatingNavigationBar(
            color = if (backdrop != null) Color.Transparent else MiuixTheme.colorScheme.surfaceContainer,
            modifier = Modifier.frostedGlass(
                backdrop = backdrop.takeIf { bottomBlur },
                shape = navShape,
                tint = MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.6f),
                gradient = if (bottomBlur) ProgressiveBlur.Bottom else null,
            ),
        ) {
            visibleTabs.forEach { entry ->
                FloatingNavigationBarItem(
                    selected = tab == entry,
                    onClick = { goToTab(visibleTabs.indexOf(entry)) },
                    icon = mainTabIcon(entry),
                    label = stringResource(entry.labelRes),
                    badge = tabBadge(entry),
                )
            }
        }
    }
    val dockedItems: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
        visibleTabs.forEach { entry ->
            NavigationBarItem(
                selected = tab == entry,
                onClick = { goToTab(visibleTabs.indexOf(entry)) },
                icon = mainTabIcon(entry),
                label = stringResource(entry.labelRes),
                badge = tabBadge(entry),
            )
        }
    }
    val dockedMode = when (navLabels) {
        NavLabelMode.IconAndText -> NavigationBarDisplayMode.IconAndText
        NavLabelMode.SelectedOnly -> NavigationBarDisplayMode.IconWithSelectedLabel
        NavLabelMode.IconOnly -> NavigationBarDisplayMode.IconOnly
    }
    val dockedBar: @Composable () -> Unit = {
        if (backdrop != null) {
            // Wallpaper / content shows through the bar, softened by frost.
            NavigationBar(
                color = Color.Transparent,
                mode = dockedMode,
                modifier = Modifier.frostedGlass(
                    backdrop = backdrop.takeIf { bottomBlur },
                    shape = RectangleShape,
                    tint = MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f),
                    gradient = if (bottomBlur) ProgressiveBlur.Bottom else null,
                ),
            ) { dockedItems() }
        } else {
            NavigationBar(mode = dockedMode) { dockedItems() }
        }
    }
    val rail: @Composable () -> Unit = {
        NavigationRail {
            visibleTabs.forEach { entry ->
                NavigationRailItem(
                    selected = tab == entry,
                    onClick = { goToTab(visibleTabs.indexOf(entry)) },
                    icon = mainTabIcon(entry),
                    label = stringResource(entry.labelRes),
                    badge = tabBadge(entry),
                )
            }
        }
    }
    val materialIcon: @Composable (MainTab) -> Unit = { entry ->
        MaterialBadgedBox(
            badge = { if (entry == MainTab.Home && availableUpdate != null) MaterialBadge() },
        ) {
            MaterialIcon(imageVector = mainTabIcon(entry), contentDescription = null)
        }
    }
    val materialBar: @Composable () -> Unit = {
        // Over a wallpaper the Material bar floats like every other style:
        // transparent with frost, never an opaque sheet hiding the image.
        MaterialNavigationBar(
            containerColor = if (backdrop != null) Color.Transparent else Material.colorScheme.surfaceContainer,
            modifier = Modifier.frostedGlass(
                backdrop = backdrop.takeIf { bottomBlur },
                shape = RectangleShape,
                tint = Material.colorScheme.surfaceContainer.copy(alpha = 0.55f),
                gradient = if (bottomBlur) ProgressiveBlur.Bottom else null,
            ),
        ) {
            visibleTabs.forEach { entry ->
                MaterialNavigationBarItem(
                    selected = tab == entry,
                    onClick = { goToTab(visibleTabs.indexOf(entry)) },
                    icon = { materialIcon(entry) },
                    label = if (navLabels == NavLabelMode.IconOnly) {
                        null
                    } else {
                        { MaterialText(stringResource(entry.labelRes)) }
                    },
                    alwaysShowLabel = navLabels == NavLabelMode.IconAndText,
                )
            }
        }
    }
    val materialRail: @Composable () -> Unit = {
        MaterialNavigationRail {
            visibleTabs.forEach { entry ->
                MaterialNavigationRailItem(
                    selected = tab == entry,
                    onClick = { goToTab(visibleTabs.indexOf(entry)) },
                    icon = { materialIcon(entry) },
                    label = { MaterialText(stringResource(entry.labelRes)) },
                )
            }
        }
    }

    val navTransition = LocalNavTransitionScope.current
    val reducedMotion = LocalReducedMotion.current
    val bottomRetreat = Modifier.retreatWhenCovered(navTransition, NavEdge.Bottom, reducedMotion)

    val pageBackground = rememberPageBackground()
        ?.takeIf { LocalAppearanceExtras.current.bgScope == BackgroundScope.All }
    CompositionLocalProvider(
        LocalPageBackground provides pageBackground,
        LocalShellBackground provides (pageBackground != null),
    ) {
        val shellGlass = LocalCardGlass.current
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(if (shellGlass != null) Color.Transparent else background),
        ) {
            when {
                maxWidth >= RailMinWidth && railAllowed -> Row(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.retreatWhenCovered(navTransition, NavEdge.Start, reducedMotion)) {
                        if (material) materialRail() else rail()
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) { tabs(0.dp) }
                }
                material -> Box(modifier = Modifier.fillMaxSize()) {
                    tabs(MaterialNavBottomPadding)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .then(bottomRetreat),
                    ) {
                        if (LocalAppearanceExtras.current.dockFab &&
                            !LocalAppearanceExtras.current.dockFabOrbit
                        ) {
                            // Floating-button dock: works for the Material
                            // style too (frosted ball over the wallpaper,
                            // plain glass otherwise).
                            var fabExpanded by rememberSaveable { mutableStateOf(false) }
                            LiquidDockFab(
                                expanded = fabExpanded,
                                onExpandedChange = { fabExpanded = it },
                                blur = backdrop.takeIf { bottomBlur },
                                ballIcon = mainTabIcon(tab),
                                intensity = intensity,
                                dock = { materialBar() },
                            )
                            LaunchedEffect(tab) { if (fabExpanded) fabExpanded = false }
                        } else if (LocalAppearanceExtras.current.dockFab &&
                            backdrop != null
                        ) {
                            var orbitExpanded by rememberSaveable { mutableStateOf(false) }
                            LiquidOrbitFab(
                                expanded = orbitExpanded,
                                onExpandedChange = { orbitExpanded = it },
                                blur = backdrop.takeIf { bottomBlur },
                                icons = visibleTabs.map { mainTabIcon(it) },
                                labels = visibleTabs.map { stringResource(it.labelRes) },
                                selectedIndex = selectedTabProvider,
                                onSelect = { goToTab(it) },
                                intensity = intensity,
                                modifier = Modifier.matchParentSize(),
                            )
                        } else {
                            materialBar()
                        }
                    }
                }
                liquid && liquidBackdrop != null -> Box(modifier = Modifier.fillMaxSize()) {
                    // Content feeds BOTH sampling layers: liquid (dock/cards)
                    // and the chrome blur (the progressive bottom band).
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .liquidSource(liquidBackdrop)
                            .blurSource(backdrop),
                    ) { tabs(NavBottomPadding) }
                    if (bottomBlur && backdrop != null) {
                        // The same progressive blur the top bar gets, mirrored
                        // at the bottom edge behind the dock.
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(BottomProgressiveBlurHeight)
                                .frostedGlass(
                                    backdrop = backdrop,
                                    shape = RectangleShape,
                                    tint = Color.Transparent,
                                    gradient = ProgressiveBlur.Bottom,
                                ),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = LiquidNavBottomGap)
                            .retreatWhenCovered(navTransition, NavEdge.Bottom, reducedMotion, LiquidNavBottomGap),
                    ) {
                        val dockBackdrop = LocalCardGlass.current?.liquid?.plus(liquidBackdrop)
                            ?: liquidBackdrop
                        if (LocalAppearanceExtras.current.dockFab &&
                            !LocalAppearanceExtras.current.dockFabOrbit
                        ) {
                            // Floating-button dock style: the bar collapses
                            // into a draggable glass ball; tap/long-press
                            // expands it back into the full dock.
                            var fabExpanded by rememberSaveable { mutableStateOf(false) }
                            LiquidDockFab(
                                expanded = fabExpanded,
                                onExpandedChange = { fabExpanded = it },
                                liquid = dockBackdrop,
                                ballIcon = mainTabIcon(tab),
                                ballSize = NavGlassHeight,
                                intensity = intensity,
                                modifier = Modifier.fillMaxWidth(),
                                dock = {
                                    LiquidBottomTabs(
                                        selectedTabIndex = selectedTabProvider,
                                        onTabSelected = { index ->
                                            goToTab(index)
                                            fabExpanded = false
                                        },
                                        backdrop = dockBackdrop,
                                        tabsCount = visibleTabs.size,
                                        modifier = Modifier.width(NavGlassWidth),
                                        barHeight = NavGlassHeight,
                                        intensity = intensity,
                                    ) {
                                        val iconColor = MiuixTheme.colorScheme.onSurfaceContainer
                                        visibleTabs.forEach { entry ->
                                            LiquidBottomTab(onClick = { goToTab(visibleTabs.indexOf(entry)) }) {
                                                val active = LocalLiquidBottomTabActive.current
                                                Icon(
                                                    imageVector = mainTabIcon(entry),
                                                    contentDescription = stringResource(entry.labelRes),
                                                    tint = if (active) iconColor else iconColor.copy(alpha = 0.4f),
                                                    modifier = Modifier.size(28.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            )
                        } else if (LocalAppearanceExtras.current.dockFab) {
                            // Fullscreen orbit ball (liquid material).
                            var orbitExpanded by rememberSaveable { mutableStateOf(false) }
                            LiquidOrbitFab(
                                expanded = orbitExpanded,
                                onExpandedChange = { orbitExpanded = it },
                                liquid = dockBackdrop,
                                icons = visibleTabs.map { mainTabIcon(it) },
                                labels = visibleTabs.map { stringResource(it.labelRes) },
                                selectedIndex = selectedTabProvider,
                                onSelect = { goToTab(it) },
                                ballSize = NavGlassHeight,
                                intensity = intensity,
                                modifier = Modifier.matchParentSize(),
                            )
                        } else {
                            LiquidBottomTabs(
                                selectedTabIndex = selectedTabProvider,
                                onTabSelected = goToTab,
                                backdrop = dockBackdrop,
                                tabsCount = visibleTabs.size,
                                modifier = Modifier.width(NavGlassWidth),
                                barHeight = NavGlassHeight,
                                intensity = intensity,
                            ) {
                                val iconColor = MiuixTheme.colorScheme.onSurfaceContainer
                                visibleTabs.forEach { entry ->
                                    LiquidBottomTab(onClick = { goToTab(visibleTabs.indexOf(entry)) }) {
                                        val active = LocalLiquidBottomTabActive.current
                                        Icon(
                                            imageVector = mainTabIcon(entry),
                                            contentDescription = stringResource(entry.labelRes),
                                            tint = if (active) iconColor else iconColor.copy(alpha = 0.4f),
                                            modifier = Modifier.size(28.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                else -> Box(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (backdrop != null) Modifier.blurSource(backdrop) else Modifier),
                    ) {
                        tabs(if (docked) DockedNavBottomPadding else NavBottomPadding)
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .then(bottomRetreat),
                    ) {
                        if (LocalAppearanceExtras.current.dockFab &&
                            !LocalAppearanceExtras.current.dockFabOrbit
                        ) {
                            // Floating-button dock: NOT liquid-only. The same
                            // switch works for every glass theme — the ball
                            // wears the active theme's material, expanding
                            // shows this theme's own bar.
                            var fabExpanded by rememberSaveable { mutableStateOf(false) }
                            LiquidDockFab(
                                expanded = fabExpanded,
                                onExpandedChange = { fabExpanded = it },
                                blur = backdrop.takeIf { bottomBlur },
                                ballIcon = mainTabIcon(tab),
                                intensity = intensity,
                                dock = {
                                    if (docked) dockedBar() else floatingBar()
                                },
                            )
                            // Collapse when the current tab changes (a tab was
                            // picked inside the expanded dock).
                            LaunchedEffect(tab) { if (fabExpanded) fabExpanded = false }
                        } else if (LocalAppearanceExtras.current.dockFab &&
                            backdrop != null
                        ) {
                            var orbitExpanded by rememberSaveable { mutableStateOf(false) }
                            LiquidOrbitFab(
                                expanded = orbitExpanded,
                                onExpandedChange = { orbitExpanded = it },
                                blur = backdrop.takeIf { bottomBlur },
                                icons = visibleTabs.map { mainTabIcon(it) },
                                labels = visibleTabs.map { stringResource(it.labelRes) },
                                selectedIndex = selectedTabProvider,
                                onSelect = { goToTab(it) },
                                intensity = intensity,
                                modifier = Modifier.matchParentSize(),
                            )
                        } else {
                            if (docked) dockedBar() else floatingBar()
                        }
                    }
                }
            }
        }
    }

    if (showExit) {
        ConfirmDialog(
            title = stringResource(R.string.exit_app),
            message = stringResource(R.string.exit_app_msg),
            confirmText = stringResource(R.string.exit),
            onDismiss = { showExit = false },
            onConfirm = {
                showExit = false
                (context as? Activity)?.finish()
            },
        )
    }

    UpdateDialog(
        update = if (showUpdateDialog) availableUpdate else null,
        onDismiss = { showUpdateDialog = false },
        onUpdate = {
            availableUpdate?.let { openDownload(context, it.downloadUrl) }
            showUpdateDialog = false
        },
    )
}

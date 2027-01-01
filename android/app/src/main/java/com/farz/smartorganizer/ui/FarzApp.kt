package com.farz.smartorganizer.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.farz.smartorganizer.R
import com.farz.smartorganizer.data.local.dao.ReceiptArchiveRow
import com.farz.smartorganizer.data.local.entity.*
import com.farz.smartorganizer.engine.*
import com.farz.smartorganizer.ui.components.*
import com.farz.smartorganizer.ui.screens.*
import com.farz.smartorganizer.ui.theme.FarzMonoStyle
import com.farz.smartorganizer.ui.theme.FarzTheme
import com.farz.smartorganizer.ui.theme.FarzTokens
import java.util.Locale

private enum class FarzScreen(val id: String, val labelRes: Int, val icon: ImageVector) {
    DASHBOARD("dashboard", R.string.nav_dashboard, Icons.Rounded.Home),
    RECEIPTS("receipts", R.string.nav_receipts, Icons.Rounded.ReceiptLong),
    TEMPLATES("templates", R.string.nav_templates, Icons.Rounded.Style),
    ADD_TEMPLATE("add_template", R.string.nav_add_template, Icons.Rounded.Add),
    REPORTS("reports", R.string.nav_reports, Icons.Rounded.Assessment),
    SEARCH("search", R.string.nav_search, Icons.Rounded.Search),
    SCAN_HISTORY("scan_history", R.string.nav_scan_history, Icons.Rounded.History),
    PERMISSIONS("permissions", R.string.nav_permissions, Icons.Rounded.Shield),
    SETTINGS("settings", R.string.nav_settings, Icons.Rounded.Settings)
}

@Composable
fun FarzApp(viewModel: FarzViewModel) {
    var activeScreen by remember { mutableStateOf(FarzScreen.DASHBOARD) }
    var editingTemplate by remember { mutableStateOf<ReceiptTemplateEntity?>(null) }
    var moreOpen by remember { mutableStateOf(false) }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val accessState by viewModel.accessState.collectAsStateWithLifecycle()
    val scan by viewModel.scanProgress.collectAsStateWithLifecycle()
    val analytics by viewModel.analytics.collectAsStateWithLifecycle()
    val pendingDuplicates by viewModel.pendingDuplicateCount.collectAsStateWithLifecycle()
    val deleteConsentSender by viewModel.deleteConsentSender.collectAsStateWithLifecycle()
    val needsLegacyWrite by viewModel.needsLegacyWritePermission.collectAsStateWithLifecycle()
    val isArabic = settings.language == "ar"
    val c = FarzTheme.colors

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshAccessState()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        // Scan runs regardless; granting POST_NOTIFICATIONS displays foreground progress notification
    }

    val deleteIntentSenderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.onPermanentDeleteConsentResult(result.resultCode == Activity.RESULT_OK)
    }

    val legacyWriteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onLegacyWritePermissionResult(granted)
    }

    LaunchedEffect(deleteConsentSender) {
        val sender = deleteConsentSender ?: return@LaunchedEffect
        deleteIntentSenderLauncher.launch(IntentSenderRequest.Builder(sender).build())
    }

    LaunchedEffect(needsLegacyWrite) {
        if (needsLegacyWrite) {
            legacyWriteLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }

    val requestGalleryPermission: () -> Unit = {
        permissionLauncher.launch(MediaPermissionHelper.requiredPermissions())
    }

    val context = LocalContext.current
    val startScanWithNotificationPrompt: (Boolean) -> Unit = { fullRescan ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        viewModel.triggerScan(fullRescan = fullRescan)
    }

    LaunchedEffect(Unit) {
        viewModel.refreshAccessState()
        viewModel.seedOfficialReferenceTemplatesIfNeeded()
    }

    val navigateTo: (FarzScreen) -> Unit = { screen ->
        if (screen != FarzScreen.ADD_TEMPLATE) {
            editingTemplate = null
        }
        activeScreen = screen
        moreOpen = false
    }

    val openAddTemplate: () -> Unit = {
        editingTemplate = null
        activeScreen = FarzScreen.ADD_TEMPLATE
    }

    val openEditTemplate: (ReceiptTemplateEntity) -> Unit = { tpl ->
        editingTemplate = tpl
        activeScreen = FarzScreen.ADD_TEMPLATE
    }

    val primaryTabs = listOf(
        FarzNavEntry(
            id = FarzScreen.DASHBOARD.id,
            label = stringResource(FarzScreen.DASHBOARD.labelRes),
            icon = FarzScreen.DASHBOARD.icon
        ),
        FarzNavEntry(
            id = FarzScreen.RECEIPTS.id,
            label = stringResource(FarzScreen.RECEIPTS.labelRes),
            icon = FarzScreen.RECEIPTS.icon,
            badgeCount = analytics.requiresReviewCount + pendingDuplicates
        ),
        FarzNavEntry(
            id = FarzScreen.TEMPLATES.id,
            label = stringResource(FarzScreen.TEMPLATES.labelRes),
            icon = FarzScreen.TEMPLATES.icon
        ),
        FarzNavEntry(
            id = FarzScreen.SEARCH.id,
            label = stringResource(FarzScreen.SEARCH.labelRes),
            icon = FarzScreen.SEARCH.icon
        )
    )

    val allMoreItems = listOf(
        FarzNavEntry(FarzScreen.REPORTS.id, stringResource(FarzScreen.REPORTS.labelRes), FarzScreen.REPORTS.icon),
        FarzNavEntry(FarzScreen.SCAN_HISTORY.id, stringResource(FarzScreen.SCAN_HISTORY.labelRes), FarzScreen.SCAN_HISTORY.icon),
        FarzNavEntry(FarzScreen.PERMISSIONS.id, stringResource(FarzScreen.PERMISSIONS.labelRes), FarzScreen.PERMISSIONS.icon),
        FarzNavEntry(FarzScreen.SETTINGS.id, stringResource(FarzScreen.SETTINGS.labelRes), FarzScreen.SETTINGS.icon)
    )

    val isMoreRouteActive = activeScreen in setOf(
        FarzScreen.REPORTS,
        FarzScreen.SCAN_HISTORY,
        FarzScreen.PERMISSIONS,
        FarzScreen.SETTINGS
    )

    if (moreOpen) {
        FarzMoreBottomSheet(
            title = stringResource(R.string.nav_more),
            items = allMoreItems,
            activeId = activeScreen.id,
            onSelect = { id ->
                val target = FarzScreen.entries.firstOrNull { it.id == id } ?: FarzScreen.DASHBOARD
                if (target == FarzScreen.ADD_TEMPLATE) openAddTemplate() else navigateTo(target)
            },
            onDismiss = { moreOpen = false }
        )
    }

    Scaffold(
        containerColor = c.background,
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                FarzTopBar(
                    brandName = stringResource(R.string.app_brand),
                    isArabic = isArabic,
                    isDark = settings.darkMode,
                    onBrandClick = { navigateTo(FarzScreen.DASHBOARD) },
                    onToggleLanguage = { viewModel.setLanguage(if (isArabic) "en" else "ar") },
                    onToggleTheme = { viewModel.setDarkMode(!settings.darkMode) }
                )
                if (scan.running) {
                    FarzScanProgressBanner(
                        scanned = scan.scanned,
                        total = scan.total,
                        matched = scan.matched,
                        isArabic = isArabic,
                        onStop = { viewModel.cancelScan() }
                    )
                }
            }
        },
        bottomBar = {
            FarzBottomNavBar(
                tabs = primaryTabs,
                activeId = activeScreen.id,
                moreActive = moreOpen || isMoreRouteActive,
                moreLabel = stringResource(R.string.nav_more),
                onSelect = { id ->
                    val target = FarzScreen.entries.firstOrNull { it.id == id } ?: FarzScreen.DASHBOARD
                    navigateTo(target)
                },
                onOpenMore = { moreOpen = true }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(c.background)
                .padding(padding)
        ) {
            when (activeScreen) {
                FarzScreen.DASHBOARD -> DashboardScreen(
                    viewModel = viewModel,
                    accessState = accessState,
                    isArabic = isArabic,
                    onRequestPermission = requestGalleryPermission,
                    onStartScan = startScanWithNotificationPrompt,
                    onNavigate = navigateTo,
                    onAddTemplate = openAddTemplate,
                    onEditTemplate = openEditTemplate
                )
                FarzScreen.RECEIPTS -> ReceiptsScreen(
                    viewModel = viewModel,
                    isArabic = isArabic
                )
                FarzScreen.TEMPLATES -> TemplatesScreen(
                    viewModel = viewModel,
                    isArabic = isArabic,
                    onAddTemplate = openAddTemplate,
                    onEditTemplate = openEditTemplate
                )
                FarzScreen.ADD_TEMPLATE -> AddTemplateScreen(
                    existing = editingTemplate,
                    viewModel = viewModel,
                    isArabic = isArabic,
                    onDone = { navigateTo(FarzScreen.TEMPLATES) }
                )
                FarzScreen.REPORTS -> ReportsScreen(
                    viewModel = viewModel,
                    isArabic = isArabic,
                    onOpenScanHistory = { navigateTo(FarzScreen.SCAN_HISTORY) }
                )
                FarzScreen.SEARCH -> GlobalSearchScreen(
                    viewModel = viewModel,
                    isArabic = isArabic,
                    onEditTemplate = openEditTemplate
                )
                FarzScreen.SCAN_HISTORY -> ScanHistoryScreen(
                    viewModel = viewModel,
                    isArabic = isArabic,
                    onStartScan = startScanWithNotificationPrompt
                )
                FarzScreen.PERMISSIONS -> PermissionsScreen(
                    accessState = accessState,
                    isArabic = isArabic,
                    onRequestPermission = requestGalleryPermission
                )
                FarzScreen.SETTINGS -> SettingsScreen(
                    viewModel = viewModel,
                    accessState = accessState,
                    isArabic = isArabic,
                    onRequestPermission = requestGalleryPermission,
                    onStartScan = startScanWithNotificationPrompt
                )
            }
        }
    }
}

@Composable
private fun DashboardScreen(
    viewModel: FarzViewModel,
    accessState: GalleryAccessState,
    isArabic: Boolean,
    onRequestPermission: () -> Unit,
    onStartScan: (Boolean) -> Unit,
    onNavigate: (FarzScreen) -> Unit,
    onAddTemplate: () -> Unit,
    onEditTemplate: (ReceiptTemplateEntity) -> Unit
) {
    val c = FarzTheme.colors
    val analytics by viewModel.analytics.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val scan by viewModel.scanProgress.collectAsStateWithLifecycle()
    val pendingDuplicates by viewModel.pendingDuplicateCount.collectAsStateWithLifecycle()
    val indexedCount by viewModel.indexedCount.collectAsStateWithLifecycle()
    val templates by viewModel.templates.collectAsStateWithLifecycle()
    val archiveRows by viewModel.archiveRows.collectAsStateWithLifecycle()

    var activeDetailRow by remember { mutableStateOf<ReceiptArchiveRow?>(null) }

    if (activeDetailRow != null) {
        ReceiptDetailDialog(
            row = activeDetailRow!!,
            viewModel = viewModel,
            isArabic = isArabic,
            onDismiss = { activeDetailRow = null }
        )
    }

    val isEmptyFirstRun = templates.isEmpty() && archiveRows.isEmpty()
    val activeTemplateCount = templates.count { it.enabled }

    LazyColumn(
        contentPadding = PaddingValues(FarzTokens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Web-master Header Row + CTA actions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.nav_dashboard),
                        style = MaterialTheme.typography.headlineMedium,
                        color = c.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.dashboard_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textMuted
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FarzSecondaryButton(
                        text = stringResource(R.string.action_scan_gallery),
                        icon = Icons.Rounded.Upload,
                        onClick = {
                            if (accessState == GalleryAccessState.DENIED) onRequestPermission()
                            else onStartScan(false)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    FarzPrimaryButton(
                        text = stringResource(R.string.nav_add_template),
                        icon = Icons.Rounded.Add,
                        onClick = onAddTemplate,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (accessState != GalleryAccessState.FULL_ACCESS) {
            item {
                PermissionBanner(accessState, onRequestPermission)
            }
        }

        if (!scan.running && scan.lastError == "no_templates") {
            item {
                Surface(
                    shape = RoundedCornerShape(FarzTokens.TileRadius),
                    color = c.warningBg,
                    border = BorderStroke(1.dp, c.warningBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = c.warningText,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.scan_no_templates),
                                style = MaterialTheme.typography.bodySmall,
                                color = c.warningText
                            )
                        }
                        Text(
                            text = stringResource(R.string.nav_add_template),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = c.accent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onAddTemplate)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Web-master First-Run Empty Card
        if (isEmptyFirstRun) {
            item {
                FarzCard(padding = 20.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.dashboard_first_run_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = c.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.dashboard_first_run_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textMuted
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FarzPrimaryButton(
                                text = stringResource(R.string.action_add_template),
                                onClick = onAddTemplate
                            )
                            FarzSecondaryButton(
                                text = stringResource(R.string.nav_permissions),
                                onClick = { onNavigate(FarzScreen.PERMISSIONS) }
                            )
                        }
                    }
                }
            }
        }

        // Date filter strip
        item {
            DatePresetRow(
                selected = filter.preset,
                isArabic = isArabic,
                onSelect = { viewModel.setPreset(it) }
            )
        }

        // Web-master 2x2 KPI Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FarzKpiCard(
                        label = stringResource(R.string.kpi_recognized),
                        value = analytics.confirmedReceiptCount.toString(),
                        icon = Icons.Rounded.CheckCircle,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            viewModel.updateFilter { it.copy(recognitionStatus = RecognitionStatus.HIGH_CONFIDENCE) }
                            onNavigate(FarzScreen.RECEIPTS)
                        }
                    )
                    FarzKpiCard(
                        label = stringResource(R.string.kpi_review),
                        value = analytics.requiresReviewCount.toString(),
                        icon = Icons.Rounded.Warning,
                        valueColor = if (analytics.requiresReviewCount > 0) c.warningText else c.textPrimary,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            viewModel.updateFilter { it.copy(recognitionStatus = RecognitionStatus.REQUIRES_REVIEW) }
                            onNavigate(FarzScreen.RECEIPTS)
                        }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FarzKpiCard(
                        label = stringResource(R.string.kpi_templates),
                        value = activeTemplateCount.toString(),
                        icon = Icons.Rounded.Style,
                        modifier = Modifier.weight(1f),
                        caption = stringResource(R.string.dashboard_caption_total, templates.size),
                        onClick = { onNavigate(FarzScreen.TEMPLATES) }
                    )
                    FarzKpiCard(
                        label = if (pendingDuplicates > 0) stringResource(R.string.kpi_duplicates) else stringResource(R.string.kpi_indexed),
                        value = if (pendingDuplicates > 0) pendingDuplicates.toString() else indexedCount.toString(),
                        icon = if (pendingDuplicates > 0) Icons.Rounded.FilterList else Icons.Rounded.Image,
                        valueColor = if (pendingDuplicates > 0) c.dangerText else c.textPrimary,
                        modifier = Modifier.weight(1f),
                        caption = stringResource(R.string.dashboard_caption_indexed, indexedCount),
                        onClick = { onNavigate(FarzScreen.RECEIPTS) }
                    )
                }
            }
        }

        // Currency Summaries (multi-currency exact Long minor units)
        if (analytics.currencySummaries.isNotEmpty()) {
            item {
                FarzSectionHeader(
                    title = stringResource(R.string.dashboard_cashflow_title),
                    actionLabel = stringResource(R.string.nav_reports),
                    onAction = { onNavigate(FarzScreen.REPORTS) }
                )
            }
            items(analytics.currencySummaries, key = { it.currency }) { summary ->
                CurrencySummaryCard(summary, isArabic)
            }
        }

        // Web-master Quick Templates divided list card
        if (templates.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FarzSectionHeader(
                        title = stringResource(R.string.nav_templates),
                        actionLabel = stringResource(R.string.common_manage),
                        onAction = { onNavigate(FarzScreen.TEMPLATES) }
                    )
                    FarzCard(padding = 0.dp) {
                        templates.take(4).forEachIndexed { idx, tpl ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onEditTemplate(tpl) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (tpl.enabled) c.successBar else c.textSubtle)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = tpl.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = c.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = tpl.bankName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = c.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                FarzStatusBadge(
                                    text = "${(tpl.sensitivityThreshold * 100).toInt()}%",
                                    tone = FarzBadgeTone.NEUTRAL
                                )
                            }
                            if (idx < templates.take(4).lastIndex) {
                                HorizontalDivider(thickness = 1.dp, color = c.divider)
                            }
                        }
                    }
                }
            }
        }

        // Web-master Recent Receipts divided list card
        if (archiveRows.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FarzSectionHeader(
                        title = stringResource(R.string.dashboard_recent_receipts),
                        actionLabel = stringResource(R.string.common_view_all),
                        onAction = { onNavigate(FarzScreen.RECEIPTS) }
                    )
                    FarzCard(padding = 0.dp) {
                        archiveRows.take(5).forEachIndexed { idx, row ->
                            val dirColor = when (row.direction) {
                                TransactionDirection.INCOMING -> c.successText
                                TransactionDirection.OUTGOING -> c.dangerText
                                TransactionDirection.UNKNOWN -> c.textMuted
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { activeDetailRow = row }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AsyncImage(
                                    model = row.uriString,
                                    contentDescription = row.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(FarzTokens.ControlRadius))
                                        .border(1.dp, c.border, RoundedCornerShape(FarzTokens.ControlRadius))
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = row.bankName ?: stringResource(R.string.common_unknown_bank),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = c.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${row.transactionDate ?: "—"} · ${(row.confidence * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall.merge(FarzMonoStyle),
                                        color = c.textMuted
                                    )
                                }
                                Text(
                                    text = row.amountMinor?.let { MoneyUtils.formatMinor(it, row.currencyDecimals, row.currency) } ?: "—",
                                    style = MaterialTheme.typography.labelLarge.merge(FarzMonoStyle),
                                    fontWeight = FontWeight.SemiBold,
                                    color = dirColor
                                )
                            }
                            if (idx < archiveRows.take(5).lastIndex) {
                                HorizontalDivider(thickness = 1.dp, color = c.divider)
                            }
                        }
                    }
                }
            }
        }

        // Subtle offline privacy note (matching Web footer note)
        item {
            Surface(
                shape = RoundedCornerShape(FarzTokens.TileRadius),
                color = c.surfaceSubtle,
                border = BorderStroke(1.dp, c.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = c.accent,
                        modifier = Modifier.size(16.dp).padding(top = 2.dp)
                    )
                    Text(
                        text = stringResource(R.string.privacy_banner),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textMuted
                    )
                }
            }
        }
    }
}

@Composable
internal fun CurrencySummaryCard(summary: CurrencySummary, isArabic: Boolean) {
    val c = FarzTheme.colors
    val totalFlow = (summary.incomingMinor + summary.outgoingMinor).coerceAtLeast(1L)
    val inRatio = (summary.incomingMinor.toFloat() / totalFlow.toFloat()).coerceIn(0f, 1f)

    FarzCard(padding = 16.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FarzStatusBadge(text = summary.currency, tone = FarzBadgeTone.BLUE)
            Text(
                text = "${summary.incomingCount + summary.outgoingCount} ${stringResource(R.string.common_tx_unit)}",
                style = MaterialTheme.typography.labelSmall.merge(FarzMonoStyle),
                color = c.textMuted
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.kpi_incoming),
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textMuted
                )
                Text(
                    text = MoneyUtils.formatMinor(summary.incomingMinor, summary.decimals, summary.currency),
                    style = MaterialTheme.typography.titleMedium.merge(FarzMonoStyle),
                    fontWeight = FontWeight.Bold,
                    color = c.successText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${summary.incomingCount} ${stringResource(R.string.common_tx_unit)}",
                    style = MaterialTheme.typography.labelSmall.merge(FarzMonoStyle),
                    color = c.textSubtle
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stringResource(R.string.kpi_outgoing),
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textMuted
                )
                Text(
                    text = MoneyUtils.formatMinor(summary.outgoingMinor, summary.decimals, summary.currency),
                    style = MaterialTheme.typography.titleMedium.merge(FarzMonoStyle),
                    fontWeight = FontWeight.Bold,
                    color = c.dangerText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${summary.outgoingCount} ${stringResource(R.string.common_tx_unit)}",
                    style = MaterialTheme.typography.labelSmall.merge(FarzMonoStyle),
                    color = c.textSubtle
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(c.dangerBg)
        ) {
            if (summary.incomingMinor > 0L) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(inRatio)
                        .background(c.successBar)
                )
            }
            if (summary.outgoingMinor > 0L) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight(1f)
                        .background(c.dangerFill)
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(thickness = 1.dp, color = c.divider)
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.kpi_net),
                style = MaterialTheme.typography.labelLarge,
                color = c.textSecondary
            )
            Text(
                text = MoneyUtils.formatMinor(summary.netMinor, summary.decimals, summary.currency),
                style = MaterialTheme.typography.titleSmall.merge(FarzMonoStyle),
                fontWeight = FontWeight.Bold,
                color = if (summary.netMinor >= 0L) c.successText else c.dangerText
            )
        }
    }
}

@Composable
internal fun PermissionBanner(accessState: GalleryAccessState, onRequest: () -> Unit) {
    val c = FarzTheme.colors
    val labelRes = when (accessState) {
        GalleryAccessState.FULL_ACCESS -> R.string.perm_full
        GalleryAccessState.PARTIAL_ACCESS -> R.string.perm_partial
        GalleryAccessState.DENIED -> R.string.perm_denied
    }
    Surface(
        shape = RoundedCornerShape(FarzTokens.TileRadius),
        color = c.warningBg,
        border = BorderStroke(1.dp, c.warningBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f).padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = c.warningText,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(labelRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.warningText
                )
            }
            Text(
                text = stringResource(R.string.action_grant_full_access),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = c.accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onRequest)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
internal fun DatePresetRow(selected: DateRangePreset, isArabic: Boolean, onSelect: (DateRangePreset) -> Unit) {
    val labels = listOf(
        DateRangePreset.TODAY to stringResource(R.string.preset_today),
        DateRangePreset.YESTERDAY to stringResource(R.string.preset_yesterday),
        DateRangePreset.LAST_7_DAYS to stringResource(R.string.preset_7_days),
        DateRangePreset.LAST_30_DAYS to stringResource(R.string.preset_30_days),
        DateRangePreset.THIS_MONTH to stringResource(R.string.preset_this_month),
        DateRangePreset.LAST_MONTH to stringResource(R.string.preset_last_month),
        DateRangePreset.THIS_YEAR to stringResource(R.string.preset_this_year),
        DateRangePreset.ALL to stringResource(R.string.common_all)
    )
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(labels) { (preset, label) ->
            FarzFilterChipButton(
                label = label,
                selected = selected == preset,
                onClick = { onSelect(preset) }
            )
        }
    }
}

@Composable
private fun ReceiptsScreen(viewModel: FarzViewModel, isArabic: Boolean) {
    val c = FarzTheme.colors
    val groups by viewModel.chronologicalGroups.collectAsStateWithLifecycle()
    val filteredRows by viewModel.filteredRows.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val selectedIds by viewModel.selection.selectedIds.collectAsStateWithLifecycle()
    val allRows by viewModel.archiveRows.collectAsStateWithLifecycle()
    val duplicates by viewModel.duplicateCandidates.collectAsStateWithLifecycle()
    val deleteMessage by viewModel.deleteMessage.collectAsStateWithLifecycle()
    val pendingDuplicates = duplicates.filter { it.resolution == DuplicateResolution.PENDING }

    // Safety invariant: never auto-target a photo marked as primary/original for deletion.
    val pendingDupPrimaryIds = pendingDuplicates.map { it.primaryTransactionId }.toSet()
    val pendingDupIds = pendingDuplicates.map { it.duplicateTransactionId }.toSet() - pendingDupPrimaryIds
    val pendingDupRows = allRows.filter { it.transactionId in pendingDupIds }
    val excludedDupRows = allRows.filter { it.isDuplicateExcluded && it.transactionId !in pendingDupPrimaryIds }
    val removableDupRows = (pendingDupRows + excludedDupRows).distinctBy { it.imageId }
    val allDupTxIds = (pendingDupIds + excludedDupRows.map { it.transactionId }).toSet()

    var activeDetailRow by remember { mutableStateOf<ReceiptArchiveRow?>(null) }
    var showDeleteChoiceDialog by remember { mutableStateOf(false) }
    var showDuplicatesOnly by remember { mutableStateOf(false) }
    var duplicateDeleteTargets by remember { mutableStateOf<List<ReceiptArchiveRow>>(emptyList()) }

    if (activeDetailRow != null) {
        ReceiptDetailDialog(
            row = activeDetailRow!!,
            viewModel = viewModel,
            isArabic = isArabic,
            onDismiss = { activeDetailRow = null }
        )
    }

    if (duplicateDeleteTargets.isNotEmpty()) {
        FarzConfirmDialog(
            title = stringResource(R.string.delete_duplicates_title),
            description = stringResource(R.string.delete_duplicates_desc, duplicateDeleteTargets.size),
            confirmLabel = stringResource(R.string.action_delete_permanent),
            cancelLabel = stringResource(R.string.action_cancel),
            destructive = true,
            onConfirm = {
                val targets = duplicateDeleteTargets
                duplicateDeleteTargets = emptyList()
                viewModel.requestPermanentDeleteRows(targets)
            },
            onDismiss = { duplicateDeleteTargets = emptyList() }
        )
    }

    // Web-master styled Dual Delete Dialog preserving both Permanent MediaStore Delete & App-Only Remove
    if (showDeleteChoiceDialog) {
        Dialog(
            onDismissRequest = { showDeleteChoiceDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.50f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { showDeleteChoiceDialog = false }
                    )
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 440.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        ),
                    shape = RoundedCornerShape(FarzTokens.CardRadius),
                    color = c.surface,
                    border = BorderStroke(1.dp, c.border),
                    tonalElevation = 0.dp
                ) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(FarzTokens.TileRadius))
                                        .background(c.dangerBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = c.dangerText, modifier = Modifier.size(18.dp))
                                }
                                Text(
                                    text = stringResource(R.string.delete_dialog_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = c.textPrimary
                                )
                            }
                            IconButton(onClick = { showDeleteChoiceDialog = false }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.common_close), tint = c.textMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                        Text(
                            text = stringResource(R.string.delete_dialog_desc, selectedIds.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary
                        )
                        FarzDangerButton(
                            text = stringResource(R.string.action_delete_permanent),
                            icon = Icons.Rounded.Delete,
                            onClick = {
                                viewModel.requestPermanentDeleteSelected()
                                showDeleteChoiceDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        FarzSecondaryButton(
                            text = stringResource(R.string.action_remove_app_only),
                            onClick = {
                                viewModel.bulkArchiveSelected()
                                showDeleteChoiceDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        FarzSecondaryButton(
                            text = stringResource(R.string.action_cancel),
                            onClick = { showDeleteChoiceDialog = false },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = FarzTokens.ScreenPadding, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (deleteMessage != null) {
            FarzInlineFeedbackBanner(
                message = deleteMessage!!,
                tone = FarzBadgeTone.BLUE,
                onDismiss = { viewModel.clearDeleteMessage() }
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(R.string.nav_receipts),
                style = MaterialTheme.typography.headlineMedium,
                color = c.textPrimary
            )
            Text(
                text = stringResource(R.string.receipts_count_in_view, filteredRows.size),
                style = MaterialTheme.typography.bodySmall.merge(FarzMonoStyle),
                color = c.textMuted
            )
        }

        OutlinedTextField(
            value = filter.searchQuery,
            onValueChange = { q -> viewModel.updateFilter { it.copy(searchQuery = q) } },
            placeholder = {
                Text(stringResource(R.string.receipts_search_hint))
            },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = c.textSubtle) },
            trailingIcon = {
                if (filter.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { viewModel.updateFilter { it.copy(searchQuery = "") } }) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.common_reset), tint = c.textSubtle)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(FarzTokens.ControlRadius),
            colors = farzTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )

        DatePresetRow(filter.preset, isArabic) { viewModel.setPreset(it) }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FarzFilterChipButton(
                label = stringResource(R.string.dir_incoming),
                selected = !showDuplicatesOnly && filter.direction == TransactionDirection.INCOMING,
                onClick = {
                    showDuplicatesOnly = false
                    viewModel.updateFilter {
                        it.copy(direction = if (it.direction == TransactionDirection.INCOMING) null else TransactionDirection.INCOMING)
                    }
                }
            )
            FarzFilterChipButton(
                label = stringResource(R.string.dir_outgoing),
                selected = !showDuplicatesOnly && filter.direction == TransactionDirection.OUTGOING,
                onClick = {
                    showDuplicatesOnly = false
                    viewModel.updateFilter {
                        it.copy(direction = if (it.direction == TransactionDirection.OUTGOING) null else TransactionDirection.OUTGOING)
                    }
                }
            )
            FarzFilterChipButton(
                label = stringResource(R.string.status_review),
                selected = !showDuplicatesOnly && filter.recognitionStatus == RecognitionStatus.REQUIRES_REVIEW,
                onClick = {
                    showDuplicatesOnly = false
                    viewModel.updateFilter {
                        it.copy(recognitionStatus = if (it.recognitionStatus == RecognitionStatus.REQUIRES_REVIEW) null else RecognitionStatus.REQUIRES_REVIEW)
                    }
                }
            )
            FarzFilterChipButton(
                label = if (removableDupRows.isNotEmpty()) {
                    "${stringResource(R.string.filter_duplicates)} (${removableDupRows.size})"
                } else {
                    stringResource(R.string.filter_duplicates)
                },
                selected = showDuplicatesOnly,
                onClick = { showDuplicatesOnly = !showDuplicatesOnly }
            )
        }

        // Sticky Bulk Action Bar (Web blue-50 / dark blue-950 style)
        if (selectedIds.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(FarzTokens.TileRadius),
                color = c.accentSoftBg,
                border = BorderStroke(1.dp, c.accentSoftBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FarzStatusBadge(text = "${selectedIds.size}", tone = FarzBadgeTone.BLUE)
                    FarzSecondaryButton(
                        text = stringResource(R.string.dir_incoming),
                        onClick = { viewModel.bulkSetDirection(TransactionDirection.INCOMING) }
                    )
                    FarzSecondaryButton(
                        text = stringResource(R.string.dir_outgoing),
                        onClick = { viewModel.bulkSetDirection(TransactionDirection.OUTGOING) }
                    )
                    FarzSecondaryButton(
                        text = "CSV",
                        onClick = { viewModel.exportReport("CSV", selectedOnly = true) }
                    )
                    FarzDangerButton(
                        text = stringResource(R.string.action_delete),
                        onClick = { showDeleteChoiceDialog = true }
                    )
                    FarzSecondaryButton(
                        text = stringResource(R.string.action_cancel),
                        onClick = { viewModel.selection.clear() }
                    )
                }
            }
        } else if (filteredRows.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FarzFilterChipButton(
                    label = stringResource(R.string.action_select_all),
                    selected = false,
                    onClick = { viewModel.selection.selectAll(filteredRows.map { it.transactionId }) }
                )
                FarzFilterChipButton(
                    label = stringResource(R.string.action_select_incoming),
                    selected = false,
                    onClick = { viewModel.selection.selectByDirection(filteredRows, TransactionDirection.INCOMING) }
                )
                FarzFilterChipButton(
                    label = stringResource(R.string.action_select_outgoing),
                    selected = false,
                    onClick = { viewModel.selection.selectByDirection(filteredRows, TransactionDirection.OUTGOING) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 14.dp)
        ) {
            if (pendingDuplicates.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(FarzTokens.CardRadius),
                        color = c.warningBg,
                        border = BorderStroke(1.dp, c.warningBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Warning, contentDescription = null, tint = c.warningText, modifier = Modifier.size(18.dp))
                                Text(
                                    text = stringResource(R.string.receipts_suspected_duplicates, pendingDuplicates.size),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = c.warningText
                                )
                            }
                            pendingDuplicates.take(5).forEach { cand ->
                                val localizedDupReason = duplicateReasonLabel(cand.matchReason)
                                val dupRow = allRows.firstOrNull {
                                    it.transactionId == cand.duplicateTransactionId &&
                                        it.transactionId !in pendingDupPrimaryIds
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "$localizedDupReason (${(cand.similarityScore * 100).toInt()}%)",
                                        style = MaterialTheme.typography.labelSmall.merge(FarzMonoStyle),
                                        color = c.textSecondary,
                                        modifier = Modifier.weight(1f).padding(end = 4.dp)
                                    )
                                    TextButton(onClick = { viewModel.resolveDuplicate(cand, confirmDuplicate = true) }) {
                                        Text(stringResource(R.string.action_exclude_dup), color = c.dangerText)
                                    }
                                    TextButton(onClick = { viewModel.resolveDuplicate(cand, confirmDuplicate = false) }) {
                                        Text(stringResource(R.string.action_keep_dup), color = c.accent)
                                    }
                                    if (dupRow != null) {
                                        IconButton(
                                            onClick = { duplicateDeleteTargets = listOf(dupRow) },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = stringResource(R.string.action_delete_single_from_gallery),
                                                tint = c.dangerText,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            if (pendingDupRows.isNotEmpty()) {
                                FarzDangerButton(
                                    text = "${stringResource(R.string.action_delete_duplicates_gallery)} (${pendingDupRows.distinctBy { it.imageId }.size})",
                                    icon = Icons.Rounded.Delete,
                                    onClick = { duplicateDeleteTargets = pendingDupRows.distinctBy { it.imageId } },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            if (showDuplicatesOnly) {
                val dupList = allRows.filter { it.transactionId in allDupTxIds }
                if (removableDupRows.isNotEmpty() && pendingDuplicates.isEmpty()) {
                    item(key = "dup-delete-all") {
                        FarzDangerButton(
                            text = "${stringResource(R.string.action_delete_duplicates_gallery)} (${removableDupRows.size})",
                            icon = Icons.Rounded.Delete,
                            onClick = { duplicateDeleteTargets = removableDupRows },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                if (dupList.isEmpty()) {
                    item(key = "dup-empty") {
                        FarzEmptyState(
                            title = stringResource(R.string.delete_duplicates_empty),
                            description = stringResource(R.string.receipts_empty_desc),
                            icon = Icons.Rounded.FilterList
                        )
                    }
                } else {
                    items(dupList, key = { "dup-${it.transactionId}" }) { row ->
                        val isSelected = selectedIds.contains(row.transactionId)
                        ReceiptCard(
                            row = row,
                            isSelected = isSelected,
                            isArabic = isArabic,
                            onClick = {
                                if (selectedIds.isNotEmpty()) viewModel.selection.toggle(row.transactionId)
                                else activeDetailRow = row
                            },
                            onToggleSelect = { viewModel.selection.toggle(row.transactionId) }
                        )
                    }
                }
            } else if (groups.isEmpty()) {
                item {
                    FarzEmptyState(
                        title = stringResource(R.string.receipts_empty_title),
                        description = stringResource(R.string.receipts_empty_desc),
                        icon = Icons.Rounded.ReceiptLong
                    )
                }
            } else {
                groups.forEach { yearGroup ->
                    item(key = "y-${yearGroup.year}") {
                        Text(
                            text = yearGroup.year,
                            style = MaterialTheme.typography.titleMedium.merge(FarzMonoStyle),
                            color = c.accent,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    yearGroup.months.forEach { monthGroup ->
                        item(key = "m-${monthGroup.month}") {
                            Text(
                                text = monthGroup.month,
                                style = MaterialTheme.typography.labelLarge.merge(FarzMonoStyle),
                                color = c.textSecondary
                            )
                        }
                        monthGroup.days.forEach { dayGroup ->
                            item(key = "d-${dayGroup.day}") {
                                Text(
                                    text = dayGroup.day,
                                    style = MaterialTheme.typography.labelSmall.merge(FarzMonoStyle),
                                    color = c.textMuted
                                )
                            }
                            items(dayGroup.rows, key = { it.transactionId }) { row ->
                                val isSelected = selectedIds.contains(row.transactionId)
                                ReceiptCard(
                                    row = row,
                                    isSelected = isSelected,
                                    isArabic = isArabic,
                                    onClick = {
                                        if (selectedIds.isNotEmpty()) viewModel.selection.toggle(row.transactionId)
                                        else activeDetailRow = row
                                    },
                                    onToggleSelect = { viewModel.selection.toggle(row.transactionId) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun auditFieldLabelRes(fieldName: String): Int = when (fieldName) {
    "bankName" -> R.string.audit_bank_name
    "amountMinor" -> R.string.audit_amount
    "currency" -> R.string.audit_currency
    "transactionDate" -> R.string.audit_date
    "transactionTime" -> R.string.audit_time
    "direction" -> R.string.audit_direction
    "referenceNumber" -> R.string.audit_reference
    "senderName" -> R.string.audit_sender
    "recipientName" -> R.string.audit_recipient
    "recognitionStatus" -> R.string.audit_status
    else -> R.string.audit_status
}

@Composable
private fun duplicateReasonLabel(rawReason: String): String {
    val upper = rawReason.uppercase(Locale.ROOT)
    return when {
        upper.contains("EXACT") || upper.contains("HASH") -> stringResource(R.string.dup_exact_hash)
        upper.contains("REF") -> stringResource(R.string.dup_reference_match)
        upper.contains("AMOUNT") || upper.contains("DATE") -> stringResource(R.string.dup_amount_date_match)
        upper.contains("VISUAL") || upper.contains("DHASH") -> stringResource(R.string.dup_visual_match)
        else -> rawReason
    }
}

private fun formatReviewReasons(context: Context, missingFieldsCsv: String): List<String> {
    if (missingFieldsCsv.isBlank()) return emptyList()
    return missingFieldsCsv.split(",")
        .map { it.trim() }
        .filter { it.startsWith("reason:") }
        .mapNotNull { token ->
            val resId = when (token.removePrefix("reason:")) {
                "arabic_ocr_limited" -> R.string.reason_arabic_ocr_limited
                "missing_amount" -> R.string.reason_missing_amount
                "missing_currency" -> R.string.reason_missing_currency
                "missing_date" -> R.string.reason_missing_date
                "missing_identifier" -> R.string.reason_missing_identifier
                "missing_direction" -> R.string.reason_missing_direction
                "partial_financial_fields" -> R.string.reason_partial_financial_fields
                "low_visual_structure" -> R.string.reason_low_visual_structure
                "negative_context_warning" -> R.string.reason_negative_context_warning
                "chat_like_layout" -> R.string.reason_chat_like_layout
                "photo_like_texture" -> R.string.reason_photo_like_texture
                else -> null
            }
            resId?.let { context.getString(it) }
        }
        .distinct()
}

@Composable
private fun ReceiptCard(
    row: ReceiptArchiveRow,
    isSelected: Boolean,
    isArabic: Boolean,
    onClick: () -> Unit,
    onToggleSelect: () -> Unit
) {
    val c = FarzTheme.colors
    val context = LocalContext.current
    val dirColor = when (row.direction) {
        TransactionDirection.INCOMING -> c.successText
        TransactionDirection.OUTGOING -> c.dangerText
        TransactionDirection.UNKNOWN -> c.textMuted
    }
    val reviewReasons = remember(row.missingFieldsCsv, context) {
        formatReviewReasons(context, row.missingFieldsCsv)
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(FarzTokens.CardRadius),
        color = if (isSelected) c.accentSoftBg else c.surface,
        border = BorderStroke(
            1.dp,
            when {
                isSelected -> c.accentSoftBorder
                row.requiresReview -> c.warningBorder
                else -> c.border
            }
        ),
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = isSelected,
                onCheckedChange = { onToggleSelect() },
                colors = CheckboxDefaults.colors(checkedColor = c.accentFill)
            )
            AsyncImage(
                model = row.uriString,
                contentDescription = row.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(FarzTokens.TileRadius))
                    .border(1.dp, c.border, RoundedCornerShape(FarzTokens.TileRadius))
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = row.bankName ?: stringResource(R.string.common_unknown_bank),
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${row.transactionDate ?: stringResource(R.string.common_missing_date)} · ${row.referenceNumber ?: "—"}",
                    style = MaterialTheme.typography.labelSmall.merge(FarzMonoStyle),
                    color = c.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FarzStatusBadge(
                        text = if (row.requiresReview) {
                            "${stringResource(R.string.status_possible)} · ${(row.confidence * 100).toInt()}%"
                        } else {
                            "${stringResource(R.string.status_confirmed)} · ${(row.confidence * 100).toInt()}%"
                        },
                        tone = if (row.requiresReview) FarzBadgeTone.AMBER else FarzBadgeTone.EMERALD
                    )
                    if (row.isDuplicateExcluded) {
                        FarzStatusBadge(text = stringResource(R.string.badge_duplicate), tone = FarzBadgeTone.RED)
                    }
                }
                if (row.requiresReview && reviewReasons.isNotEmpty()) {
                    Text(
                        text = reviewReasons.first(),
                        style = MaterialTheme.typography.labelSmall,
                        color = c.warningText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = row.amountMinor?.let { MoneyUtils.formatMinor(it, row.currencyDecimals, row.currency) } ?: "—",
                    style = MaterialTheme.typography.labelLarge.merge(FarzMonoStyle),
                    fontWeight = FontWeight.Bold,
                    color = dirColor
                )
                Text(
                    text = when (row.direction) {
                        TransactionDirection.INCOMING -> stringResource(R.string.dir_incoming)
                        TransactionDirection.OUTGOING -> stringResource(R.string.dir_outgoing)
                        TransactionDirection.UNKNOWN -> stringResource(R.string.dir_unknown)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = dirColor
                )
            }
        }
    }
}

@Composable
internal fun ReceiptDetailDialog(
    row: ReceiptArchiveRow,
    viewModel: FarzViewModel,
    isArabic: Boolean,
    onDismiss: () -> Unit
) {
    val c = FarzTheme.colors
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val corrections by viewModel.observeCorrections(row.transactionId).collectAsStateWithLifecycle(emptyList())
    var bank by remember(row) { mutableStateOf(row.bankName.orEmpty()) }
    var amount by remember(row) { mutableStateOf(row.amountMinor?.let { MoneyUtils.toExactDecimalString(it, row.currencyDecimals) }.orEmpty()) }
    var currency by remember(row, settings.defaultCurrency) { mutableStateOf(row.currency ?: settings.defaultCurrency) }
    var date by remember(row) { mutableStateOf(row.transactionDate.orEmpty()) }
    var time by remember(row) { mutableStateOf(row.transactionTime.orEmpty()) }
    var ref by remember(row) { mutableStateOf(row.referenceNumber.orEmpty()) }
    var sender by remember(row) { mutableStateOf(row.senderName.orEmpty()) }
    var recipient by remember(row) { mutableStateOf(row.recipientName.orEmpty()) }
    var direction by remember(row) { mutableStateOf(row.direction) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.50f))
                .padding(14.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
                    .heightIn(max = 720.dp),
                shape = RoundedCornerShape(FarzTokens.CardRadius),
                color = c.surface,
                border = BorderStroke(1.dp, c.border),
                tonalElevation = 0.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.detail_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = c.textPrimary
                        )
                        IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.common_close), tint = c.textMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = c.divider)

                    // Scrollable Body
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AsyncImage(
                            model = row.uriString,
                            contentDescription = row.displayName,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(FarzTokens.TileRadius))
                                .background(c.surfaceSubtle)
                                .border(1.dp, c.border, RoundedCornerShape(FarzTokens.TileRadius))
                        )
                        Surface(
                            shape = RoundedCornerShape(FarzTokens.ControlRadius),
                            color = c.surfaceSubtle,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.detail_score_summary,
                                    (row.confidence * 100).toInt()
                                ),
                                style = MaterialTheme.typography.labelMedium.merge(FarzMonoStyle),
                                color = c.textSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                        val detailReviewReasons = remember(row.missingFieldsCsv, context) {
                            formatReviewReasons(context, row.missingFieldsCsv)
                        }
                        if (row.requiresReview && detailReviewReasons.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(FarzTokens.ControlRadius),
                                color = c.warningBg,
                                border = BorderStroke(1.dp, c.warningBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.detail_why_review),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = c.warningText
                                    )
                                    detailReviewReasons.forEach { reason ->
                                        Text(
                                            text = "• $reason",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = c.warningText
                                        )
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FarzSecondaryButton(
                                text = stringResource(R.string.action_confirm_receipt),
                                icon = Icons.Rounded.CheckCircle,
                                contentColor = c.successText,
                                onClick = {
                                    viewModel.confirmReceipt(row)
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f)
                            )
                            FarzSecondaryButton(
                                text = stringResource(R.string.action_not_receipt),
                                icon = Icons.Rounded.Block,
                                contentColor = c.dangerText,
                                onClick = {
                                    viewModel.rejectReceiptAsNonReceipt(row)
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        FarzSegmentedToggle(
                            options = listOf(
                                TransactionDirection.INCOMING to stringResource(R.string.dir_incoming),
                                TransactionDirection.OUTGOING to stringResource(R.string.dir_outgoing),
                                TransactionDirection.UNKNOWN to stringResource(R.string.dir_unknown)
                            ),
                            selected = direction,
                            onSelect = { direction = it },
                            modifier = Modifier.fillMaxWidth(),
                            equalWidth = true
                        )
                        OutlinedTextField(
                            value = bank,
                            onValueChange = { bank = it },
                            label = { Text(stringResource(R.string.detail_field_bank)) },
                            singleLine = true,
                            shape = RoundedCornerShape(FarzTokens.ControlRadius),
                            colors = farzTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = amount,
                                onValueChange = { amount = it },
                                label = { Text(stringResource(R.string.detail_field_amount)) },
                                singleLine = true,
                                shape = RoundedCornerShape(FarzTokens.ControlRadius),
                                colors = farzTextFieldColors(),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = currency,
                                onValueChange = { currency = it },
                                label = { Text(stringResource(R.string.detail_field_currency)) },
                                singleLine = true,
                                shape = RoundedCornerShape(FarzTokens.ControlRadius),
                                colors = farzTextFieldColors(),
                                modifier = Modifier.weight(0.7f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = date,
                                onValueChange = { date = it },
                                label = { Text(stringResource(R.string.detail_field_date_label)) },
                                singleLine = true,
                                shape = RoundedCornerShape(FarzTokens.ControlRadius),
                                colors = farzTextFieldColors(),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = time,
                                onValueChange = { time = it },
                                label = { Text(stringResource(R.string.detail_field_time_label)) },
                                singleLine = true,
                                shape = RoundedCornerShape(FarzTokens.ControlRadius),
                                colors = farzTextFieldColors(),
                                modifier = Modifier.weight(0.7f)
                            )
                        }
                        OutlinedTextField(
                            value = ref,
                            onValueChange = { ref = it },
                            label = { Text(stringResource(R.string.detail_field_reference)) },
                            singleLine = true,
                            shape = RoundedCornerShape(FarzTokens.ControlRadius),
                            colors = farzTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = sender,
                            onValueChange = { sender = it },
                            label = { Text(stringResource(R.string.detail_field_sender)) },
                            singleLine = true,
                            shape = RoundedCornerShape(FarzTokens.ControlRadius),
                            colors = farzTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = recipient,
                            onValueChange = { recipient = it },
                            label = { Text(stringResource(R.string.detail_field_recipient)) },
                            singleLine = true,
                            shape = RoundedCornerShape(FarzTokens.ControlRadius),
                            colors = farzTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (row.rawOcrText.isNotBlank()) {
                            Text(
                                text = stringResource(R.string.detail_raw_ocr),
                                style = MaterialTheme.typography.labelMedium,
                                color = c.textSecondary
                            )
                            Surface(
                                shape = RoundedCornerShape(FarzTokens.ControlRadius),
                                color = c.surfaceSubtle,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = row.rawOcrText.take(600),
                                    style = MaterialTheme.typography.bodySmall.merge(FarzMonoStyle),
                                    color = c.textMuted,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                        if (corrections.isNotEmpty()) {
                            HorizontalDivider(thickness = 1.dp, color = c.divider)
                            Text(
                                text = stringResource(R.string.detail_audit_trail),
                                style = MaterialTheme.typography.labelMedium,
                                color = c.textSecondary
                            )
                            corrections.take(5).forEach { entry ->
                                val fieldLabel = stringResource(auditFieldLabelRes(entry.fieldName))
                                Text(
                                    text = "$fieldLabel: ${entry.oldValue ?: "—"} → ${entry.newValue ?: "—"}",
                                    style = MaterialTheme.typography.labelSmall.merge(FarzMonoStyle),
                                    color = c.textMuted
                                )
                            }
                        }
                        HorizontalDivider(thickness = 1.dp, color = c.divider)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FarzDangerButton(
                                text = stringResource(R.string.action_delete_permanent),
                                onClick = {
                                    viewModel.requestPermanentDeleteRows(listOf(row))
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        FarzSecondaryButton(
                            text = stringResource(R.string.action_remove_app_only),
                            onClick = {
                                viewModel.archiveSingleReceipt(row)
                                onDismiss()
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    HorizontalDivider(thickness = 1.dp, color = c.divider)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
                    ) {
                        FarzSecondaryButton(
                            text = stringResource(R.string.action_cancel),
                            onClick = onDismiss
                        )
                        FarzPrimaryButton(
                            text = stringResource(R.string.action_save),
                            onClick = {
                                viewModel.saveManualCorrection(
                                    row, bank, amount, currency, date, time, direction, ref, sender, recipient
                                )
                                onDismiss()
                            }
                        )
                    }
                }
            }
        }
    }
}

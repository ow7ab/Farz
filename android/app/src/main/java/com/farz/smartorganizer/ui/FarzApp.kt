package com.farz.smartorganizer.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.farz.smartorganizer.R
import com.farz.smartorganizer.data.local.dao.ReceiptArchiveRow
import com.farz.smartorganizer.data.local.entity.*
import com.farz.smartorganizer.engine.*
import java.util.Locale

private enum class FarzTab(val labelRes: Int, val icon: ImageVector) {
    DASHBOARD(R.string.nav_dashboard, Icons.Rounded.Dashboard),
    RECEIPTS(R.string.nav_receipts, Icons.Rounded.ReceiptLong),
    TEMPLATES(R.string.nav_templates, Icons.Rounded.Style),
    REPORTS(R.string.nav_reports, Icons.Rounded.Assessment),
    SETTINGS(R.string.nav_settings, Icons.Rounded.Settings)
}

@Composable
fun FarzApp(viewModel: FarzViewModel) {
    var activeTab by remember { mutableStateOf(FarzTab.DASHBOARD) }
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val accessState by viewModel.accessState.collectAsStateWithLifecycle()
    val deleteConsentSender by viewModel.deleteConsentSender.collectAsStateWithLifecycle()
    val needsLegacyWrite by viewModel.needsLegacyWritePermission.collectAsStateWithLifecycle()
    val isArabic = settings.language == "ar"

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshAccessState()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        // Scan runs regardless; granting POST_NOTIFICATIONS displays the background progress notification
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
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    tonalElevation = 6.dp,
                    shadowElevation = 10.dp,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FarzTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            Surface(
                                onClick = { activeTab = tab },
                                shape = RoundedCornerShape(20.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(56.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 2.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = stringResource(tab.labelRes),
                                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (activeTab) {
                FarzTab.DASHBOARD -> DashboardScreen(
                    viewModel = viewModel,
                    accessState = accessState,
                    isArabic = isArabic,
                    onRequestPermission = requestGalleryPermission,
                    onStartScan = startScanWithNotificationPrompt,
                    onNavigate = { activeTab = it }
                )
                FarzTab.RECEIPTS -> ReceiptsScreen(
                    viewModel = viewModel,
                    isArabic = isArabic
                )
                FarzTab.TEMPLATES -> TemplatesScreen(
                    viewModel = viewModel,
                    isArabic = isArabic
                )
                FarzTab.REPORTS -> ReportsScreen(
                    viewModel = viewModel,
                    isArabic = isArabic
                )
                FarzTab.SETTINGS -> SettingsScreen(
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
    onNavigate: (FarzTab) -> Unit
) {
    val analytics by viewModel.analytics.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val scan by viewModel.scanProgress.collectAsStateWithLifecycle()
    val pendingDuplicates by viewModel.pendingDuplicateCount.collectAsStateWithLifecycle()
    val indexedCount by viewModel.indexedCount.collectAsStateWithLifecycle()

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.app_brand),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stringResource(R.string.dashboard_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (accessState != GalleryAccessState.FULL_ACCESS) {
            item {
                PermissionBanner(accessState, onRequestPermission)
            }
        }

        item {
            DatePresetRow(
                selected = filter.preset,
                isArabic = isArabic,
                onSelect = { viewModel.setPreset(it) }
            )
        }

        if (scan.running) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (isArabic) "جاري فحص المعرض: ${scan.scanned} / ${scan.total} (مطابق: ${scan.matched})"
                                else "Scanning gallery: ${scan.scanned} / ${scan.total} (matched: ${scan.matched})",
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { viewModel.cancelScan() }) {
                                Text(stringResource(R.string.action_stop_scan), color = MaterialTheme.colorScheme.error)
                            }
                        }
                        if (scan.total > 0) {
                            LinearProgressIndicator(
                                progress = { (scan.scanned.toFloat() / scan.total).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        Text(
                            text = stringResource(R.string.scan_bg_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else if (scan.lastError == "no_templates") {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.28f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.scan_no_templates),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        TextButton(onClick = { onNavigate(FarzTab.TEMPLATES) }) {
                            Text(stringResource(R.string.nav_templates))
                        }
                    }
                }
            }
        }

        if (analytics.currencySummaries.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            if (isArabic) "لا توجد إيصالات مؤكدة في هذه الفترة" else "No confirmed receipts in this period",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            if (isArabic) "ابدأ بإضافة قالب إيصال ثم اضغط فحص المعرض لاستخراج الإيصالات وحساب الوارد والصادر بدقة."
                            else "Start by adding a receipt template, then scan your gallery to detect receipts and calculate totals.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(analytics.currencySummaries, key = { it.currency }) { summary ->
                CurrencySummaryCard(summary, isArabic)
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CompactStatCard(
                    label = stringResource(R.string.kpi_recognized),
                    value = analytics.confirmedReceiptCount.toString(),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        viewModel.updateFilter { it.copy(recognitionStatus = RecognitionStatus.HIGH_CONFIDENCE) }
                        onNavigate(FarzTab.RECEIPTS)
                    }
                )
                CompactStatCard(
                    label = stringResource(R.string.kpi_review),
                    value = analytics.requiresReviewCount.toString(),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        viewModel.updateFilter { it.copy(recognitionStatus = RecognitionStatus.REQUIRES_REVIEW) }
                        onNavigate(FarzTab.RECEIPTS)
                    }
                )
                CompactStatCard(
                    label = stringResource(R.string.kpi_duplicates),
                    value = pendingDuplicates.toString(),
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(FarzTab.RECEIPTS) }
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        if (accessState == GalleryAccessState.DENIED) onRequestPermission()
                        else onStartScan(false)
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(stringResource(R.string.action_scan_gallery), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { onNavigate(FarzTab.TEMPLATES) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(stringResource(R.string.action_add_template), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        item {
            Text(
                if (isArabic) "الصور المفهرسة محلياً: $indexedCount" else "Locally indexed images: $indexedCount",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.privacy_banner),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
    }
}

@Composable
private fun CurrencySummaryCard(summary: CurrencySummary, isArabic: Boolean) {
    val totalFlow = (summary.incomingMinor + summary.outgoingMinor).coerceAtLeast(1L)
    val inRatio = summary.incomingMinor.toFloat() / totalFlow.toFloat()

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(summary.currency, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.kpi_incoming), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        MoneyUtils.formatMinor(summary.incomingMinor, summary.decimals, summary.currency),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF15803D)
                    )
                    Text("${summary.incomingCount} ${if (isArabic) "عملية" else "tx"}", style = MaterialTheme.typography.labelSmall)
                }
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text(stringResource(R.string.kpi_outgoing), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        MoneyUtils.formatMinor(summary.outgoingMinor, summary.decimals, summary.currency),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFB91C1C)
                    )
                    Text("${summary.outgoingCount} ${if (isArabic) "عملية" else "tx"}", style = MaterialTheme.typography.labelSmall)
                }
            }
            // Minimal incoming/outgoing ratio bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFFB91C1C))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(inRatio.coerceIn(0f, 1f))
                        .background(Color(0xFF15803D))
                )
            }
            HorizontalDivider()
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.kpi_net), style = MaterialTheme.typography.labelLarge)
                Text(
                    MoneyUtils.formatMinor(summary.netMinor, summary.decimals, summary.currency),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (summary.netMinor >= 0L) Color(0xFF15803D) else Color(0xFFB91C1C)
                )
            }
        }
    }
}

@Composable
private fun CompactStatCard(label: String, value: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PermissionBanner(accessState: GalleryAccessState, onRequest: () -> Unit) {
    val labelRes = when (accessState) {
        GalleryAccessState.FULL_ACCESS -> R.string.perm_full
        GalleryAccessState.PARTIAL_ACCESS -> R.string.perm_partial
        GalleryAccessState.DENIED -> R.string.perm_denied
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.25f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(stringResource(labelRes), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f).padding(end = 8.dp))
            TextButton(onClick = onRequest) {
                Text(stringResource(R.string.action_grant_full_access))
            }
        }
    }
}

@Composable
private fun DatePresetRow(selected: DateRangePreset, isArabic: Boolean, onSelect: (DateRangePreset) -> Unit) {
    val labels = listOf(
        DateRangePreset.TODAY to if (isArabic) "اليوم" else "Today",
        DateRangePreset.YESTERDAY to if (isArabic) "أمس" else "Yesterday",
        DateRangePreset.LAST_7_DAYS to if (isArabic) "7 أيام" else "7 Days",
        DateRangePreset.LAST_30_DAYS to if (isArabic) "30 يوماً" else "30 Days",
        DateRangePreset.THIS_MONTH to if (isArabic) "هذا الشهر" else "This Month",
        DateRangePreset.LAST_MONTH to if (isArabic) "الشهر الماضي" else "Last Month",
        DateRangePreset.THIS_YEAR to if (isArabic) "هذه السنة" else "This Year",
        DateRangePreset.ALL to if (isArabic) "الكل" else "All"
    )
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(labels) { (preset, label) ->
            FilterChip(
                selected = selected == preset,
                onClick = { onSelect(preset) },
                label = { Text(label, maxLines = 1) }
            )
        }
    }
}

@Composable
private fun ReceiptsScreen(viewModel: FarzViewModel, isArabic: Boolean) {
    val groups by viewModel.chronologicalGroups.collectAsStateWithLifecycle()
    val filteredRows by viewModel.filteredRows.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val selectedIds by viewModel.selection.selectedIds.collectAsStateWithLifecycle()
    val duplicates by viewModel.duplicateCandidates.collectAsStateWithLifecycle()
    val deleteMessage by viewModel.deleteMessage.collectAsStateWithLifecycle()
    val pendingDuplicates = duplicates.filter { it.resolution == DuplicateResolution.PENDING }

    var activeDetailRow by remember { mutableStateOf<ReceiptArchiveRow?>(null) }
    var showArchiveConfirm by remember { mutableStateOf(false) }

    if (activeDetailRow != null) {
        ReceiptDetailDialog(
            row = activeDetailRow!!,
            viewModel = viewModel,
            isArabic = isArabic,
            onDismiss = { activeDetailRow = null }
        )
    }

    if (showArchiveConfirm) {
        AlertDialog(
            onDismissRequest = { showArchiveConfirm = false },
            title = { Text(stringResource(R.string.delete_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (isArabic) "اختر طريقة حذف ${selectedIds.size} إيصال:\n• الحذف النهائي يحذف الصور الأصلية من معرض الجهاز نهائياً (بموافقة النظام) ومن التطبيق.\n• الإزالة من التطبيق فقط تحفظ الصور الأصلية في المعرض."
                        else "Choose how to remove ${selectedIds.size} receipt(s):\n• Permanent Delete removes the original photos from your device gallery (via system confirmation) and from FARZ.\n• Remove from App Only keeps original photos untouched in your gallery."
                    )
                    Button(
                        onClick = {
                            viewModel.requestPermanentDeleteSelected()
                            showArchiveConfirm = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.action_delete_permanent))
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.bulkArchiveSelected()
                            showArchiveConfirm = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.action_remove_app_only))
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showArchiveConfirm = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp)) {
        if (deleteMessage != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(deleteMessage!!, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = { viewModel.clearDeleteMessage() }) {
                        Text(if (isArabic) "إغلاق" else "OK")
                    }
                }
            }
        }
        OutlinedTextField(
            value = filter.searchQuery,
            onValueChange = { q -> viewModel.updateFilter { it.copy(searchQuery = q) } },
            placeholder = { Text(if (isArabic) "بحث بالبنك، المرجع، المرسل، المستفيد..." else "Search bank, reference, sender, recipient...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
        DatePresetRow(filter.preset, isArabic) { viewModel.setPreset(it) }
        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = filter.direction == TransactionDirection.INCOMING,
                onClick = {
                    viewModel.updateFilter {
                        it.copy(direction = if (it.direction == TransactionDirection.INCOMING) null else TransactionDirection.INCOMING)
                    }
                },
                label = { Text(stringResource(R.string.dir_incoming)) }
            )
            FilterChip(
                selected = filter.direction == TransactionDirection.OUTGOING,
                onClick = {
                    viewModel.updateFilter {
                        it.copy(direction = if (it.direction == TransactionDirection.OUTGOING) null else TransactionDirection.OUTGOING)
                    }
                },
                label = { Text(stringResource(R.string.dir_outgoing)) }
            )
            FilterChip(
                selected = filter.recognitionStatus == RecognitionStatus.REQUIRES_REVIEW,
                onClick = {
                    viewModel.updateFilter {
                        it.copy(recognitionStatus = if (it.recognitionStatus == RecognitionStatus.REQUIRES_REVIEW) null else RecognitionStatus.REQUIRES_REVIEW)
                    }
                },
                label = { Text(stringResource(R.string.status_review)) }
            )
        }

        if (selectedIds.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${selectedIds.size}", fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp))
                    TextButton(onClick = { viewModel.bulkSetDirection(TransactionDirection.INCOMING) }) { Text(stringResource(R.string.dir_incoming)) }
                    TextButton(onClick = { viewModel.bulkSetDirection(TransactionDirection.OUTGOING) }) { Text(stringResource(R.string.dir_outgoing)) }
                    TextButton(onClick = { viewModel.exportReport("CSV", selectedOnly = true) }) { Text("CSV") }
                    TextButton(onClick = { showArchiveConfirm = true }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
                    TextButton(onClick = { viewModel.selection.clear() }) { Text(stringResource(R.string.action_cancel)) }
                }
            }
        } else if (filteredRows.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TextButton(onClick = { viewModel.selection.selectAll(filteredRows.map { it.transactionId }) }) {
                    Text(if (isArabic) "تحديد الكل" else "Select All")
                }
                TextButton(onClick = { viewModel.selection.selectByDirection(filteredRows, TransactionDirection.INCOMING) }) {
                    Text(if (isArabic) "الوارد فقط" else "Select Incoming")
                }
                TextButton(onClick = { viewModel.selection.selectByDirection(filteredRows, TransactionDirection.OUTGOING) }) {
                    Text(if (isArabic) "الصادر فقط" else "Select Outgoing")
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            if (pendingDuplicates.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "${if (isArabic) "إيصالات مشتبه بتكرارها:" else "Suspected duplicates:"} ${pendingDuplicates.size}",
                                fontWeight = FontWeight.Bold
                            )
                            pendingDuplicates.take(3).forEach { cand ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${cand.matchReason} (${(cand.similarityScore * 100).toInt()}%)", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                                    TextButton(onClick = { viewModel.resolveDuplicate(cand, confirmDuplicate = true) }) {
                                        Text(if (isArabic) "تكرار" else "Exclude")
                                    }
                                    TextButton(onClick = { viewModel.resolveDuplicate(cand, confirmDuplicate = false) }) {
                                        Text(if (isArabic) "مختلف" else "Keep")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (groups.isEmpty()) {
                item {
                    Text(
                        if (isArabic) "لا توجد إيصالات مطابقة للبحث أو الفلتر الحالي." else "No receipts match the current filter.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                }
            } else {
                groups.forEach { yearGroup ->
                    item(key = "y-${yearGroup.year}") {
                        Text(yearGroup.year, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
                    }
                    yearGroup.months.forEach { monthGroup ->
                        item(key = "m-${monthGroup.month}") {
                            Text(monthGroup.month, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        monthGroup.days.forEach { dayGroup ->
                            item(key = "d-${dayGroup.day}") {
                                Text(dayGroup.day, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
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

@Composable
private fun ReceiptCard(
    row: ReceiptArchiveRow,
    isSelected: Boolean,
    isArabic: Boolean,
    onClick: () -> Unit,
    onToggleSelect: () -> Unit
) {
    val dirColor = when (row.direction) {
        TransactionDirection.INCOMING -> Color(0xFF15803D)
        TransactionDirection.OUTGOING -> Color(0xFFB91C1C)
        TransactionDirection.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = isSelected, onCheckedChange = { onToggleSelect() })
            AsyncImage(
                model = row.uriString,
                contentDescription = row.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp))
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(row.bankName ?: (if (isArabic) "بنك غير معروف" else "Unknown Bank"), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${row.transactionDate ?: if (isArabic) "تاريخ مفقود" else "Missing date"} · ${row.referenceNumber ?: "—"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${(row.confidence * 100).toInt()}% · ${row.recognitionStatus.name}" +
                        if (row.isDuplicateExcluded) " · DUP" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (row.requiresReview) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    row.amountMinor?.let { MoneyUtils.formatMinor(it, row.currencyDecimals, row.currency) } ?: "—",
                    fontWeight = FontWeight.Bold,
                    color = dirColor,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    when (row.direction) {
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
private fun ReceiptDetailDialog(
    row: ReceiptArchiveRow,
    viewModel: FarzViewModel,
    isArabic: Boolean,
    onDismiss: () -> Unit
) {
    val corrections by viewModel.observeCorrections(row.transactionId).collectAsStateWithLifecycle(emptyList())
    var bank by remember(row) { mutableStateOf(row.bankName.orEmpty()) }
    var amount by remember(row) { mutableStateOf(row.amountMinor?.let { MoneyUtils.toExactDecimalString(it, row.currencyDecimals) }.orEmpty()) }
    var currency by remember(row) { mutableStateOf(row.currency ?: "SAR") }
    var date by remember(row) { mutableStateOf(row.transactionDate.orEmpty()) }
    var time by remember(row) { mutableStateOf(row.transactionTime.orEmpty()) }
    var ref by remember(row) { mutableStateOf(row.referenceNumber.orEmpty()) }
    var sender by remember(row) { mutableStateOf(row.senderName.orEmpty()) }
    var recipient by remember(row) { mutableStateOf(row.recipientName.orEmpty()) }
    var direction by remember(row) { mutableStateOf(row.direction) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isArabic) "تفاصيل الإيصال والتصحيح" else "Receipt Details & Correction") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AsyncImage(
                    model = row.uriString,
                    contentDescription = row.displayName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(12.dp))
                )
                Text(
                    String.format(
                        Locale.US,
                        "Confidence: %d%% (Visual %d%% · Layout %d%% · dHash %d%% · OCR %d%%)",
                        (row.confidence * 100).toInt(),
                        (row.visualScore * 100).toInt(),
                        (row.layoutScore * 100).toInt(),
                        (row.hashScore * 100).toInt(),
                        (row.ocrScore * 100).toInt()
                    ),
                    style = MaterialTheme.typography.labelSmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TransactionDirection.entries.forEach { d ->
                        FilterChip(
                            selected = direction == d,
                            onClick = { direction = d },
                            label = { Text(d.name) }
                        )
                    }
                }
                OutlinedTextField(value = bank, onValueChange = { bank = it }, label = { Text(if (isArabic) "البنك" else "Bank") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text(if (isArabic) "المبلغ" else "Amount") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = currency, onValueChange = { currency = it }, label = { Text(if (isArabic) "العملة" else "Currency") }, singleLine = true, modifier = Modifier.weight(0.7f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("yyyy-MM-dd") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = time, onValueChange = { time = it }, label = { Text("HH:mm") }, singleLine = true, modifier = Modifier.weight(0.7f))
                }
                OutlinedTextField(value = ref, onValueChange = { ref = it }, label = { Text(if (isArabic) "المرجع" else "Reference") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = sender, onValueChange = { sender = it }, label = { Text(if (isArabic) "المرسل" else "Sender") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = recipient, onValueChange = { recipient = it }, label = { Text(if (isArabic) "المستفيد" else "Recipient") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (row.rawOcrText.isNotBlank()) {
                    Text(if (isArabic) "النص الخام (OCR):" else "Raw OCR Text:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Text(row.rawOcrText.take(600), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (corrections.isNotEmpty()) {
                    HorizontalDivider()
                    Text(if (isArabic) "سجل التعديلات:" else "Audit Trail:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    corrections.take(5).forEach { c ->
                        Text("${c.fieldName}: ${c.oldValue ?: "—"} → ${c.newValue ?: "—"}", style = MaterialTheme.typography.labelSmall)
                    }
                }
                HorizontalDivider()
                OutlinedButton(
                    onClick = {
                        viewModel.requestPermanentDeleteRows(listOf(row))
                        onDismiss()
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.action_delete_permanent))
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                viewModel.saveManualCorrection(row, bank, amount, currency, date, time, direction, ref, sender, recipient)
                onDismiss()
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
private fun TemplatesScreen(viewModel: FarzViewModel, isArabic: Boolean) {
    val templates by viewModel.templates.collectAsStateWithLifecycle()
    val samples by viewModel.samples.collectAsStateWithLifecycle()
    var showAddDialog by remember { mutableStateOf(false) }
    var editingTemplate by remember { mutableStateOf<ReceiptTemplateEntity?>(null) }

    if (showAddDialog || editingTemplate != null) {
        TemplateEditorDialog(
            existing = editingTemplate,
            isArabic = isArabic,
            onDismiss = {
                showAddDialog = false
                editingTemplate = null
            },
            onSave = { name, bank, dir, desc, threshold, uris, replace ->
                viewModel.createOrUpdateTemplate(editingTemplate?.id, name, bank, dir, desc, threshold, uris, replace)
                showAddDialog = false
                editingTemplate = null
            }
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.nav_templates), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Button(onClick = { showAddDialog = true }, shape = RoundedCornerShape(14.dp)) {
                    Text(stringResource(R.string.action_add_template))
                }
            }
        }

        if (templates.isEmpty()) {
            item {
                Text(
                    if (isArabic) "أضف صورة إيصال كقالب مرجعي ليتمكن التطبيق من البحث عن الإيصالات المشابهة في المعرض."
                    else "Add a sample receipt image so FARZ can recognize matching receipts across your gallery.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(templates, key = { it.id }) { tpl ->
            val tplSamples = samples.filter { it.templateId == tpl.id }
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tpl.name, fontWeight = FontWeight.Bold)
                            Text("${tpl.bankName} · ${tpl.direction.name} · ${(tpl.sensitivityThreshold * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = tpl.enabled, onCheckedChange = { viewModel.toggleTemplate(tpl) })
                    }
                    if (tplSamples.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(tplSamples, key = { it.id }) { s ->
                                AsyncImage(
                                    model = s.uriString,
                                    contentDescription = s.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(10.dp))
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { editingTemplate = tpl }) { Text(stringResource(R.string.action_edit)) }
                        TextButton(onClick = { viewModel.deleteTemplate(tpl) }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TemplateEditorDialog(
    existing: ReceiptTemplateEntity?,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, TransactionDirection, String, Float, List<Uri>, Boolean) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var bankName by remember { mutableStateOf(existing?.bankName.orEmpty()) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var direction by remember { mutableStateOf(existing?.direction ?: TransactionDirection.OUTGOING) }
    var threshold by remember { mutableFloatStateOf(existing?.sensitivityThreshold ?: 0.70f) }
    var selectedUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var replaceSamples by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        selectedUris = uris
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) stringResource(R.string.action_add_template) else stringResource(R.string.action_edit)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(if (isArabic) "اسم القالب" else "Template Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = bankName, onValueChange = { bankName = it }, label = { Text(if (isArabic) "اسم البنك" else "Bank Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text(if (isArabic) "وصف (اختياري)" else "Description (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TransactionDirection.entries.forEach { d ->
                        FilterChip(selected = direction == d, onClick = { direction = d }, label = { Text(d.name) })
                    }
                }
                Text("${if (isArabic) "حساسية المطابقة:" else "Threshold:"} ${(threshold * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                Slider(value = threshold, onValueChange = { threshold = it }, valueRange = 0.50f..0.92f)
                OutlinedButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (selectedUris.isEmpty()) (if (isArabic) "اختر صور عينات الإيصال" else "Pick Receipt Samples") else "${selectedUris.size} selected")
                }
                if (existing != null && selectedUris.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = replaceSamples, onCheckedChange = { replaceSamples = it })
                        Text(if (isArabic) "استبدال العينات السابقة" else "Replace previous samples", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, bankName, direction, description, threshold, selectedUris, replaceSamples) }) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
private fun ReportsScreen(viewModel: FarzViewModel, isArabic: Boolean) {
    val analytics by viewModel.analytics.collectAsStateWithLifecycle()
    val filteredRows by viewModel.filteredRows.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val exportMessage by viewModel.exportMessage.collectAsStateWithLifecycle()
    val history by viewModel.scanHistory.collectAsStateWithLifecycle()

    var breakdownMode by remember { mutableIntStateOf(7) } // 10=daily, 7=monthly, 4=yearly
    val breakdowns = remember(filteredRows, breakdownMode) {
        FinancialAnalyticsEngine.buildPeriodBreakdown(filteredRows, breakdownMode)
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(stringResource(R.string.nav_reports), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        item {
            DatePresetRow(filter.preset, isArabic) { viewModel.setPreset(it) }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { viewModel.exportReport("PDF") }, modifier = Modifier.weight(1f)) { Text("PDF") }
                Button(onClick = { viewModel.exportReport("CSV") }, modifier = Modifier.weight(1f)) { Text("CSV") }
                Button(onClick = { viewModel.exportReport("XLSX") }, modifier = Modifier.weight(1f)) { Text("XLSX") }
            }
            if (exportMessage != null) {
                Text(exportMessage!!, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
        items(analytics.currencySummaries, key = { it.currency }) { summary ->
            CurrencySummaryCard(summary, isArabic)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = breakdownMode == 10, onClick = { breakdownMode = 10 }, label = { Text(if (isArabic) "يومي" else "Daily") })
                FilterChip(selected = breakdownMode == 7, onClick = { breakdownMode = 7 }, label = { Text(if (isArabic) "شهري" else "Monthly") })
                FilterChip(selected = breakdownMode == 4, onClick = { breakdownMode = 4 }, label = { Text(if (isArabic) "سنوي" else "Yearly") })
            }
        }
        items(breakdowns, key = { "${it.periodKey}-${it.currency}" }) { b ->
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("${b.periodKey} · ${b.currency}", fontWeight = FontWeight.SemiBold)
                        Text("${b.count} ${if (isArabic) "عملية" else "tx"}", style = MaterialTheme.typography.labelSmall)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("+${MoneyUtils.formatMinor(b.incomingMinor, b.decimals)}", color = Color(0xFF15803D), style = MaterialTheme.typography.labelSmall)
                        Text("-${MoneyUtils.formatMinor(b.outgoingMinor, b.decimals)}", color = Color(0xFFB91C1C), style = MaterialTheme.typography.labelSmall)
                        Text(MoneyUtils.formatMinor(b.netMinor, b.decimals, b.currency), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        if (history.isNotEmpty()) {
            item {
                HorizontalDivider()
                Text(if (isArabic) "سجل الفحص:" else "Scan History:", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            items(history.take(5), key = { it.id }) { h ->
                Text("${h.status} · scanned=${h.scannedCount} · matched=${h.matchedReceiptsCount} · review=${h.requiresReviewCount} · skipped=${h.skippedUnchangedCount}", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    viewModel: FarzViewModel,
    accessState: GalleryAccessState,
    isArabic: Boolean,
    onRequestPermission: () -> Unit,
    onStartScan: (Boolean) -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val bankProfiles by viewModel.bankProfiles.collectAsStateWithLifecycle()
    var showClearConfirm by remember { mutableStateOf(false) }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(stringResource(R.string.action_clear_all)) },
            text = {
                Text(
                    if (isArabic) "سيتم حذف جميع القوالب والإيصالات وسجل التعديلات المخزنة محلياً في التطبيق فقط."
                    else "All locally saved templates, receipts, transactions, and audit logs will be permanently deleted."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearAllLocalData()
                    showClearConfirm = false
                }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(stringResource(R.string.nav_settings), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        item {
            PermissionBanner(accessState, onRequestPermission)
        }
        item {
            Button(onClick = { onStartScan(true) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.action_full_rescan))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (isArabic) "الوضع الداكن" else "Dark Theme")
                Switch(checked = settings.darkMode, onCheckedChange = { viewModel.setDarkMode(it) })
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (isArabic) "اللغة: العربية (RTL)" else "Language: English (LTR)")
                OutlinedButton(onClick = { viewModel.setLanguage(if (isArabic) "en" else "ar") }) {
                    Text(if (isArabic) "English" else "العربية")
                }
            }
        }
        item {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f), modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (isArabic)
                        "الخصوصية والعمل دون إنترنت: جميع الصور والنصوص تبقى داخل جهازك فقط. ملاحظة تقنية: محرك ML Kit المدمج يدعم النص اللاتيني دون اتصال بدقة عالية، بينما قد تتطلب الإيصالات العربية بالكامل مراجعة يدوية أو إضافة نموذج OCR عربي محلي."
                    else
                        "Privacy & Offline: All images and OCR text stay strictly on-device. Technical note: bundled ML Kit Text Recognition supports Latin script offline; Arabic-only receipts may require manual review or an added offline Arabic OCR model.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
        item {
            HorizontalDivider()
            Text(if (isArabic) "ملفات البنوك المدعومة" else "Supported Bank Profiles", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        items(bankProfiles, key = { it.id }) { profile ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(if (isArabic) profile.displayNameAr else profile.displayName, style = MaterialTheme.typography.bodyMedium)
                    Text("${profile.defaultCurrency} · ${profile.bankKey}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = profile.enabled, onCheckedChange = { viewModel.toggleBankProfile(profile) })
            }
        }
        item {
            Button(
                onClick = { showClearConfirm = true },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.action_clear_all))
            }
        }
    }
}

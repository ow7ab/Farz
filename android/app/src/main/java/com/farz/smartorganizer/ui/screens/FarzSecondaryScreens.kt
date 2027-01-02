package com.farz.smartorganizer.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.farz.smartorganizer.BuildConfig
import com.farz.smartorganizer.R
import com.farz.smartorganizer.data.local.dao.ReceiptArchiveRow
import com.farz.smartorganizer.data.local.entity.*
import com.farz.smartorganizer.engine.*
import com.farz.smartorganizer.ui.*
import com.farz.smartorganizer.ui.components.*
import com.farz.smartorganizer.ui.theme.FarzMonoStyle
import com.farz.smartorganizer.ui.theme.FarzTheme
import com.farz.smartorganizer.ui.theme.FarzTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun formatEpochMillis(millis: Long): String {
    if (millis <= 0L) return "—"
    return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(millis))
}

/**
 * Web-master equivalent of `CategoriesScreen.tsx` adapted for receipt templates.
 */
@Composable
fun TemplatesScreen(
    viewModel: FarzViewModel,
    isArabic: Boolean,
    onAddTemplate: () -> Unit,
    onEditTemplate: (ReceiptTemplateEntity) -> Unit
) {
    val c = FarzTheme.colors
    val templates by viewModel.templates.collectAsStateWithLifecycle()
    val samples by viewModel.samples.collectAsStateWithLifecycle()
    val archiveRows by viewModel.archiveRows.collectAsStateWithLifecycle()

    var pendingDelete by remember { mutableStateOf<ReceiptTemplateEntity?>(null) }
    var activeSampleTargetId by remember { mutableStateOf<String?>(null) }

    val addSamplesPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        val targetId = activeSampleTargetId
        if (targetId != null && uris.isNotEmpty()) {
            viewModel.addSamplesToTemplate(targetId, uris)
        }
        activeSampleTargetId = null
    }

    if (pendingDelete != null) {
        val tpl = pendingDelete!!
        FarzConfirmDialog(
            title = stringResource(R.string.templates_delete_title),
            description = stringResource(R.string.templates_delete_desc, tpl.name),
            confirmLabel = stringResource(R.string.action_delete),
            cancelLabel = stringResource(R.string.action_cancel),
            destructive = true,
            onConfirm = {
                viewModel.deleteTemplate(tpl)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }

    val templateCardContent: @Composable (ReceiptTemplateEntity) -> Unit = { tpl ->
        val tplSamples = samples.filter { it.templateId == tpl.id }
        val matchCount = archiveRows.count { it.templateId == tpl.id }
        var sliderThreshold by remember(tpl.id, tpl.sensitivityThreshold) {
            mutableFloatStateOf(tpl.sensitivityThreshold)
        }

        FarzCard(padding = FarzTokens.CardPaddingLg) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onEditTemplate(tpl) }
                        .padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = tpl.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (tpl.description.isNotBlank()) {
                        Text(
                            text = tpl.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FarzStatusBadge(
                            text = tpl.bankName,
                            tone = FarzBadgeTone.NEUTRAL
                        )
                        FarzStatusBadge(
                            text = when (tpl.direction) {
                                TransactionDirection.INCOMING -> stringResource(R.string.dir_incoming)
                                TransactionDirection.OUTGOING -> stringResource(R.string.dir_outgoing)
                                TransactionDirection.UNKNOWN -> stringResource(R.string.dir_unknown)
                            },
                            tone = when (tpl.direction) {
                                TransactionDirection.INCOMING -> FarzBadgeTone.EMERALD
                                TransactionDirection.OUTGOING -> FarzBadgeTone.RED
                                TransactionDirection.UNKNOWN -> FarzBadgeTone.NEUTRAL
                            }
                        )
                    }
                    Text(
                        text = stringResource(R.string.templates_match_stats, matchCount, tplSamples.size),
                        style = MaterialTheme.typography.labelSmall.merge(FarzMonoStyle),
                        color = c.textSubtle,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = { viewModel.toggleTemplate(tpl) },
                        shape = RoundedCornerShape(FarzTokens.ControlRadius),
                        color = if (tpl.enabled) c.successBg else c.surfaceSubtle,
                        border = BorderStroke(1.dp, if (tpl.enabled) c.successBorder else c.border)
                    ) {
                        Text(
                            text = if (tpl.enabled) stringResource(R.string.common_enabled) else stringResource(R.string.common_disabled),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (tpl.enabled) c.successText else c.textMuted,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    IconButton(
                        onClick = { onEditTemplate(tpl) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.action_edit),
                            tint = c.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = { pendingDelete = tpl },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = c.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(thickness = 1.dp, color = c.divider)
            Spacer(modifier = Modifier.height(10.dp))

            // Inline confidence threshold slider matching Web CategoriesScreen
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.templates_threshold_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textMuted
                )
                Text(
                    text = "${(sliderThreshold * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium.merge(FarzMonoStyle),
                    fontWeight = FontWeight.SemiBold,
                    color = c.textPrimary
                )
            }
            Slider(
                value = sliderThreshold,
                onValueChange = { sliderThreshold = it },
                onValueChangeFinished = { viewModel.updateTemplateThreshold(tpl, sliderThreshold) },
                valueRange = 0.50f..0.92f,
                colors = SliderDefaults.colors(
                    thumbColor = c.accentFill,
                    activeTrackColor = c.accentFill,
                    inactiveTrackColor = c.border
                )
            )

            // Sample thumbnail strip with dashed "+ Add" tile
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                items(tplSamples, key = { it.id }) { sample ->
                    Box(modifier = Modifier.size(64.dp)) {
                        AsyncImage(
                            model = sample.uriString,
                            contentDescription = sample.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(FarzTokens.TileRadius))
                                .border(1.dp, c.border, RoundedCornerShape(FarzTokens.TileRadius))
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(3.dp)
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.65f))
                                .clickable { viewModel.deleteSample(sample.id) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
                item {
                    val dashColor = if (c.isDark) c.inputBorder else Color(0xFFCBD5E1)
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(FarzTokens.TileRadius))
                            .background(c.surfaceSubtle)
                            .drawBehind {
                                drawRoundRect(
                                    color = dashColor,
                                    cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                                    style = Stroke(
                                        width = 1.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                                    )
                                )
                            }
                            .clickable {
                                activeSampleTargetId = tpl.id
                                addSamplesPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = c.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.common_add),
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textMuted
                            )
                        }
                    }
                }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 700.dp
        val hPad = if (isWide) FarzTokens.ScreenPaddingWide else FarzTokens.ScreenPadding

        LazyColumn(
            contentPadding = PaddingValues(horizontal = hPad, vertical = if (isWide) 24.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (isWide) 20.dp else 14.dp)
        ) {
            item {
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(
                            modifier = Modifier.weight(1f).padding(end = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.nav_templates),
                                style = MaterialTheme.typography.headlineMedium,
                                color = c.textPrimary
                            )
                            Text(
                                text = stringResource(R.string.templates_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.textMuted
                            )
                        }
                        FarzPrimaryButton(
                            text = stringResource(R.string.action_add_template),
                            icon = Icons.Rounded.Add,
                            onClick = onAddTemplate
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.nav_templates),
                                style = MaterialTheme.typography.headlineMedium,
                                color = c.textPrimary
                            )
                            Text(
                                text = stringResource(R.string.templates_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.textMuted
                            )
                        }
                        FarzPrimaryButton(
                            text = stringResource(R.string.action_add_template),
                            icon = Icons.Rounded.Add,
                            onClick = onAddTemplate
                        )
                    }
                }
            }

            if (templates.isEmpty()) {
                item {
                    FarzEmptyState(
                        title = stringResource(R.string.templates_empty_title),
                        description = stringResource(R.string.templates_empty_desc),
                        icon = Icons.Rounded.Style,
                        actionLabel = stringResource(R.string.action_add_template),
                        onAction = onAddTemplate
                    )
                }
            } else if (isWide) {
                items(templates.chunked(2)) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        pair.forEach { tpl ->
                            Box(modifier = Modifier.weight(1f)) {
                                templateCardContent(tpl)
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                items(templates, key = { it.id }) { tpl ->
                    templateCardContent(tpl)
                }
            }
        }
    }
}

/**
 * Web-master equivalent of `AddTemplateScreen.tsx` (dedicated form screen instead of cramped dialog).
 */
@Composable
fun AddTemplateScreen(
    existing: ReceiptTemplateEntity?,
    viewModel: FarzViewModel,
    isArabic: Boolean,
    onDone: () -> Unit
) {
    val c = FarzTheme.colors
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var bankName by remember(existing) { mutableStateOf(existing?.bankName.orEmpty()) }
    var description by remember(existing) { mutableStateOf(existing?.description.orEmpty()) }
    var direction by remember(existing) { mutableStateOf(existing?.direction ?: TransactionDirection.OUTGOING) }
    var threshold by remember(existing) { mutableFloatStateOf(existing?.sensitivityThreshold ?: 0.70f) }
    var selectedUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var replaceSamples by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedUris = (selectedUris + uris).distinct()
        }
    }

    val canSave = name.isNotBlank() && bankName.isNotBlank()

    LazyColumn(
        contentPadding = PaddingValues(FarzTokens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onDone)
                        .padding(vertical = 2.dp, horizontal = 2.dp)
                ) {
                    Icon(
                        imageVector = if (isArabic) Icons.Rounded.ChevronRight else Icons.Rounded.ChevronLeft,
                        contentDescription = null,
                        tint = c.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.nav_templates),
                        style = MaterialTheme.typography.labelLarge,
                        color = c.textMuted
                    )
                }
                Text(
                    text = if (existing == null) stringResource(R.string.action_add_template) else stringResource(R.string.action_edit),
                    style = MaterialTheme.typography.headlineMedium,
                    color = c.textPrimary
                )
                Text(
                    text = stringResource(R.string.add_template_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textMuted
                )
            }
        }

        item {
            FarzCard(padding = 18.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.add_template_name_label)) },
                        placeholder = { Text(stringResource(R.string.add_template_name_hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(FarzTokens.ControlRadius),
                        colors = farzTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = bankName,
                        onValueChange = { bankName = it },
                        label = { Text(stringResource(R.string.add_template_bank_label)) },
                        placeholder = { Text(stringResource(R.string.add_template_bank_hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(FarzTokens.ControlRadius),
                        colors = farzTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.add_template_direction_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = c.textSecondary
                        )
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
                    }

                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text(stringResource(R.string.add_template_desc_label)) },
                        singleLine = true,
                        shape = RoundedCornerShape(FarzTokens.ControlRadius),
                        colors = farzTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.templates_threshold_label),
                                style = MaterialTheme.typography.labelLarge,
                                color = c.textSecondary
                            )
                            Text(
                                text = "${(threshold * 100).toInt()}%",
                                style = MaterialTheme.typography.labelLarge.merge(FarzMonoStyle),
                                fontWeight = FontWeight.Bold,
                                color = c.accent
                            )
                        }
                        Slider(
                            value = threshold,
                            onValueChange = { threshold = it },
                            valueRange = 0.50f..0.92f,
                            colors = SliderDefaults.colors(
                                thumbColor = c.accentFill,
                                activeTrackColor = c.accentFill,
                                inactiveTrackColor = c.border
                            )
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.add_template_samples_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = c.textSecondary
                        )
                        FarzSecondaryButton(
                            text = if (selectedUris.isEmpty()) {
                                stringResource(R.string.add_template_pick_samples)
                            } else {
                                stringResource(R.string.add_template_add_more_samples, selectedUris.size)
                            },
                            icon = Icons.Rounded.Image,
                            onClick = {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (selectedUris.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(selectedUris, key = { it.toString() }) { uri ->
                                    Box(modifier = Modifier.size(72.dp)) {
                                        AsyncImage(
                                            model = uri,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(FarzTokens.TileRadius))
                                                .border(1.dp, c.border, RoundedCornerShape(FarzTokens.TileRadius))
                                        )
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.68f))
                                                .clickable { selectedUris = selectedUris.filterNot { it == uri } },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (existing != null && selectedUris.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable { replaceSamples = !replaceSamples }
                            ) {
                                Checkbox(checked = replaceSamples, onCheckedChange = { replaceSamples = it })
                                Text(
                                    text = stringResource(R.string.add_template_replace_samples),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary
                                )
                            }
                        }
                    }

                    HorizontalDivider(thickness = 1.dp, color = c.divider)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
                    ) {
                        FarzSecondaryButton(
                            text = stringResource(R.string.action_cancel),
                            onClick = onDone
                        )
                        FarzPrimaryButton(
                            text = stringResource(R.string.action_save),
                            enabled = canSave,
                            onClick = {
                                viewModel.createOrUpdateTemplate(
                                    existingId = existing?.id,
                                    name = name,
                                    bankName = bankName,
                                    direction = direction,
                                    description = description,
                                    threshold = threshold,
                                    sampleUris = selectedUris,
                                    replaceExistingSamples = replaceSamples
                                )
                                onDone()
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Web-master styled Reports & Analytics screen preserving PDF / CSV / XLSX export and exact integer math.
 */
@Composable
fun ReportsScreen(
    viewModel: FarzViewModel,
    isArabic: Boolean,
    onOpenScanHistory: () -> Unit
) {
    val c = FarzTheme.colors
    val analytics by viewModel.analytics.collectAsStateWithLifecycle()
    val filteredRows by viewModel.filteredRows.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val exportMessage by viewModel.exportMessage.collectAsStateWithLifecycle()
    val exportIsError by viewModel.exportIsError.collectAsStateWithLifecycle()
    val history by viewModel.scanHistory.collectAsStateWithLifecycle()

    var breakdownMode by remember { mutableIntStateOf(7) } // 10=daily, 7=monthly, 4=yearly
    val breakdowns = remember(filteredRows, breakdownMode) {
        FinancialAnalyticsEngine.buildPeriodBreakdown(filteredRows, breakdownMode)
    }

    LazyColumn(
        contentPadding = PaddingValues(FarzTokens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.nav_reports),
                    style = MaterialTheme.typography.headlineMedium,
                    color = c.textPrimary
                )
                Text(
                    text = stringResource(R.string.reports_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textMuted
                )
            }
        }

        item {
            DatePresetRow(filter.preset, isArabic) { viewModel.setPreset(it) }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FarzPrimaryButton(
                    text = "PDF",
                    icon = Icons.Rounded.Upload,
                    onClick = { viewModel.exportReport("PDF") },
                    modifier = Modifier.weight(1f)
                )
                FarzSecondaryButton(
                    text = "CSV",
                    onClick = { viewModel.exportReport("CSV") },
                    modifier = Modifier.weight(1f)
                )
                FarzSecondaryButton(
                    text = "XLSX",
                    onClick = { viewModel.exportReport("XLSX") },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (exportMessage != null) {
            item {
                FarzInlineFeedbackBanner(
                    message = exportMessage!!,
                    tone = if (exportIsError) FarzBadgeTone.RED else FarzBadgeTone.EMERALD,
                    onDismiss = { viewModel.clearExportMessage() }
                )
            }
        }

        if (analytics.currencySummaries.isEmpty()) {
            item {
                FarzEmptyState(
                    title = stringResource(R.string.reports_empty_title),
                    description = stringResource(R.string.reports_empty_desc),
                    icon = Icons.Rounded.Assessment
                )
            }
        } else {
            items(analytics.currencySummaries, key = { it.currency }) { summary ->
                CurrencySummaryCard(summary, isArabic)
            }
        }

        item {
            FarzSectionHeader(
                title = stringResource(R.string.reports_breakdown_title)
            )
            Spacer(modifier = Modifier.height(8.dp))
            FarzSegmentedToggle(
                options = listOf(
                    10 to stringResource(R.string.reports_daily),
                    7 to stringResource(R.string.reports_monthly),
                    4 to stringResource(R.string.reports_yearly)
                ),
                selected = breakdownMode,
                onSelect = { breakdownMode = it }
            )
        }

        if (breakdowns.isNotEmpty()) {
            item {
                FarzCard(padding = 0.dp) {
                    breakdowns.forEachIndexed { index, b ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${b.periodKey} · ${b.currency}",
                                    style = MaterialTheme.typography.titleSmall.merge(FarzMonoStyle),
                                    color = c.textPrimary
                                )
                                Text(
                                    text = "${b.count} ${stringResource(R.string.common_tx_unit)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textMuted
                                )
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = "+${MoneyUtils.formatMinor(b.incomingMinor, b.decimals)}",
                                    style = MaterialTheme.typography.labelSmall.merge(FarzMonoStyle),
                                    color = c.successText
                                )
                                Text(
                                    text = "-${MoneyUtils.formatMinor(b.outgoingMinor, b.decimals)}",
                                    style = MaterialTheme.typography.labelSmall.merge(FarzMonoStyle),
                                    color = c.dangerText
                                )
                                Text(
                                    text = MoneyUtils.formatMinor(b.netMinor, b.decimals, b.currency),
                                    style = MaterialTheme.typography.labelMedium.merge(FarzMonoStyle),
                                    fontWeight = FontWeight.Bold,
                                    color = if (b.netMinor >= 0L) c.successText else c.dangerText
                                )
                            }
                        }
                        if (index < breakdowns.lastIndex) {
                            HorizontalDivider(thickness = 1.dp, color = c.divider)
                        }
                    }
                }
            }
        }

        if (history.isNotEmpty()) {
            item {
                FarzSectionHeader(
                    title = stringResource(R.string.nav_scan_history),
                    actionLabel = stringResource(R.string.common_view_all),
                    onAction = onOpenScanHistory
                )
            }
        }
    }
}

/**
 * Web-master equivalent of `GlobalSearchScreen.tsx` (previously missing in Android).
 */
@Composable
fun GlobalSearchScreen(
    viewModel: FarzViewModel,
    isArabic: Boolean,
    onEditTemplate: (ReceiptTemplateEntity) -> Unit
) {
    val c = FarzTheme.colors
    val archiveRows by viewModel.archiveRows.collectAsStateWithLifecycle()
    val templates by viewModel.templates.collectAsStateWithLifecycle()

    var query by remember { mutableStateOf("") }
    var scope by remember { mutableStateOf("all") } // all | receipts | templates
    var directionFilter by remember { mutableStateOf<TransactionDirection?>(null) }
    var activeDetailRow by remember { mutableStateOf<ReceiptArchiveRow?>(null) }

    if (activeDetailRow != null) {
        ReceiptDetailDialog(
            row = activeDetailRow!!,
            viewModel = viewModel,
            isArabic = isArabic,
            onDismiss = { activeDetailRow = null }
        )
    }

    val q = query.trim().lowercase(Locale.ROOT)
    val matchingReceipts = remember(archiveRows, q, scope, directionFilter) {
        if (scope == "templates") emptyList()
        else archiveRows.filter { r ->
            if (directionFilter != null && r.direction != directionFilter) return@filter false
            if (q.isEmpty()) return@filter true
            val hay = listOfNotNull(
                r.bankName,
                r.referenceNumber,
                r.senderName,
                r.recipientName,
                r.currency,
                r.transactionDate,
                r.displayName,
                r.rawOcrText
            ).joinToString(" ").lowercase(Locale.ROOT)
            hay.contains(q)
        }
    }

    val matchingTemplates = remember(templates, q, scope, directionFilter) {
        if (scope == "receipts") emptyList()
        else templates.filter { t ->
            if (directionFilter != null && t.direction != directionFilter) return@filter false
            if (q.isEmpty()) return@filter true
            "${t.name} ${t.bankName} ${t.description}".lowercase(Locale.ROOT).contains(q)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(FarzTokens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.nav_search),
                    style = MaterialTheme.typography.headlineMedium,
                    color = c.textPrimary
                )
                Text(
                    text = stringResource(R.string.search_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textMuted
                )
            }
        }

        item {
            FarzCard(padding = 14.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = {
                            Text(stringResource(R.string.search_placeholder))
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = c.textSubtle)
                        },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = null, tint = c.textSubtle)
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(FarzTokens.ControlRadius),
                        colors = farzTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    FarzSegmentedToggle(
                        options = listOf(
                            "all" to stringResource(R.string.common_all),
                            "receipts" to stringResource(R.string.nav_receipts),
                            "templates" to stringResource(R.string.nav_templates)
                        ),
                        selected = scope,
                        onSelect = { scope = it }
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FarzFilterChipButton(
                            label = stringResource(R.string.dir_incoming),
                            selected = directionFilter == TransactionDirection.INCOMING,
                            onClick = {
                                directionFilter = if (directionFilter == TransactionDirection.INCOMING) null else TransactionDirection.INCOMING
                            }
                        )
                        FarzFilterChipButton(
                            label = stringResource(R.string.dir_outgoing),
                            selected = directionFilter == TransactionDirection.OUTGOING,
                            onClick = {
                                directionFilter = if (directionFilter == TransactionDirection.OUTGOING) null else TransactionDirection.OUTGOING
                            }
                        )
                        if (query.isNotEmpty() || directionFilter != null || scope != "all") {
                            Text(
                                text = stringResource(R.string.common_reset),
                                style = MaterialTheme.typography.labelMedium,
                                color = c.accent,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        query = ""
                                        directionFilter = null
                                        scope = "all"
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        if (scope != "templates") {
            item {
                FarzSectionHeader(
                    title = "${stringResource(R.string.nav_receipts)} (${matchingReceipts.size})"
                )
            }
            if (matchingReceipts.isEmpty()) {
                item {
                    FarzEmptyState(
                        title = stringResource(R.string.common_no_data),
                        icon = Icons.Rounded.Search
                    )
                }
            } else {
                item {
                    FarzCard(padding = 0.dp) {
                        matchingReceipts.take(60).forEachIndexed { idx, row ->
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
                                        text = "${row.transactionDate ?: "—"} · ${row.referenceNumber ?: "—"}",
                                        style = MaterialTheme.typography.labelSmall.merge(FarzMonoStyle),
                                        color = c.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = row.amountMinor?.let { MoneyUtils.formatMinor(it, row.currencyDecimals, row.currency) } ?: "—",
                                    style = MaterialTheme.typography.labelLarge.merge(FarzMonoStyle),
                                    fontWeight = FontWeight.SemiBold,
                                    color = dirColor
                                )
                            }
                            if (idx < matchingReceipts.take(60).lastIndex) {
                                HorizontalDivider(thickness = 1.dp, color = c.divider)
                            }
                        }
                    }
                }
            }
        }

        if (scope != "receipts") {
            item {
                FarzSectionHeader(
                    title = "${stringResource(R.string.nav_templates)} (${matchingTemplates.size})"
                )
            }
            if (matchingTemplates.isEmpty()) {
                item {
                    FarzEmptyState(
                        title = stringResource(R.string.common_no_data),
                        icon = Icons.Rounded.Style
                    )
                }
            } else {
                item {
                    FarzCard(padding = 0.dp) {
                        matchingTemplates.forEachIndexed { idx, tpl ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onEditTemplate(tpl) }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = tpl.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = c.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${tpl.bankName} · ${(tpl.sensitivityThreshold * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall.merge(FarzMonoStyle),
                                        color = c.textMuted
                                    )
                                }
                                FarzStatusBadge(
                                    text = if (tpl.enabled) stringResource(R.string.common_enabled) else stringResource(R.string.common_disabled),
                                    tone = if (tpl.enabled) FarzBadgeTone.EMERALD else FarzBadgeTone.NEUTRAL
                                )
                            }
                            if (idx < matchingTemplates.lastIndex) {
                                HorizontalDivider(thickness = 1.dp, color = c.divider)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Web-master equivalent of `ScanHistoryScreen.tsx` (previously missing as a dedicated screen in Android).
 */
@Composable
fun ScanHistoryScreen(
    viewModel: FarzViewModel,
    isArabic: Boolean,
    onStartScan: (Boolean) -> Unit
) {
    val c = FarzTheme.colors
    val history by viewModel.scanHistory.collectAsStateWithLifecycle()

    LazyColumn(
        contentPadding = PaddingValues(FarzTokens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.nav_scan_history),
                        style = MaterialTheme.typography.headlineMedium,
                        color = c.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.history_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textMuted
                    )
                }
                FarzPrimaryButton(
                    text = stringResource(R.string.action_scan_gallery),
                    icon = Icons.Rounded.Refresh,
                    onClick = { onStartScan(false) }
                )
            }
        }

        if (history.isEmpty()) {
            item {
                FarzEmptyState(
                    title = stringResource(R.string.common_no_data),
                    description = stringResource(R.string.history_empty_desc),
                    icon = Icons.Rounded.History
                )
            }
        } else {
            item {
                FarzCard(padding = 0.dp) {
                    history.forEachIndexed { idx, entry ->
                        val tone = when (entry.status) {
                            "COMPLETED" -> FarzBadgeTone.EMERALD
                            "RUNNING" -> FarzBadgeTone.BLUE
                            "CANCELLED" -> FarzBadgeTone.AMBER
                            else -> FarzBadgeTone.RED
                        }
                        val statusLabel = stringResource(
                            when (entry.status) {
                                "COMPLETED" -> R.string.history_status_completed
                                "RUNNING" -> R.string.history_status_running
                                "CANCELLED" -> R.string.history_status_cancelled
                                else -> R.string.history_status_failed
                            }
                        )
                        val triggerLabel = stringResource(
                            if (entry.triggerSource == "RESCAN") R.string.history_trigger_rescan
                            else R.string.history_trigger_manual
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = formatEpochMillis(entry.startedAt),
                                    style = MaterialTheme.typography.labelLarge.merge(FarzMonoStyle),
                                    color = c.textPrimary
                                )
                                FarzStatusBadge(text = statusLabel, tone = tone)
                            }
                            Text(
                                text = stringResource(
                                    R.string.history_stats_row1,
                                    triggerLabel,
                                    entry.scannedCount,
                                    entry.newlyIndexedCount,
                                    entry.skippedUnchangedCount
                                ),
                                style = MaterialTheme.typography.bodySmall.merge(FarzMonoStyle),
                                color = c.textSecondary
                            )
                            Text(
                                text = stringResource(
                                    R.string.history_stats_row2,
                                    entry.matchedReceiptsCount,
                                    entry.requiresReviewCount,
                                    entry.duplicateCandidatesCount,
                                    entry.removedMissingCount
                                ),
                                style = MaterialTheme.typography.labelSmall.merge(FarzMonoStyle),
                                color = c.textMuted
                            )
                        }
                        if (idx < history.lastIndex) {
                            HorizontalDivider(thickness = 1.dp, color = c.divider)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Web-master equivalent of `PermissionsScreen` adapted to real Android MediaStore / Notification permissions.
 */
@Composable
fun PermissionsScreen(
    accessState: GalleryAccessState,
    isArabic: Boolean,
    onRequestPermission: () -> Unit
) {
    val c = FarzTheme.colors
    val context = LocalContext.current
    val notifGranted = remember(accessState) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(FarzTokens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.nav_permissions),
                    style = MaterialTheme.typography.headlineMedium,
                    color = c.textPrimary
                )
                Text(
                    text = stringResource(R.string.perm_screen_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textMuted
                )
            }
        }

        item {
            FarzCard(padding = 0.dp) {
                PermissionRowItem(
                    icon = Icons.Rounded.Folder,
                    title = stringResource(R.string.perm_library_title),
                    badgeText = when (accessState) {
                        GalleryAccessState.FULL_ACCESS -> stringResource(R.string.perm_full)
                        GalleryAccessState.PARTIAL_ACCESS -> stringResource(R.string.perm_partial)
                        GalleryAccessState.DENIED -> stringResource(R.string.perm_denied)
                    },
                    badgeTone = when (accessState) {
                        GalleryAccessState.FULL_ACCESS -> FarzBadgeTone.EMERALD
                        GalleryAccessState.PARTIAL_ACCESS -> FarzBadgeTone.AMBER
                        GalleryAccessState.DENIED -> FarzBadgeTone.RED
                    },
                    description = stringResource(R.string.perm_library_desc),
                    actionLabel = if (accessState != GalleryAccessState.FULL_ACCESS) stringResource(R.string.action_grant_full_access) else null,
                    onAction = onRequestPermission
                )
                HorizontalDivider(thickness = 1.dp, color = c.divider)
                PermissionRowItem(
                    icon = Icons.Rounded.Notifications,
                    title = stringResource(R.string.perm_notif_title),
                    badgeText = stringResource(if (notifGranted) R.string.perm_granted else R.string.perm_not_granted),
                    badgeTone = if (notifGranted) FarzBadgeTone.EMERALD else FarzBadgeTone.AMBER,
                    description = stringResource(R.string.perm_notif_desc)
                )
                HorizontalDivider(thickness = 1.dp, color = c.divider)
                PermissionRowItem(
                    icon = Icons.Rounded.Delete,
                    title = stringResource(R.string.perm_delete_title),
                    badgeText = stringResource(R.string.perm_delete_badge),
                    badgeTone = FarzBadgeTone.BLUE,
                    description = stringResource(R.string.perm_delete_desc)
                )
                HorizontalDivider(thickness = 1.dp, color = c.divider)
                PermissionRowItem(
                    icon = Icons.Rounded.Shield,
                    title = stringResource(R.string.perm_offline_title),
                    badgeText = stringResource(R.string.perm_offline_badge),
                    badgeTone = FarzBadgeTone.EMERALD,
                    description = stringResource(R.string.perm_offline_desc)
                )
            }
        }
    }
}

@Composable
private fun PermissionRowItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    badgeText: String,
    badgeTone: FarzBadgeTone,
    description: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val c = FarzTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(FarzTokens.TileRadius))
                .background(c.surfaceSubtle),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = c.textSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textPrimary,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                FarzStatusBadge(text = badgeText, tone = badgeTone)
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = c.textMuted
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(2.dp))
                FarzSecondaryButton(text = actionLabel, onClick = onAction)
            }
        }
    }
}

/**
 * Web-master equivalent of `SettingsScreen.tsx` with grouped bordered cards and segmented pill toggles.
 */
@Composable
fun SettingsScreen(
    viewModel: FarzViewModel,
    accessState: GalleryAccessState,
    isArabic: Boolean,
    onRequestPermission: () -> Unit,
    onStartScan: (Boolean) -> Unit
) {
    val c = FarzTheme.colors
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val bankProfiles by viewModel.bankProfiles.collectAsStateWithLifecycle()
    val templates by viewModel.templates.collectAsStateWithLifecycle()
    val archiveRows by viewModel.archiveRows.collectAsStateWithLifecycle()
    val indexedCount by viewModel.indexedCount.collectAsStateWithLifecycle()

    var autoMatch by remember(settings.defaultThreshold) { mutableFloatStateOf(settings.defaultThreshold) }
    var reviewFloor by remember(settings.reviewFloor) { mutableFloatStateOf(settings.reviewFloor) }
    var showClearConfirm by remember { mutableStateOf(false) }

    if (showClearConfirm) {
        FarzConfirmDialog(
            title = stringResource(R.string.action_clear_all),
            description = stringResource(R.string.settings_clear_desc),
            note = stringResource(R.string.settings_clear_note),
            confirmLabel = stringResource(R.string.action_delete),
            cancelLabel = stringResource(R.string.action_cancel),
            destructive = true,
            onConfirm = {
                viewModel.clearAllLocalData()
                showClearConfirm = false
            },
            onDismiss = { showClearConfirm = false }
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(FarzTokens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.nav_settings),
                    style = MaterialTheme.typography.headlineMedium,
                    color = c.textPrimary
                )
                Text(
                    text = stringResource(R.string.settings_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textMuted
                )
            }
        }

        if (accessState != GalleryAccessState.FULL_ACCESS) {
            item {
                PermissionBanner(accessState, onRequestPermission)
            }
        }

        // Section 1: Language, Appearance & Default Currency
        item {
            FarzCard(padding = 18.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(
                        text = stringResource(R.string.settings_lang_appearance),
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.settings_language),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textSecondary
                        )
                        FarzSegmentedToggle(
                            options = listOf("en" to "English", "ar" to "العربية"),
                            selected = settings.language,
                            onSelect = { viewModel.setLanguage(it) }
                        )
                    }
                    HorizontalDivider(thickness = 1.dp, color = c.divider)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.settings_theme),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textSecondary
                        )
                        FarzSegmentedToggle(
                            options = listOf(
                                false to stringResource(R.string.common_light),
                                true to stringResource(R.string.common_dark)
                            ),
                            selected = settings.darkMode,
                            onSelect = { viewModel.setDarkMode(it) }
                        )
                    }
                    HorizontalDivider(thickness = 1.dp, color = c.divider)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.settings_default_currency),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textSecondary
                        )
                        val currencies = remember { listOf("SDG", "SAR", "AED", "EGP", "KWD", "QAR", "USD", "EUR") }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(currencies, key = { it }) { curr ->
                                FarzFilterChipButton(
                                    label = curr,
                                    selected = settings.defaultCurrency == curr,
                                    onClick = { viewModel.setDefaultCurrency(curr) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section 2: Recognition Thresholds
        item {
            FarzCard(padding = 18.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.settings_recognition),
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary
                    )
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.settings_auto_match),
                                style = MaterialTheme.typography.labelLarge,
                                color = c.textSecondary
                            )
                            Text(
                                text = "${(autoMatch * 100).toInt()}%",
                                style = MaterialTheme.typography.labelLarge.merge(FarzMonoStyle),
                                fontWeight = FontWeight.SemiBold,
                                color = c.textPrimary
                            )
                        }
                        Slider(
                            value = autoMatch,
                            onValueChange = { autoMatch = it },
                            onValueChangeFinished = {
                                val safeFloor = reviewFloor.coerceAtMost(autoMatch - 0.05f)
                                reviewFloor = safeFloor
                                viewModel.setThresholds(autoMatch, safeFloor)
                            },
                            valueRange = 0.55f..0.95f,
                            colors = SliderDefaults.colors(
                                thumbColor = c.accentFill,
                                activeTrackColor = c.accentFill,
                                inactiveTrackColor = c.border
                            )
                        )
                    }
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.settings_review_floor),
                                style = MaterialTheme.typography.labelLarge,
                                color = c.textSecondary
                            )
                            Text(
                                text = "${(reviewFloor * 100).toInt()}%",
                                style = MaterialTheme.typography.labelLarge.merge(FarzMonoStyle),
                                fontWeight = FontWeight.SemiBold,
                                color = c.textPrimary
                            )
                        }
                        Slider(
                            value = reviewFloor,
                            onValueChange = { reviewFloor = it },
                            onValueChangeFinished = {
                                val safeFloor = reviewFloor.coerceAtMost(autoMatch - 0.05f)
                                viewModel.setThresholds(autoMatch, safeFloor)
                            },
                            valueRange = 0.30f..(autoMatch - 0.05f).coerceAtLeast(0.35f),
                            colors = SliderDefaults.colors(
                                thumbColor = c.accentFill,
                                activeTrackColor = c.accentFill,
                                inactiveTrackColor = c.border
                            )
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(FarzTokens.TileRadius),
                        color = c.surfaceSubtle,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.settings_ocr_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textMuted,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        // Section 3: Supported Bank Profiles (divided list card)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FarzSectionHeader(title = stringResource(R.string.settings_banks))
                FarzCard(padding = 0.dp) {
                    bankProfiles.forEachIndexed { idx, profile ->
                        val keywordsPreview = profile.keywordsCsv
                            .split(",")
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .take(5)
                            .joinToString(", ")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f).padding(end = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = if (isArabic) profile.displayNameAr else profile.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = c.textPrimary
                                )
                                Text(
                                    text = "${profile.bankKey} · ${profile.defaultCurrency}",
                                    style = MaterialTheme.typography.labelSmall.merge(FarzMonoStyle),
                                    color = c.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (keywordsPreview.isNotEmpty()) {
                                    Text(
                                        text = "${stringResource(R.string.settings_keywords_prefix)} $keywordsPreview",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.textSubtle,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FarzStatusBadge(
                                    text = stringResource(if (profile.enabled) R.string.common_enabled else R.string.common_disabled),
                                    tone = if (profile.enabled) FarzBadgeTone.EMERALD else FarzBadgeTone.NEUTRAL
                                )
                                Switch(
                                    checked = profile.enabled,
                                    onCheckedChange = { viewModel.toggleBankProfile(profile) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = c.accentFill
                                    )
                                )
                            }
                        }
                        if (idx < bankProfiles.lastIndex) {
                            HorizontalDivider(thickness = 1.dp, color = c.divider)
                        }
                    }
                }
            }
        }

        // Section 4: Local Data Management
        item {
            FarzCard(padding = 18.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.settings_local_data),
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.settings_local_stats, templates.size, indexedCount, archiveRows.size),
                        style = MaterialTheme.typography.bodySmall.merge(FarzMonoStyle),
                        color = c.textMuted
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FarzSecondaryButton(
                            text = stringResource(R.string.action_full_rescan),
                            icon = Icons.Rounded.Refresh,
                            onClick = { onStartScan(true) },
                            modifier = Modifier.weight(1f)
                        )
                        FarzDangerButton(
                            text = stringResource(R.string.action_delete),
                            icon = Icons.Rounded.Delete,
                            onClick = { showClearConfirm = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Section 5: About & Safe Update Info
        item {
            FarzCard(padding = 18.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.settings_about),
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.settings_version_label),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textMuted
                        )
                        Text(
                            text = BuildConfig.VERSION_NAME,
                            style = MaterialTheme.typography.labelMedium.merge(FarzMonoStyle),
                            color = c.textPrimary
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(FarzTokens.TileRadius),
                        color = c.accentSoftBg,
                        border = BorderStroke(1.dp, c.accentSoftBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.settings_update_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }
    }
}

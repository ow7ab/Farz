package com.farz.smartorganizer.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.farz.smartorganizer.R
import com.farz.smartorganizer.ui.theme.FarzMonoStyle
import com.farz.smartorganizer.ui.theme.FarzTheme
import com.farz.smartorganizer.ui.theme.FarzTokens

enum class FarzBadgeTone {
    NEUTRAL,
    BLUE,
    EMERALD,
    AMBER,
    RED
}

data class FarzNavEntry(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val badgeCount: Int = 0
)

data class FarzSidebarGroup(
    val label: String,
    val items: List<FarzNavEntry>
)

/**
 * Web-master flat bordered card (`rounded-2xl border border-slate-200 bg-white dark:border-slate-800 dark:bg-slate-900`).
 */
@Composable
fun FarzCard(
    modifier: Modifier = Modifier,
    padding: Dp = FarzTokens.CardPadding,
    containerColor: Color = FarzTheme.colors.surface,
    borderColor: Color = FarzTheme.colors.border,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(FarzTokens.CardRadius)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Column(modifier = Modifier.padding(padding), content = content)
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Column(modifier = Modifier.padding(padding), content = content)
        }
    }
}

/**
 * Web-master KPI tile used in 2x2 grids on Dashboard.
 */
@Composable
fun FarzKpiCard(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    caption: String? = null,
    valueColor: Color = FarzTheme.colors.textPrimary,
    onClick: (() -> Unit)? = null
) {
    val c = FarzTheme.colors
    FarzCard(
        modifier = modifier,
        padding = 18.dp,
        borderColor = c.border,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = c.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = c.textMuted,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.merge(FarzMonoStyle),
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!caption.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = c.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun FarzPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    val c = FarzTheme.colors
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = FarzTokens.ControlMinHeight),
        shape = RoundedCornerShape(FarzTokens.ControlRadius),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = c.accentFill,
            contentColor = Color.White,
            disabledContainerColor = c.accentFill.copy(alpha = 0.5f),
            disabledContentColor = Color.White.copy(alpha = 0.7f)
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp)
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun FarzSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    contentColor: Color = FarzTheme.colors.textPrimary
) {
    val c = FarzTheme.colors
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = FarzTokens.ControlMinHeight),
        shape = RoundedCornerShape(FarzTokens.ControlRadius),
        border = BorderStroke(1.dp, c.inputBorder),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = c.surface,
            contentColor = contentColor
        )
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun FarzDangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    val c = FarzTheme.colors
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = FarzTokens.ControlMinHeight),
        shape = RoundedCornerShape(FarzTokens.ControlRadius),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = c.dangerFill,
            contentColor = Color.White
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp)
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun FarzStatusBadge(
    text: String,
    tone: FarzBadgeTone = FarzBadgeTone.NEUTRAL,
    modifier: Modifier = Modifier
) {
    val c = FarzTheme.colors
    val (bg, fg, border) = when (tone) {
        FarzBadgeTone.BLUE -> Triple(c.accentSoftBg, c.accent, c.accentSoftBorder)
        FarzBadgeTone.EMERALD -> Triple(c.successBg, c.successText, c.successBorder)
        FarzBadgeTone.AMBER -> Triple(c.warningBg, c.warningText, c.warningBorder)
        FarzBadgeTone.RED -> Triple(c.dangerBg, c.dangerText, c.dangerBorder)
        FarzBadgeTone.NEUTRAL -> Triple(c.surfaceSubtle, c.textSecondary, c.border)
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = bg,
        border = BorderStroke(1.dp, border)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun FarzFilterChipButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = FarzTheme.colors
    val isSelected = selected
    Surface(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 34.dp)
            .semantics { this.selected = isSelected },
        shape = RoundedCornerShape(FarzTokens.ControlRadius),
        color = if (isSelected) c.accentSoftBg else c.surface,
        border = BorderStroke(1.dp, if (isSelected) c.accentSoftBorder else c.inputBorder)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) c.accent else c.textSecondary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * Web-master segmented toggle used in Settings (`English | العربية`, `Light | Dark`) and Search scope.
 */
@Composable
fun <T> FarzSegmentedToggle(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    equalWidth: Boolean = false
) {
    val c = FarzTheme.colors
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(FarzTokens.TileRadius))
            .background(c.surfaceSubtle)
            .border(1.dp, c.inputBorder, RoundedCornerShape(FarzTokens.TileRadius))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEach { (value, label) ->
            val active = value == selected
            val itemModifier = if (equalWidth) {
                Modifier.weight(1f).heightIn(min = 34.dp)
            } else {
                Modifier.heightIn(min = 34.dp)
            }
            Surface(
                onClick = { onSelect(value) },
                modifier = itemModifier.semantics {
                    this.selected = active
                    this.role = Role.Tab
                },
                shape = RoundedCornerShape(FarzTokens.ControlRadius),
                color = if (active) c.surface else Color.Transparent,
                border = if (active) BorderStroke(1.dp, c.border) else null,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (active) c.textPrimary else c.textMuted,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun FarzSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val c = FarzTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = c.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = c.accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }
}

/**
 * Web-master dashed empty state card.
 */
@Composable
fun FarzEmptyState(
    title: String,
    description: String? = null,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val c = FarzTheme.colors
    val dashColor = if (c.isDark) c.inputBorder else Color(0xFFCBD5E1)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(FarzTokens.CardRadius))
            .background(c.surface)
            .drawBehind {
                drawRoundRect(
                    color = dashColor,
                    cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
                    style = Stroke(
                        width = 1.2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                    )
                )
            }
            .padding(horizontal = 20.dp, vertical = 28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icon != null) {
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
                        tint = c.textMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = c.textPrimary,
                textAlign = TextAlign.Center
            )
            if (!description.isNullOrBlank()) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                    textAlign = TextAlign.Center
                )
            }
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(8.dp))
                FarzPrimaryButton(text = actionLabel, onClick = onAction)
            }
        }
    }
}

/**
 * Web-master compact sticky mobile top bar (52dp height, brand + AR/EN + Sun/Moon).
 */
@Composable
fun FarzTopBar(
    brandName: String,
    isArabic: Boolean,
    isDark: Boolean,
    onBrandClick: () -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = FarzTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = c.chromeBackground,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(FarzTokens.TopBarHeight)
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = brandName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp,
                    color = c.textPrimary,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onBrandClick)
                        .padding(vertical = 4.dp, horizontal = 2.dp)
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val switchLangDesc = if (isArabic) "Switch to English" else "التبديل إلى العربية"
                    Surface(
                        onClick = onToggleLanguage,
                        shape = RoundedCornerShape(FarzTokens.ControlRadius),
                        color = Color.Transparent,
                        modifier = Modifier
                            .height(38.dp)
                            .widthIn(min = 44.dp)
                            .semantics { contentDescription = switchLangDesc }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isArabic) "EN" else "AR",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = c.textSecondary
                            )
                        }
                    }
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = stringResource(if (isDark) R.string.common_light_mode else R.string.common_dark_mode),
                            tint = c.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = c.border)
        }
    }
}

/**
 * Web-master fixed desktop/tablet sidebar (256dp wide, grouped navigation, bottom language/theme row).
 * Matches `src/components/AppShell.tsx` without any experimental Material3 APIs.
 */
@Composable
fun FarzDesktopSidebar(
    brandName: String,
    groups: List<FarzSidebarGroup>,
    activeId: String,
    isArabic: Boolean,
    isDark: Boolean,
    onBrandClick: () -> Unit,
    onSelect: (String) -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = FarzTheme.colors
    Row(
        modifier = modifier
            .width(FarzTokens.SidebarWidth)
            .fillMaxHeight()
            .background(if (c.isDark) c.chromeBackground else c.surface)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Brand wordmark header (h-16 matching Web AppShell)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = brandName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp,
                    color = c.textPrimary,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onBrandClick)
                        .padding(vertical = 4.dp, horizontal = 2.dp)
                )
            }
            HorizontalDivider(thickness = 1.dp, color = c.divider)

            // Grouped scrollable navigation
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                groups.forEach { group ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = group.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textSubtle,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                        group.items.forEach { item ->
                            val active = item.id == activeId
                            Surface(
                                onClick = { onSelect(item.id) },
                                shape = RoundedCornerShape(FarzTokens.ControlRadius),
                                color = if (active) c.accentSoftBg else Color.Transparent,
                                tonalElevation = 0.dp,
                                shadowElevation = 0.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 40.dp)
                                    .semantics {
                                        this.selected = active
                                        this.role = Role.Tab
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = null,
                                            tint = if (active) c.accent else c.textMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = item.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (active) c.accent else c.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (item.badgeCount > 0) {
                                        Text(
                                            text = item.badgeCount.toString(),
                                            style = MaterialTheme.typography.labelSmall.merge(FarzMonoStyle),
                                            color = if (active) c.accent else c.textMuted,
                                            modifier = Modifier.padding(start = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom 2-column Language & Theme controls (matching Web AppShell)
            HorizontalDivider(thickness = 1.dp, color = c.divider)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    onClick = onToggleLanguage,
                    shape = RoundedCornerShape(FarzTokens.ControlRadius),
                    color = c.surface,
                    border = BorderStroke(1.dp, c.inputBorder),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 38.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Translate,
                            contentDescription = null,
                            tint = c.textSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isArabic) "English" else "العربية",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = c.textSecondary,
                            maxLines = 1
                        )
                    }
                }
                Surface(
                    onClick = onToggleTheme,
                    shape = RoundedCornerShape(FarzTokens.ControlRadius),
                    color = c.surface,
                    border = BorderStroke(1.dp, c.inputBorder),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 38.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = null,
                            tint = c.textSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(if (isDark) R.string.common_light else R.string.common_dark),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = c.textSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
        // Sidebar trailing hairline divider
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(c.border)
        )
    }
}

/**
 * Web-master global scan progress banner directly beneath top bar.
 */
@Composable
fun FarzScanProgressBanner(
    scanned: Int,
    total: Int,
    matched: Int,
    isArabic: Boolean,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = FarzTheme.colors
    val progress = if (total > 0) (scanned.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(c.accentSoftBg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.scan_banner_progress, matched),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = c.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                Text(
                    text = if (total > 0) "$scanned / $total" else "$scanned",
                    style = MaterialTheme.typography.labelMedium.merge(FarzMonoStyle),
                    color = c.accent
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(c.accentSoftBorder)
            ) {
                if (total > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progress)
                            .clip(CircleShape)
                            .background(c.accentFill)
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxSize(),
                        color = c.accentFill,
                        trackColor = c.accentSoftBorder
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.scan_bg_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                Text(
                    text = stringResource(R.string.action_stop_scan),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = c.dangerText,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onStop)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = c.accentSoftBorder)
    }
}

/**
 * Web-master edge-to-edge 56dp mobile bottom navigation bar (5 tabs: 4 primary + More).
 */
@Composable
fun FarzBottomNavBar(
    tabs: List<FarzNavEntry>,
    activeId: String,
    moreActive: Boolean,
    moreLabel: String,
    onSelect: (String) -> Unit,
    onOpenMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = FarzTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = c.chromeBackground,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(thickness = 1.dp, color = c.border)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(FarzTokens.BottomBarHeight),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val active = tab.id == activeId && !moreActive
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .semantics {
                                this.selected = active
                                this.role = Role.Tab
                            }
                            .clickable(onClick = { onSelect(tab.id) })
                            .padding(horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = if (active) c.accent else c.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                            if (tab.badgeCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .offset(x = 6.dp, y = (-3).dp)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(c.dangerFill)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (active) c.accent else c.textMuted,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .semantics {
                            this.selected = moreActive
                            this.role = Role.Tab
                        }
                        .clickable(onClick = onOpenMore)
                        .padding(horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Menu,
                        contentDescription = moreLabel,
                        tint = if (moreActive) c.accent else c.textMuted,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = moreLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        fontWeight = if (moreActive) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (moreActive) c.accent else c.textMuted,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Web-master mobile "More" bottom sheet (`rounded-t-3xl` with 2-col bordered grid of ALL screens).
 * Uses a full-width bottom-aligned Dialog for zero experimental API risk under Material3.
 */
@Composable
fun FarzMoreBottomSheet(
    title: String,
    items: List<FarzNavEntry>,
    activeId: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = FarzTheme.colors
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.50f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = RoundedCornerShape(
                    topStart = FarzTokens.SheetTopRadius,
                    topEnd = FarzTokens.SheetTopRadius
                ),
                color = c.surface,
                border = BorderStroke(1.dp, c.border),
                tonalElevation = 0.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    // Drag handle
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(40.dp)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(if (c.isDark) c.inputBorder else Color(0xFFCBD5E1))
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = c.textPrimary
                        )
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.common_close),
                                tint = c.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    val rows = remember(items) { items.chunked(2) }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        rows.forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { entry ->
                                    val active = entry.id == activeId
                                    Surface(
                                        onClick = {
                                            onSelect(entry.id)
                                            onDismiss()
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp),
                                        shape = RoundedCornerShape(FarzTokens.TileRadius),
                                        color = if (active) c.accentSoftBg else c.surface,
                                        border = BorderStroke(
                                            1.dp,
                                            if (active) c.accentSoftBorder else c.border
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(
                                                    imageVector = entry.icon,
                                                    contentDescription = null,
                                                    tint = if (active) c.accent else c.textSecondary,
                                                    modifier = Modifier.size(17.dp)
                                                )
                                                Text(
                                                    text = entry.label,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (active) c.accent else c.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (entry.badgeCount > 0) {
                                                Text(
                                                    text = entry.badgeCount.toString(),
                                                    style = MaterialTheme.typography.labelSmall.merge(FarzMonoStyle),
                                                    color = c.textMuted,
                                                    modifier = Modifier.padding(start = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
        }
    }
}

/**
 * Web-master ConfirmDialog (`rounded-2xl border p-6`, warning box for destructive actions, optional note).
 */
@Composable
fun FarzConfirmDialog(
    title: String,
    description: String,
    confirmLabel: String,
    cancelLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    note: String? = null,
    destructive: Boolean = false
) {
    val c = FarzTheme.colors
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.50f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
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
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (destructive) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(FarzTokens.TileRadius))
                                        .background(c.dangerBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Warning,
                                        contentDescription = null,
                                        tint = c.dangerText,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                color = c.textPrimary
                            )
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = cancelLabel,
                                tint = c.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary
                    )

                    if (!note.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(FarzTokens.TileRadius),
                            color = c.surfaceSubtle
                        ) {
                            Text(
                                text = note,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
                    ) {
                        FarzSecondaryButton(text = cancelLabel, onClick = onDismiss)
                        if (destructive) {
                            FarzDangerButton(text = confirmLabel, onClick = onConfirm)
                        } else {
                            FarzPrimaryButton(text = confirmLabel, onClick = onConfirm)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Web-master ToastHost-style toned bordered feedback banner.
 */
@Composable
fun FarzInlineFeedbackBanner(
    message: String,
    tone: FarzBadgeTone = FarzBadgeTone.BLUE,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = FarzTheme.colors
    val border = when (tone) {
        FarzBadgeTone.EMERALD -> c.successBorder
        FarzBadgeTone.AMBER -> c.warningBorder
        FarzBadgeTone.RED -> c.dangerBorder
        FarzBadgeTone.BLUE -> c.accentSoftBorder
        FarzBadgeTone.NEUTRAL -> c.border
    }
    val iconColor = when (tone) {
        FarzBadgeTone.EMERALD -> c.successText
        FarzBadgeTone.AMBER -> c.warningText
        FarzBadgeTone.RED -> c.dangerText
        FarzBadgeTone.BLUE -> c.accent
        FarzBadgeTone.NEUTRAL -> c.textMuted
    }
    val icon = when (tone) {
        FarzBadgeTone.EMERALD -> Icons.Rounded.CheckCircle
        FarzBadgeTone.AMBER -> Icons.Rounded.Warning
        FarzBadgeTone.RED -> Icons.Rounded.ErrorOutline
        FarzBadgeTone.BLUE -> Icons.Rounded.Info
        FarzBadgeTone.NEUTRAL -> Icons.Rounded.Info
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FarzTokens.TileRadius),
        color = c.surface,
        border = BorderStroke(1.dp, border),
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = c.textPrimary,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.common_close),
                    tint = c.textSubtle,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun farzTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = FarzTheme.colors.accent,
    unfocusedBorderColor = FarzTheme.colors.inputBorder,
    focusedContainerColor = FarzTheme.colors.surface,
    unfocusedContainerColor = FarzTheme.colors.surface,
    focusedTextColor = FarzTheme.colors.textPrimary,
    unfocusedTextColor = FarzTheme.colors.textPrimary,
    focusedLabelColor = FarzTheme.colors.accent,
    unfocusedLabelColor = FarzTheme.colors.textMuted,
    focusedPlaceholderColor = FarzTheme.colors.textSubtle,
    unfocusedPlaceholderColor = FarzTheme.colors.textSubtle,
    cursorColor = FarzTheme.colors.accent
)

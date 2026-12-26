package com.farz.smartorganizer.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.farz.smartorganizer.R

private enum class FarzDestination(
    val titleRes: Int,
    val icon: ImageVector
) {
    HOME(R.string.nav_home, Icons.Rounded.Home),
    IMAGES(R.string.nav_images, Icons.Rounded.PhotoLibrary),
    BANKING(R.string.nav_banking, Icons.Rounded.AccountBalance),
    CATEGORIES(R.string.nav_categories, Icons.Rounded.Category),
    SETTINGS(R.string.nav_settings, Icons.Rounded.Settings)
}

@Composable
fun FarzApp(viewModel: FarzViewModel) {
    var current by remember { mutableStateOf(FarzDestination.HOME) }
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            // Floating Modern Bottom Navigation Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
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
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FarzDestination.entries.forEach { dest ->
                            val selected = current == dest
                            IconButton(
                                onClick = { current = dest },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .background(
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        },
                                        shape = RoundedCornerShape(20.dp)
                                    )
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = dest.icon,
                                        contentDescription = stringResource(dest.titleRes),
                                        tint = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                    Text(
                                        text = stringResource(dest.titleRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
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
            when (current) {
                FarzDestination.HOME -> HomeScreen(viewModel, onNavigate = { current = it })
                FarzDestination.IMAGES -> ImagesScreen(viewModel)
                FarzDestination.BANKING -> BankingScreen(viewModel)
                FarzDestination.CATEGORIES -> CategoriesScreen(viewModel)
                FarzDestination.SETTINGS -> SettingsScreen(viewModel, settings.language, settings.darkMode, settings.blockOtpStorage)
            }
        }
    }
}

@Composable
private fun HomeScreen(viewModel: FarzViewModel, onNavigate: (FarzDestination) -> Unit) {
    val metrics by viewModel.metrics.collectAsStateWithLifecycle()

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.app_brand),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stringResource(R.string.home_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricCard(stringResource(R.string.kpi_indexed), metrics.totalImages.toString(), Modifier.weight(1f))
                MetricCard(stringResource(R.string.kpi_recognized), metrics.recognizedImages.toString(), Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricCard(stringResource(R.string.kpi_notifications), metrics.totalNotifications.toString(), Modifier.weight(1f))
                MetricCard(stringResource(R.string.kpi_unclassified), metrics.unclassifiedImages.toString(), Modifier.weight(1f))
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = { viewModel.triggerIncrementalScan() },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(stringResource(R.string.action_scan_images))
                }
                OutlinedButton(
                    onClick = { onNavigate(FarzDestination.BANKING) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(stringResource(R.string.action_view_banking))
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.privacy_banner),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }
}

@Composable
private fun MetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier.shadow(1.dp, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(6.dp))
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ImagesScreen(viewModel: FarzViewModel) {
    val images by viewModel.images.collectAsStateWithLifecycle()
    val selected by viewModel.imageSelection.selectedIds.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.nav_images), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (selected.isNotEmpty()) {
                TextButton(onClick = { viewModel.softDeleteSelectedImages() }) {
                    Text("${selected.size} · Delete")
                }
            } else {
                TextButton(onClick = { viewModel.triggerIncrementalScan() }) {
                    Text(stringResource(R.string.action_scan_images))
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(images, key = { it.id }) { img ->
                val isSelected = selected.contains(img.id)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    onClick = { viewModel.imageSelection.toggle(img.id) },
                    modifier = Modifier.aspectRatio(1f)
                ) {
                    AsyncImage(
                        model = img.uriString,
                        contentDescription = img.displayName,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
private fun BankingScreen(viewModel: FarzViewModel) {
    val context = LocalContext.current
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val selected by viewModel.bankingSelection.selectedIds.collectAsStateWithLifecycle()

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.nav_banking), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (selected.isNotEmpty()) {
                    TextButton(onClick = { viewModel.softDeleteSelectedNotifications() }) {
                        Text("${selected.size} · Delete")
                    }
                } else {
                    TextButton(onClick = {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    }) {
                        Text(stringResource(R.string.action_enable_notification_access))
                    }
                }
            }
        }
        items(transactions, key = { it.id }) { tx ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                onClick = { viewModel.bankingSelection.toggle(tx.notificationId) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tx.bankName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${tx.transactionType.name}${tx.transactionDate?.let { " · $it" } ?: ""}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = tx.amount?.let { "%.2f %s".format(it, tx.currency ?: "") } ?: "—",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoriesScreen(viewModel: FarzViewModel) {
    val categories by viewModel.categories.collectAsStateWithLifecycle()

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text(stringResource(R.string.nav_categories), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        items(categories, key = { it.id }) { cat ->
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(14.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(cat.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${(cat.sensitivityThreshold * 100).toInt()}% threshold",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = cat.enabled, onCheckedChange = { viewModel.toggleCategory(cat) })
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    viewModel: FarzViewModel,
    language: String,
    darkMode: Boolean,
    blockOtp: Boolean
) {
    val bankApps by viewModel.bankApps.collectAsStateWithLifecycle()

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(stringResource(R.string.nav_settings), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Dark Theme (Deep Charcoal)")
                Switch(checked = darkMode, onCheckedChange = { viewModel.setDarkMode(it) })
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Language: ${if (language == "ar") "العربية (RTL)" else "English (LTR)"}")
                OutlinedButton(onClick = { viewModel.setLanguage(if (language == "ar") "en" else "ar") }) {
                    Text(if (language == "ar") "English" else "العربية")
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("OTP / PIN / Password Blocker")
                Switch(checked = blockOtp, onCheckedChange = { viewModel.setBlockOtp(it) })
            }
        }
        item {
            HorizontalDivider()
            Spacer(modifier = Modifier.height(4.dp))
            Text("Monitored Banking Apps", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }
        items(bankApps, key = { it.id }) { app ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text(if (language == "ar") app.displayNameAr else app.displayName, style = MaterialTheme.typography.bodyMedium)
                    Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = app.enabled, onCheckedChange = { viewModel.toggleBankApp(app) })
            }
        }
        item {
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = { viewModel.clearAllLocalData() },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.action_clear_all))
            }
        }
    }
}

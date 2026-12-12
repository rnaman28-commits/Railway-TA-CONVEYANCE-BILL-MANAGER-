package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BillFormatters
import com.example.data.PayLevelTier
import com.example.ui.theme.BentoCyan
import com.example.ui.theme.BentoIce
import com.example.ui.theme.BentoLavender
import com.example.ui.theme.BentoLilac
import com.example.ui.theme.BentoMint
import com.example.ui.theme.BentoPeach
import com.example.ui.theme.BentoRose
import com.example.ui.theme.BentoSand
import com.example.ui.theme.BentoSky
import com.example.ui.theme.BentoSlate
import com.example.ui.theme.RailwayNavy
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.RailwayUiSnapshot
import kotlin.math.roundToInt

@Composable
fun HomeDashboardScreen(
    snapshot: RailwayUiSnapshot,
    userEmail: String?,
    onChangeMonth: (String) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenTa: () -> Unit,
    onOpenConv: () -> Unit,
    onOpenDiary: () -> Unit,
    onOpenPhotoScan: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenPrintPreview: (String) -> Unit,
    onSaveToDrive: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHelp: () -> Unit
) {
    var showMonthDialog by remember { mutableStateOf(false) }

    val levelTier = PayLevelTier.fromCode(snapshot.profile.payLevel)
    val rateInt = (if (snapshot.profile.dailyRate > 0) snapshot.profile.dailyRate else 625.0).roundToInt()
    val totalTaEntries = snapshot.monthTaEntries.size + snapshot.monthBreakdownEntries.size
    val taGrandTotal = snapshot.monthTaGrandTotal.roundToInt()
    val convGrandTotal = snapshot.monthConvGrandTotal.roundToInt()
    val hasPin = snapshot.prefs.appPin.length == 4

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Month Selector Bar
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(20.dp),
                tonalElevation = 1.dp,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Selected Billing Month",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = BillFormatters.formatMonthName(snapshot.activeMonth),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Button(
                        onClick = { showMonthDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("change_month_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = "Change Month",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = snapshot.activeMonth,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        // Top Asymmetric Bento Grid: Left (Profile + TA Bill Entries), Right (TA Total GA 31 Card)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CompactBentoTile(
                        containerColor = BentoLavender,
                        icon = Icons.Default.Badge,
                        iconTint = Color(0xFF5B3CC4),
                        title = "Profile",
                        subtitle = "${levelTier.label} • ₹$rateInt",
                        testTag = "tile_profile",
                        onClick = onOpenProfile
                    )
                    CompactBentoTile(
                        containerColor = BentoSky,
                        icon = Icons.Default.CalendarMonth,
                        iconTint = Color(0xFF0066CC),
                        title = "TA Bill",
                        subtitle = "$totalTaEntries Entries",
                        testTag = "tile_ta_entry",
                        onClick = onOpenTa
                    )
                }

                // Tall GA 31 Hero Bento Tile
                Surface(
                    color = BentoPeach,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(156.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .clickable(onClick = { onOpenPrintPreview("TA") })
                        .testTag("tile_ta_ga31_preview")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.ReceiptLong,
                                contentDescription = "TA Bill Summary",
                                tint = Color(0xFFD9531E),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "TA Bill",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = TextPrimary
                            )
                            Text(
                                text = "₹$taGrandTotal",
                                style = MaterialTheme.typography.headlineSmall,
                                color = RailwayNavy
                            )
                            Text(
                                text = "Tap for GA 31 Print →",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Full-Width Conveyance Bill Banner
        item {
            WideBentoRow(
                containerColor = BentoMint,
                icon = Icons.Default.DirectionsBus,
                iconTint = Color(0xFF047857),
                title = "Conveyance Bill (अनुषंगिक बिल)",
                subtitle = "${snapshot.activeDepot.baseFrom} List • ${snapshot.monthConvEntries.size} Trips • ₹$convGrandTotal",
                testTag = "tile_conveyance",
                onClick = onOpenConv
            )
        }

        // Duty Diary + Photo Scan Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CompactBentoTile(
                    containerColor = BentoSand,
                    icon = Icons.Default.MenuBook,
                    iconTint = Color(0xFFB45309),
                    title = "Duty Diary",
                    subtitle = "${snapshot.diaryEntries.size} Notes • Daily Log",
                    testTag = "tile_diary",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenDiary
                )
                CompactBentoTile(
                    containerColor = BentoLilac,
                    icon = Icons.Default.DocumentScanner,
                    iconTint = Color(0xFF6D28D9),
                    title = "Photo Scan",
                    subtitle = if (snapshot.prefs.scannedBillPhotoPath.isNotBlank()) "Photo Ready" else "OCR & Print",
                    testTag = "tile_photo_scan",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenPhotoScan
                )
            }
        }

        // History & Month Summary Banner
        item {
            WideBentoRow(
                containerColor = BentoCyan,
                icon = Icons.Default.History,
                iconTint = Color(0xFF0E7490),
                title = "History & Month Summary",
                subtitle = "All Years, Monthly Totals & Activity Log",
                testTag = "tile_history",
                onClick = onOpenHistory
            )
        }

        // Print PDF + Save to Drive Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CompactBentoTile(
                    containerColor = BentoRose,
                    icon = Icons.Default.PictureAsPdf,
                    iconTint = Color(0xFFDC2626),
                    title = "Print / PDF",
                    subtitle = "GA 31 Official Sheet",
                    testTag = "tile_print_pdf",
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenPrintPreview("TA") }
                )
                CompactBentoTile(
                    containerColor = BentoIce,
                    icon = Icons.Default.CloudUpload,
                    iconTint = Color(0xFF1D4ED8),
                    title = "Save to Drive",
                    subtitle = "Export JSON Backup",
                    testTag = "tile_save_drive",
                    modifier = Modifier.weight(1f),
                    onClick = onSaveToDrive
                )
            }
        }

        // Cloud Account Status Card
        item {
            Surface(
                color = BentoSand.copy(alpha = 0.85f),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(onClick = onOpenProfile)
                    .testTag("tile_cloud_sync")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = "Google Cloud Sync",
                            tint = Color(0xFF0F766E),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Google Cloud Sync Active",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = userEmail ?: "Synced with Firebase Firestore",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = TextPrimary
                    )
                }
            }
        }

        // Settings & App Lock Banner
        item {
            WideBentoRow(
                containerColor = BentoSlate,
                icon = Icons.Default.Settings,
                iconTint = Color(0xFF334155),
                title = "Settings, App Lock & Storage",
                subtitle = if (hasPin) "App Lock: Active (4-Digit PIN)" else "App Lock: Off • Backup & Permissions",
                testTag = "tile_settings",
                onClick = onOpenSettings
            )
        }

        // Railway Rules & HRMS / NTES Guide
        item {
            Surface(
                color = RailwayNavy,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onOpenHelp)
                    .testTag("tile_help_rules")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = Color(0xFFF3D085),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Railway TA Rules & HRMS / NTES Portal",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White
                    )
                }
            }
        }
    }

    if (showMonthDialog) {
        MonthPickerDialog(
            currentMonth = snapshot.activeMonth,
            onDismiss = { showMonthDialog = false },
            onMonthSelected = {
                onChangeMonth(it)
                showMonthDialog = false
            }
        )
    }
}

@Composable
private fun CompactBentoTile(
    containerColor: Color,
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(72.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun WideBentoRow(
    containerColor: Color,
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = TextPrimary
            )
        }
    }
}

@Composable
fun MonthPickerDialog(
    currentMonth: String,
    onDismiss: () -> Unit,
    onMonthSelected: (String) -> Unit
) {
    val parts = currentMonth.split("-")
    var selectedYear by remember { mutableStateOf(parts.getOrNull(0)?.toIntOrNull() ?: 2026) }
    val currentM = parts.getOrNull(1)?.toIntOrNull() ?: 12
    val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Select Month", style = MaterialTheme.typography.titleLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { selectedYear -= 1 }) { Text("◀") }
                    Text("$selectedYear", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { selectedYear += 1 }) { Text("▶") }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                months.chunked(3).forEachIndexed { rowIdx, rowMonths ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowMonths.forEachIndexed { colIdx, name ->
                            val monthNum = rowIdx * 3 + colIdx + 1
                            val ym = "$selectedYear-${monthNum.toString().padStart(2, '0')}"
                            val isSelected = (ym == currentMonth) || (selectedYear == (parts.getOrNull(0)?.toIntOrNull() ?: 2026) && monthNum == currentM)
                            Surface(
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onMonthSelected(ym) }
                            ) {
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.BillFormatters
import com.example.data.OcrAndExportHelper
import com.example.data.PayLevelTier
import com.example.ui.theme.RailwayNavy
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SignalEmeraldContainer
import com.example.viewmodel.RailwayUiSnapshot
import com.example.viewmodel.RailwayViewModel
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ProfileScreen(
    snapshot: RailwayUiSnapshot,
    currentUser: FirebaseUser?,
    viewModel: RailwayViewModel,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val p = snapshot.profile

    var editMode by remember(p.name) { mutableStateOf(p.name.isBlank()) }
    var name by remember(p) { mutableStateOf(p.name) }
    var nameHindi by remember(p) { mutableStateOf(p.nameHindi) }
    var desig by remember(p) { mutableStateOf(p.desig) }
    var empid by remember(p) { mutableStateOf(p.empid) }
    var payLevel by remember(p) { mutableStateOf(PayLevelTier.fromCode(p.payLevel)) }
    var dailyRate by remember(p) { mutableStateOf(p.dailyRate.roundToInt().toString()) }
    var basicPay by remember(p) { mutableStateOf(p.basicPay) }
    var payScale by remember(p) { mutableStateOf(p.payScale) }
    var branch by remember(p) { mutableStateOf(p.branch) }
    var hq by remember(p) { mutableStateOf(p.hq) }
    var division by remember(p) { mutableStateOf(p.division) }
    var confirmReset by remember { mutableStateOf(false) }
    var confirmLogout by remember { mutableStateOf(false) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = OcrAndExportHelper.saveImageUriToInternalFile(
                    context = context,
                    uri = uri,
                    fileName = "profile_avatar.jpg",
                    maxWidth = 512
                )
                res.onSuccess { viewModel.saveProfilePhotoPath(it) }
                    .onFailure { viewModel.emitToast("Failed to save avatar") }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Google Cloud Account Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, SignalEmerald.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(SignalEmeraldContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = SignalEmerald)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentUser?.displayName ?: "Google Account Connected",
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = currentUser?.email ?: "Real-time Firestore Sync Enabled",
                                style = MaterialTheme.typography.bodySmall,
                                color = SignalEmerald,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = { confirmLogout = true },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Logout", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Employee Profile Summary + Form Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(24.dp),
                tonalElevation = 1.dp,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Employee Profile", style = MaterialTheme.typography.titleLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(onClick = { confirmReset = true }) {
                                Text("Clear", color = MaterialTheme.colorScheme.error)
                            }
                            TextButton(onClick = { editMode = !editMode }) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (editMode) "Done" else "Edit")
                            }
                        }
                    }

                    // Clean Summary Card
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                val localPhoto = snapshot.prefs.profilePhotoPath
                                val photoModel: Any? = when {
                                    localPhoto.isNotBlank() && File(localPhoto).exists() -> File(localPhoto)
                                    currentUser?.photoUrl != null -> currentUser.photoUrl
                                    else -> null
                                }
                                Box(
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(CircleShape)
                                        .background(RailwayNavy)
                                        .clickable {
                                            avatarPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (photoModel != null) {
                                        AsyncImage(
                                            model = photoModel,
                                            contentDescription = "Employee Avatar",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(Icons.Default.Person, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = p.name.ifBlank { "Set Employee Name" },
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = p.nameHindi.ifBlank { "Tap Edit to add Hindi name" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${p.desig.ifBlank { "Designation" }} • ${p.hq.ifBlank { "HQ" }}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SignalEmerald
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ProfileMetricPill("Daily Rate", "₹${p.dailyRate.roundToInt()}/day", Modifier.weight(1f))
                                ProfileMetricPill("PF / HRMS", p.empid.ifBlank { "—" }, Modifier.weight(1f))
                                ProfileMetricPill("Division", p.division.ifBlank { "—" }, Modifier.weight(1f))
                            }
                        }
                    }

                    if (editMode) {
                        OutlinedButton(
                            onClick = {
                                avatarPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Upload Employee Photo")
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = { Text("Name (English) *") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("profile_name_input")
                            )
                            OutlinedTextField(
                                value = nameHindi,
                                onValueChange = { nameHindi = it },
                                label = { Text("नाम (हिन्दी)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = desig,
                                onValueChange = { desig = it },
                                label = { Text("Designation") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = empid,
                                onValueChange = { empid = it },
                                label = { Text("PF / HRMS No.") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Text("7th CPC Pay Level", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(PayLevelTier.entries) { tier ->
                                FilterChip(
                                    selected = payLevel == tier,
                                    onClick = {
                                        payLevel = tier
                                        if (tier != PayLevelTier.CUSTOM) {
                                            dailyRate = tier.defaultRate.roundToInt().toString()
                                        }
                                    },
                                    label = { Text(tier.label) }
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = dailyRate,
                                onValueChange = {
                                    dailyRate = it
                                    it.toDoubleOrNull()?.let { r -> payLevel = PayLevelTier.detectFromRate(r) }
                                },
                                label = { Text("Daily TA Rate (₹)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = basicPay,
                                onValueChange = { basicPay = it },
                                label = { Text("Basic Pay (वेतन)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = payScale,
                                onValueChange = { payScale = it },
                                label = { Text("Pay Scale / GP") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = hq,
                                onValueChange = { hq = it },
                                label = { Text("Headquarters") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = branch,
                                onValueChange = { branch = it },
                                label = { Text("Branch (शाखा)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = division,
                                onValueChange = { division = it },
                                label = { Text("Division (मंडल)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Button(
                            onClick = {
                                viewModel.saveProfile(
                                    p.copy(
                                        name = name.trim(),
                                        nameHindi = nameHindi.trim(),
                                        desig = desig.trim(),
                                        empid = empid.trim(),
                                        payLevel = payLevel.code,
                                        dailyRate = dailyRate.toDoubleOrNull() ?: 625.0,
                                        basicPay = basicPay.trim(),
                                        payScale = payScale.trim(),
                                        branch = branch.trim(),
                                        hq = hq.trim(),
                                        division = division.trim()
                                    )
                                )
                                editMode = false
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("save_profile_button")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Save Employee Profile")
                        }
                    }
                }
            }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Clear Profile?") },
            text = { Text("Reset all employee profile fields to set up a new profile?") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.resetProfileClean()
                    confirmReset = false
                    editMode = true
                }) { Text("Clear", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } }
        )
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("Sign Out?") },
            text = { Text("Sign out of your Google account? All synced bills remain safely stored in your cloud account.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmLogout = false
                    onSignOut()
                }) { Text("Sign Out", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ProfileMetricPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun HistorySummaryScreen(
    snapshot: RailwayUiSnapshot,
    viewModel: RailwayViewModel,
    onSelectMonthAndGoHome: (String) -> Unit
) {
    val activeYear = snapshot.activeMonth.split("-").firstOrNull() ?: "2026"
    var selectedYear by remember { mutableStateOf(activeYear) }
    val years = listOf("2025", "2026", "2027")
    val months = (1..12).map { it.toString().padStart(2, '0') }
    val rate = if (snapshot.profile.dailyRate > 0) snapshot.profile.dailyRate else 625.0

    val yearTaTotal = months.sumOf { m ->
        val ym = "$selectedYear-$m"
        val ta = snapshot.taEntries.filter { it.month == ym }.sumOf { rate * it.slab }
        val bd = snapshot.breakdownEntries.filter { it.month == ym }.sumOf { if (it.amount > 0) it.amount else rate }
        ta + bd
    }
    val yearConvTotal = months.sumOf { m ->
        val ym = "$selectedYear-$m"
        snapshot.convEntries.filter { it.month == ym }.sumOf { it.amount * if (it.includeReturn) 2 else 1 }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(24.dp),
                tonalElevation = 1.dp,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Bill & Activity History", style = MaterialTheme.typography.titleLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            years.forEach { y ->
                                FilterChip(
                                    selected = selectedYear == y,
                                    onClick = { selectedYear = y },
                                    label = { Text(y) }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProfileMetricPill("Total TA", "₹${yearTaTotal.roundToInt()}", Modifier.weight(1f))
                        ProfileMetricPill("Total Conv", "₹${yearConvTotal.roundToInt()}", Modifier.weight(1f))
                        ProfileMetricPill("Diary Logs", "${snapshot.diaryEntries.size}", Modifier.weight(1f))
                    }

                    months.forEach { m ->
                        val ym = "$selectedYear-$m"
                        val taList = snapshot.taEntries.filter { it.month == ym }
                        val bdList = snapshot.breakdownEntries.filter { it.month == ym }
                        val convList = snapshot.convEntries.filter { it.month == ym }
                        val taSum = taList.sumOf { rate * it.slab } + bdList.sumOf { if (it.amount > 0) it.amount else rate }
                        val convSum = convList.sumOf { it.amount * if (it.includeReturn) 2 else 1 }
                        val isCurrent = ym == snapshot.activeMonth

                        Surface(
                            color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(16.dp),
                            border = if (isCurrent) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onSelectMonthAndGoHome(ym) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(BillFormatters.formatMonthName(ym), style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "TA: ${taList.size + bdList.size} days • Conv: ${convList.size} trips",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("TA: ₹${taSum.roundToInt()}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    Text("Conv: ₹${convSum.roundToInt()}", style = MaterialTheme.typography.labelMedium, color = SignalEmerald)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Activity History Log
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(24.dp),
                tonalElevation = 1.dp,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Recent Action History Log", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { viewModel.clearActivityLogs() }) {
                            Text("Clear Log", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    if (snapshot.activityLogs.isEmpty()) {
                        Text(
                            text = "No activity recorded yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val sdf = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.US) }
                        snapshot.activityLogs.take(30).forEach { log ->
                            val timeLabel = log.createdAt?.toDate()?.let { sdf.format(it) } ?: sdf.format(Date())
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = log.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(timeLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    snapshot: RailwayUiSnapshot,
    viewModel: RailwayViewModel,
    onExportBackupShare: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var confirmClearMonth by remember { mutableStateOf(false) }

    val hasPin = snapshot.prefs.appPin.length == 4
    val storageKb = remember(snapshot.prefs) {
        OcrAndExportHelper.calculateLocalStorageBytes(context) / 1024L
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    if (!content.isNullOrBlank()) {
                        viewModel.importBackupJson(content)
                    } else {
                        viewModel.emitToast("Selected file is empty")
                    }
                } catch (e: Exception) {
                    viewModel.emitToast("Unable to read backup file")
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 4-Digit PIN App Lock Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(24.dp),
                tonalElevation = 1.dp,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text("App Lock (4-Digit PIN)", style = MaterialTheme.typography.titleMedium)
                                Text("Protect your TA, Diary & Conveyance bills", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Surface(
                            color = if (hasPin) SignalEmeraldContainer else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = if (hasPin) "Enabled" else "Off",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (hasPin) SignalEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = newPin,
                            onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) newPin = it },
                            label = { Text("New 4-Digit PIN") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("new_pin_input")
                        )
                        OutlinedTextField(
                            value = confirmPin,
                            onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) confirmPin = it },
                            label = { Text("Confirm PIN") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("confirm_pin_input")
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                when {
                                    newPin.length != 4 -> viewModel.emitToast("Enter a valid 4-digit PIN")
                                    newPin != confirmPin -> viewModel.emitToast("Both PIN fields must match")
                                    else -> {
                                        viewModel.setAppPin(newPin)
                                        newPin = ""
                                        confirmPin = ""
                                    }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("save_pin_button")
                        ) {
                            Text(if (hasPin) "Change PIN" else "Enable PIN Lock")
                        }
                        if (hasPin) {
                            OutlinedButton(
                                onClick = { viewModel.setAppPin("") },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Disable", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        // Storage, Backup & Clear Month Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(24.dp),
                tonalElevation = 1.dp,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Cloud Sync, Local Storage & Backup", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Firestore offline cache active • Local media storage used: ${storageKb} KB",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = onExportBackupShare,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_save_drive_button")
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Save / Share Backup to Google Drive (.json)")
                    }

                    OutlinedButton(
                        onClick = { importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_restore_json_button")
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Restore from Backup File (.json)")
                    }

                    OutlinedButton(
                        onClick = { confirmClearMonth = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_clear_month_button")
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Clear ${snapshot.activeMonth} Entries", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    if (confirmClearMonth) {
        AlertDialog(
            onDismissRequest = { confirmClearMonth = false },
            title = { Text("Clear ${snapshot.activeMonth} Data?") },
            text = { Text("Delete all TA, Breakdown, and Conveyance entries for ${BillFormatters.formatMonthName(snapshot.activeMonth)}?") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearSelectedMonthData()
                    confirmClearMonth = false
                }) { Text("Clear", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmClearMonth = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun HelpRulesScreen() {
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(24.dp),
                tonalElevation = 1.dp,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Indian Railways TA Rules (7th CPC)", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "• Daily TA Rates: Level 1–5 (₹625), Level 6–8 (₹1000), Level 9–11 (₹1125), Level 12–13 (₹1250), Level 14 & Above (₹1500).",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "• Absence Slabs: 100% TA for absence exceeding 12 hours • 70% TA for 6 to 12 hours • 30% TA for up to 6 hours.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "• 8 KM Rule: Travelling Allowance is admissible only for official journeys beyond 8 KM from headquarters.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "• Offline + Cloud Sync: All journeys, conveyance trips, depot rate lists, and duty diary notes work offline and automatically sync to your Google account when online.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Railway Portals Quick Launch", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Open Indian Railways HRMS portal to submit your TA/Conveyance figures, or check live train timings on NTES while filling TA journeys.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://hrms.indianrail.gov.in")))
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("HRMS Portal")
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                        }
                        Button(
                            onClick = {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://enquiry.indianrail.gov.in/mntes/")))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SignalEmerald),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("NTES Live")
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }
    }
}

package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.OcrAndExportHelper
import com.example.data.currentIsoDate
import com.example.ui.theme.RailwayNavy
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SignalEmeraldContainer
import com.example.viewmodel.RailwayUiSnapshot
import com.example.viewmodel.RailwayViewModel
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConveyanceScreen(
    snapshot: RailwayUiSnapshot,
    viewModel: RailwayViewModel,
    onOpenPrintConv: () -> Unit
) {
    val activeDepot = snapshot.activeDepot
    val fareShift = snapshot.prefs.fareShift
    val chartPhotoPath = snapshot.prefs.depotChartPaths[activeDepot.id] ?: ""

    val defaultDate = remember(snapshot.activeMonth) {
        val today = currentIsoDate()
        if (today.startsWith(snapshot.activeMonth)) today else "${snapshot.activeMonth}-01"
    }

    var cDate by remember(defaultDate) { mutableStateOf(defaultDate) }
    var cMode by remember { mutableStateOf("Bus") }
    var cFrom by remember(activeDepot.baseFrom) { mutableStateOf(activeDepot.baseFrom) }
    var cTo by remember { mutableStateOf("") }
    var cKm by remember { mutableStateOf("") }
    var cAmt by remember { mutableStateOf("") }
    var cPurpose by remember { mutableStateOf("OHE कार्य हेतु") }
    var includeReturn by remember { mutableStateOf(true) }

    var depotDropdownExpanded by remember { mutableStateOf(false) }
    var routeDropdownExpanded by remember { mutableStateOf(false) }
    var modeDropdownExpanded by remember { mutableStateOf(false) }
    var showChartPhoto by remember { mutableStateOf(false) }
    var showRateManagerSheet by remember { mutableStateOf(false) }
    var pendingDeleteConvId by remember { mutableStateOf<String?>(null) }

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
                        Text("अनुषंगिक बिल (Conveyance)", style = MaterialTheme.typography.titleMedium)
                        Button(
                            onClick = { showRateManagerSheet = true },
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("open_rate_manager_button")
                        ) {
                            Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Rate Lists", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    // Active Depot Selector + Day/Night Toggle
                    Surface(
                        color = SignalEmeraldContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, SignalEmerald.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ExposedDropdownMenuBox(
                                    expanded = depotDropdownExpanded,
                                    onExpandedChange = { depotDropdownExpanded = it },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    OutlinedTextField(
                                        value = "${activeDepot.title} (${activeDepot.routes.size})",
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Depot Rate List") },
                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = depotDropdownExpanded) },
                                        singleLine = true,
                                        modifier = Modifier
                                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                            .fillMaxWidth()
                                    )
                                    ExposedDropdownMenu(
                                        expanded = depotDropdownExpanded,
                                        onDismissRequest = { depotDropdownExpanded = false }
                                    ) {
                                        snapshot.effectiveDepots.forEach { depot ->
                                            DropdownMenuItem(
                                                text = { Text("${depot.title} (${depot.routes.size} routes)") },
                                                onClick = {
                                                    viewModel.selectActiveDepot(depot.id)
                                                    cFrom = depot.baseFrom
                                                    depotDropdownExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterChip(
                                    selected = fareShift == "DAY",
                                    onClick = { viewModel.setFareShift("DAY") },
                                    label = { Text("Day Fare") }
                                )
                                FilterChip(
                                    selected = fareShift == "NIGHT",
                                    onClick = { viewModel.setFareShift("NIGHT") },
                                    label = { Text("Night Fare") }
                                )
                            }

                            // Station Route Dropdown
                            ExposedDropdownMenuBox(
                                expanded = routeDropdownExpanded,
                                onExpandedChange = { routeDropdownExpanded = it },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = if (cTo.isBlank()) "-- Choose Station Route (${fareShift}) --" else "$cFrom → $cTo (₹$cAmt)",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Quick Fill from ${activeDepot.baseFrom} List") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = routeDropdownExpanded) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                        .fillMaxWidth()
                                )
                                ExposedDropdownMenu(
                                    expanded = routeDropdownExpanded,
                                    onDismissRequest = { routeDropdownExpanded = false }
                                ) {
                                    activeDepot.routes.forEach { route ->
                                        val fare = if (fareShift == "NIGHT") route.night else route.day
                                        DropdownMenuItem(
                                            text = { Text("${route.from} → ${route.to} (${route.km} KM | Day ₹${route.day} / Night ₹${route.night})") },
                                            onClick = {
                                                cFrom = route.from
                                                cTo = route.to
                                                cKm = route.km.toString()
                                                cAmt = fare.toString()
                                                routeDropdownExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            if (chartPhotoPath.isNotBlank() && File(chartPhotoPath).exists()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Rate Chart Photo Saved", style = MaterialTheme.typography.labelMedium, color = SignalEmerald)
                                    TextButton(onClick = { showChartPhoto = !showChartPhoto }) {
                                        Text(if (showChartPhoto) "Hide Photo" else "View Photo")
                                    }
                                }
                                if (showChartPhoto) {
                                    AsyncImage(
                                        model = File(chartPhotoPath),
                                        contentDescription = "Depot Rate Chart",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 220.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                    )
                                }
                            }
                        }
                    }

                    // Conveyance Entry Fields
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = cDate,
                            onValueChange = { cDate = it },
                            label = { Text("Date *") },
                            singleLine = true,
                            modifier = Modifier.weight(1.1f)
                        )
                        ExposedDropdownMenuBox(
                            expanded = modeDropdownExpanded,
                            onExpandedChange = { modeDropdownExpanded = it },
                            modifier = Modifier.weight(0.9f)
                        ) {
                            OutlinedTextField(
                                value = cMode,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Mode") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = modeDropdownExpanded) },
                                singleLine = true,
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = modeDropdownExpanded,
                                onDismissRequest = { modeDropdownExpanded = false }
                            ) {
                                listOf("Bus", "Auto / Taxi", "Own Bike").forEach { m ->
                                    DropdownMenuItem(
                                        text = { Text(m) },
                                        onClick = {
                                            cMode = m
                                            modeDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = cFrom,
                            onValueChange = { cFrom = it },
                            label = { Text("From *") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("conv_from_input")
                        )
                        OutlinedTextField(
                            value = cTo,
                            onValueChange = { cTo = it },
                            label = { Text("To *") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("conv_to_input")
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = cKm,
                            onValueChange = { cKm = it },
                            label = { Text("One-Way KM") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = cAmt,
                            onValueChange = { cAmt = it },
                            label = { Text("One-Way Fare (₹)*") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("conv_fare_input")
                        )
                    }

                    OutlinedTextField(
                        value = cPurpose,
                        onValueChange = { cPurpose = it },
                        label = { Text("यात्रा का उद्देश्य (Purpose)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(checked = includeReturn, onCheckedChange = { includeReturn = it })
                        Text(
                            text = "Include Return Row (— वापसी —) automatically",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Button(
                        onClick = {
                            val amtVal = cAmt.toDoubleOrNull() ?: 0.0
                            viewModel.addConveyanceEntry(cDate, cFrom, cTo, cMode, cKm, amtVal, cPurpose, includeReturn)
                            if (cDate.length == 10 && cFrom.isNotBlank() && cTo.isNotBlank() && amtVal > 0.0) {
                                cTo = ""
                                cKm = ""
                                cAmt = ""
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("add_conveyance_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Conveyance Entry", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }

        // Saved Conveyance Entries Card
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Entries (${snapshot.monthConvEntries.size})", style = MaterialTheme.typography.titleMedium)
                        Button(
                            onClick = onOpenPrintConv,
                            colors = ButtonDefaults.buttonColors(containerColor = SignalEmerald),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("print_conv_button")
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Print अनुषंगिक", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    if (snapshot.monthConvEntries.isEmpty()) {
                        Text(
                            text = "No conveyance entries for ${snapshot.activeMonth}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        snapshot.monthConvEntries.forEach { entry ->
                            val tripTotal = entry.amount * if (entry.includeReturn) 2 else 1
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${entry.date} • ${entry.fromStn} ↔ ${entry.toStn} (${entry.km} KM)",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = SignalEmerald
                                        )
                                        Text(
                                            text = "${entry.purpose} • ${if (entry.includeReturn) "Out + वापसी" else "One-Way"} (₹${tripTotal.roundToInt()})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { pendingDeleteConvId = entry.id }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete entry", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }

                    Surface(
                        color = SignalEmeraldContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("योग (Grand Total)", style = MaterialTheme.typography.titleSmall, color = Color(0xFF064E3B))
                            Text(
                                text = "₹${String.format("%.2f", snapshot.monthConvGrandTotal)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF064E3B)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRateManagerSheet) {
        DepotRateManagerBottomSheet(
            snapshot = snapshot,
            viewModel = viewModel,
            onDismiss = { showRateManagerSheet = false }
        )
    }

    if (pendingDeleteConvId != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteConvId = null },
            title = { Text("Delete Conveyance Entry?") },
            text = { Text("Remove this trip from ${snapshot.activeMonth}?") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteConveyanceEntry(pendingDeleteConvId!!)
                    pendingDeleteConvId = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteConvId = null }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DepotRateManagerBottomSheet(
    snapshot: RailwayUiSnapshot,
    viewModel: RailwayViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val activeDepot = snapshot.activeDepot
    val isScanning by viewModel.isScanningOcr.collectAsState()
    val chartPhotoPath = snapshot.prefs.depotChartPaths[activeDepot.id] ?: ""

    var selectedTab by remember { mutableIntStateOf(0) } // 0=Manual, 1=Bulk, 2=Photo Scan
    var showNewDepotForm by remember { mutableStateOf(false) }
    var newDepotTitle by remember { mutableStateOf("") }
    var newDepotBase by remember { mutableStateOf("") }

    var mgrFrom by remember(activeDepot.baseFrom) { mutableStateOf(activeDepot.baseFrom) }
    var mgrTo by remember { mutableStateOf("") }
    var mgrKm by remember { mutableStateOf("") }
    var mgrDay by remember { mutableStateOf("") }
    var mgrNight by remember { mutableStateOf("") }
    var bulkText by remember { mutableStateOf("") }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = OcrAndExportHelper.saveImageUriToInternalFile(
                    context = context,
                    uri = uri,
                    fileName = "rate_chart_${activeDepot.id}.jpg",
                    maxWidth = 1200
                )
                res.onSuccess { path -> viewModel.saveDepotChartPhotoPath(activeDepot.id, path) }
                    .onFailure { viewModel.emitToast("Failed to save rate chart photo") }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Depot Rate List Manager", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "${activeDepot.title} (${activeDepot.routes.size} routes)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { showNewDepotForm = !showNewDepotForm }) {
                        Text("+ New List")
                    }
                    if (activeDepot.id != "NSZ_DEFAULT") {
                        TextButton(onClick = { viewModel.deleteDepotList(activeDepot.id) }) {
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            if (showNewDepotForm) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = newDepotTitle,
                                onValueChange = { newDepotTitle = it },
                                label = { Text("List Name (e.g. ODG TRD)") },
                                singleLine = true,
                                modifier = Modifier.weight(1.3f)
                            )
                            OutlinedTextField(
                                value = newDepotBase,
                                onValueChange = { newDepotBase = it },
                                label = { Text("Base Stn") },
                                singleLine = true,
                                modifier = Modifier.weight(0.7f)
                            )
                        }
                        Button(
                            onClick = {
                                if (newDepotTitle.isNotBlank()) {
                                    viewModel.createDepotList(newDepotTitle, newDepotBase)
                                    newDepotTitle = ""
                                    newDepotBase = ""
                                    showNewDepotForm = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Create Empty Rate List")
                        }
                    }
                }
            }

            // 3 Mode Tabs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("1-by-1", "Bulk Text", "Photo OCR").forEachIndexed { idx, label ->
                    FilterChip(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        label = { Text(label) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = mgrFrom,
                                onValueChange = { mgrFrom = it },
                                label = { Text("From *") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = mgrTo,
                                onValueChange = { mgrTo = it },
                                label = { Text("To Station *") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = mgrKm,
                                onValueChange = { mgrKm = it },
                                label = { Text("KM") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = mgrDay,
                                onValueChange = { mgrDay = it },
                                label = { Text("Day ₹ *") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = mgrNight,
                                onValueChange = { mgrNight = it },
                                label = { Text("Night ₹") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Button(
                            onClick = {
                                viewModel.addSingleRouteToActiveDepot(
                                    from = mgrFrom,
                                    to = mgrTo,
                                    km = mgrKm.toLongOrNull() ?: 0L,
                                    day = mgrDay.toLongOrNull() ?: 0L,
                                    night = mgrNight.toLongOrNull() ?: (mgrDay.toLongOrNull() ?: 0L)
                                )
                                mgrTo = ""
                                mgrKm = ""
                                mgrDay = ""
                                mgrNight = ""
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("+ Add Station to ${activeDepot.title}")
                        }
                    }
                }
                1 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Format per line: To Station, KM, Day Fare, Night Fare",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = bulkText,
                            onValueChange = { bulkText = it },
                            placeholder = { Text("CHQ STN, 22, 70, 90\nBKA STN, 12, 50, 60") },
                            minLines = 3,
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                viewModel.importBulkRoutesToActiveDepot(bulkText)
                                bulkText = ""
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Import All Lines into List")
                        }
                    }
                }
                2 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Pick Rate Chart Photo")
                        }
                        if (chartPhotoPath.isNotBlank() && File(chartPhotoPath).exists()) {
                            AsyncImage(
                                model = File(chartPhotoPath),
                                contentDescription = "Rate Chart Preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { viewModel.scanDepotRateChartOcr(chartPhotoPath) },
                                    enabled = !isScanning,
                                    colors = ButtonDefaults.buttonColors(containerColor = SignalEmerald),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (isScanning) "Scanning..." else "Auto-Read Stations")
                                }
                                OutlinedButton(
                                    onClick = { viewModel.saveDepotChartPhotoPath(activeDepot.id, "") }
                                ) {
                                    Text("Remove", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            // Routes List inside Selected Depot
            Text(
                text = "Stations (${activeDepot.routes.size})",
                style = MaterialTheme.typography.titleSmall
            )
            Box(modifier = Modifier.heightIn(max = 200.dp)) {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(activeDepot.routes) { idx, route ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${route.from} → ${route.to} (${route.km} KM)",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Text(
                                        text = "Day ₹${route.day} | Night ₹${route.night}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { viewModel.deleteRouteFromActiveDepot(idx) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Remove route", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = RailwayNavy),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Done & Use This List")
            }
        }
    }
}

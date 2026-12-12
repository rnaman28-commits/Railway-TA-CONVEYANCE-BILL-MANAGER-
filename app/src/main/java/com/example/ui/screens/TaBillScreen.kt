package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.BillFormatters
import com.example.data.PayLevelTier
import com.example.data.currentIsoDate
import com.example.ui.theme.RailwayNavy
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalAmberContainer
import com.example.ui.theme.SignalEmerald
import com.example.viewmodel.RailwayUiSnapshot
import com.example.viewmodel.RailwayViewModel
import kotlin.math.roundToInt

@Composable
fun TaBillScreen(
    snapshot: RailwayUiSnapshot,
    viewModel: RailwayViewModel,
    onOpenPrintTa: () -> Unit
) {
    val activeRate = if (snapshot.profile.dailyRate > 0) snapshot.profile.dailyRate else 625.0
    val selectedTier = PayLevelTier.fromCode(snapshot.profile.payLevel)
    var customRateInput by remember(snapshot.profile.dailyRate) {
        mutableStateOf(activeRate.roundToInt().toString())
    }

    // TA Journey Form State
    val defaultDate = remember(snapshot.activeMonth) {
        val today = currentIsoDate()
        if (today.startsWith(snapshot.activeMonth)) today else "${snapshot.activeMonth}-01"
    }
    var taDate by remember(defaultDate) { mutableStateOf(defaultDate) }
    var taKm by remember { mutableStateOf("") }
    var taSlab by remember { mutableDoubleStateOf(0.7) }
    var taPurpose by remember { mutableStateOf("") }
    var outTrain by remember { mutableStateOf("") }
    var outDep by remember { mutableStateOf("") }
    var outArr by remember { mutableStateOf("") }
    var outFrom by remember { mutableStateOf(snapshot.profile.hq.ifBlank { "" }) }
    var outTo by remember { mutableStateOf("") }
    var retTrain by remember { mutableStateOf("") }
    var retDep by remember { mutableStateOf("") }
    var retArr by remember { mutableStateOf("") }
    var retFrom by remember { mutableStateOf("") }
    var retTo by remember { mutableStateOf("") }

    // Breakdown Form State
    var bdDate by remember(defaultDate) { mutableStateOf(defaultDate) }
    var bdTime by remember { mutableStateOf("") }
    var bdVehicle by remember { mutableStateOf("") }
    var bdPlace by remember { mutableStateOf("") }
    var bdPurpose by remember { mutableStateOf("") }

    var pendingDeleteTaId by remember { mutableStateOf<String?>(null) }
    var pendingDeleteBdId by remember { mutableStateOf<String?>(null) }

    val kmValue = taKm.toDoubleOrNull() ?: 0.0
    val showEightKmWarning = kmValue > 0.0 && kmValue <= 8.0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Add TA Journey Card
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
                        Text("Add TA Journey", style = MaterialTheme.typography.titleLarge)
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "${selectedTier.label} • ₹${activeRate.roundToInt()}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    // 7th CPC Pay Level Selector Chips
                    Text(
                        text = "7th CPC Pay Level / Daily Rate",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PayLevelTier.entries) { tier ->
                            FilterChip(
                                selected = selectedTier == tier,
                                onClick = {
                                    if (tier == PayLevelTier.CUSTOM) {
                                        viewModel.updatePayLevelQuick(tier, customRateInput.toDoubleOrNull() ?: activeRate)
                                    } else {
                                        viewModel.updatePayLevelQuick(tier)
                                    }
                                },
                                label = {
                                    Text(
                                        if (tier == PayLevelTier.CUSTOM) "Custom" else "${tier.label} (₹${tier.defaultRate.roundToInt()})",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            )
                        }
                    }

                    if (selectedTier == PayLevelTier.CUSTOM) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = customRateInput,
                                onValueChange = { customRateInput = it },
                                label = { Text("Custom Daily Rate (₹)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    customRateInput.toDoubleOrNull()?.takeIf { it > 0 }?.let {
                                        viewModel.updatePayLevelQuick(PayLevelTier.CUSTOM, it)
                                    }
                                },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Apply")
                            }
                        }
                    }

                    // Date & Distance Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = taDate,
                            onValueChange = { taDate = it },
                            label = { Text("Date (YYYY-MM-DD)*") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1.3f)
                                .testTag("ta_date_input")
                        )
                        OutlinedTextField(
                            value = taKm,
                            onValueChange = { taKm = it },
                            label = { Text("KM") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(0.7f)
                                .testTag("ta_km_input")
                        )
                    }

                    if (showEightKmWarning) {
                        Surface(
                            color = SignalAmberContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = SignalAmber, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Railway Rule: TA is admissible only for journeys beyond 8 KM from headquarters.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF78350F)
                                )
                            }
                        }
                    }

                    // TA Slab Chips
                    Text(
                        text = "TA Slab (%) — Auto-updates from Outward Left & Return Arrived",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            1.0 to "100%\n>12h",
                            0.7 to "70%\n6–12h",
                            0.3 to "30%\n≤6h",
                            0.0 to "0%\nNil"
                        ).forEach { (slabVal, label) ->
                            val selected = kotlin.math.abs(taSlab - slabVal) < 0.01
                            Surface(
                                color = if (selected) RailwayNavy else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("slab_${(slabVal * 100).roundToInt()}"),
                                onClick = { taSlab = slabVal }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = taPurpose,
                        onValueChange = { taPurpose = it },
                        label = { Text("Object of Journey (यात्रा का उद्देश्य)") },
                        placeholder = { Text("e.g. OHE MAINTENANCE WORK") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ta_purpose_input")
                    )

                    // 1. Outward Journey Box
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "1. Outward Journey (जाने का विवरण)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            OutlinedTextField(
                                value = outTrain,
                                onValueChange = { outTrain = it },
                                label = { Text("Train No. / Vehicle (e.g. DETC150/2)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = outDep,
                                    onValueChange = {
                                        outDep = it
                                        BillFormatters.autoCalculateSlab(it, retArr)?.let { s -> taSlab = s }
                                    },
                                    label = { Text("Left (HH:MM)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = outArr,
                                    onValueChange = { outArr = it },
                                    label = { Text("Arrived (HH:MM)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = outFrom,
                                    onValueChange = { outFrom = it },
                                    label = { Text("From Stn *") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("ta_out_from_input")
                                )
                                OutlinedTextField(
                                    value = outTo,
                                    onValueChange = { outTo = it },
                                    label = { Text("To Stn *") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("ta_out_to_input")
                                )
                            }
                        }
                    }

                    // 2. Return Journey Box
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "2. Return Journey (वापसी — Auto-swaps if blank)",
                                style = MaterialTheme.typography.titleSmall
                            )
                            OutlinedTextField(
                                value = retTrain,
                                onValueChange = { retTrain = it },
                                label = { Text("Train No. / Vehicle (Auto-copies Outward)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = retDep,
                                    onValueChange = { retDep = it },
                                    label = { Text("Left (HH:MM)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = retArr,
                                    onValueChange = {
                                        retArr = it
                                        BillFormatters.autoCalculateSlab(outDep, it)?.let { s -> taSlab = s }
                                    },
                                    label = { Text("Arrived (HH:MM)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = retFrom,
                                    onValueChange = { retFrom = it },
                                    label = { Text("From (Auto)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = retTo,
                                    onValueChange = { retTo = it },
                                    label = { Text("To (Auto)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            viewModel.addTaEntry(
                                date = taDate,
                                km = taKm,
                                slab = taSlab,
                                purpose = taPurpose,
                                outTrain = outTrain,
                                outDep = outDep,
                                outArr = outArr,
                                outFrom = outFrom,
                                outTo = outTo,
                                retTrain = retTrain,
                                retDep = retDep,
                                retArr = retArr,
                                retFrom = retFrom,
                                retTo = retTo
                            )
                            if (taDate.length == 10 && outFrom.isNotBlank() && outTo.isNotBlank()) {
                                taKm = ""
                                taPurpose = ""
                                outTrain = ""
                                outDep = ""
                                outArr = ""
                                outTo = ""
                                retTrain = ""
                                retDep = ""
                                retArr = ""
                                retFrom = ""
                                retTo = ""
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("add_ta_entry_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Add TA Journey Entry", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }

        // 2. Saved TA Journeys List & Summary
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
                        Text(
                            text = "Journeys (${snapshot.monthTaEntries.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Button(
                            onClick = onOpenPrintTa,
                            colors = ButtonDefaults.buttonColors(containerColor = SignalEmerald),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("print_ta_journal_button")
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Print GA 31", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    if (snapshot.monthTaEntries.isEmpty()) {
                        Text(
                            text = "No TA journeys added for ${snapshot.activeMonth} yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        snapshot.monthTaEntries.forEach { entry ->
                            val rowAmt = activeRate * entry.slab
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
                                            text = "${BillFormatters.formatDocxDate(entry.date)} • ${entry.percent}% (₹${String.format("%.2f", rowAmt)})",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "${entry.outFrom} → ${entry.outTo} → ${entry.retTo}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (entry.purpose.isNotBlank()) {
                                            Text(
                                                text = entry.purpose,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { pendingDeleteTaId = entry.id },
                                        modifier = Modifier.testTag("delete_ta_${entry.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Delete TA entry",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Combined TA + Breakdown Grand Total Box
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Grand Total (TA ${snapshot.monthTaEntries.size} + B/D ${snapshot.monthBreakdownEntries.size})",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "₹${snapshot.monthTaGrandTotal.roundToInt()}/-",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Text(
                                text = BillFormatters.numberToIndianWords(snapshot.monthTaGrandTotal),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 3. Breakdown Entry Section (Right Beneath TA Journeys)
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.5.dp, SignalAmber.copy(alpha = 0.45f)),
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Bolt, contentDescription = null, tint = SignalAmber)
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text("Breakdown Entry (ब्रेकडाउन विवरण)", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Auto-placed beneath same-date TA row in GA 31",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            color = SignalAmberContainer,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "${snapshot.monthBreakdownEntries.size}",
                                style = MaterialTheme.typography.labelLarge,
                                color = SignalAmber,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = bdDate,
                            onValueChange = { bdDate = it },
                            label = { Text("Date *") },
                            singleLine = true,
                            modifier = Modifier.weight(1.2f)
                        )
                        OutlinedTextField(
                            value = bdTime,
                            onValueChange = { bdTime = it },
                            label = { Text("Time (HH:MM)") },
                            singleLine = true,
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = bdVehicle,
                            onValueChange = { bdVehicle = it },
                            label = { Text("Vehicle / T/W") },
                            placeholder = { Text("T/W 230051") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = bdPlace,
                            onValueChange = { bdPlace = it },
                            label = { Text("Place / Mast *") },
                            placeholder = { Text("NSZ KM 810") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("bd_place_input")
                        )
                    }
                    OutlinedTextField(
                        value = bdPurpose,
                        onValueChange = { bdPurpose = it },
                        label = { Text("Purpose (उद्देश्य) *") },
                        placeholder = { Text("AS PER TPC MSG B/D OHE FAULT ATTEND") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bd_purpose_input")
                    )

                    Surface(
                        color = SignalAmberContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Slab Rate (100% Auto)", style = MaterialTheme.typography.labelLarge, color = Color(0xFF78350F))
                            Text("₹${activeRate.roundToInt()}/-", style = MaterialTheme.typography.titleSmall, color = RailwayNavy)
                        }
                    }

                    Button(
                        onClick = {
                            viewModel.addBreakdownEntry(bdDate, bdTime, bdVehicle, bdPlace, bdPurpose)
                            if (bdDate.length == 10 && bdPlace.isNotBlank() && bdPurpose.isNotBlank()) {
                                bdTime = ""
                                bdVehicle = ""
                                bdPlace = ""
                                bdPurpose = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SignalAmber),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("add_breakdown_button")
                    ) {
                        Text("+ Add Breakdown Entry", style = MaterialTheme.typography.titleSmall)
                    }

                    snapshot.monthBreakdownEntries.forEach { bd ->
                        Surface(
                            color = SignalAmberContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${BillFormatters.formatDocxDate(bd.date)} • ${bd.time.ifBlank { "—" }} • ₹${bd.amount.roundToInt()}/-",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color(0xFF78350F)
                                    )
                                    Text(
                                        text = "${bd.vehicle} | ${bd.place} — ${bd.purpose}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                IconButton(onClick = { pendingDeleteBdId = bd.id }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete breakdown", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (pendingDeleteTaId != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteTaId = null },
            title = { Text("Delete TA Entry?") },
            text = { Text("Remove this TA journey from ${snapshot.activeMonth}?") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteTaEntry(pendingDeleteTaId!!)
                    pendingDeleteTaId = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteTaId = null }) { Text("Cancel") } }
        )
    }

    if (pendingDeleteBdId != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteBdId = null },
            title = { Text("Delete Breakdown?") },
            text = { Text("Remove this breakdown duty entry?") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteBreakdownEntry(pendingDeleteBdId!!)
                    pendingDeleteBdId = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteBdId = null }) { Text("Cancel") } }
        )
    }
}

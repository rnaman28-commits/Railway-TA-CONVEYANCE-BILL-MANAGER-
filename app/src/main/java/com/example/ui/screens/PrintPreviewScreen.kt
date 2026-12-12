package com.example.ui.screens

import android.annotation.SuppressLint
import android.webkit.WebView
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.BillFormatters
import com.example.data.OcrAndExportHelper
import com.example.ui.theme.SignalEmerald
import com.example.viewmodel.RailwayUiSnapshot
import com.example.viewmodel.RailwayViewModel

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PrintPreviewScreen(
    snapshot: RailwayUiSnapshot,
    previewType: String,
    onChangePreviewType: (String) -> Unit,
    viewModel: RailwayViewModel
) {
    val context = LocalContext.current

    val htmlContent = remember(
        previewType,
        snapshot.profile,
        snapshot.activeMonth,
        snapshot.monthTaEntries,
        snapshot.monthBreakdownEntries,
        snapshot.monthConvEntries,
        snapshot.prefs.scannedBillPhotoPath
    ) {
        when (previewType) {
            "CONV" -> BillFormatters.buildConveyanceHtml(
                profile = snapshot.profile,
                month = snapshot.activeMonth,
                convEntries = snapshot.monthConvEntries
            )
            "SCAN" -> BillFormatters.buildScannedPhotoHtml(
                profile = snapshot.profile,
                month = snapshot.activeMonth,
                photoFilePath = snapshot.prefs.scannedBillPhotoPath
            )
            else -> BillFormatters.buildGa31TaHtml(
                profile = snapshot.profile,
                month = snapshot.activeMonth,
                taEntries = snapshot.monthTaEntries,
                breakdownEntries = snapshot.monthBreakdownEntries
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top Preview Switcher & Print/Share Actions
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(18.dp),
            tonalElevation = 1.dp,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("TA" to "TA (GA 31)", "CONV" to "अनुषंगिक", "SCAN" to "Scan").forEach { (code, label) ->
                        FilterChip(
                            selected = previewType == code,
                            onClick = { onChangePreviewType(code) },
                            label = { Text(label) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("preview_tab_$code")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            val fileName = "Railway_${previewType}_Bill_${snapshot.activeMonth}.html"
                            OcrAndExportHelper.shareTextFile(
                                context = context,
                                fileName = fileName,
                                mimeType = "text/html",
                                content = htmlContent,
                                chooserTitle = "Share Railway $previewType Bill (${snapshot.activeMonth})"
                            )
                            viewModel.logPrintOrShare("Shared Bill: $fileName")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8)),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_bill_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share / Save")
                    }

                    Button(
                        onClick = {
                            OcrAndExportHelper.printHtmlDocument(
                                context = context,
                                jobName = "Railway_${previewType}_${snapshot.activeMonth}",
                                htmlContent = htmlContent
                            )
                            viewModel.logPrintOrShare("Printed / Saved PDF ($previewType)")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SignalEmerald),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("print_pdf_button")
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Print / PDF")
                    }
                }
            }
        }

        // Official Printable Paper Preview (Pinch-Zoomable WebView)
        Surface(
            color = Color.White,
            shape = RoundedCornerShape(18.dp),
            shadowElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        setBackgroundColor(android.graphics.Color.WHITE)
                    }
                },
                update = { webView ->
                    webView.loadDataWithBaseURL(null, htmlContent, "text/html", "UTF-8", null)
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

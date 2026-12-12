package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.content.FileProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object OcrAndExportHelper {

    suspend fun saveImageUriToInternalFile(
        context: Context,
        uri: Uri,
        fileName: String,
        maxWidth: Int = 1400
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val imagesDir = File(context.filesDir, "images").apply { mkdirs() }
            val outFile = File(imagesDir, fileName)
            val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return@withContext Result.failure(IllegalArgumentException("Unable to read image"))

            val scaled = if (bitmap.width > maxWidth) {
                val ratio = maxWidth.toFloat() / bitmap.width.toFloat()
                Bitmap.createScaledBitmap(bitmap, maxWidth, (bitmap.height * ratio).toInt(), true)
            } else bitmap

            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 84, fos)
            }
            if (scaled !== bitmap) scaled.recycle()
            bitmap.recycle()
            Result.success(outFile.absolutePath)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun createCameraCaptureUri(context: Context, fileName: String): Pair<File, Uri> {
        val imagesDir = File(context.filesDir, "images").apply { mkdirs() }
        val file = File(imagesDir, fileName)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return file to uri
    }

    suspend fun recognizeTextFromFile(filePath: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val file = File(filePath)
            if (!file.exists()) return@withContext Result.failure(IllegalStateException("Image file not found"))
            val bitmap = BitmapFactory.decodeFile(file.absolutePath)
                ?: return@withContext Result.failure(IllegalStateException("Unable to decode image"))
            val inputImage = InputImage.fromBitmap(bitmap, 0)
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val textResult = recognizer.process(inputImage).await()
            recognizer.close()
            bitmap.recycle()
            Result.success(textResult.text.trim())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun parseRateRoutesFromText(rawText: String, baseFrom: String): List<DepotRoute> {
        val cleanBase = baseFrom.trim().uppercase().ifBlank { "STN" }
        val result = mutableListOf<DepotRoute>()
        rawText.lines().forEach { line ->
            val clean = line.trim()
            if (clean.isBlank()) return@forEach
            val commaParts = clean.split(Regex("[,|\\t]+")).map { it.trim() }.filter { it.isNotEmpty() }
            if (commaParts.size >= 2) {
                var from = cleanBase
                var to = ""
                var km = 0L
                var day = 0L
                var night = 0L
                when {
                    commaParts.size >= 5 -> {
                        from = commaParts[0].uppercase()
                        to = commaParts[1].uppercase()
                        km = commaParts[2].replace(Regex("[^\\d]"), "").toLongOrNull() ?: 0L
                        day = commaParts[3].replace(Regex("[^\\d]"), "").toLongOrNull() ?: 0L
                        night = commaParts[4].replace(Regex("[^\\d]"), "").toLongOrNull() ?: day
                    }
                    commaParts.size == 4 -> {
                        to = commaParts[0].uppercase()
                        km = commaParts[1].replace(Regex("[^\\d]"), "").toLongOrNull() ?: 0L
                        day = commaParts[2].replace(Regex("[^\\d]"), "").toLongOrNull() ?: 0L
                        night = commaParts[3].replace(Regex("[^\\d]"), "").toLongOrNull() ?: day
                    }
                    commaParts.size == 3 -> {
                        to = commaParts[0].uppercase()
                        km = commaParts[1].replace(Regex("[^\\d]"), "").toLongOrNull() ?: 0L
                        day = commaParts[2].replace(Regex("[^\\d]"), "").toLongOrNull() ?: 0L
                        night = day
                    }
                    else -> {
                        to = commaParts[0].uppercase()
                        day = commaParts[1].replace(Regex("[^\\d]"), "").toLongOrNull() ?: 0L
                        night = day
                    }
                }
                if (to.isNotBlank() && day > 0L) {
                    result.add(DepotRoute(from = from, to = to.take(28), km = km, day = day, night = night))
                }
            } else {
                // Free-form OCR fallback line parsing
                val nums = Regex("\\d+").findAll(clean).mapNotNull { it.value.toLongOrNull() }.toList()
                val label = clean.replace(Regex("[\\d₹Rs./\\-:|]+", RegexOption.IGNORE_CASE), " ")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                    .uppercase()
                if (label.length >= 2 && nums.isNotEmpty()) {
                    val (km, day, night) = when {
                        nums.size >= 3 -> Triple(nums[0], nums[1], nums[2])
                        nums.size == 2 -> Triple(nums[0], nums[1], nums[1])
                        else -> Triple(0L, nums[0], nums[0])
                    }
                    if (day in 10L..5000L) {
                        result.add(DepotRoute(from = cleanBase, to = label.take(24), km = km, day = day, night = night))
                    }
                }
            }
        }
        return result
    }

    fun parseScannedTaRows(
        rawText: String,
        activeMonth: String,
        dailyRate: Double,
        hqFallback: String
    ): List<TaEntry> {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val entries = mutableListOf<TaEntry>()
        val dateRegex = Regex("(\\d{1,2})[/\\-](\\d{1,2})[/\\-](\\d{2,4})")
        val stnRegex = Regex("\\b[A-Z]{2,6}\\b")

        lines.forEach { line ->
            val match = dateRegex.find(line)
            if (match != null) {
                val d = match.groupValues[1].padStart(2, '0')
                val m = match.groupValues[2].padStart(2, '0')
                val yRaw = match.groupValues[3]
                val y = if (yRaw.length == 2) "20$yRaw" else yRaw
                val isoDate = "$y-$m-$d"
                val monthKey = "$y-$m"
                val stns = stnRegex.findAll(line.replace(match.value, "")).map { it.value }.toList()
                val fromStn = stns.getOrNull(0) ?: hqFallback.ifBlank { "HQ" }
                val toStn = stns.getOrNull(1) ?: stns.getOrNull(0) ?: "SITE"
                entries.add(
                    TaEntry(
                        month = if (monthKey.length == 7) monthKey else activeMonth,
                        date = if (isoDate.length == 10) isoDate else "$activeMonth-01",
                        km = "20",
                        slab = 0.7,
                        percent = 70L,
                        purpose = "OHE DUTY (SCANNED)",
                        amount = dailyRate * 0.7,
                        outTrain = "TRAIN",
                        outFrom = fromStn,
                        outTo = toStn,
                        retTrain = "TRAIN",
                        retFrom = toStn,
                        retTo = fromStn
                    )
                )
            }
        }

        if (entries.isEmpty() && lines.isNotEmpty()) {
            val hq = hqFallback.ifBlank { "HQ" }
            entries.add(
                TaEntry(
                    month = activeMonth,
                    date = "$activeMonth-01",
                    km = "20",
                    slab = 0.7,
                    percent = 70L,
                    purpose = lines.take(2).joinToString(" ").uppercase().take(48).ifBlank { "OHE WORK" },
                    amount = dailyRate * 0.7,
                    outTrain = "TRAIN",
                    outFrom = hq,
                    outTo = "SITE",
                    retTrain = "TRAIN",
                    retFrom = "SITE",
                    retTo = hq
                )
            )
        }
        return entries
    }

    fun printHtmlDocument(context: Context, jobName: String, htmlContent: String) {
        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String?) {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                    ?: return
                val adapter = view.createPrintDocumentAdapter(jobName)
                val attrs = PrintAttributes.Builder()
                    .setMediaSize(PrintAttributes.MediaSize.ISO_A4.asLandscape())
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .build()
                printManager.print(jobName, adapter, attrs)
            }
        }
        webView.loadDataWithBaseURL(null, htmlContent, "text/html", "UTF-8", null)
    }

    fun shareTextFile(
        context: Context,
        fileName: String,
        mimeType: String,
        content: String,
        chooserTitle: String
    ): Result<Unit> {
        return try {
            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(exportsDir, fileName)
            file.writeText(content, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, fileName)
                putExtra(Intent.EXTRA_TEXT, chooserTitle)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun calculateLocalStorageBytes(context: Context): Long {
        fun dirSize(dir: File): Long =
            dir.listFiles()?.sumOf { if (it.isDirectory) dirSize(it) else it.length() } ?: 0L
        return dirSize(context.filesDir) + dirSize(context.cacheDir)
    }
}

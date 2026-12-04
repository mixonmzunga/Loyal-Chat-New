package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.backend.services.UploadService
import com.example.model.ChatAttachmentMeta
import com.example.model.ChatMessage
import com.example.ui.theme.BorderBlue
import com.example.ui.theme.IncomingBubbleBg
import com.example.ui.theme.LoyalChatPrimaryGradient
import com.example.ui.theme.MissedCallRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SecondaryText
import com.example.ui.theme.SoftBlueTint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.roundToInt

data class DocumentPreviewInfo(
    val thumbnailFile: File? = null,
    val pageCount: Int? = null,
    val textSnippet: String? = null
)

private val docPreviewMemoryCache = ConcurrentHashMap<String, DocumentPreviewInfo>()

internal fun formatDocumentMetaLine(
    pageCount: Int?,
    sizeLabel: String,
    extensionLower: String,
    isPending: Boolean,
    uploadProgress: Float?,
    isDownloading: Boolean
): String {
    val parts = mutableListOf<String>()
    if (pageCount != null && pageCount > 0) {
        parts += if (pageCount == 1) "1 page" else "$pageCount pages"
    }
    if (sizeLabel.isNotBlank()) {
        parts += sizeLabel
    }
    if (extensionLower.isNotBlank()) {
        parts += extensionLower.lowercase()
    }
    when {
        isPending && uploadProgress != null -> parts += "Uploading ${(uploadProgress * 100).toInt().coerceIn(0, 100)}%"
        isPending -> parts += "Uploading..."
        isDownloading -> parts += "Opening..."
    }
    return parts.joinToString(" • ").ifBlank { "Document" }
}

private suspend fun loadDocumentPreview(
    context: Context,
    cacheKey: String,
    url: String,
    extLower: String
): DocumentPreviewInfo = withContext(Dispatchers.IO) {
    docPreviewMemoryCache[cacheKey]?.let { cached ->
        if (cached.thumbnailFile == null || cached.thumbnailFile.exists()) return@withContext cached
    }

    val safeKey = cacheKey.replace(Regex("[^A-Za-z0-9_-]"), "_").take(64)
    val previewDir = File(context.cacheDir, "doc_previews").apply { mkdirs() }
    val thumbFile = File(previewDir, "$safeKey.jpg")
    val pagesFile = File(previewDir, "$safeKey.pages")

    if (extLower == "pdf" && thumbFile.exists() && thumbFile.length() > 0L) {
        val pages = runCatching { pagesFile.readText().trim().toIntOrNull() }.getOrNull()
        val info = DocumentPreviewInfo(thumbnailFile = thumbFile, pageCount = pages)
        docPreviewMemoryCache[cacheKey] = info
        return@withContext info
    }

    if (extLower == "pdf") {
        val rendered = runCatching {
            val localPdf = resolveLocalDocumentFile(context, url, "$safeKey.pdf") ?: return@runCatching null
            ParcelFileDescriptor.open(localPdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = renderer.pageCount
                    if (count <= 0) return@use DocumentPreviewInfo(pageCount = 0)
                    renderer.openPage(0).use { page ->
                        val targetW = 720
                        val aspect = if (page.width > 0) page.height.toFloat() / page.width.toFloat() else 1.41f
                        val targetH = max(240, (targetW * aspect).roundToInt().coerceAtMost(1200))
                        val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                        val canvas = AndroidCanvas(bmp)
                        canvas.drawColor(AndroidColor.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        FileOutputStream(thumbFile).use { fos ->
                            bmp.compress(Bitmap.CompressFormat.JPEG, 88, fos)
                        }
                        bmp.recycle()
                    }
                    runCatching { pagesFile.writeText(count.toString()) }
                    DocumentPreviewInfo(thumbnailFile = thumbFile, pageCount = count)
                }
            }
        }.getOrNull()
        if (rendered != null) {
            docPreviewMemoryCache[cacheKey] = rendered
            return@withContext rendered
        }
    } else if (extLower == "txt" || extLower == "csv" || extLower == "md" || extLower == "json") {
        val snippet = runCatching {
            val localFile = resolveLocalDocumentFile(context, url, "$safeKey.$extLower") ?: return@runCatching null
            if (localFile.length() > 512 * 1024L) return@runCatching null
            localFile.bufferedReader().useLines { lines ->
                lines.take(8).joinToString("\n").take(360).trim()
            }.takeIf { it.isNotEmpty() }
        }.getOrNull()
        if (snippet != null) {
            val info = DocumentPreviewInfo(textSnippet = snippet)
            docPreviewMemoryCache[cacheKey] = info
            return@withContext info
        }
    }

    DocumentPreviewInfo().also { docPreviewMemoryCache[cacheKey] = it }
}

private suspend fun resolveLocalDocumentFile(
    context: Context,
    url: String,
    preferredName: String
): File? {
    if (url.startsWith("file://") || url.startsWith("/")) {
        val f = File(url.removePrefix("file://"))
        if (f.exists() && f.length() > 0L) return f
    }
    if (url.startsWith("content://")) {
        val tempDir = File(context.cacheDir, "doc_preview_src").apply { mkdirs() }
        val out = File(tempDir, preferredName)
        runCatching {
            context.contentResolver.openInputStream(Uri.parse(url))?.use { input ->
                FileOutputStream(out).use { output -> input.copyTo(output) }
            }
        }
        if (out.exists() && out.length() > 0L) return out
    }
    return UploadService.downloadToCacheFile(
        context = context,
        url = url,
        subdir = "doc_preview_src",
        preferredFileName = preferredName
    ).getOrNull()?.takeIf { it.exists() && it.length() > 0L }
}

@Composable
fun ChatDocumentBubble(
    message: ChatMessage,
    fileName: String?,
    mimeType: String,
    sizeLabel: String,
    isDownloading: Boolean,
    uploadProgress: Float?,
    onOpenDocument: () -> Unit,
    onRetryClick: (() -> Unit)?,
    onLongPress: () -> Unit,
    onForwardClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val attachUrl = message.attachmentUrl.orEmpty()
    val docDisplayName = fileName
        ?: message.text.takeIf { it.isNotBlank() && it != "Shared an attachment" && it != "Document" }
        ?: "Document"
    val extLower = (docDisplayName.substringAfterLast('.', "")
        .takeIf { it.isNotBlank() && it.length <= 5 && docDisplayName.contains('.') }
        ?: UploadService.extensionForMime(mimeType))
        .lowercase()
        .ifBlank { "file" }

    val badgeAccent = remember(extLower) {
        when (extLower) {
            "pdf" -> Color(0xFFDC2626)
            "doc", "docx" -> Color(0xFF2563EB)
            "xls", "xlsx", "csv" -> Color(0xFF059669)
            "ppt", "pptx" -> Color(0xFFEA580C)
            "zip", "rar", "7z" -> Color(0xFF7C3AED)
            "mp3", "m4a", "wav", "ogg", "aac" -> Color(0xFF0891B2)
            else -> Color(0xFF475569)
        }
    }

    val cacheKey = remember(message.id, attachUrl) {
        "${message.id}_${attachUrl.hashCode()}"
    }
    var previewInfo by remember(cacheKey) {
        mutableStateOf(docPreviewMemoryCache[cacheKey] ?: DocumentPreviewInfo())
    }

    LaunchedEffect(cacheKey, attachUrl, extLower) {
        if (attachUrl.isNotBlank() && previewInfo.thumbnailFile == null && previewInfo.textSnippet == null) {
            if (extLower == "pdf" || extLower == "txt" || extLower == "csv" || extLower == "md" || extLower == "json") {
                previewInfo = loadDocumentPreview(context.applicationContext, cacheKey, attachUrl, extLower)
            }
        }
    }

    val captionText = remember(message.text, docDisplayName) {
        val t = message.text.trim()
        t.takeIf {
            it.isNotEmpty() &&
                it != docDisplayName &&
                it != "Document" &&
                it != "Shared an attachment"
        }
    }

    val metaLine = remember(previewInfo.pageCount, sizeLabel, extLower, message.isPending, uploadProgress, isDownloading) {
        formatDocumentMetaLine(
            pageCount = previewInfo.pageCount,
            sizeLabel = sizeLabel,
            extensionLower = extLower,
            isPending = message.isPending,
            uploadProgress = uploadProgress,
            isDownloading = isDownloading
        )
    }

    val showForwardAction = onForwardClick != null && !message.isPending && !message.sendFailed && !message.isDeleted

    val outerShape = RoundedCornerShape(
        topStart = 16.dp,
        topEnd = 16.dp,
        bottomStart = if (message.isFromMe) 16.dp else 4.dp,
        bottomEnd = if (message.isFromMe) 4.dp else 16.dp
    )

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (message.isFromMe) Arrangement.End else Arrangement.Start
    ) {
        if (message.isFromMe && showForwardAction) {
            QuickForwardBubbleButton(
                tag = "doc_forward_button_${message.id}",
                onClick = { onForwardClick?.invoke() }
            )
            Spacer(Modifier.width(2.dp))
        }

        Box(
            modifier = Modifier
                .widthIn(min = 248.dp, max = 304.dp)
                .clip(outerShape)
                .then(
                    if (message.isFromMe) Modifier.background(LoyalChatPrimaryGradient)
                    else Modifier.background(IncomingBubbleBg)
                )
                .pointerInput(message.id, message.sendFailed) {
                    detectTapGestures(
                        onTap = {
                            if (message.sendFailed && onRetryClick != null) onRetryClick()
                            else onOpenDocument()
                        },
                        onLongPress = { onLongPress() }
                    )
                }
                .padding(start = 5.dp, end = 5.dp, top = 5.dp, bottom = 6.dp)
                .testTag("chat_document_bubble_${message.id}")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (!message.replyToText.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (message.isFromMe) PureWhite.copy(alpha = 0.18f) else SoftBlueTint,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Replying to: ${message.replyToText}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (message.isFromMe) PureWhite.copy(alpha = 0.92f) else PrimaryBlue,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }

                // Inner document card: white top page preview + darker bottom metadata strip
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                ) {
                    // White page-1 preview area (matches WhatsApp reference)
                    val thumb = previewInfo.thumbnailFile
                    val showTopPreview = extLower !in setOf("mp3", "m4a", "wav", "ogg", "aac")
                    if (showTopPreview) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(126.dp)
                                .background(PureWhite),
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                thumb != null && thumb.exists() -> {
                                    AsyncImage(
                                        model = thumb,
                                        contentDescription = "First page preview of $docDisplayName",
                                        contentScale = ContentScale.Crop,
                                        alignment = Alignment.TopCenter,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                !previewInfo.textSnippet.isNullOrBlank() -> {
                                    Text(
                                        text = previewInfo.textSnippet!!,
                                        color = Color(0xFF1F2937),
                                        fontSize = 10.sp,
                                        lineHeight = 14.sp,
                                        fontFamily = FontFamily.Monospace,
                                        overflow = TextOverflow.Clip,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 16.dp, vertical = 14.dp)
                                    )
                                }
                                else -> {
                                    // Clean document cover sheet fallback (for DOCX, XLSX, PPTX, ZIP, or while PDF loads)
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 24.dp, vertical = 18.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = docDisplayName.substringBeforeLast('.').ifBlank { docDisplayName }.uppercase(),
                                            color = Color(0xFF111827),
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFamily = FontFamily.Serif,
                                            textAlign = TextAlign.Center,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(0.76f)
                                                .height(4.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(Color(0xFFE5E7EB))
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(0.56f)
                                                .height(4.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(Color(0xFFE5E7EB))
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        Text(
                                            text = "${extLower.uppercase()} DOCUMENT",
                                            color = badgeAccent.copy(alpha = 0.85f),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Bottom darker metadata footer strip (matches WhatsApp reference)
                    val footerBg = if (message.isFromMe) {
                        Color.Black.copy(alpha = 0.24f)
                    } else {
                        Color(0xFFDCE6F4)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(footerBg)
                            .padding(horizontal = 12.dp, vertical = 11.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FoldedDocumentTypeIcon(
                                extLower = extLower,
                                accentColor = badgeAccent,
                                isLoading = isDownloading,
                                modifier = Modifier.size(width = 30.dp, height = 38.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = docDisplayName,
                                    color = if (message.isFromMe) PureWhite else Color(0xFF0F254A),
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = metaLine,
                                    color = if (message.isFromMe) PureWhite.copy(alpha = 0.78f) else SecondaryText,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (message.isPending) {
                            Spacer(Modifier.height(8.dp))
                            if (uploadProgress != null) {
                                LinearProgressIndicator(
                                    progress = { uploadProgress.coerceIn(0.04f, 1f) },
                                    color = if (message.isFromMe) PureWhite else PrimaryBlue,
                                    trackColor = if (message.isFromMe) PureWhite.copy(alpha = 0.25f) else BorderBlue,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                )
                            } else {
                                LinearProgressIndicator(
                                    color = if (message.isFromMe) PureWhite else PrimaryBlue,
                                    trackColor = if (message.isFromMe) PureWhite.copy(alpha = 0.25f) else BorderBlue,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                )
                            }
                        }
                    }
                }

                if (captionText != null) {
                    Text(
                        text = captionText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (message.isFromMe) PureWhite else Color(0xFF102A56),
                        modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 7.dp)
                    )
                }

                // Bottom-right timestamp + double-check read receipt row
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(end = 6.dp, start = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when {
                            message.sendFailed -> "Failed • Tap to retry"
                            message.isPending && uploadProgress != null -> "${(uploadProgress * 100).toInt()}%"
                            message.isPending -> "Sending..."
                            else -> message.timestamp
                        },
                        fontSize = 11.sp,
                        color = when {
                            message.sendFailed -> if (message.isFromMe) Color(0xFFFEE2E2) else MissedCallRed
                            message.isFromMe -> PureWhite.copy(alpha = 0.80f)
                            else -> SecondaryText
                        }
                    )
                    if (message.isFromMe) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = if (message.sendFailed) Icons.Filled.ErrorOutline else Icons.Filled.DoneAll,
                            contentDescription = if (message.sendFailed) "Failed" else "Sent",
                            tint = when {
                                message.sendFailed -> Color(0xFFFEE2E2)
                                message.isRead -> PureWhite
                                else -> PureWhite.copy(alpha = 0.65f)
                            },
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        if (!message.isFromMe && showForwardAction) {
            Spacer(Modifier.width(2.dp))
            QuickForwardBubbleButton(
                tag = "doc_forward_button_${message.id}",
                onClick = { onForwardClick?.invoke() }
            )
        }
    }
}

@Composable
private fun QuickForwardBubbleButton(
    tag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = Color(0xFF4B5563).copy(alpha = 0.72f),
            border = BorderStroke(0.5.dp, PureWhite.copy(alpha = 0.18f)),
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Forward,
                    contentDescription = "Forward document",
                    tint = PureWhite,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun FoldedDocumentTypeIcon(
    extLower: String,
    accentColor: Color,
    isLoading: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val fold = w * 0.30f
            val corner = w * 0.10f

            val pagePath = Path().apply {
                moveTo(corner, 0f)
                lineTo(w - fold, 0f)
                lineTo(w, fold)
                lineTo(w, h - corner)
                quadraticTo(w, h, w - corner, h)
                lineTo(corner, h)
                quadraticTo(0f, h, 0f, h - corner)
                lineTo(0f, corner)
                quadraticTo(0f, 0f, corner, 0f)
                close()
            }
            drawPath(pagePath, color = Color.White)

            val foldPath = Path().apply {
                moveTo(w - fold, 0f)
                lineTo(w, fold)
                lineTo(w - fold, fold)
                close()
            }
            drawPath(foldPath, color = Color(0xFFD1D5DB))
        }
        if (isLoading) {
            CircularProgressIndicator(
                strokeWidth = 1.8.dp,
                color = accentColor,
                modifier = Modifier
                    .padding(top = 6.dp)
                    .size(14.dp)
            )
        } else {
            Text(
                text = extLower.take(4),
                color = accentColor,
                fontSize = if (extLower.length >= 4) 8.sp else 9.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

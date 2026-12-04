package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Title
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix as ComposeColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class MediaCropMode(val label: String, val ratio: Float?) {
    ORIGINAL("Original", null),
    SQUARE("1:1", 1f),
    PORTRAIT("4:5", 0.8f),
    LANDSCAPE("16:9", 16f / 9f)
}

enum class MediaFilterPreset(val label: String) {
    ORIGINAL("Original"),
    VIVID("Vivid"),
    WARM("Warm"),
    COOL("Cool"),
    BW("B&W"),
    FADE("Fade");

    fun toColorMatrix(): FloatArray = when (this) {
        ORIGINAL -> floatArrayOf(
            1f, 0f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f, 0f,
            0f, 0f, 1f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
        VIVID -> floatArrayOf(
            1.28f, -0.10f, -0.04f, 0f, 4f,
            -0.06f, 1.24f, -0.04f, 0f, 4f,
            -0.06f, -0.10f, 1.30f, 0f, 4f,
            0f, 0f, 0f, 1f, 0f
        )
        WARM -> floatArrayOf(
            1.14f, 0f, 0f, 0f, 12f,
            0f, 1.04f, 0f, 0f, 4f,
            0f, 0f, 0.88f, 0f, -8f,
            0f, 0f, 0f, 1f, 0f
        )
        COOL -> floatArrayOf(
            0.90f, 0f, 0f, 0f, -6f,
            0f, 1.02f, 0f, 0f, 4f,
            0f, 0f, 1.16f, 0f, 12f,
            0f, 0f, 0f, 1f, 0f
        )
        BW -> floatArrayOf(
            0.33f, 0.59f, 0.11f, 0f, 0f,
            0.33f, 0.59f, 0.11f, 0f, 0f,
            0.33f, 0.59f, 0.11f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
        FADE -> floatArrayOf(
            0.88f, 0.06f, 0.06f, 0f, 18f,
            0.06f, 0.88f, 0.06f, 0f, 18f,
            0.06f, 0.06f, 0.88f, 0f, 22f,
            0f, 0f, 0f, 1f, 0f
        )
    }
}

data class DrawStroke(
    val colorArgb: Int,
    val widthNorm: Float,
    val points: List<Pair<Float, Float>>
)

data class DraftImageItem(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri,
    val rotationDeg: Int = 0,
    val flipHorizontal: Boolean = false,
    val cropMode: MediaCropMode = MediaCropMode.ORIGINAL,
    val filter: MediaFilterPreset = MediaFilterPreset.ORIGINAL,
    val strokes: List<DrawStroke> = emptyList(),
    val overlayText: String = "",
    val overlayTextColorArgb: Int = 0xFFFFFFFF.toInt()
) {
    val hasEdits: Boolean
        get() = rotationDeg % 360 != 0 ||
            flipHorizontal ||
            cropMode != MediaCropMode.ORIGINAL ||
            filter != MediaFilterPreset.ORIGINAL ||
            strokes.isNotEmpty() ||
            overlayText.isNotBlank()
}

private enum class EditorTool { NONE, CROP, FILTER, DRAW, TEXT }

private val EditorPalette = listOf(
    0xFFFFFFFF.toInt(),
    0xFF111827.toInt(),
    0xFFEF4444.toInt(),
    0xFFF59E0B.toInt(),
    0xFF22C55E.toInt(),
    0xFF3B82F6.toInt(),
    0xFFA855F7.toInt(),
    0xFFEC4899.toInt()
)

private const val MAX_EXPORT_EDGE_PX = 1920

suspend fun exportEditedImageToCache(context: Context, item: DraftImageItem): File =
    withContext(Dispatchers.IO) {
        val raw = decodeScaledBitmap(context, item.uri, MAX_EXPORT_EDGE_PX)
            ?: error("Could not decode selected image")

        // 1. Rotation & flip
        val transformed = if (item.rotationDeg % 360 != 0 || item.flipHorizontal) {
            val matrix = Matrix().apply {
                if (item.rotationDeg % 360 != 0) postRotate((item.rotationDeg % 360).toFloat())
                if (item.flipHorizontal) postScale(-1f, 1f)
            }
            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true).also {
                if (it !== raw) raw.recycle()
            }
        } else {
            raw
        }

        // 2. Centered aspect-ratio crop
        val targetRatio = item.cropMode.ratio
        val cropped = if (targetRatio != null && transformed.width > 0 && transformed.height > 0) {
            val curRatio = transformed.width.toFloat() / transformed.height.toFloat()
            val cropW: Int
            val cropH: Int
            if (curRatio > targetRatio) {
                cropH = transformed.height
                cropW = max(1, (cropH * targetRatio).roundToInt().coerceAtMost(transformed.width))
            } else {
                cropW = transformed.width
                cropH = max(1, (cropW / targetRatio).roundToInt().coerceAtMost(transformed.height))
            }
            val startX = ((transformed.width - cropW) / 2).coerceAtLeast(0)
            val startY = ((transformed.height - cropH) / 2).coerceAtLeast(0)
            Bitmap.createBitmap(transformed, startX, startY, cropW, cropH).also {
                if (it !== transformed) transformed.recycle()
            }
        } else {
            transformed
        }

        // 3. Draw into mutable output bitmap with filter, strokes, and text overlay
        val out = Bitmap.createBitmap(cropped.width, cropped.height, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(out)
        val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            if (item.filter != MediaFilterPreset.ORIGINAL) {
                colorFilter = ColorMatrixColorFilter(ColorMatrix(item.filter.toColorMatrix()))
            }
        }
        canvas.drawBitmap(cropped, 0f, 0f, imagePaint)
        cropped.recycle()

        val w = out.width.toFloat()
        val h = out.height.toFloat()
        val minEdge = min(w, h)

        if (item.strokes.isNotEmpty()) {
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            item.strokes.forEach { stroke ->
                if (stroke.points.isEmpty()) return@forEach
                strokePaint.color = stroke.colorArgb
                strokePaint.strokeWidth = max(3f, stroke.widthNorm * minEdge)
                if (stroke.points.size == 1) {
                    val (px, py) = stroke.points.first()
                    canvas.drawPoint(px * w, py * h, strokePaint)
                } else {
                    val path = AndroidPath()
                    val first = stroke.points.first()
                    path.moveTo(first.first * w, first.second * h)
                    for (i in 1 until stroke.points.size) {
                        val pt = stroke.points[i]
                        path.lineTo(pt.first * w, pt.second * h)
                    }
                    canvas.drawPath(path, strokePaint)
                }
            }
        }

        val captionOverlay = item.overlayText.trim()
        if (captionOverlay.isNotEmpty()) {
            val textSizePx = (minEdge * 0.055f).coerceIn(24f, 76f)
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = item.overlayTextColorArgb
                textSize = textSizePx
                textAlign = Paint.Align.CENTER
                isFakeBoldText = true
            }
            val lines = captionOverlay.split("\n").take(4)
            val fm = textPaint.fontMetrics
            val lineHeight = fm.descent - fm.ascent
            val maxLineWidth = lines.maxOf { textPaint.measureText(it) }.coerceAtMost(w * 0.86f)
            val padH = textSizePx * 0.65f
            val padV = textSizePx * 0.35f
            val boxW = maxLineWidth + padH * 2f
            val boxH = lineHeight * lines.size + padV * 2f
            val centerX = w / 2f
            val centerY = h * 0.5f
            val rect = RectF(centerX - boxW / 2f, centerY - boxH / 2f, centerX + boxW / 2f, centerY + boxH / 2f)
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (item.overlayTextColorArgb == 0xFF111827.toInt()) 0xCCFFFFFF.toInt() else 0xAA0B1220.toInt()
            }
            canvas.drawRoundRect(rect, textSizePx * 0.45f, textSizePx * 0.45f, bgPaint)
            lines.forEachIndexed { idx, line ->
                val baseline = rect.top + padV + lineHeight * idx - fm.ascent
                canvas.drawText(line, centerX, baseline, textPaint)
            }
        }

        val dir = File(context.cacheDir, "edited_media").apply { mkdirs() }
        val file = File(dir, "chat_img_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg")
        FileOutputStream(file).use { fos ->
            out.compress(Bitmap.CompressFormat.JPEG, 90, fos)
        }
        out.recycle()
        file
    }

private fun decodeScaledBitmap(context: Context, uri: Uri, maxEdge: Int): Bitmap? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val source = if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            ImageDecoder.createSource(File(uri.path!!))
        } else {
            ImageDecoder.createSource(context.contentResolver, uri)
        }
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = true
            val srcW = info.size.width
            val srcH = info.size.height
            val longest = max(srcW, srcH)
            if (longest > maxEdge && longest > 0) {
                val scale = maxEdge.toFloat() / longest.toFloat()
                decoder.setTargetSize(
                    max(1, (srcW * scale).roundToInt()),
                    max(1, (srcH * scale).roundToInt())
                )
            }
        }
    }
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    val longest = max(bounds.outWidth, bounds.outHeight)
    var sampleSize = 1
    while (longest / sampleSize > maxEdge) sampleSize *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
}

private suspend fun readImageAspectRatio(context: Context, uri: Uri): Float =
    withContext(Dispatchers.IO) {
        runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
                BitmapFactory.decodeFile(uri.path, opts)
            } else {
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            }
            if (opts.outWidth > 0 && opts.outHeight > 0) {
                (opts.outWidth.toFloat() / opts.outHeight.toFloat()).coerceIn(0.45f, 2.2f)
            } else 1f
        }.getOrDefault(1f)
    }

@Composable
fun ChatMediaPreviewEditorDialog(
    items: List<DraftImageItem>,
    initialCaption: String = "",
    recipientName: String = "",
    onUpdateItems: (List<DraftImageItem>) -> Unit,
    onAddMorePhotos: () -> Unit,
    onDismiss: () -> Unit,
    onSend: (exportedFiles: List<Pair<File, String>>, caption: String) -> Unit
) {
    if (items.isEmpty()) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedIndex by remember { mutableIntStateOf(0) }
    val safeIndex = selectedIndex.coerceIn(0, items.lastIndex)
    val current = items[safeIndex]

    var caption by remember { mutableStateOf(initialCaption) }
    var activeTool by remember { mutableStateOf(EditorTool.NONE) }
    var activeColorArgb by remember { mutableIntStateOf(EditorPalette[2]) } // vibrant red default for draw
    var activeStrokeWidthNorm by remember { mutableStateOf(0.014f) }
    var isExporting by remember { mutableStateOf(false) }
    var exportError by remember { mutableStateOf<String?>(null) }
    var naturalAspect by remember(current.uri) { mutableStateOf(1f) }
    val liveStrokePoints = remember { mutableStateListOf<Pair<Float, Float>>() }

    LaunchedEffect(items.size) {
        if (selectedIndex > items.lastIndex) selectedIndex = items.lastIndex.coerceAtLeast(0)
    }

    LaunchedEffect(current.uri) {
        naturalAspect = readImageAspectRatio(context, current.uri)
    }

    fun updateCurrent(transform: (DraftImageItem) -> DraftImageItem) {
        val updated = items.toMutableList()
        if (safeIndex in updated.indices) {
            updated[safeIndex] = transform(updated[safeIndex])
            onUpdateItems(updated)
        }
    }

    val effectiveAspect = remember(naturalAspect, current.rotationDeg, current.cropMode) {
        current.cropMode.ratio ?: run {
            val rotated = (current.rotationDeg % 180) != 0
            val base = if (rotated && naturalAspect > 0f) 1f / naturalAspect else naturalAspect
            base.coerceIn(0.5f, 2.0f)
        }
    }

    Dialog(
        onDismissRequest = { if (!isExporting) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A0D12))
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .testTag("chat_media_editor_dialog")
        ) {
            // Top Signal-style toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { if (!isExporting) onDismiss() },
                    modifier = Modifier.testTag("editor_close_button")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Close editor", tint = PureWhite)
                }
                Spacer(Modifier.weight(1f))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { updateCurrent { it.copy(rotationDeg = (it.rotationDeg + 90) % 360) } },
                        modifier = Modifier.testTag("editor_rotate_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = "Rotate 90 degrees", tint = PureWhite)
                    }
                    IconButton(
                        onClick = { updateCurrent { it.copy(flipHorizontal = !it.flipHorizontal) } },
                        modifier = Modifier.testTag("editor_flip_button")
                    ) {
                        Icon(
                            Icons.Filled.Flip,
                            contentDescription = "Flip horizontally",
                            tint = if (current.flipHorizontal) PrimaryBlue else PureWhite
                        )
                    }
                    EditorToolIcon(
                        icon = Icons.Filled.Crop,
                        contentDescription = "Crop aspect ratio",
                        active = activeTool == EditorTool.CROP || current.cropMode != MediaCropMode.ORIGINAL,
                        tag = "editor_crop_button",
                        onClick = { activeTool = if (activeTool == EditorTool.CROP) EditorTool.NONE else EditorTool.CROP }
                    )
                    EditorToolIcon(
                        icon = Icons.Filled.AutoFixHigh,
                        contentDescription = "Color filters",
                        active = activeTool == EditorTool.FILTER || current.filter != MediaFilterPreset.ORIGINAL,
                        tag = "editor_filter_button",
                        onClick = { activeTool = if (activeTool == EditorTool.FILTER) EditorTool.NONE else EditorTool.FILTER }
                    )
                    EditorToolIcon(
                        icon = Icons.Filled.Brush,
                        contentDescription = "Draw on image",
                        active = activeTool == EditorTool.DRAW || current.strokes.isNotEmpty(),
                        tag = "editor_draw_button",
                        onClick = { activeTool = if (activeTool == EditorTool.DRAW) EditorTool.NONE else EditorTool.DRAW }
                    )
                    EditorToolIcon(
                        icon = Icons.Filled.Title,
                        contentDescription = "Add text overlay",
                        active = activeTool == EditorTool.TEXT || current.overlayText.isNotBlank(),
                        tag = "editor_text_button",
                        onClick = { activeTool = if (activeTool == EditorTool.TEXT) EditorTool.NONE else EditorTool.TEXT }
                    )
                    if (current.hasEdits) {
                        IconButton(
                            onClick = {
                                updateCurrent {
                                    DraftImageItem(id = it.id, uri = it.uri)
                                }
                                activeTool = EditorTool.NONE
                            },
                            modifier = Modifier.testTag("editor_reset_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Reset edits", tint = Color(0xFFFBBF24))
                        }
                    }
                }
            }

            // Center image preview + live doodle canvas + live text overlay
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                val frameModifier = Modifier
                    .aspectRatio(effectiveAspect, matchHeightConstraintsFirst = maxWidth / maxHeight > effectiveAspect)
                    .clip(RoundedCornerShape(16.dp))

                Box(modifier = frameModifier, contentAlignment = Alignment.Center) {
                    AsyncImage(
                        model = current.uri,
                        contentDescription = "Selected photo preview",
                        contentScale = if (current.cropMode != MediaCropMode.ORIGINAL) ContentScale.Crop else ContentScale.Fit,
                        colorFilter = if (current.filter != MediaFilterPreset.ORIGINAL) {
                            ColorFilter.colorMatrix(ComposeColorMatrix(current.filter.toColorMatrix()))
                        } else null,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                rotationZ = current.rotationDeg.toFloat()
                                scaleX = if (current.flipHorizontal) -1f else 1f
                            }
                    )

                    // Freehand draw overlay (normalized 0..1 coordinates)
                    val drawModifier = if (activeTool == EditorTool.DRAW) {
                        Modifier
                            .fillMaxSize()
                            .pointerInput(current.id, activeColorArgb, activeStrokeWidthNorm) {
                                detectDragGestures(
                                    onDragStart = { start ->
                                        liveStrokePoints.clear()
                                        if (size.width > 0 && size.height > 0) {
                                            liveStrokePoints.add(
                                                (start.x / size.width).coerceIn(0f, 1f) to
                                                    (start.y / size.height).coerceIn(0f, 1f)
                                            )
                                        }
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        if (size.width > 0 && size.height > 0) {
                                            liveStrokePoints.add(
                                                (change.position.x / size.width).coerceIn(0f, 1f) to
                                                    (change.position.y / size.height).coerceIn(0f, 1f)
                                            )
                                        }
                                    },
                                    onDragEnd = {
                                        if (liveStrokePoints.isNotEmpty()) {
                                            val committed = DrawStroke(
                                                colorArgb = activeColorArgb,
                                                widthNorm = activeStrokeWidthNorm,
                                                points = liveStrokePoints.toList()
                                            )
                                            liveStrokePoints.clear()
                                            updateCurrent { it.copy(strokes = it.strokes + committed) }
                                        }
                                    },
                                    onDragCancel = { liveStrokePoints.clear() }
                                )
                            }
                    } else {
                        Modifier.fillMaxSize()
                    }

                    Canvas(modifier = drawModifier) {
                        val minEdge = min(size.width, size.height)
                        fun renderStroke(stroke: DrawStroke) {
                            if (stroke.points.isEmpty()) return
                            val widthPx = max(2.dp.toPx(), stroke.widthNorm * minEdge)
                            val color = Color(stroke.colorArgb)
                            if (stroke.points.size == 1) {
                                val (px, py) = stroke.points.first()
                                drawCircle(color, radius = widthPx / 2f, center = Offset(px * size.width, py * size.height))
                            } else {
                                val path = Path().apply {
                                    val first = stroke.points.first()
                                    moveTo(first.first * size.width, first.second * size.height)
                                    for (i in 1 until stroke.points.size) {
                                        val pt = stroke.points[i]
                                        lineTo(pt.first * size.width, pt.second * size.height)
                                    }
                                }
                                drawPath(
                                    path = path,
                                    color = color,
                                    style = Stroke(width = widthPx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                        }
                        current.strokes.forEach(::renderStroke)
                        if (liveStrokePoints.isNotEmpty()) {
                            renderStroke(DrawStroke(activeColorArgb, activeStrokeWidthNorm, liveStrokePoints.toList()))
                        }
                    }

                    // Live text overlay pill
                    if (current.overlayText.isNotBlank()) {
                        val isDarkText = current.overlayTextColorArgb == 0xFF111827.toInt()
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isDarkText) PureWhite.copy(alpha = 0.85f) else Color(0xAA0B1220),
                            modifier = Modifier
                                .padding(horizontal = 20.dp)
                                .clickable { activeTool = EditorTool.TEXT }
                        ) {
                            Text(
                                text = current.overlayText.trim(),
                                color = Color(current.overlayTextColorArgb),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            // Error notice if export fails
            exportError?.let { err ->
                Text(
                    text = err,
                    color = Color(0xFFFCA5A5),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            // Contextual active tool controls
            when (activeTool) {
                EditorTool.CROP -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MediaCropMode.entries.forEach { mode ->
                            val selected = current.cropMode == mode
                            FilterChip(
                                selected = selected,
                                onClick = { updateCurrent { it.copy(cropMode = mode) } },
                                label = { Text(mode.label, color = PureWhite) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Color(0xFF1E2430),
                                    selectedContainerColor = PrimaryBlue
                                )
                            )
                        }
                    }
                }
                EditorTool.FILTER -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MediaFilterPreset.entries.forEach { preset ->
                            val selected = current.filter == preset
                            FilterChip(
                                selected = selected,
                                onClick = { updateCurrent { it.copy(filter = preset) } },
                                label = { Text(preset.label, color = PureWhite) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Color(0xFF1E2430),
                                    selectedContainerColor = PrimaryBlue
                                )
                            )
                        }
                    }
                }
                EditorTool.DRAW -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EditorPalette.forEach { argb ->
                                val selected = activeColorArgb == argb
                                Box(
                                    modifier = Modifier
                                        .size(if (selected) 30.dp else 26.dp)
                                        .clip(CircleShape)
                                        .background(Color(argb))
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) PrimaryBlue else PureWhite.copy(alpha = 0.5f),
                                            shape = CircleShape
                                        )
                                        .clickable { activeColorArgb = argb }
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                if (current.strokes.isNotEmpty()) {
                                    updateCurrent { it.copy(strokes = it.strokes.dropLast(1)) }
                                }
                            },
                            enabled = current.strokes.isNotEmpty()
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Undo,
                                contentDescription = "Undo stroke",
                                tint = if (current.strokes.isNotEmpty()) PureWhite else PureWhite.copy(alpha = 0.35f)
                            )
                        }
                        IconButton(
                            onClick = { updateCurrent { it.copy(strokes = emptyList()) } },
                            enabled = current.strokes.isNotEmpty()
                        ) {
                            Icon(
                                Icons.Filled.DeleteSweep,
                                contentDescription = "Clear drawing",
                                tint = if (current.strokes.isNotEmpty()) PureWhite else PureWhite.copy(alpha = 0.35f)
                            )
                        }
                    }
                }
                EditorTool.TEXT -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        OutlinedTextField(
                            value = current.overlayText,
                            onValueChange = { txt -> updateCurrent { it.copy(overlayText = txt.take(120)) } },
                            placeholder = { Text("Type text on photo...", color = PureWhite.copy(alpha = 0.55f)) },
                            singleLine = false,
                            maxLines = 2,
                            trailingIcon = {
                                IconButton(onClick = { activeTool = EditorTool.NONE }) {
                                    Icon(Icons.Filled.Check, contentDescription = "Done text", tint = PrimaryBlue)
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = PureWhite,
                                unfocusedTextColor = PureWhite,
                                focusedBorderColor = PrimaryBlue,
                                unfocusedBorderColor = PureWhite.copy(alpha = 0.35f),
                                focusedContainerColor = Color(0xFF161B24),
                                unfocusedContainerColor = Color(0xFF161B24)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_text_overlay_input")
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            EditorPalette.forEach { argb ->
                                val selected = current.overlayTextColorArgb == argb
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(Color(argb))
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) PrimaryBlue else PureWhite.copy(alpha = 0.5f),
                                            shape = CircleShape
                                        )
                                        .clickable { updateCurrent { it.copy(overlayTextColorArgb = argb) } }
                                )
                            }
                        }
                    }
                }
                EditorTool.NONE -> Unit
            }

            // Bottom thumbnail filmstrip + Add More (+) tile
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                    val isSelected = index == safeIndex
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) PureWhite else PureWhite.copy(alpha = 0.25f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { selectedIndex = index }
                    ) {
                        AsyncImage(
                            model = item.uri,
                            contentDescription = "Photo ${index + 1}",
                            contentScale = ContentScale.Crop,
                            colorFilter = if (item.filter != MediaFilterPreset.ORIGINAL) {
                                ColorFilter.colorMatrix(ComposeColorMatrix(item.filter.toColorMatrix()))
                            } else null,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    rotationZ = item.rotationDeg.toFloat()
                                    scaleX = if (item.flipHorizontal) -1f else 1f
                                }
                        )
                        if (items.size > 1) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(2.dp)
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.72f))
                                    .clickable {
                                        val next = items.toMutableList().also { it.removeAt(index) }
                                        onUpdateItems(next)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "Remove photo",
                                    tint = PureWhite,
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                        }
                    }
                }
                item(key = "add_more_tile") {
                    Surface(
                        onClick = { if (!isExporting) onAddMorePhotos() },
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF1E2430),
                        border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .size(56.dp)
                            .testTag("editor_add_more_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Add, contentDescription = "Add more photos", tint = PureWhite)
                        }
                    }
                }
            }

            // Bottom Signal-style caption bar + Send FAB
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xFF1A202C),
                    border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.14f))
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (caption.isEmpty()) {
                                Text(
                                    text = "Add a message...",
                                    color = PureWhite.copy(alpha = 0.52f),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            BasicTextField(
                                value = caption,
                                onValueChange = { caption = it },
                                textStyle = TextStyle(color = PureWhite, fontSize = 15.sp),
                                cursorBrush = SolidColor(PrimaryBlue),
                                maxLines = 3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("editor_caption_input")
                            )
                        }
                        if (recipientName.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "To: $recipientName",
                                color = PureWhite.copy(alpha = 0.45f),
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Box(contentAlignment = Alignment.TopEnd) {
                    Surface(
                        onClick = {
                            if (isExporting) return@Surface
                            isExporting = true
                            exportError = null
                            scope.launch {
                                runCatching {
                                    items.map { draft ->
                                        exportEditedImageToCache(context, draft) to "image/jpeg"
                                    }
                                }.onSuccess { exported ->
                                    isExporting = false
                                    onSend(exported, caption.trim())
                                }.onFailure { err ->
                                    isExporting = false
                                    exportError = err.message ?: "Failed to prepare image"
                                }
                            }
                        },
                        shape = CircleShape,
                        color = PrimaryBlue,
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("editor_send_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isExporting) {
                                CircularProgressIndicator(
                                    color = PureWhite,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                            } else {
                                Icon(
                                    Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send photos",
                                    tint = PureWhite,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                    if (items.size > 1 && !isExporting) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(PureWhite),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = items.size.toString(),
                                color = PrimaryBlue,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorToolIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    active: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.testTag(tag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) PrimaryBlue else PureWhite
        )
    }
}

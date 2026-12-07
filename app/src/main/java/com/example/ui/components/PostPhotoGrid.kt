package com.example.ui.components

import android.content.Context
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.backend.services.UploadService
import com.example.ui.theme.BorderBlue
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SecondaryText
import com.example.ui.theme.SoftBlueTint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

private val CollageGap = 3.dp
private val CollageCorner = 16.dp

private suspend fun resolvePostImageFile(
    context: Context,
    postId: String,
    imageUrl: String
): Result<Pair<File, String>> {
    val appContext = context.applicationContext
    val lower = imageUrl.substringBefore('?').lowercase()
    val ext = when {
        lower.endsWith(".png") -> "png"
        lower.endsWith(".webp") -> "webp"
        lower.endsWith(".gif") -> "gif"
        else -> "jpg"
    }
    val mime = when (ext) {
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        else -> "image/jpeg"
    }
    val localFile = when {
        imageUrl.startsWith("/") -> File(imageUrl).takeIf { it.exists() }
        imageUrl.startsWith("file://") -> File(imageUrl.removePrefix("file://")).takeIf { it.exists() }
        else -> null
    }
    val fileRes = if (localFile != null) {
        Result.success(localFile)
    } else {
        UploadService.downloadToCacheFile(
            context = appContext,
            url = imageUrl,
            subdir = "saved_post_images",
            preferredFileName = "post_${postId.take(12)}_${imageUrl.hashCode()}.$ext"
        )
    }
    return fileRes.map { it to mime }
}

/**
 * Clean, social-feed multi-photo collage grid for published posts.
 * Handles 1, 2, 3, 4, and 5+ photos without awkward horizontal cutoff,
 * and opens a swipeable fullscreen viewer with Save & Share on tap.
 */
@Composable
fun PostPhotoGrid(
    postId: String,
    imageUrls: List<String>,
    authorName: String,
    modifier: Modifier = Modifier
) {
    if (imageUrls.isEmpty()) return
    var viewerStartIndex by remember { mutableStateOf<Int?>(null) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CollageCorner))
            .background(SoftBlueTint.copy(alpha = 0.45f))
            .testTag("post_photo_grid_$postId")
    ) {
        PhotoCollageLayout(
            models = imageUrls,
            onPhotoClick = { index -> viewerStartIndex = index },
            onRemoveClick = null
        )

        if (imageUrls.size > 1) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.58f),
                border = BorderStroke(0.5.dp, PureWhite.copy(alpha = 0.22f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PhotoLibrary,
                        contentDescription = null,
                        tint = PureWhite,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "${imageUrls.size}",
                        color = PureWhite,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    viewerStartIndex?.let { startIdx ->
        FullscreenPostPhotoDialog(
            postId = postId,
            images = imageUrls,
            initialIndex = startIdx.coerceIn(0, imageUrls.lastIndex),
            authorName = authorName,
            onDismiss = { viewerStartIndex = null }
        )
    }
}

/**
 * Interactive multi-photo collage preview for CreatePostScreen.
 * Shows live collage matching how the published post will look, lets users
 * add more photos (up to [maxPhotos]), remove individual photos, clear all,
 * and inspect any photo fullscreen before publishing.
 */
@Composable
fun PostPhotoDraftGrid(
    uris: List<Uri>,
    maxPhotos: Int = 10,
    isUploading: Boolean = false,
    uploadProgress: Float? = null,
    onAddMore: () -> Unit,
    onRemoveAt: (Int) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (uris.isEmpty()) return
    var previewIndex by remember { mutableStateOf<Int?>(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("create_post_photo_grid"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header bar: count + Add more + Clear all
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = SoftBlueTint,
                border = BorderStroke(1.dp, BorderBlue)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PhotoLibrary,
                        contentDescription = null,
                        tint = PrimaryBlue,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (uris.size == 1) "1 photo" else "${uris.size} / $maxPhotos photos",
                        style = MaterialTheme.typography.labelMedium,
                        color = PrimaryBlue,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            if (!isUploading && uris.size < maxPhotos) {
                Surface(
                    onClick = onAddMore,
                    shape = RoundedCornerShape(50),
                    color = PrimaryBlue.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.35f)),
                    modifier = Modifier.testTag("create_post_add_more_photos")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddPhotoAlternate,
                            contentDescription = "Add more photos",
                            tint = PrimaryBlue,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Add",
                            style = MaterialTheme.typography.labelMedium,
                            color = PrimaryBlue,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
            }

            if (!isUploading) {
                Text(
                    text = "Clear",
                    style = MaterialTheme.typography.labelMedium,
                    color = SecondaryText,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onClearAll)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("create_post_clear_photos")
                )
            }
        }

        // Main collage preview
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(CollageCorner))
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(CollageCorner)
                )
                .background(SoftBlueTint.copy(alpha = 0.35f))
        ) {
            PhotoCollageLayout(
                models = uris,
                onPhotoClick = { idx -> previewIndex = idx },
                onRemoveClick = if (isUploading) null else onRemoveAt
            )

            if (isUploading) {
                val pct = ((uploadProgress ?: 0f).coerceIn(0f, 1f) * 100).toInt()
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(Color.Black.copy(alpha = 0.42f)),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xE6111827),
                        border = BorderStroke(0.8.dp, PureWhite.copy(alpha = 0.25f))
                    ) {
                        Column(
                            modifier = Modifier
                                .width(200.dp)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Uploading photos… $pct%",
                                color = PureWhite,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            LinearProgressIndicator(
                                progress = { (uploadProgress ?: 0.15f).coerceIn(0f, 1f) },
                                color = PrimaryBlue,
                                trackColor = PureWhite.copy(alpha = 0.25f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(50))
                            )
                        }
                    }
                }
            }
        }

        // Extra filmstrip when more than 4 photos are attached so every photo can be viewed/removed
        if (uris.size > 4) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(uris) { index, uri ->
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { previewIndex = index }
                    ) {
                        AsyncImage(
                            model = uri,
                            contentDescription = "Selected photo ${index + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (!isUploading) {
                            Surface(
                                onClick = { onRemoveAt(index) },
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.72f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(3.dp)
                                    .size(18.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Remove photo ${index + 1}",
                                        tint = PureWhite,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    previewIndex?.let { startIdx ->
        if (uris.isNotEmpty()) {
            FullscreenDraftPhotoDialog(
                uris = uris,
                initialIndex = startIdx.coerceIn(0, uris.lastIndex),
                onRemoveAt = { removeIdx ->
                    onRemoveAt(removeIdx)
                    if (uris.size <= 1) previewIndex = null
                },
                onDismiss = { previewIndex = null }
            )
        }
    }
}

@Composable
internal fun PhotoCollageLayout(
    models: List<Any>,
    onPhotoClick: (Int) -> Unit,
    onRemoveClick: ((Int) -> Unit)?
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val singleHeight = (maxWidth * 0.68f).coerceIn(195.dp, 380.dp)
        val pairHeight = (maxWidth * 0.62f).coerceIn(180.dp, 340.dp)
        val trioHeight = (maxWidth * 0.70f).coerceIn(200.dp, 370.dp)
        val quadHeight = (maxWidth * 0.74f).coerceIn(215.dp, 390.dp)

    when (models.size) {
        1 -> {
            CollageTile(
                model = models[0],
                contentDescription = "Post photo",
                onClick = { onPhotoClick(0) },
                onRemove = onRemoveClick?.let { { it(0) } },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(singleHeight)
            )
        }
        2 -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(pairHeight),
                horizontalArrangement = Arrangement.spacedBy(CollageGap)
            ) {
                CollageTile(
                    model = models[0],
                    contentDescription = "Post photo 1 of 2",
                    onClick = { onPhotoClick(0) },
                    onRemove = onRemoveClick?.let { { it(0) } },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                CollageTile(
                    model = models[1],
                    contentDescription = "Post photo 2 of 2",
                    onClick = { onPhotoClick(1) },
                    onRemove = onRemoveClick?.let { { it(1) } },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }
        3 -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(trioHeight),
                horizontalArrangement = Arrangement.spacedBy(CollageGap)
            ) {
                CollageTile(
                    model = models[0],
                    contentDescription = "Post photo 1 of 3",
                    onClick = { onPhotoClick(0) },
                    onRemove = onRemoveClick?.let { { it(0) } },
                    modifier = Modifier
                        .weight(1.22f)
                        .fillMaxHeight()
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(CollageGap)
                ) {
                    CollageTile(
                        model = models[1],
                        contentDescription = "Post photo 2 of 3",
                        onClick = { onPhotoClick(1) },
                        onRemove = onRemoveClick?.let { { it(1) } },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                    CollageTile(
                        model = models[2],
                        contentDescription = "Post photo 3 of 3",
                        onClick = { onPhotoClick(2) },
                        onRemove = onRemoveClick?.let { { it(2) } },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        }
        else -> {
            val extraCount = models.size - 4
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(quadHeight),
                verticalArrangement = Arrangement.spacedBy(CollageGap)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(CollageGap)
                ) {
                    CollageTile(
                        model = models[0],
                        contentDescription = "Post photo 1 of ${models.size}",
                        onClick = { onPhotoClick(0) },
                        onRemove = onRemoveClick?.let { { it(0) } },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    CollageTile(
                        model = models[1],
                        contentDescription = "Post photo 2 of ${models.size}",
                        onClick = { onPhotoClick(1) },
                        onRemove = onRemoveClick?.let { { it(1) } },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(CollageGap)
                ) {
                    CollageTile(
                        model = models[2],
                        contentDescription = "Post photo 3 of ${models.size}",
                        onClick = { onPhotoClick(2) },
                        onRemove = onRemoveClick?.let { { it(2) } },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    CollageTile(
                        model = models[3],
                        contentDescription = "Post photo 4 of ${models.size}",
                        onClick = { onPhotoClick(3) },
                        onRemove = if (extraCount > 0) null else onRemoveClick?.let { { it(3) } },
                        extraOverlayCount = extraCount,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
        }
    }
    }
}

@Composable
private fun CollageTile(
    model: Any,
    contentDescription: String,
    onClick: () -> Unit,
    onRemove: (() -> Unit)?,
    extraOverlayCount: Int = 0,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(Color(0xFF111827).copy(alpha = 0.08f))
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = model,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        if (extraOverlayCount > 0) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.54f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "+$extraOverlayCount",
                    color = PureWhite,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (onRemove != null) {
            Surface(
                onClick = onRemove,
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.66f),
                border = BorderStroke(0.6.dp, PureWhite.copy(alpha = 0.35f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(26.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Remove photo",
                        tint = PureWhite,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FullscreenPostPhotoDialog(
    postId: String,
    images: List<String>,
    initialIndex: Int,
    authorName: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = initialIndex, pageCount = { images.size })
    var showChrome by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var toastMessage by remember { mutableStateOf<String?>(null) }
    var toastIsError by remember { mutableStateOf(false) }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2000L)
            toastMessage = null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                var zoomed by remember(page) { mutableStateOf(false) }
                val scale by animateFloatAsState(if (zoomed) 2.1f else 1f, label = "photo_zoom")

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(page) {
                            detectTapGestures(
                                onTap = { showChrome = !showChrome },
                                onDoubleTap = { zoomed = !zoomed }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = images[page],
                        contentDescription = "Photo ${page + 1} of ${images.size}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(scaleX = scale, scaleY = scale)
                    )
                }
            }

            AnimatedVisibility(
                visible = showChrome,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)))
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close viewer", tint = PureWhite)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = authorName.ifBlank { "Photos" },
                            color = PureWhite,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (images.size > 1) {
                            Text(
                                text = "${pagerState.currentPage + 1} of ${images.size}",
                                color = PureWhite.copy(alpha = 0.78f),
                                fontSize = 12.sp
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            val currentUrl = images.getOrNull(pagerState.currentPage) ?: return@IconButton
                            scope.launch {
                                resolvePostImageFile(context, postId, currentUrl).onSuccess { (file, mime) ->
                                    UploadService.shareFileWithIntent(context, file, mime)
                                }.onFailure {
                                    toastIsError = true
                                    toastMessage = "Could not share image"
                                }
                            }
                        }
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "Share image", tint = PureWhite)
                    }
                    IconButton(
                        enabled = !isSaving,
                        onClick = {
                            val currentUrl = images.getOrNull(pagerState.currentPage) ?: return@IconButton
                            isSaving = true
                            scope.launch {
                                val res = resolvePostImageFile(context, postId, currentUrl).fold(
                                    onSuccess = { (file, mime) ->
                                        val ext = UploadService.extensionForMime(mime).ifBlank { "jpg" }
                                        UploadService.saveImageToGallery(
                                            context = context.applicationContext,
                                            sourceFile = file,
                                            displayName = "LoyalChat_${System.currentTimeMillis()}.$ext",
                                            mimeType = mime
                                        )
                                    },
                                    onFailure = { Result.failure(it) }
                                )
                                isSaving = false
                                res.onSuccess {
                                    toastIsError = false
                                    toastMessage = "Image saved"
                                }.onFailure {
                                    toastIsError = true
                                    toastMessage = "Could not save image"
                                }
                            }
                        }
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                color = PureWhite,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(Icons.Filled.Download, contentDescription = "Save image", tint = PureWhite)
                        }
                    }
                }
            }

            if (images.size > 1 && showChrome) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 22.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(images.size.coerceAtMost(10)) { idx ->
                        val active = pagerState.currentPage == idx
                        Box(
                            modifier = Modifier
                                .size(if (active) 8.dp else 6.dp)
                                .clip(CircleShape)
                                .background(if (active) PureWhite else PureWhite.copy(alpha = 0.42f))
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = toastMessage != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 56.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xE6111827),
                    border = BorderStroke(
                        0.8.dp,
                        if (toastIsError) Color(0xFFEF4444).copy(alpha = 0.6f) else Color(0xFF22C55E).copy(alpha = 0.55f)
                    ),
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = if (toastIsError) Icons.Filled.ErrorOutline else Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = if (toastIsError) Color(0xFFFCA5A5) else Color(0xFF22C55E),
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = toastMessage.orEmpty(),
                            color = PureWhite,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FullscreenDraftPhotoDialog(
    uris: List<Uri>,
    initialIndex: Int,
    onRemoveAt: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val pagerState = rememberPagerState(initialPage = initialIndex, pageCount = { uris.size })

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val uri = uris.getOrNull(page)
                if (uri != null) {
                    AsyncImage(
                        model = uri,
                        contentDescription = "Draft photo ${page + 1}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)))
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close preview", tint = PureWhite)
                }
                Text(
                    text = "Photo ${pagerState.currentPage + 1} of ${uris.size}",
                    color = PureWhite,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        val idx = pagerState.currentPage
                        if (idx in uris.indices) onRemoveAt(idx)
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Remove photo",
                        tint = Color(0xFFFCA5A5)
                    )
                }
            }
        }
    }
}

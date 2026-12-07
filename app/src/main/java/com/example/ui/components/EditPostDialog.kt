package com.example.ui.components

import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage
import com.example.model.NewsPost
import com.example.model.PostVisualType
import com.example.model.UserProfile
import com.example.ui.theme.BorderBlue
import com.example.ui.theme.MissedCallRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SecondaryText
import com.example.ui.theme.SoftBlueTint

data class PostEditRequest(
    val postId: String,
    val content: String,
    val keptMediaUrls: List<String>,
    val newMediaUris: List<Uri>,
    val isVideo: Boolean,
    val mediaChanged: Boolean,
    val audience: String,
    val locationTag: String?,
    val feelingTag: String?
)

private sealed interface EditablePhoto {
    val model: Any

    data class Remote(val url: String) : EditablePhoto {
        override val model: Any get() = url
    }

    data class Local(val uri: Uri) : EditablePhoto {
        override val model: Any get() = uri
    }
}

@Composable
fun EditPostDialog(
    post: NewsPost,
    currentUser: UserProfile,
    isBusy: Boolean = false,
    isUploadingMedia: Boolean = false,
    uploadProgress: Float? = null,
    errorMessage: String? = null,
    onDismissError: () -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (PostEditRequest) -> Unit
) {
    val maxPhotos = 10
    val isPollPost = post.visualType == PostVisualType.POLL && post.pollOptions.size >= 2

    val initialUrls = remember(post.id, post.mediaUrl, post.mediaUrls) {
        post.mediaUrls.ifEmpty { listOfNotNull(post.mediaUrl?.takeIf { it.isNotBlank() }) }
    }
    val initialIsVideo = remember(post.id, post.visualType, post.mediaType) {
        post.visualType == PostVisualType.VIDEO_PREVIEW || post.mediaType == "video"
    }

    var content by remember(post.id) { mutableStateOf(post.content) }
    var audience by remember(post.id) {
        mutableStateOf(
            when (post.audience.lowercase()) {
                "friends", "followers" -> "Friends"
                "only me", "private" -> "Only Me"
                else -> "Public"
            }
        )
    }
    var audienceMenu by remember { mutableStateOf(false) }
    var locationTag by remember(post.id) { mutableStateOf(post.locationTag) }
    var feelingTag by remember(post.id) { mutableStateOf(post.feelingTag) }
    var showLocationPrompt by remember { mutableStateOf(false) }
    var showFeelingPrompt by remember { mutableStateOf(false) }

    // Media editor state
    var isVideoMode by remember(post.id) { mutableStateOf(initialIsVideo && initialUrls.isNotEmpty()) }
    var existingVideoUrl by remember(post.id) {
        mutableStateOf(if (initialIsVideo) initialUrls.firstOrNull() else null)
    }
    var newVideoUri by remember(post.id) { mutableStateOf<Uri?>(null) }

    val photos = remember(post.id) {
        mutableStateListOf<EditablePhoto>().apply {
            if (!initialIsVideo) {
                initialUrls.forEach { add(EditablePhoto.Remote(it)) }
            }
        }
    }

    val multiPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxPhotos)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onDismissError()
            if (isVideoMode) {
                isVideoMode = false
                existingVideoUrl = null
                newVideoUri = null
            }
            val existingLocal = photos.filterIsInstance<EditablePhoto.Local>().map { it.uri }.toSet()
            val remaining = (maxPhotos - photos.size).coerceAtLeast(0)
            uris.filterNot { it in existingLocal }
                .take(remaining)
                .forEach { photos.add(EditablePhoto.Local(it)) }
        }
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onDismissError()
            photos.clear()
            isVideoMode = true
            existingVideoUrl = null
            newVideoUri = uri
        }
    }

    val currentKeptUrls = if (isVideoMode) {
        listOfNotNull(existingVideoUrl)
    } else {
        photos.filterIsInstance<EditablePhoto.Remote>().map { it.url }
    }
    val currentNewUris = if (isVideoMode) {
        listOfNotNull(newVideoUri)
    } else {
        photos.filterIsInstance<EditablePhoto.Local>().map { it.uri }
    }
    val mediaChanged = !isPollPost && (
        isVideoMode != (initialIsVideo && initialUrls.isNotEmpty()) ||
            currentNewUris.isNotEmpty() ||
            currentKeptUrls != initialUrls
        )

    val hasAnyMedia = currentKeptUrls.isNotEmpty() || currentNewUris.isNotEmpty()
    val canSave = !isBusy && (content.isNotBlank() || hasAnyMedia || isPollPost)

    val audienceIcon = when (audience) {
        "Friends" -> Icons.Filled.People
        "Only Me" -> Icons.Filled.Lock
        else -> Icons.Filled.Public
    }

    Dialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            dialogWindow?.let { win ->
                WindowCompat.setDecorFitsSystemWindows(win, false)
                win.setLayout(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT
                )
                win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING)
            }
        }
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            ) {
                // Top App Bar
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { if (!isBusy) onDismiss() },
                            enabled = !isBusy,
                            modifier = Modifier.testTag("edit_post_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close editor",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Edit Post",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Update text, photos, video, or tags",
                                style = MaterialTheme.typography.bodySmall,
                                color = SecondaryText
                            )
                        }
                        Button(
                            onClick = {
                                onSave(
                                    PostEditRequest(
                                        postId = post.id,
                                        content = content,
                                        keptMediaUrls = currentKeptUrls,
                                        newMediaUris = currentNewUris,
                                        isVideo = isVideoMode,
                                        mediaChanged = mediaChanged,
                                        audience = audience,
                                        locationTag = locationTag,
                                        feelingTag = feelingTag
                                    )
                                )
                            },
                            enabled = canSave,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrimaryBlue,
                                contentColor = PureWhite
                            ),
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .testTag("edit_post_save_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    color = PureWhite,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isUploadingMedia) {
                                        val pct = ((uploadProgress ?: 0f).coerceIn(0f, 1f) * 100).toInt()
                                        "$pct%"
                                    } else "Saving",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            } else {
                                Text("Save", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                if (isBusy) {
                    LinearProgressIndicator(
                        progress = {
                            (uploadProgress ?: if (isUploadingMedia) 0.25f else 0.85f).coerceIn(0f, 1f)
                        },
                        color = PrimaryBlue,
                        trackColor = SoftBlueTint,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Scrollable Body
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (!errorMessage.isNullOrBlank()) {
                            LoyalErrorBanner(
                                message = errorMessage,
                                onDismiss = onDismissError
                            )
                        }

                        // Author & Audience
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProfileAvatar(
                                name = currentUser.fullName.ifBlank { post.authorName },
                                size = 46.dp,
                                photoRes = currentUser.photoRes,
                                avatarUrl = currentUser.avatarUrl,
                                isOnline = true
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = currentUser.fullName.ifBlank { post.authorName },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(3.dp))
                                Box {
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = SoftBlueTint,
                                        border = BorderStroke(1.dp, BorderBlue),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(20.dp))
                                            .clickable(enabled = !isBusy) { audienceMenu = true }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(audienceIcon, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text(audience, style = MaterialTheme.typography.labelMedium, color = PrimaryBlue)
                                            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    DropdownMenu(expanded = audienceMenu, onDismissRequest = { audienceMenu = false }) {
                                        listOf("Public", "Friends", "Only Me").forEach { opt ->
                                            DropdownMenuItem(
                                                text = { Text(opt) },
                                                onClick = {
                                                    audience = opt
                                                    audienceMenu = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Content Editor
                        OutlinedTextField(
                            value = content,
                            onValueChange = { content = it },
                            enabled = !isBusy,
                            placeholder = { Text("Update your post caption...") },
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PrimaryBlue,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f),
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp)
                                .testTag("edit_post_content_input")
                        )

                        // Active Location / Feeling tags
                        if (locationTag != null || feelingTag != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                locationTag?.let { loc ->
                                    FilterChip(
                                        selected = true,
                                        enabled = !isBusy,
                                        onClick = { locationTag = null },
                                        label = { Text(loc) },
                                        leadingIcon = { Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                        trailingIcon = { Icon(Icons.Filled.Close, contentDescription = "Remove location", modifier = Modifier.size(14.dp)) }
                                    )
                                }
                                feelingTag?.let { feel ->
                                    FilterChip(
                                        selected = true,
                                        enabled = !isBusy,
                                        onClick = { feelingTag = null },
                                        label = { Text(feel) },
                                        leadingIcon = { Icon(Icons.Filled.Mood, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                        trailingIcon = { Icon(Icons.Filled.Close, contentDescription = "Remove feeling", modifier = Modifier.size(14.dp)) }
                                    )
                                }
                            }
                        }

                        // Media Section
                        if (isPollPost) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = SoftBlueTint.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, BorderBlue),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Poll options stay locked while votes are live. You can update the caption, audience, and tags above.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SecondaryText,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        } else if (isVideoMode && (newVideoUri != null || existingVideoUrl != null)) {
                            val localVid = newVideoUri
                            if (localVid != null) {
                                PostVideoPreviewCard(
                                    videoUri = localVid,
                                    onRemove = {
                                        if (!isBusy) {
                                            newVideoUri = null
                                            existingVideoUrl = null
                                            isVideoMode = false
                                        }
                                    },
                                    onReplace = if (!isBusy) {
                                        {
                                            videoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                            )
                                        }
                                    } else null
                                )
                            } else if (existingVideoUrl != null) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                                Icon(Icons.Filled.Videocam, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(14.dp))
                                                Text("Attached video", style = MaterialTheme.typography.labelMedium, color = PrimaryBlue, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                        Spacer(Modifier.weight(1f))
                                        if (!isBusy) {
                                            Surface(
                                                onClick = {
                                                    videoPickerLauncher.launch(
                                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                                    )
                                                },
                                                shape = RoundedCornerShape(50),
                                                color = PrimaryBlue.copy(alpha = 0.1f),
                                                border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.35f))
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(Icons.Filled.SwapHoriz, contentDescription = "Replace video", tint = PrimaryBlue, modifier = Modifier.size(14.dp))
                                                    Text("Replace", style = MaterialTheme.typography.labelMedium, color = PrimaryBlue, fontWeight = FontWeight.SemiBold)
                                                }
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "Remove",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MissedCallRed,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable {
                                                        existingVideoUrl = null
                                                        isVideoMode = false
                                                    }
                                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    PostedVideoPlayerCard(
                                        postId = "${post.id}_edit",
                                        videoUrl = existingVideoUrl,
                                        authorName = post.authorName,
                                        fallbackDuration = post.videoDuration,
                                        fallbackImageRes = post.imageRes
                                    )
                                }
                            }
                        } else if (photos.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(14.dp))
                                            Text(
                                                text = if (photos.size == 1) "1 photo" else "${photos.size} / $maxPhotos photos",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = PrimaryBlue,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                    Spacer(Modifier.weight(1f))
                                    if (!isBusy && photos.size < maxPhotos) {
                                        Surface(
                                            onClick = {
                                                multiPhotoLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                            shape = RoundedCornerShape(50),
                                            color = PrimaryBlue.copy(alpha = 0.10f),
                                            border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.35f))
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Filled.AddPhotoAlternate, contentDescription = "Add photos", tint = PrimaryBlue, modifier = Modifier.size(14.dp))
                                                Text("Add", style = MaterialTheme.typography.labelMedium, color = PrimaryBlue, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                        Spacer(Modifier.width(8.dp))
                                    }
                                    if (!isBusy) {
                                        Text(
                                            text = "Clear",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MissedCallRed,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { photos.clear() }
                                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                                ) {
                                    PhotoCollageLayout(
                                        models = photos.map { it.model },
                                        onPhotoClick = {},
                                        onRemoveClick = if (isBusy) null else { idx ->
                                            if (idx in photos.indices) photos.removeAt(idx)
                                        }
                                    )
                                }

                                if (photos.size > 4) {
                                    LazyRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        itemsIndexed(photos) { idx, item ->
                                            Box(
                                                modifier = Modifier
                                                    .size(56.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                                            ) {
                                                AsyncImage(
                                                    model = item.model,
                                                    contentDescription = "Photo ${idx + 1}",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                                if (!isBusy) {
                                                    Surface(
                                                        onClick = { if (idx in photos.indices) photos.removeAt(idx) },
                                                        shape = CircleShape,
                                                        color = Color.Black.copy(alpha = 0.72f),
                                                        modifier = Modifier
                                                            .align(Alignment.TopEnd)
                                                            .padding(3.dp)
                                                            .size(18.dp)
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Icon(Icons.Filled.Close, contentDescription = "Remove", tint = PureWhite, modifier = Modifier.size(11.dp))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom Attachment Toolbar
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!isPollPost) {
                            EditToolbarChip(
                                icon = Icons.Filled.AddPhotoAlternate,
                                label = if (photos.isNotEmpty()) "Photos (${photos.size})" else "Photos",
                                active = photos.isNotEmpty(),
                                enabled = !isBusy && photos.size < maxPhotos,
                                onClick = {
                                    multiPhotoLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            )
                            EditToolbarChip(
                                icon = Icons.Filled.Videocam,
                                label = if (isVideoMode) "Change Video" else "Video",
                                active = isVideoMode,
                                enabled = !isBusy,
                                onClick = {
                                    videoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                }
                            )
                        }
                        EditToolbarChip(
                            icon = Icons.Filled.LocationOn,
                            label = "Location",
                            active = locationTag != null,
                            enabled = !isBusy,
                            onClick = { showLocationPrompt = true }
                        )
                        EditToolbarChip(
                            icon = Icons.Filled.Mood,
                            label = "Feeling",
                            active = feelingTag != null,
                            enabled = !isBusy,
                            onClick = { showFeelingPrompt = true }
                        )
                    }
                }
            }
        }
    }

    if (showLocationPrompt) {
        var locDraft by remember(locationTag) { mutableStateOf(locationTag.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showLocationPrompt = false },
            title = { Text("Location Tag") },
            text = {
                OutlinedTextField(
                    value = locDraft,
                    onValueChange = { locDraft = it },
                    placeholder = { Text("e.g. Lilongwe, Malawi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        locationTag = locDraft.trim().takeIf { it.isNotEmpty() }
                        showLocationPrompt = false
                    }
                ) { Text("Apply", color = PrimaryBlue) }
            },
            dismissButton = {
                TextButton(onClick = { showLocationPrompt = false }) { Text("Cancel", color = SecondaryText) }
            }
        )
    }

    if (showFeelingPrompt) {
        var feelDraft by remember(feelingTag) { mutableStateOf(feelingTag.orEmpty()) }
        val presets = listOf("Feeling Blessed", "Feeling Inspired", "Feeling Grateful", "Feeling Happy", "Celebrating")
        AlertDialog(
            onDismissRequest = { showFeelingPrompt = false },
            title = { Text("Feeling / Mood") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = feelDraft,
                        onValueChange = { feelDraft = it },
                        placeholder = { Text("e.g. Feeling Grateful") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presets.forEach { preset ->
                            FilterChip(
                                selected = feelDraft == preset,
                                onClick = { feelDraft = preset },
                                label = { Text(preset, fontSize = 12.sp) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        feelingTag = feelDraft.trim().takeIf { it.isNotEmpty() }
                        showFeelingPrompt = false
                    }
                ) { Text("Apply", color = PrimaryBlue) }
            },
            dismissButton = {
                TextButton(onClick = { showFeelingPrompt = false }) { Text("Cancel", color = SecondaryText) }
            }
        )
    }
}

@Composable
private fun EditToolbarChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        color = if (active) SoftBlueTint else Color.Transparent,
        border = if (active) BorderStroke(1.dp, BorderBlue) else null
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) PrimaryBlue else SecondaryText.copy(alpha = 0.5f),
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) PrimaryBlue else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
            )
        }
    }
}

@Composable
fun DeletePostConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.DeleteOutline,
                contentDescription = null,
                tint = MissedCallRed,
                modifier = Modifier.size(28.dp)
            )
        },
        title = { Text("Delete Post?") },
        text = { Text("This post will be permanently removed from your feed and profile.") },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Delete", color = MissedCallRed, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = PrimaryBlue)
            }
        }
    )
}

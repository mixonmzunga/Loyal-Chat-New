package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.model.ChatConversation
import com.example.model.ChatMessage
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SecondaryText

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ChatImageViewerDialog(
    messages: List<ChatMessage>,
    initialIndex: Int = 0,
    isPreparingEdit: Boolean = false,
    statusMessage: String? = null,
    onDismiss: () -> Unit,
    onForwardClick: (ChatMessage) -> Unit,
    onShareClick: (ChatMessage) -> Unit,
    onEditImageClick: (ChatMessage) -> Unit,
    onSaveClick: (ChatMessage) -> Unit,
    onDeleteClick: ((ChatMessage) -> Unit)? = null
) {
    val validMessages = remember(messages) { messages.filter { !it.attachmentUrl.isNullOrBlank() } }
    if (validMessages.isEmpty()) return

    val safeInitial = initialIndex.coerceIn(0, validMessages.lastIndex)
    val pagerState = rememberPagerState(initialPage = safeInitial, pageCount = { validMessages.size })
    val scope = rememberCoroutineScope()
    val activeMessage = validMessages[pagerState.currentPage.coerceIn(0, validMessages.lastIndex)]
    var showChrome by remember { mutableStateOf(true) }
    var saveRequested by remember { mutableStateOf(false) }
    var visibleToast by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(statusMessage, saveRequested) {
        if (saveRequested && !statusMessage.isNullOrBlank()) {
            visibleToast = statusMessage
            saveRequested = false
        }
    }

    LaunchedEffect(visibleToast) {
        if (!visibleToast.isNullOrBlank()) {
            delay(2000L)
            visibleToast = null
        }
    }

    val caption = remember(activeMessage.text, validMessages) {
        val own = meaningfulPhotoCaption(activeMessage.text)
        own ?: if (validMessages.size > 1) {
            validMessages.firstNotNullOfOrNull { meaningfulPhotoCaption(it.text) }.orEmpty()
        } else ""
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .testTag("chat_image_viewer_dialog")
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val pageMsg = validMessages[page]
                val imageUrl = pageMsg.attachmentUrl.orEmpty()
                var scale by remember(pageMsg.id) { mutableFloatStateOf(1f) }
                var offset by remember(pageMsg.id) { mutableStateOf(Offset.Zero) }

                AsyncImage(
                    model = imageUrl,
                    contentDescription = "Full screen photo ${page + 1}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(pageMsg.id) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val newScale = (scale * zoom).coerceIn(1f, 4f)
                                scale = newScale
                                offset = if (newScale > 1.02f) {
                                    val maxX = (size.width * (newScale - 1f)) / 2f
                                    val maxY = (size.height * (newScale - 1f)) / 2f
                                    Offset(
                                        x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                        y = (offset.y + pan.y).coerceIn(-maxY, maxY)
                                    )
                                } else {
                                    Offset.Zero
                                }
                            }
                        }
                        .pointerInput(pageMsg.id) {
                            detectTapGestures(
                                onTap = { showChrome = !showChrome },
                                onDoubleTap = {
                                    if (scale > 1.1f) {
                                        scale = 1f
                                        offset = Offset.Zero
                                    } else {
                                        scale = 2.4f
                                    }
                                }
                            )
                        }
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        }
                )
            }

            // Top translucent header bar
            if (showChrome) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.75f), Color.Transparent)
                            )
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("viewer_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Close viewer",
                            tint = PureWhite
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (activeMessage.isFromMe) "You" else activeMessage.senderName.ifBlank { "Photo" },
                            color = PureWhite,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitle = listOfNotNull(
                            activeMessage.timestamp.takeIf { it.isNotBlank() },
                            if (validMessages.size > 1) "${pagerState.currentPage + 1} of ${validMessages.size}" else null
                        ).joinToString(" • ")
                        if (subtitle.isNotBlank()) {
                            Text(
                                text = subtitle,
                                color = PureWhite.copy(alpha = 0.76f),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }

            // Bottom caption + thumbnail strip (for stacks) + Signal-style 5-action bar
            if (showChrome) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))
                            )
                        )
                        .navigationBarsPadding()
                        .padding(top = 24.dp, bottom = 12.dp, start = 8.dp, end = 8.dp)
                ) {
                    if (caption.isNotBlank()) {
                        Text(
                            text = caption,
                            color = PureWhite,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }

                    if (validMessages.size > 1) {
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                        ) {
                            itemsIndexed(validMessages, key = { _, m -> m.id }) { idx, m ->
                                val selected = idx == pagerState.currentPage
                                AsyncImage(
                                    model = m.attachmentUrl,
                                    contentDescription = "Photo thumbnail ${idx + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(if (selected) 48.dp else 42.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(
                                            width = if (selected) 2.dp else 0.75.dp,
                                            color = if (selected) PureWhite else PureWhite.copy(alpha = 0.35f),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable {
                                            scope.launch { pagerState.animateScrollToPage(idx) }
                                        }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ViewerActionButton(
                            icon = Icons.AutoMirrored.Filled.Forward,
                            label = "Forward",
                            tag = "viewer_forward_button",
                            onClick = { onForwardClick(activeMessage) }
                        )
                        ViewerActionButton(
                            icon = Icons.Filled.Share,
                            label = "Share",
                            tag = "viewer_share_button",
                            onClick = { onShareClick(activeMessage) }
                        )
                        ViewerActionButton(
                            icon = Icons.Filled.Edit,
                            label = if (isPreparingEdit) "Loading" else "Edit",
                            tag = "viewer_edit_button",
                            loading = isPreparingEdit,
                            onClick = { onEditImageClick(activeMessage) }
                        )
                        ViewerActionButton(
                            icon = if (visibleToast?.startsWith("Image saved") == true) Icons.Filled.CheckCircle else Icons.Filled.Download,
                            label = when {
                                saveRequested -> "Saving"
                                visibleToast?.startsWith("Image saved") == true -> "Saved"
                                else -> "Save"
                            },
                            tint = if (visibleToast?.startsWith("Image saved") == true) Color(0xFF4ADE80) else PureWhite,
                            tag = "viewer_save_button",
                            loading = saveRequested,
                            onClick = {
                                saveRequested = true
                                visibleToast = null
                                onSaveClick(activeMessage)
                            }
                        )
                        if (onDeleteClick != null && activeMessage.isFromMe && !activeMessage.isDeleted) {
                            ViewerActionButton(
                                icon = Icons.Filled.DeleteOutline,
                                label = "Delete",
                                tint = Color(0xFFF87171),
                                tag = "viewer_delete_button",
                                onClick = { onDeleteClick(activeMessage) }
                            )
                        }
                    }
                }
            }

            // In-dialog floating confirmation pill (visible directly over the dark viewer)
            AnimatedVisibility(
                visible = !visibleToast.isNullOrBlank(),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 112.dp, start = 24.dp, end = 24.dp)
            ) {
                val toastText = visibleToast.orEmpty()
                val isError = toastText.contains("failed", ignoreCase = true)
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xE6181E29),
                    border = BorderStroke(
                        1.dp,
                        if (isError) Color(0xFFF87171).copy(alpha = 0.6f) else Color(0xFF4ADE80).copy(alpha = 0.6f)
                    ),
                    shadowElevation = 8.dp,
                    modifier = Modifier.testTag("viewer_save_confirmation_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isError) Icons.Filled.ErrorOutline else Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = if (isError) Color(0xFFF87171) else Color(0xFF4ADE80),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = toastText,
                            color = PureWhite,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewerActionButton(
    icon: ImageVector,
    label: String,
    tag: String,
    tint: Color = PureWhite,
    loading: Boolean = false,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = !loading, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag(tag)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(PureWhite.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            if (loading) {
                CircularProgressIndicator(
                    color = tint,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForwardMessageSheet(
    conversations: List<ChatConversation>,
    onDismiss: () -> Unit,
    onSelectConversation: (ChatConversation) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(conversations, query) {
        if (query.isBlank()) conversations
        else conversations.filter { it.title.contains(query, ignoreCase = true) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
                .testTag("forward_message_sheet")
        ) {
            Text(
                text = "Forward to...",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search conversations") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("forward_search_input")
            )
            Spacer(Modifier.height(12.dp))
            if (filtered.isEmpty()) {
                Text(
                    text = "No matching conversations",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SecondaryText,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { conv ->
                        Surface(
                            onClick = { onSelectConversation(conv) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("forward_target_${conv.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ProfileAvatar(
                                    name = conv.title,
                                    size = 42.dp,
                                    photoRes = null,
                                    avatarUrl = conv.avatarUrl,
                                    isOnline = conv.isOnline,
                                    isGroup = conv.isGroup,
                                    colorStart = conv.avatarColorStart,
                                    colorEnd = conv.avatarColorEnd
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = conv.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (conv.lastMessage.isNotBlank()) {
                                        Text(
                                            text = conv.lastMessage,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SecondaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Forward,
                                    contentDescription = "Send forward",
                                    tint = PrimaryBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

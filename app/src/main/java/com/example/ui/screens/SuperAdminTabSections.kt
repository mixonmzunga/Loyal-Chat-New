package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.backend.services.AdminAppSettings
import com.example.backend.services.AdminAuditLogRecord
import com.example.backend.services.AdminAuthMode
import com.example.backend.services.AdminGroupRecord
import com.example.backend.services.AdminReportRecord
import com.example.model.NewsPost
import com.example.state.SuperAdminUiState
import com.example.ui.theme.GoldBadge
import com.example.ui.theme.LoyalChatPrimaryGradient
import com.example.ui.theme.MissedCallRed
import com.example.ui.theme.OutgoingCallTeal
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SecondaryText
import com.example.ui.theme.SoftBlueTint
import com.example.ui.theme.SoftRedSurface

@Composable
internal fun AdminContentHubTab(
    selectedSegment: Int,
    onSegmentChange: (Int) -> Unit,
    posts: List<NewsPost>,
    groups: List<AdminGroupRecord>,
    isBusy: Boolean,
    onToggleTrending: (postId: String, isTrending: Boolean) -> Unit,
    onDeletePost: (NewsPost) -> Unit,
    onDeleteGroup: (AdminGroupRecord) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Modern segmented switcher
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            shape = RoundedCornerShape(16.dp),
            color = adminFieldFill(),
            border = BorderStroke(1.dp, adminCardBorder())
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SegmentedTabButton(
                    label = "Posts (${posts.size})",
                    icon = Icons.AutoMirrored.Filled.Article,
                    selected = selectedSegment == 0,
                    onClick = { onSegmentChange(0) },
                    modifier = Modifier.weight(1f).testTag("super_admin_segment_posts")
                )
                SegmentedTabButton(
                    label = "Groups (${groups.size})",
                    icon = Icons.Filled.Groups,
                    selected = selectedSegment == 1,
                    onClick = { onSegmentChange(1) },
                    modifier = Modifier.weight(1f).testTag("super_admin_tab_groups")
                )
            }
        }

        if (selectedSegment == 0) {
            AdminPostsSection(
                posts = posts,
                isBusy = isBusy,
                onToggleTrending = onToggleTrending,
                onDeletePost = onDeletePost
            )
        } else {
            AdminGroupsSection(
                groups = groups,
                isBusy = isBusy,
                onDeleteGroup = onDeleteGroup
            )
        }
    }
}

@Composable
private fun SegmentedTabButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) PrimaryBlue else Color.Transparent,
        shadowElevation = if (selected) 2.dp else 0.dp
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) PureWhite else SecondaryText,
                modifier = Modifier.size(17.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) PureWhite else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AdminPostsSection(
    posts: List<NewsPost>,
    isBusy: Boolean,
    onToggleTrending: (postId: String, isTrending: Boolean) -> Unit,
    onDeletePost: (NewsPost) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var onlyTrending by rememberSaveable { mutableStateOf(false) }

    val filtered = remember(posts, query, onlyTrending) {
        val q = query.trim().lowercase()
        posts.filter { p ->
            val matchesTrend = !onlyTrending || p.isTrending
            val matchesQuery = q.isEmpty() ||
                p.content.lowercase().contains(q) ||
                p.authorName.lowercase().contains(q) ||
                p.authorUsername.lowercase().contains(q)
            matchesTrend && matchesQuery
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AdminPillSearchBar(
                value = query,
                onValueChange = { query = it },
                placeholder = "Search posts or authors",
                testTag = "super_admin_posts_search"
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AdminFilterPill("All (${posts.size})", !onlyTrending) { onlyTrending = false }
                AdminFilterPill("Trending (${posts.count { it.isTrending }})", onlyTrending) { onlyTrending = true }
            }
        }

        if (filtered.isEmpty()) {
            item {
                AdminEmptyState(
                    icon = Icons.AutoMirrored.Filled.Article,
                    title = "No posts to moderate",
                    subtitle = "News posts created in LoyalChat will appear here for review."
                )
            }
        } else {
            items(filtered, key = { it.id }) { post ->
                val previewUrl = post.mediaUrls.firstOrNull() ?: post.mediaUrl
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = adminCardSurface(),
                    border = BorderStroke(1.dp, adminCardBorder())
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(LoyalChatPrimaryGradient),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = post.authorName.take(1).uppercase(),
                                    color = PureWhite,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = post.authorName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "@${post.authorUsername} • ${post.postedAt}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SecondaryText
                                )
                            }
                            if (post.isTrending) {
                                AdminStatusChip(
                                    text = "Trending",
                                    containerColor = GoldBadge.copy(alpha = 0.16f),
                                    contentColor = Color(0xFFB45309)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (post.content.isNotBlank()) {
                                    Text(
                                        text = post.content,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                } else {
                                    Text(
                                        text = "Media post",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SecondaryText
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    MiniStat(Icons.Filled.Favorite, post.likesCount.toString(), Color(0xFFEF4444))
                                    MiniStat(Icons.AutoMirrored.Filled.Chat, post.commentsCount.toString(), PrimaryBlue)
                                    MiniStat(Icons.Filled.Share, post.sharesCount.toString(), SecondaryText)
                                }
                            }

                            if (!previewUrl.isNullOrBlank()) {
                                Box(
                                    modifier = Modifier
                                        .size(74.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(adminFieldFill())
                                ) {
                                    AsyncImage(
                                        model = previewUrl,
                                        contentDescription = "Post media preview",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    if (post.mediaUrls.size > 1) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color.Black.copy(alpha = 0.65f),
                                            modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)
                                        ) {
                                            Text(
                                                text = "+${post.mediaUrls.size - 1}",
                                                color = PureWhite,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = adminCardBorder().copy(alpha = 0.65f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onToggleTrending(post.id, !post.isTrending) },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, if (post.isTrending) GoldBadge else adminCardBorder()),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = if (post.isTrending) Color(0xFFB45309) else PrimaryBlue
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.TrendingUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = if (post.isTrending) "Unfeature" else "Feature",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            OutlinedButton(
                                onClick = { onDeletePost(post) },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MissedCallRed.copy(alpha = 0.4f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MissedCallRed),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Remove", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniStat(icon: ImageVector, count: String, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
        Text(count, fontSize = 11.5.sp, color = SecondaryText, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun AdminGroupsSection(
    groups: List<AdminGroupRecord>,
    isBusy: Boolean,
    onDeleteGroup: (AdminGroupRecord) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(groups, query) {
        val q = query.trim().lowercase()
        groups.filter { g ->
            q.isEmpty() ||
                g.name.lowercase().contains(q) ||
                g.description.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AdminPillSearchBar(
                value = query,
                onValueChange = { query = it },
                placeholder = "Search group chats",
                testTag = "super_admin_groups_search"
            )
        }

        if (filtered.isEmpty()) {
            item {
                AdminEmptyState(
                    icon = Icons.Filled.Groups,
                    title = "No groups found",
                    subtitle = "Active LoyalChat group conversations appear here."
                )
            }
        } else {
            items(filtered, key = { it.id }) { group ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = adminCardSurface(),
                    border = BorderStroke(1.dp, adminCardBorder())
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (group.avatarUrl.isNotBlank()) {
                            AsyncImage(
                                model = group.avatarUrl,
                                contentDescription = group.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(LoyalChatPrimaryGradient),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Groups, contentDescription = null, tint = PureWhite, modifier = Modifier.size(24.dp))
                            }
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = group.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = group.description.ifBlank { "Community group" },
                                style = MaterialTheme.typography.bodySmall,
                                color = SecondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AdminStatusChip(
                                    text = group.privacy.replaceFirstChar { it.uppercase() },
                                    containerColor = SoftBlueTint,
                                    contentColor = PrimaryBlue
                                )
                                if (group.createdAt.isNotBlank()) {
                                    Text(group.createdAt.take(10), fontSize = 11.sp, color = SecondaryText)
                                }
                            }
                        }

                        IconButton(
                            onClick = { onDeleteGroup(group) },
                            enabled = !isBusy,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isAdminDarkTheme()) MissedCallRed.copy(alpha = 0.18f) else SoftRedSurface)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Delete ${group.name}",
                                tint = MissedCallRed,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AdminReportsTab(
    reports: List<AdminReportRecord>,
    isBusy: Boolean,
    onUpdateStatus: (reportId: String, status: String) -> Unit
) {
    var statusFilter by rememberSaveable { mutableStateOf("open") }
    val openCount = remember(reports) { reports.count { it.status == "pending" || it.status == "reviewing" } }
    val resolvedCount = remember(reports) { reports.count { it.status == "resolved" } }

    val filtered = remember(reports, statusFilter) {
        reports.filter { r ->
            when (statusFilter) {
                "open" -> r.status == "pending" || r.status == "reviewing"
                "resolved" -> r.status == "resolved"
                "dismissed" -> r.status == "dismissed"
                else -> true
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Queue summary strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QueueCountCard("Open Queue", openCount, if (openCount > 0) MissedCallRed else PrimaryBlue, Modifier.weight(1f))
                QueueCountCard("Resolved", resolvedCount, Color(0xFF16A34A), Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "open" to "Open ($openCount)",
                    "resolved" to "Resolved",
                    "dismissed" to "Dismissed",
                    "all" to "All (${reports.size})"
                ).forEach { (key, label) ->
                    AdminFilterPill(label, statusFilter == key) { statusFilter = key }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                AdminEmptyState(
                    icon = Icons.Filled.VerifiedUser,
                    title = if (statusFilter == "open") "All clear — no open reports" else "No reports here",
                    subtitle = "Community abuse reports submitted by users will appear in this queue."
                )
            }
        } else {
            items(filtered, key = { it.id }) { report ->
                val isOpen = report.status == "pending" || report.status == "reviewing"
                val accentColor = when (report.status) {
                    "pending" -> MissedCallRed
                    "reviewing" -> GoldBadge
                    "resolved" -> Color(0xFF16A34A)
                    else -> SecondaryText
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = adminCardSurface(),
                    border = BorderStroke(1.dp, if (isOpen) accentColor.copy(alpha = 0.35f) else adminCardBorder())
                ) {
                    Column(
                        modifier = Modifier.padding(15.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                AdminStatusChip(
                                    text = report.targetType.uppercase(),
                                    containerColor = adminFieldFill(),
                                    contentColor = PrimaryBlue
                                )
                                Text(
                                    text = report.reason,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            AdminStatusChip(
                                text = report.status.replaceFirstChar { it.uppercase() },
                                containerColor = accentColor.copy(alpha = 0.14f),
                                contentColor = accentColor
                            )
                        }

                        Text(
                            text = "Reported by ${report.reporterName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = SecondaryText
                        )

                        if (report.description.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = adminFieldFill(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = report.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(11.dp)
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("reviewing" to "Mark Reviewing", "resolved" to "Resolve", "dismissed" to "Dismiss")
                                .forEach { (status, label) ->
                                    if (report.status != status) {
                                        OutlinedButton(
                                            onClick = { onUpdateStatus(report.id, status) },
                                            enabled = !isBusy,
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, adminCardBorder()),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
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

@Composable
private fun QueueCountCard(label: String, count: Int, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = adminCardSurface(),
        border = BorderStroke(1.dp, adminCardBorder())
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = SecondaryText, fontWeight = FontWeight.Medium)
            Text(count.toString(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = accent)
        }
    }
}

@Composable
internal fun AdminSystemTab(
    adminState: SuperAdminUiState,
    onSendBroadcast: (title: String, body: String) -> Unit,
    onSaveAppSettings: (AdminAppSettings) -> Unit,
    onUpdateCredentials: (current: String, newUser: String, newPass: String, confirm: String) -> Unit
) {
    var broadcastTitle by rememberSaveable { mutableStateOf("") }
    var broadcastBody by rememberSaveable { mutableStateOf("") }

    var draftMaintenance by remember { mutableStateOf(adminState.appSettings.maintenanceMode) }
    var draftRegistrations by remember { mutableStateOf(adminState.appSettings.allowRegistrations) }
    var draftMedia by remember { mutableStateOf(adminState.appSettings.allowMediaUploads) }
    var draftCalls by remember { mutableStateOf(adminState.appSettings.allowCalls) }
    var draftBanner by remember { mutableStateOf(adminState.appSettings.announcementBanner) }

    LaunchedEffect(adminState.appSettings) {
        draftMaintenance = adminState.appSettings.maintenanceMode
        draftRegistrations = adminState.appSettings.allowRegistrations
        draftMedia = adminState.appSettings.allowMediaUploads
        draftCalls = adminState.appSettings.allowCalls
        draftBanner = adminState.appSettings.announcementBanner
    }

    val hasUnsavedControls = draftMaintenance != adminState.appSettings.maintenanceMode ||
        draftRegistrations != adminState.appSettings.allowRegistrations ||
        draftMedia != adminState.appSettings.allowMediaUploads ||
        draftCalls != adminState.appSettings.allowCalls ||
        draftBanner.trim() != adminState.appSettings.announcementBanner.trim()

    var currentPass by rememberSaveable { mutableStateOf("") }
    var newAdminUser by rememberSaveable(adminState.claimedUsernameHint) {
        mutableStateOf(adminState.claimedUsernameHint)
    }
    var newAdminPass by rememberSaveable { mutableStateOf("") }
    var confirmNewPass by rememberSaveable { mutableStateOf("") }
    var showNewPass by rememberSaveable { mutableStateOf(false) }

    val serverControlsEnabled = !adminState.isActionBusy
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = adminFieldFill(),
        unfocusedContainerColor = adminFieldFill(),
        focusedBorderColor = PrimaryBlue,
        unfocusedBorderColor = adminCardBorder(),
        cursorColor = PrimaryBlue
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Broadcast Announcement Composer
        item {
            AdminSectionCard(
                title = "Broadcast Announcement",
                subtitle = "Send an official notice to active users",
                icon = Icons.Filled.Campaign,
                iconTint = GoldBadge
            ) {
                OutlinedTextField(
                    value = broadcastTitle,
                    onValueChange = { broadcastTitle = it },
                    label = { Text("Headline") },
                    placeholder = { Text("e.g. Scheduled update tonight") },
                    singleLine = true,
                    enabled = serverControlsEnabled,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("super_admin_broadcast_title")
                )
                OutlinedTextField(
                    value = broadcastBody,
                    onValueChange = { broadcastBody = it },
                    label = { Text("Message") },
                    placeholder = { Text("Write a clear announcement...") },
                    minLines = 3,
                    maxLines = 5,
                    enabled = serverControlsEnabled,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("super_admin_broadcast_body")
                )
                AdminGradientButton(
                    text = "Send Announcement",
                    leadingIcon = Icons.AutoMirrored.Filled.Send,
                    enabled = serverControlsEnabled && broadcastTitle.isNotBlank() && broadcastBody.isNotBlank(),
                    onClick = {
                        onSendBroadcast(broadcastTitle, broadcastBody)
                        broadcastTitle = ""
                        broadcastBody = ""
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("super_admin_broadcast_button")
                )
            }
        }

        // 2. Global App Controls
        item {
            AdminSectionCard(
                title = "Global App Controls",
                subtitle = "Toggle features and banner visibility",
                icon = Icons.Filled.Tune,
                iconTint = PrimaryBlue,
                trailingBadge = if (hasUnsavedControls) "Unsaved" else null
            ) {
                AdminIconToggleRow(
                    icon = Icons.Filled.Build,
                    tint = if (draftMaintenance) MissedCallRed else SecondaryText,
                    title = "Maintenance Mode",
                    subtitle = "Flag app as under maintenance",
                    checked = draftMaintenance,
                    enabled = serverControlsEnabled,
                    onCheckedChange = { draftMaintenance = it }
                )
                HorizontalDivider(color = adminCardBorder().copy(alpha = 0.6f))
                AdminIconToggleRow(
                    icon = Icons.Filled.PersonAdd,
                    tint = PrimaryBlue,
                    title = "New Registrations",
                    subtitle = "Allow new account sign-ups",
                    checked = draftRegistrations,
                    enabled = serverControlsEnabled,
                    onCheckedChange = { draftRegistrations = it }
                )
                HorizontalDivider(color = adminCardBorder().copy(alpha = 0.6f))
                AdminIconToggleRow(
                    icon = Icons.Filled.CloudUpload,
                    tint = OutgoingCallTeal,
                    title = "Media Uploads",
                    subtitle = "Photos, videos, and file sharing",
                    checked = draftMedia,
                    enabled = serverControlsEnabled,
                    onCheckedChange = { draftMedia = it }
                )
                HorizontalDivider(color = adminCardBorder().copy(alpha = 0.6f))
                AdminIconToggleRow(
                    icon = Icons.Filled.Call,
                    tint = Color(0xFF10B981),
                    title = "Voice & Video Calls",
                    subtitle = "Real-time calling features",
                    checked = draftCalls,
                    enabled = serverControlsEnabled,
                    onCheckedChange = { draftCalls = it }
                )
                Spacer(Modifier.height(2.dp))
                OutlinedTextField(
                    value = draftBanner,
                    onValueChange = { draftBanner = it },
                    label = { Text("Global banner message (optional)") },
                    singleLine = true,
                    enabled = serverControlsEnabled,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                AdminGradientButton(
                    text = if (hasUnsavedControls) "Save Changes" else "Save Controls",
                    leadingIcon = Icons.Filled.Save,
                    enabled = serverControlsEnabled,
                    onClick = {
                        onSaveAppSettings(
                            AdminAppSettings(
                                maintenanceMode = draftMaintenance,
                                allowRegistrations = draftRegistrations,
                                allowMediaUploads = draftMedia,
                                allowCalls = draftCalls,
                                announcementBanner = draftBanner.trim()
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("super_admin_save_settings_button")
                )
            }
        }

        // 3. Super Admin Credentials
        item {
            AdminSectionCard(
                title = "Super Admin Credentials",
                subtitle = if (adminState.authMode == AdminAuthMode.ENV_SECRET) {
                    "Managed via project Secrets panel"
                } else {
                    "Change your admin username & password"
                },
                icon = Icons.Filled.Key,
                iconTint = Color(0xFF6366F1)
            ) {
                if (adminState.authMode == AdminAuthMode.ENV_SECRET) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = adminFieldFill(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Your credentials are managed via SUPER_ADMIN_USERNAME and SUPER_ADMIN_PASSWORD in the AI Studio Secrets panel.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SecondaryText,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = currentPass,
                        onValueChange = { currentPass = it },
                        label = { Text("Current password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newAdminUser,
                        onValueChange = { newAdminUser = it },
                        label = { Text("New username") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newAdminPass,
                        onValueChange = { newAdminPass = it },
                        label = { Text("New password (8+ chars)") },
                        singleLine = true,
                        visualTransformation = if (showNewPass) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showNewPass = !showNewPass }) {
                                Icon(
                                    imageVector = if (showNewPass) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showNewPass) "Hide password" else "Show password",
                                    tint = SecondaryText
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmNewPass,
                        onValueChange = { confirmNewPass = it },
                        label = { Text("Confirm new password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            onUpdateCredentials(currentPass, newAdminUser, newAdminPass, confirmNewPass)
                            currentPass = ""
                            newAdminPass = ""
                            confirmNewPass = ""
                        },
                        enabled = !adminState.isActionBusy &&
                            currentPass.isNotBlank() &&
                            newAdminUser.isNotBlank() &&
                            newAdminPass.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.2.dp, PrimaryBlue),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = PrimaryBlue),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("super_admin_update_credentials_button")
                    ) {
                        Text("Update Admin Credentials", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 4. Audit Log Timeline
        item {
            AdminSectionCard(
                title = "Audit Trail (${adminState.auditLogs.size})",
                subtitle = "History of administrative actions",
                icon = Icons.Filled.History,
                iconTint = OutgoingCallTeal
            ) {
                if (adminState.auditLogs.isEmpty()) {
                    Text(
                        text = "No actions recorded yet. Moderation changes will appear here automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryText
                    )
                } else {
                    adminState.auditLogs.take(30).forEachIndexed { idx, log ->
                        if (idx > 0) HorizontalDivider(color = adminCardBorder().copy(alpha = 0.55f))
                        AuditLogCompactRow(log)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
internal fun AuditLogCompactRow(log: AdminAuditLogRecord) {
    val badgeColor = when {
        log.action.contains("DELETE") || log.action.contains("SUSPEND") || log.action.contains("PURGE") -> MissedCallRed
        log.action.contains("BROADCAST") -> GoldBadge
        log.action.contains("VERIFY") || log.action.contains("FEATURE") || log.action.contains("REACTIVATE") -> Color(0xFF16A34A)
        else -> PrimaryBlue
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .padding(top = 5.dp)
                .size(9.dp)
                .clip(CircleShape)
                .background(badgeColor)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = log.action.replace('_', ' '),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = badgeColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = log.createdAt.take(16).replace('T', ' '),
                    fontSize = 10.5.sp,
                    color = SecondaryText
                )
            }
            Text(
                text = buildString {
                    append(log.actorLabel)
                    if (log.details.isNotBlank()) append(" • ${log.details}")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun AdminSectionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    trailingBadge: String? = null,
    content: @Composable () -> Unit
) {
    val dark = isAdminDarkTheme()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = adminCardSurface(),
        border = BorderStroke(1.dp, adminCardBorder())
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(iconTint.copy(alpha = if (dark) 0.22f else 0.13f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryText
                    )
                }
                if (trailingBadge != null) {
                    AdminStatusChip(
                        text = trailingBadge,
                        containerColor = GoldBadge.copy(alpha = 0.16f),
                        contentColor = Color(0xFFB45309)
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun AdminIconToggleRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(tint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = SecondaryText)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PureWhite,
                checkedTrackColor = PrimaryBlue
            )
        )
    }
}

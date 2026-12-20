package com.example.ui.components

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbDownOffAlt
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.ThumbUpOffAlt
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.Comment
import com.example.data.model.ContentType
import com.example.data.model.Post
import com.example.data.model.UiState
import com.example.localization.LocalMeldinStrings

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PostDetailDialog(
    post: Post,
    isLiked: Boolean,
    isDisliked: Boolean = false,
    isSaved: Boolean,
    isFollowingAuthor: Boolean = false,
    commentsState: UiState<List<Comment>>,
    currentUserId: String,
    isAdmin: Boolean,
    onToggleLike: () -> Unit,
    onToggleDislike: () -> Unit = {},
    onToggleSave: () -> Unit,
    onSharePost: () -> Unit = {},
    onOpenAuthorProfile: () -> Unit = {},
    onToggleFollowAuthor: () -> Unit = {},
    onReportPost: (String) -> Unit = {},
    onAddComment: (String) -> Unit,
    onDeleteComment: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalMeldinStrings.current
    val context = LocalContext.current
    var commentDraft by remember { mutableStateOf("") }
    var showReportDialog by remember { mutableStateOf(false) }
    var photoViewerUrl by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("close_detail_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back"
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            ContentTypeBadge(type = post.resolvedType())
                        }
                        Row {
                            IconButton(
                                onClick = { showReportDialog = true },
                                modifier = Modifier.testTag("report_post_button")
                            ) {
                                Icon(Icons.Filled.Flag, contentDescription = strings.reportContent)
                            }
                            IconButton(
                                onClick = {
                                    copyPostLinkToClipboard(context, post)
                                },
                                modifier = Modifier.testTag("copy_link_button")
                            ) {
                                Icon(Icons.Filled.Link, contentDescription = "Copy link")
                            }
                            IconButton(
                                onClick = {
                                    sharePostContent(context, post, onSharePost)
                                },
                                modifier = Modifier.testTag("share_post_button")
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = strings.share)
                            }
                            IconButton(
                                onClick = onToggleSave,
                                modifier = Modifier.testTag("detail_save_button")
                            ) {
                                Icon(
                                    imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                    contentDescription = if (isSaved) strings.saved else strings.save,
                                    tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            },
            bottomBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    tonalElevation = 4.dp,
                    modifier = Modifier.imePadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = commentDraft,
                            onValueChange = { if (it.length <= 1000) commentDraft = it },
                            placeholder = { Text(strings.writeCommentHint) },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("comment_input_field")
                        )
                        Spacer(Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                val text = commentDraft.trim()
                                if (text.isNotEmpty()) {
                                    onAddComment(text)
                                    commentDraft = ""
                                }
                            },
                            enabled = commentDraft.isNotBlank(),
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (commentDraft.isNotBlank()) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                                .testTag("submit_comment_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = strings.postComment,
                                tint = if (commentDraft.isNotBlank()) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                item {
                    when (post.resolvedType()) {
                        ContentType.LONG_VIDEO -> {
                            MeldinVideoPlayer(
                                mediaUrl = post.mediaUrl,
                                thumbnailUrl = post.thumbnailUrl,
                                autoPlay = false,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                            )
                        }
                        ContentType.SHORT_VIDEO -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                MeldinVideoPlayer(
                                    mediaUrl = post.mediaUrl,
                                    thumbnailUrl = post.thumbnailUrl,
                                    autoPlay = false,
                                    modifier = Modifier
                                        .width(280.dp)
                                        .aspectRatio(9f / 16f)
                                        .clip(RoundedCornerShape(20.dp))
                                )
                            }
                        }
                        ContentType.IMAGE -> {
                            val imgUrl = post.mediaUrl.ifBlank { post.thumbnailUrl }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(340.dp)
                                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                    .clickable(enabled = imgUrl.isNotBlank()) { photoViewerUrl = imgUrl }
                                    .testTag("detail_image_open_viewer")
                            ) {
                                MeldinImage(
                                    url = imgUrl,
                                    contentDescription = post.title,
                                    contentScale = ContentScale.Fit,
                                    fallbackType = ContentType.IMAGE,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (imgUrl.isNotBlank()) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.55f),
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.OpenInFull,
                                            contentDescription = "Open photo viewer",
                                            tint = Color.White,
                                            modifier = Modifier
                                                .padding(8.dp)
                                                .size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                        ContentType.ARTICLE -> {
                            val cover = post.thumbnailUrl.ifBlank { post.mediaUrl }
                            if (cover.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(240.dp)
                                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                        .clickable { photoViewerUrl = cover }
                                        .testTag("article_cover_open_viewer")
                                ) {
                                    MeldinImage(
                                        url = cover,
                                        contentDescription = post.title,
                                        contentScale = ContentScale.Fit,
                                        fallbackType = ContentType.ARTICLE,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.55f),
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.OpenInFull,
                                            contentDescription = "Open photo viewer",
                                            tint = Color.White,
                                            modifier = Modifier
                                                .padding(8.dp)
                                                .size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = post.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            post.subcategoryNames.forEach { sub ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (post.isEdited) {
                                Text(
                                    text = strings.editedLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (post.durationSeconds > 0L) {
                                Text(
                                    text = formatDuration(post.durationSeconds),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        Text(
                            text = post.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )

                        Spacer(Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable(onClick = onOpenAuthorProfile)
                            ) {
                                Text(
                                    text = post.authorName.ifBlank { "Meldin Member" },
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (post.authorVerified) {
                                    Spacer(Modifier.width(5.dp))
                                    VerifiedBadgeIcon(
                                        contentDescription = strings.verifiedPublisher,
                                        size = 18.dp
                                    )
                                }
                            }
                            if (post.authorId != currentUserId && post.authorId.isNotBlank()) {
                                TextButton(onClick = onToggleFollowAuthor) {
                                    Text(if (isFollowingAuthor) strings.following else strings.follow)
                                }
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.Visibility,
                                        contentDescription = strings.views,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = "${formatCount(post.viewsCount)} ${strings.views}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (post.description.isNotBlank()) {
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = post.description,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (post.bodyText.isNotBlank()) {
                            Spacer(Modifier.height(16.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(Modifier.height(16.dp))
                            RichArticleBody(bodyText = post.bodyText)
                        }

                        Spacer(Modifier.height(18.dp))

                        val liveCommentsCount = if (commentsState is UiState.Success) {
                            commentsState.data.size.toLong()
                        } else {
                            post.commentsCount
                        }

                        // Full Authentic Engagement Bar (Like, Dislike, Comments, Share, Save)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DetailActionPill(
                                icon = if (isLiked) Icons.Filled.ThumbUp else Icons.Filled.ThumbUpOffAlt,
                                label = "${formatCount(post.likesCount)} ${strings.like}",
                                contentDescription = strings.like,
                                active = isLiked,
                                activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                activeContentColor = MaterialTheme.colorScheme.primary,
                                testTag = "detail_like_button",
                                onClick = onToggleLike
                            )
                            DetailActionPill(
                                icon = if (isDisliked) Icons.Filled.ThumbDown else Icons.Filled.ThumbDownOffAlt,
                                label = "${formatCount(post.dislikesCount)} ${strings.dislike}",
                                contentDescription = strings.dislike,
                                active = isDisliked,
                                activeContainerColor = MaterialTheme.colorScheme.errorContainer,
                                activeContentColor = MaterialTheme.colorScheme.error,
                                testTag = "detail_dislike_button",
                                onClick = onToggleDislike
                            )
                            DetailActionPill(
                                icon = Icons.Filled.Bookmark.takeIf { isSaved } ?: Icons.Filled.BookmarkBorder,
                                label = "${formatCount(post.savesCount)} ${if (isSaved) strings.saved else strings.save}",
                                contentDescription = if (isSaved) strings.saved else strings.save,
                                active = isSaved,
                                activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                activeContentColor = MaterialTheme.colorScheme.primary,
                                testTag = "detail_save_pill",
                                onClick = onToggleSave
                            )
                            DetailActionPill(
                                icon = Icons.Filled.Share,
                                label = "${formatCount(post.sharesCount)} ${strings.share}",
                                contentDescription = strings.share,
                                active = false,
                                activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                activeContentColor = MaterialTheme.colorScheme.primary,
                                testTag = "detail_share_pill",
                                onClick = { sharePostContent(context, post, onSharePost) }
                            )
                            DetailActionPill(
                                icon = Icons.Filled.ChatBubbleOutline,
                                label = "${formatCount(liveCommentsCount)}",
                                contentDescription = strings.comments,
                                active = false,
                                activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                activeContentColor = MaterialTheme.colorScheme.primary,
                                testTag = "detail_comments_pill",
                                onClick = {}
                            )
                        }

                        Spacer(Modifier.height(22.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.height(14.dp))

                        Text(
                            text = "${strings.comments} (${formatCount(liveCommentsCount)})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                when (commentsState) {
                    is UiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    is UiState.Error -> {
                        item {
                            Text(
                                text = commentsState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                            )
                        }
                    }
                    is UiState.Success -> {
                        if (commentsState.data.isEmpty()) {
                            item {
                                Text(
                                    text = strings.noCommentsYet,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                                )
                            }
                        } else {
                            items(commentsState.data, key = { it.id }) { comment ->
                                CommentItemRow(
                                    comment = comment,
                                    isVerifiedPublisher = comment.authorVerified,
                                    canDelete = comment.userId == currentUserId || isAdmin,
                                    onDelete = { onDeleteComment(comment.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    photoViewerUrl?.let { targetUrl ->
        FullScreenPhotoViewerDialog(
            imageUrl = targetUrl,
            title = post.title,
            onDismiss = { photoViewerUrl = null },
            onShare = { sharePostContent(context, post, onSharePost) },
            onCopyLink = { copyPostLinkToClipboard(context, post) }
        )
    }

    if (showReportDialog) {
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text(strings.reportContent) },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { if (it.length <= 1000) reason = it },
                    placeholder = { Text(strings.reportReasonHint) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReportPost(reason.trim())
                        showReportDialog = false
                    },
                    enabled = reason.trim().length >= 5
                ) { Text(strings.reportContent) }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun RichArticleBody(bodyText: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val lines = remember(bodyText) { bodyText.lines() }
        var inCodeBlock = false
        lines.forEach { rawLine ->
            val line = rawLine.trimEnd()
            when {
                line.trim().startsWith("```") -> inCodeBlock = !inCodeBlock
                inCodeBlock -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                line.startsWith("## ") -> Text(
                    text = line.removePrefix("## "),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                line.startsWith("# ") -> Text(
                    text = line.removePrefix("# "),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                line.startsWith("> ") -> Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = line.removePrefix("> "),
                        style = MaterialTheme.typography.bodyLarge.copy(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic),
                        modifier = Modifier.padding(12.dp)
                    )
                }
                line.startsWith("- ") -> Row(verticalAlignment = Alignment.Top) {
                    Text("• ", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = line.removePrefix("- ").replace("**", "").replace("*", ""),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                line.isNotBlank() -> Text(
                    text = line.replace("**", "").replace("*", ""),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }
    }
}

@Composable
private fun DetailActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    contentDescription: String,
    active: Boolean,
    activeContainerColor: androidx.compose.ui.graphics.Color,
    activeContentColor: androidx.compose.ui.graphics.Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (active) activeContainerColor else MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .height(48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) activeContentColor else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(19.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (active) activeContentColor else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CommentItemRow(
    comment: Comment,
    isVerifiedPublisher: Boolean,
    canDelete: Boolean,
    onDelete: () -> Unit
) {
    val strings = LocalMeldinStrings.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 5.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = comment.authorName.take(1).uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = comment.authorName,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isVerifiedPublisher) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (isVerifiedPublisher) {
                        Spacer(Modifier.width(4.dp))
                        VerifiedBadgeIcon(
                            contentDescription = strings.verifiedPublisher,
                            size = 15.dp
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = comment.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (canDelete) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = strings.delete,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

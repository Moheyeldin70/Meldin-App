package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbDownOffAlt
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.ThumbUpOffAlt
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.discovery.CountryCatalog
import com.example.data.discovery.FeedRanker
import com.example.data.model.ContentType
import com.example.data.model.FeedFilter
import com.example.data.model.Post
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.localization.LocalMeldinStrings
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeFeedScreen(
    currentUserId: String,
    postsState: UiState<List<Post>>,
    profiles: List<UserProfile>,
    followingIds: Set<String>,
    savedPostIds: Set<String>,
    likedPostIds: Set<String>,
    dislikedPostIds: Set<String>,
    feedFilter: FeedFilter,
    userInterests: Set<String>,
    selectedCountryCode: String,
    locationDiscoveryEnabled: Boolean,
    searchQuery: String,
    unreadNotificationsCount: Int,
    languageCode: String,
    onSelectFilter: (FeedFilter) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onOpenPost: (Post) -> Unit,
    onOpenCreatorProfile: (String) -> Unit,
    onToggleFollow: (UserProfile) -> Unit,
    onToggleLike: (Post) -> Unit,
    onToggleDislike: (Post) -> Unit,
    onToggleSave: (Post, Boolean) -> Unit,
    onSharePost: (Post) -> Unit,
    onReportPost: (Post) -> Unit,
    onRetryPosts: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalMeldinStrings.current
    val context = LocalContext.current
    var showSearch by remember { mutableStateOf(false) }
    var visibleCount by remember(feedFilter, searchQuery) { mutableIntStateOf(15) }

    val profilesByUid = remember(profiles) {
        profiles.associateBy { it.uid.ifBlank { it.id } }
    }
    val suggestedCreators = remember(profiles, currentUserId, followingIds) {
        profiles.filter { p ->
            val pid = p.uid.ifBlank { p.id }
            pid.isNotBlank() && pid != currentUserId && pid !in followingIds
        }.take(10)
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Top Header: Meldin Logo + Title + Search + Notifications
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.meldin_logo),
                    contentDescription = strings.appName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp))
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = strings.appName,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1
                    )
                    Text(
                        text = if (selectedCountryCode.isNotBlank() && locationDiscoveryEnabled) {
                            CountryCatalog.findByCode(selectedCountryCode)?.localizedName(languageCode)
                                ?: strings.internationalGlobal
                        } else {
                            strings.internationalGlobal
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable(onClick = onOpenLocationSettings)
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onOpenLocationSettings,
                    modifier = Modifier.testTag("home_location_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocationOn,
                        contentDescription = strings.locationDiscovery,
                        tint = if (locationDiscoveryEnabled) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = {
                        showSearch = !showSearch
                        if (!showSearch) onSearchQueryChange("")
                    },
                    modifier = Modifier.testTag("home_search_button")
                ) {
                    Icon(
                        imageVector = if (showSearch) Icons.Filled.Close else Icons.Filled.Search,
                        contentDescription = strings.searchHint
                    )
                }
                IconButton(
                    onClick = onOpenNotifications,
                    modifier = Modifier.testTag("home_notifications_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (unreadNotificationsCount > 0) {
                                Badge {
                                    Text(if (unreadNotificationsCount > 99) "99+" else unreadNotificationsCount.toString())
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Notifications,
                            contentDescription = strings.notifications
                        )
                    }
                }
            }
        }

        AnimatedVisibility(visible = showSearch) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text(strings.searchHint) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("home_search_input")
            )
        }

        // Feed Filter Pills
        val filters = remember(strings) {
            listOf(
                FeedFilter.FOR_YOU to strings.feedForYou,
                FeedFilter.FOLLOWING to strings.feedFollowing,
                FeedFilter.LATEST to strings.feedLatest,
                FeedFilter.TRENDING to strings.feedTrending,
                FeedFilter.LOCAL to strings.feedLocal
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filters, key = { it.first.name }) { (filter, label) ->
                val selected = feedFilter == filter
                FilterChip(
                    selected = selected,
                    onClick = { onSelectFilter(filter) },
                    label = { Text(label, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("feed_filter_${filter.name.lowercase()}")
                )
            }
        }

        when (postsState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }

            is UiState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = postsState.message,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = onRetryPosts,
                        modifier = Modifier.testTag("home_retry_posts_button")
                    ) {
                        Text(strings.retry)
                    }
                }
            }

            is UiState.Success -> {
                val rankedPosts = remember(
                    postsState.data,
                    feedFilter,
                    followingIds,
                    userInterests,
                    selectedCountryCode,
                    locationDiscoveryEnabled,
                    searchQuery
                ) {
                    FeedRanker.filterAndRank(
                        posts = postsState.data,
                        filter = feedFilter,
                        followingIds = followingIds,
                        userInterests = userInterests,
                        selectedCountryCode = if (locationDiscoveryEnabled || feedFilter == FeedFilter.LOCAL) selectedCountryCode else null,
                        searchQuery = searchQuery
                    )
                }

                val pagedPosts = remember(rankedPosts, visibleCount) {
                    rankedPosts.take(visibleCount)
                }

                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                ) {
                    if (feedFilter == FeedFilter.LOCAL && selectedCountryCode.isBlank()) {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = strings.locationRationaleTitle,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Text(
                                            text = strings.emptyLocalSubtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    TextButton(onClick = onOpenLocationSettings) {
                                        Text(strings.chooseCountry)
                                    }
                                }
                            }
                        }
                    }

                    if (suggestedCreators.isNotEmpty() && searchQuery.isBlank()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = strings.suggestedCreators,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(suggestedCreators, key = { it.uid.ifBlank { it.id } }) { creator ->
                                        SuggestedCreatorCard(
                                            creator = creator,
                                            isFollowing = (creator.uid.ifBlank { creator.id }) in followingIds,
                                            onOpenProfile = { onOpenCreatorProfile(creator.uid.ifBlank { creator.id }) },
                                            onToggleFollow = { onToggleFollow(creator) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (pagedPosts.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp, horizontal = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (feedFilter == FeedFilter.FOLLOWING) "Follow creators to fill this feed"
                                    else strings.emptyFeedTitle,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = strings.emptyFeedSubtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        items(pagedPosts, key = { it.id }) { post ->
                            val authorProfile = profilesByUid[post.authorId]
                            val isVerifiedAuthor = post.authorVerified || authorProfile?.verified == true
                            val isFollowingAuthor = post.authorId in followingIds
                            val isOwnPost = post.authorId == currentUserId

                            HomeFeedPostCard(
                                post = post,
                                authorProfile = authorProfile,
                                isVerifiedAuthor = isVerifiedAuthor,
                                isOwnPost = isOwnPost,
                                isFollowing = isFollowingAuthor,
                                isSaved = post.id in savedPostIds,
                                isLiked = post.id in likedPostIds,
                                isDisliked = post.id in dislikedPostIds,
                                languageCode = languageCode,
                                onOpenPost = { onOpenPost(post) },
                                onOpenAuthor = { onOpenCreatorProfile(post.authorId) },
                                onToggleFollow = {
                                    onToggleFollow(
                                        authorProfile ?: UserProfile(
                                            id = post.authorId,
                                            uid = post.authorId,
                                            displayName = post.authorName,
                                            photoUrl = post.authorPhotoUrl,
                                            verified = isVerifiedAuthor
                                        )
                                    )
                                },
                                onToggleLike = { onToggleLike(post) },
                                onToggleDislike = { onToggleDislike(post) },
                                onToggleSave = { onToggleSave(post, post.id in savedPostIds) },
                                onShare = { sharePostContent(context, post) { onSharePost(post) } },
                                onReport = { onReportPost(post) }
                            )
                        }

                        if (rankedPosts.size > pagedPosts.size) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    OutlinedButton(
                                        onClick = { visibleCount += 15 },
                                        modifier = Modifier.testTag("home_load_more_button")
                                    ) {
                                        Text(strings.loadMore)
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
private fun SuggestedCreatorCard(
    creator: UserProfile,
    isFollowing: Boolean,
    onOpenProfile: () -> Unit,
    onToggleFollow: () -> Unit
) {
    val strings = LocalMeldinStrings.current
    Surface(
        onClick = onOpenProfile,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.width(148.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (creator.photoUrl.isNotBlank()) {
                MeldinImage(
                    url = creator.photoUrl,
                    contentDescription = creator.displayName,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                )
            } else {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = creator.displayName.take(1).uppercase(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = creator.displayName,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (creator.verified) {
                    Spacer(Modifier.width(3.dp))
                    VerifiedBadgeIcon(contentDescription = strings.verifiedPublisher, size = 14.dp)
                }
            }
            Text(
                text = "${formatCount(creator.followersCount)} ${strings.followers}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onToggleFollow,
                colors = if (isFollowing) ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ) else ButtonDefaults.buttonColors(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(if (isFollowing) strings.following else strings.follow, maxLines = 1)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeFeedPostCard(
    post: Post,
    authorProfile: UserProfile?,
    isVerifiedAuthor: Boolean,
    isOwnPost: Boolean,
    isFollowing: Boolean,
    isSaved: Boolean,
    isLiked: Boolean,
    isDisliked: Boolean,
    languageCode: String,
    onOpenPost: () -> Unit,
    onOpenAuthor: () -> Unit,
    onToggleFollow: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleDislike: () -> Unit,
    onToggleSave: () -> Unit,
    onShare: () -> Unit,
    onReport: () -> Unit
) {
    val strings = LocalMeldinStrings.current
    val dateLabel = remember(post.createdAt) {
        post.createdAt?.toDate()?.let {
            SimpleDateFormat("MMM d", Locale.getDefault()).format(it)
        }.orEmpty()
    }
    val countryLabel = remember(post.countryCode, languageCode) {
        CountryCatalog.findByCode(post.countryCode)?.localizedName(languageCode).orEmpty()
    }

    Card(
        onClick = onOpenPost,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_post_card_${post.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Author Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenAuthor),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val avatarUrl = authorProfile?.photoUrl?.ifBlank { post.authorPhotoUrl } ?: post.authorPhotoUrl
                    if (avatarUrl.isNotBlank()) {
                        MeldinImage(
                            url = avatarUrl,
                            contentDescription = post.authorName,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = post.authorName.take(1).uppercase(),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = post.authorName.ifBlank { "Meldin Member" },
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isVerifiedAuthor) {
                                Spacer(Modifier.width(4.dp))
                                VerifiedBadgeIcon(contentDescription = strings.verifiedPublisher, size = 15.dp)
                            }
                        }
                        val metaParts = listOfNotNull(
                            authorProfile?.username?.takeIf { it.isNotBlank() }?.let { "@$it" }
                                ?: post.authorUsername.takeIf { it.isNotBlank() }?.let { "@$it" },
                            dateLabel.takeIf { it.isNotBlank() },
                            countryLabel.takeIf { it.isNotBlank() },
                            strings.editedLabel.takeIf { post.isEdited }
                        )
                        if (metaParts.isNotEmpty()) {
                            Text(
                                text = metaParts.joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (!isOwnPost) {
                    TextButton(
                        onClick = onToggleFollow,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(
                            text = if (isFollowing) strings.following else strings.follow,
                            color = if (isFollowing) MaterialTheme.colorScheme.onSurfaceVariant
                            else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Category + Subcategory chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ContentTypeBadge(type = post.resolvedType())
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
                post.subcategoryNames.take(3).forEach { sub ->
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
            }

            Text(
                text = post.title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (post.description.isNotBlank()) {
                Text(
                    text = post.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val previewUrl = post.thumbnailUrl.ifBlank { post.mediaUrl }
            if (previewUrl.isNotBlank() && (post.resolvedType() != ContentType.ARTICLE || post.thumbnailUrl.isNotBlank())) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(if (post.resolvedType() == ContentType.SHORT_VIDEO) 4f / 3f else 16f / 9f)
                        .clip(RoundedCornerShape(14.dp))
                ) {
                    MeldinImage(
                        url = previewUrl,
                        contentDescription = post.title,
                        fallbackType = post.resolvedType(),
                        modifier = Modifier.fillMaxSize()
                    )
                    if (post.resolvedType() == ContentType.LONG_VIDEO || post.resolvedType() == ContentType.SHORT_VIDEO) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                                }
                            }
                        }
                    }
                }
            }

            // Engagement Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    HomeActionIcon(
                        icon = if (isLiked) Icons.Filled.ThumbUp else Icons.Filled.ThumbUpOffAlt,
                        count = formatCount(post.likesCount),
                        active = isLiked,
                        contentDescription = strings.like,
                        onClick = onToggleLike
                    )
                    HomeActionIcon(
                        icon = if (isDisliked) Icons.Filled.ThumbDown else Icons.Filled.ThumbDownOffAlt,
                        count = formatCount(post.dislikesCount),
                        active = isDisliked,
                        activeColor = MaterialTheme.colorScheme.error,
                        contentDescription = strings.dislike,
                        onClick = onToggleDislike
                    )
                    HomeActionIcon(
                        icon = Icons.Filled.ChatBubbleOutline,
                        count = formatCount(post.commentsCount),
                        active = false,
                        contentDescription = strings.comments,
                        onClick = onOpenPost
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onShare) {
                        Icon(Icons.Filled.Share, contentDescription = strings.share, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onToggleSave) {
                        Icon(
                            imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            contentDescription = if (isSaved) strings.saved else strings.save,
                            tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onReport) {
                        Icon(
                            imageVector = Icons.Filled.Flag,
                            contentDescription = strings.reportContent,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeActionIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    count: String,
    active: Boolean,
    contentDescription: String,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (active) activeColor.copy(alpha = 0.14f) else Color.Transparent,
        modifier = Modifier.height(48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = count,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) activeColor else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

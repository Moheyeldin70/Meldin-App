package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.data.media.MediaUploadHelper
import com.example.data.model.ContentType
import com.example.data.model.Post
import com.example.localization.LocalMeldinStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

object ImageCompressionHelper {
    suspend fun encodeUriToDataUri(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val inputStream = context.contentResolver.openInputStream(uri) ?: return@withContext null
            val original = inputStream.use { BitmapFactory.decodeStream(it) } ?: return@withContext null
            val maxDim = 720
            val ratio = minOf(
                maxDim.toFloat() / original.width.coerceAtLeast(1),
                maxDim.toFloat() / original.height.coerceAtLeast(1),
                1f
            )
            val targetW = (original.width * ratio).toInt().coerceAtLeast(1)
            val targetH = (original.height * ratio).toInt().coerceAtLeast(1)
            val scaled = if (ratio < 1f) {
                Bitmap.createScaledBitmap(original, targetW, targetH, true)
            } else {
                original
            }
            val out = ByteArrayOutputStream()
            var quality = 78
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            while (out.size() > 210_000 && quality > 35) {
                out.reset()
                quality -= 12
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            }
            if (scaled !== original) scaled.recycle()
            original.recycle()
            val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            "data:image/jpeg;base64,$b64"
        } catch (_: Exception) {
            null
        }
    }
}

@Composable
fun MeldinImage(
    url: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    fallbackType: ContentType = ContentType.IMAGE
) {
    val context = LocalContext.current
    if (url.startsWith("data:image")) {
        val bitmap = remember(url) {
            try {
                val base64Part = url.substringAfter("base64,", "")
                if (base64Part.isNotEmpty()) {
                    val bytes = Base64.decode(base64Part, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                } else null
            } catch (_: Exception) {
                null
            }
        }
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = modifier
            )
        } else {
            MeldinMediaPlaceholder(fallbackType = fallbackType, modifier = modifier)
        }
    } else if (url.isNotBlank()) {
        val modelData: Any = remember(url) {
            if (url.startsWith("content://") || url.startsWith("file://")) Uri.parse(url) else url
        }
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(context)
                .data(modelData)
                .crossfade(true)
                .build(),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier,
            loading = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            error = {
                MeldinMediaPlaceholder(fallbackType = fallbackType, modifier = modifier)
            }
        )
    } else {
        MeldinMediaPlaceholder(fallbackType = fallbackType, modifier = modifier)
    }
}

@Composable
fun MeldinMediaPlaceholder(
    fallbackType: ContentType,
    modifier: Modifier = Modifier
) {
    val gradientColors = when (fallbackType) {
        ContentType.LONG_VIDEO -> listOf(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.surfaceContainerHigh
        )
        ContentType.SHORT_VIDEO -> listOf(
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.primaryContainer
        )
        ContentType.IMAGE -> listOf(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.surfaceContainerHigh
        )
        ContentType.ARTICLE -> listOf(
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
        )
    }
    val icon = when (fallbackType) {
        ContentType.LONG_VIDEO -> Icons.Filled.PlayCircle
        ContentType.SHORT_VIDEO -> Icons.Filled.SmartDisplay
        ContentType.IMAGE -> Icons.Filled.Image
        ContentType.ARTICLE -> Icons.AutoMirrored.Filled.Article
    }

    Box(
        modifier = modifier.background(Brush.linearGradient(gradientColors)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
            modifier = Modifier.size(44.dp)
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
fun MeldinVideoPlayer(
    mediaUrl: String,
    thumbnailUrl: String,
    modifier: Modifier = Modifier,
    autoPlay: Boolean = false
) {
    val context = LocalContext.current
    val strings = LocalMeldinStrings.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val resolvedUrl = remember(mediaUrl) { MediaUploadHelper.resolvePlayableVideoUrl(mediaUrl) }
    val isLocalUri = remember(resolvedUrl) { MediaUploadHelper.isLocalOnlyUri(resolvedUrl) }

    var shouldLoadPlayer by remember(resolvedUrl, autoPlay) { mutableStateOf(autoPlay) }
    var reloadNonce by remember(resolvedUrl) { mutableIntStateOf(0) }
    var isBuffering by remember(resolvedUrl, reloadNonce) { mutableStateOf(autoPlay) }
    var errorDetail by remember(resolvedUrl, reloadNonce) { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier.background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        if (resolvedUrl.isBlank()) {
            if (thumbnailUrl.isNotBlank()) {
                MeldinImage(
                    url = thumbnailUrl,
                    contentDescription = strings.videoPlaybackUnavailable,
                    modifier = Modifier.fillMaxSize(),
                    fallbackType = ContentType.LONG_VIDEO
                )
            } else {
                MeldinMediaPlaceholder(
                    fallbackType = ContentType.LONG_VIDEO,
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else if (!shouldLoadPlayer) {
            if (thumbnailUrl.isNotBlank()) {
                MeldinImage(
                    url = thumbnailUrl,
                    contentDescription = "Video thumbnail",
                    modifier = Modifier.fillMaxSize(),
                    fallbackType = ContentType.LONG_VIDEO
                )
            } else {
                MeldinMediaPlaceholder(
                    fallbackType = ContentType.LONG_VIDEO,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.28f))
                    .clickable {
                        errorDetail = null
                        isBuffering = true
                        shouldLoadPlayer = true
                    }
                    .testTag("video_play_overlay"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = 6.dp,
                    modifier = Modifier.size(68.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Play",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }
            }
        } else if (errorDetail != null) {
            if (thumbnailUrl.isNotBlank()) {
                MeldinImage(
                    url = thumbnailUrl,
                    contentDescription = strings.videoPlaybackUnavailable,
                    modifier = Modifier.fillMaxSize(),
                    fallbackType = ContentType.LONG_VIDEO
                )
            } else {
                MeldinMediaPlaceholder(
                    fallbackType = ContentType.LONG_VIDEO,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.68f))
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isLocalUri) {
                            "Local video is unavailable on this device or its permission expired."
                        } else {
                            strings.videoPlaybackUnavailable
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    errorDetail?.takeIf { it.isNotBlank() && !isLocalUri }?.let { detail ->
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f),
                            textAlign = TextAlign.Center,
                            maxLines = 2
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                errorDetail = null
                                isBuffering = true
                                reloadNonce++
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("video_retry_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.retry)
                        }
                        if (MediaUploadHelper.isRemoteMediaUrl(resolvedUrl)) {
                            Button(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(resolvedUrl))
                                        )
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White.copy(alpha = 0.22f),
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.openLink)
                            }
                        }
                    }
                }
            }
        } else {
            val exoPlayer = remember(context, resolvedUrl, reloadNonce) {
                val audioAttrs = AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build()
                ExoPlayer.Builder(context)
                    .setAudioAttributes(audioAttrs, true)
                    .setHandleAudioBecomingNoisy(true)
                    .build()
                    .apply {
                        repeatMode = Player.REPEAT_MODE_ONE
                        playWhenReady = true
                        setMediaItem(MediaItem.fromUri(Uri.parse(resolvedUrl)))
                        prepare()
                    }
            }

            DisposableEffect(exoPlayer, lifecycleOwner) {
                val listener = object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        isBuffering = playbackState == Player.STATE_BUFFERING ||
                            playbackState == Player.STATE_IDLE
                        if (playbackState == Player.STATE_READY) {
                            isBuffering = false
                            errorDetail = null
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        isBuffering = false
                        errorDetail = error.errorCodeName.replace("ERROR_CODE_", "").replace('_', ' ')
                    }
                }
                val lifecycleObserver = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_PAUSE,
                        Lifecycle.Event.ON_STOP -> exoPlayer.pause()
                        else -> Unit
                    }
                }
                exoPlayer.addListener(listener)
                lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
                    exoPlayer.removeListener(listener)
                    exoPlayer.release()
                }
            }

            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        useController = true
                        controllerAutoShow = true
                        controllerShowTimeoutMs = 3000
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                        player = exoPlayer
                    }
                },
                update = { view ->
                    if (view.player !== exoPlayer) {
                        view.player = exoPlayer
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            if (isBuffering) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp)
                )
            }
        }
    }
}

@Composable
fun ContentTypeBadge(type: ContentType, modifier: Modifier = Modifier) {
    val strings = LocalMeldinStrings.current
    val (label, bgColor, fgColor) = when (type) {
        ContentType.LONG_VIDEO -> Triple(
            strings.longVideos,
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.onPrimary
        )
        ContentType.SHORT_VIDEO -> Triple(
            strings.shortVideos,
            MaterialTheme.colorScheme.tertiary,
            MaterialTheme.colorScheme.onTertiary
        )
        ContentType.IMAGE -> Triple(
            strings.images,
            MaterialTheme.colorScheme.secondary,
            MaterialTheme.colorScheme.onSecondary
        )
        ContentType.ARTICLE -> Triple(
            strings.articles,
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = fgColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

fun formatDuration(seconds: Long): String {
    if (seconds <= 0L) return ""
    val mins = seconds / 60
    val secs = seconds % 60
    return "%d:%02d".format(mins, secs)
}

fun formatCount(count: Long): String {
    val safe = count.coerceAtLeast(0L)
    return when {
        safe >= 1_000_000L -> {
            val value = safe / 100_000L
            if (value % 10L == 0L) "${value / 10L}M" else "${value / 10L}.${value % 10L}M"
        }
        safe >= 1_000L -> {
            val value = safe / 100L
            if (value % 10L == 0L) "${value / 10L}K" else "${value / 10L}.${value % 10L}K"
        }
        else -> safe.toString()
    }
}

fun isMeldinAuthor(name: String, authorId: String = "", postAuthorId: String = ""): Boolean {
    if (postAuthorId.isNotBlank() && authorId == postAuthorId) return true
    return name.contains("meldin", ignoreCase = true) || name.contains("ميلدين")
}

@Composable
fun VerifiedBadgeIcon(
    contentDescription: String? = null,
    size: Dp = 16.dp,
    modifier: Modifier = Modifier
) {
    Icon(
        imageVector = Icons.Filled.Verified,
        contentDescription = contentDescription,
        tint = MaterialTheme.colorScheme.primary,
        modifier = modifier.size(size)
    )
}

fun sharePostContent(
    context: Context,
    post: Post,
    onShared: () -> Unit
) {
    val shareText = buildString {
        append(post.title)
        if (post.description.isNotBlank()) {
            append("\n")
            append(post.description)
        }
        if (post.mediaUrl.startsWith("http")) {
            append("\n")
            append(post.mediaUrl)
        }
        append("\n— Meldin")
    }.trim()
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, post.title)
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    val launched = runCatching {
        context.startActivity(Intent.createChooser(shareIntent, post.title))
    }.isSuccess
    if (launched) {
        onShared()
    }
}


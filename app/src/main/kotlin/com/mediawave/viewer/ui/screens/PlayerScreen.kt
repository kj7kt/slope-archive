package com.mediawave.viewer.ui.screens

import android.view.Surface
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mediawave.viewer.data.PlayerTrack
import com.mediawave.viewer.ui.CastOutputDevice
import com.mediawave.viewer.ui.MediaWaveUiState
import com.mediawave.viewer.ui.components.AssetImage
import com.mediawave.viewer.ui.components.LocalArchiveUserName
import com.mediawave.viewer.ui.components.formatArchiveUserNameText
import com.mediawave.viewer.ui.formatDurationSeconds
import com.mediawave.viewer.ui.theme.SlopeTheme
import java.util.Locale

/**
 * Call-style voice mode.
 * [ACTIVE_CALL] is used for archive voice message playback.
 * [INCOMING_CALL] is reserved for the upcoming Archive Playback ("当時の時刻に着信") feature.
 */
enum class VoiceCallMode {
    ACTIVE_CALL,
    INCOMING_CALL
}

private val CallBgTop = Color(0xFF142433)
private val CallBgMid = Color(0xFF0F1924)
private val CallBgBottom = Color(0xFF0D131A)
private val CallCardSurface = Color(0xFF15202C)
private val CallPillSurface = Color(0xFF1A2736)
private val CallBorder = Color(0xFF26384B)
private val CallTextPrimary = Color(0xFFF8FAFC)
private val CallTextSecondary = Color(0xFF94A3B8)
private val CallTextMuted = Color(0xFF64748B)
private val CallTeal = Color(0xFF2DD4BF)
private val CallHangupRed = Color(0xFFEF4444)
private val CallAnswerGreen = Color(0xFF22C55E)

@Composable
fun PlayerScreen(
    state: MediaWaveUiState,
    isExpanded: Boolean = false,
    callMode: VoiceCallMode = VoiceCallMode.ACTIVE_CALL,
    onAnswerIncomingCall: () -> Unit = {},
    onDeclineIncomingCall: () -> Unit = {},
    onTogglePlayPause: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onSeekSeconds: (Int) -> Unit = {},
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onToggleFavorite: () -> Unit,
    onCycleSpeed: () -> Unit,
    onToggleShuffle: () -> Unit = {},
    onToggleRepeat: () -> Unit,
    onToggleAbLoop: () -> Unit = {},
    onSetAbPointA: (Int) -> Unit = {},
    onSetAbPointB: (Int) -> Unit = {},
    onUpdateAbRange: (Int, Int) -> Unit = { _, _ -> },
    onClearAbLoop: () -> Unit = {},
    onCycleEq: () -> Unit = {},
    onToggleEqPanel: () -> Unit = {},
    onToggleEqEnabled: (Boolean) -> Unit = {},
    onSelectEqPreset: (String) -> Unit = {},
    onUpdateEqBand: (Int, Float) -> Unit = { _, _ -> },
    onOpenCastDialog: () -> Unit = {},
    onCloseCastDialog: () -> Unit = {},
    onSelectCastDevice: (CastOutputDevice) -> Unit = {},
    onOpenSystemCastSettings: () -> Unit = {},
    onRunTranscription: () -> Unit = {},
    onAddTranscriptPhrase: (Int, String) -> Unit = { _, _ -> },
    onDeleteTranscriptPhrase: (Int) -> Unit = {},
    onAttachVideoSurface: (Surface) -> Unit = {},
    onDetachVideoSurface: (Surface?) -> Unit = {},
    onOpenPlaylistDialog: () -> Unit = {},
    onClosePlaylistDialog: () -> Unit = {},
    onSelectTrackFromPlaylist: (String) -> Unit = {},
    onDownloadTrack: () -> Unit = {},
    onShareTrack: () -> Unit = {},
    onOpenLinkedRoom: (String) -> Unit,
    onOpenFullscreen: (String, String, String?, Int) -> Unit = { _, _, _, _ -> },
    onActionToast: (String) -> Unit = {},
    onCollapse: () -> Unit = {},
    onDismissPlayer: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = SlopeTheme.colors
    val track = state.currentTrack
    val opaqueCallBrush = remember {
        Brush.verticalGradient(listOf(CallBgTop, CallBgMid, CallBgBottom))
    }

    if (track == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(CallBgBottom)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {}
                )
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(CallPillSurface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Call,
                        contentDescription = null,
                        tint = CallTeal,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Text(
                    text = "再生中のボイスメッセージがありません",
                    style = MaterialTheme.typography.titleMedium,
                    color = CallTextPrimary
                )
            }
        }
        return
    }

    val totalSeconds = track.totalSeconds.coerceAtLeast(1)
    val progress = (state.currentPositionSeconds.toFloat() / totalSeconds).coerceIn(0f, 1f)
    val speedLabel = if (state.playerSpeed % 1f == 0f) {
        String.format(Locale.US, "%.1fx", state.playerSpeed)
    } else {
        String.format(Locale.US, "%.2gx", state.playerSpeed)
    }

    if (isExpanded) {
        // Tablet / Galaxy Z Fold Unfolded: Dark Isolating Scrim + Centered 100% Opaque 2-Column Call Card
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.64f))
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = onCollapse
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = 800.dp)
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(opaqueCallBrush)
                    .border(1.dp, CallBorder, RoundedCornerShape(28.dp))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = {}
                    )
                    .padding(24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                // Left Column: Caller Portrait Halo + Name + Live Call Status
                Column(
                    modifier = Modifier
                        .weight(0.45f)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    VoiceCallAvatarHalo(
                        track = track,
                        isAnimating = state.isPlayerPlaying || callMode == VoiceCallMode.INCOMING_CALL,
                        accentColor = if (callMode == VoiceCallMode.INCOMING_CALL) CallAnswerGreen else colors.accentPrimary,
                        avatarSize = 128.dp,
                        onSwipeNext = onSkipNext,
                        onSwipePrevious = onSkipPrevious
                    )

                    VoiceCallIdentityBlock(
                        track = track,
                        callMode = callMode,
                        isPlaying = state.isPlayerPlaying,
                        currentPositionSeconds = state.currentPositionSeconds,
                        accentColor = colors.accentPrimary
                    )
                }

                // Vertical Divider
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight(0.82f)
                        .background(CallBorder)
                )

                // Right Column: Utility Actions + Scrubber + Call Controls + Original Talk Link
                Column(
                    modifier = Modifier
                        .weight(0.55f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(CallPillSurface)
                                .border(1.dp, CallBorder, CircleShape)
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = track.linkedChat.timestamp.ifBlank { "ボイス着信" },
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = CallTextSecondary
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            IconButton(onClick = onDownloadTrack) {
                                Icon(
                                    imageVector = Icons.Filled.Download,
                                    contentDescription = "保存",
                                    tint = CallTextSecondary,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            IconButton(onClick = onShareTrack) {
                                Icon(
                                    imageVector = Icons.Filled.Share,
                                    contentDescription = "共有",
                                    tint = CallTextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(onClick = onCollapse) {
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                    contentDescription = "ミニバーに縮小",
                                    tint = CallTextPrimary,
                                    modifier = Modifier.size(25.dp)
                                )
                            }
                        }
                    }

                    if (callMode == VoiceCallMode.INCOMING_CALL) {
                        IncomingCallActionRow(
                            onAnswer = onAnswerIncomingCall,
                            onDecline = onDeclineIncomingCall
                        )
                    } else {
                        VoiceCallScrubber(
                            trackId = track.id,
                            currentPositionSeconds = state.currentPositionSeconds,
                            totalSeconds = totalSeconds,
                            progress = progress,
                            accentColor = colors.accentPrimary,
                            onSeekFraction = onSeekFraction
                        )

                        VoiceCallTransportRow(
                            speedLabel = speedLabel,
                            isPlaying = state.isPlayerPlaying,
                            isRepeatEnabled = state.isRepeatEnabled,
                            accentColor = colors.accentPrimary,
                            onAccentColor = colors.onPrimary,
                            onCycleSpeed = onCycleSpeed,
                            onSkipPrevious = onSkipPrevious,
                            onTogglePlayPause = onTogglePlayPause,
                            onSkipNext = onSkipNext,
                            onToggleRepeat = onToggleRepeat
                        )

                        VoiceCallSecondaryActionRow(
                            isFavorite = track.isFavorite,
                            favoriteColor = colors.accentFavorite,
                            onToggleFavorite = onToggleFavorite,
                            onHangUp = onDismissPlayer
                        )
                    }

                    VoiceCallLinkedTalkCard(
                        track = track,
                        accentColor = colors.accentPrimary,
                        onOpenLinkedRoom = onOpenLinkedRoom
                    )
                }
            }
        }
    } else {
        // Mobile Portrait / Fold Cover Screen: 100% Opaque Full-Screen Call UI
        var topBarDragDownPx by remember { mutableFloatStateOf(0f) }

        Column(
            modifier = modifier
                .fillMaxSize()
                .background(opaqueCallBrush)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {}
                )
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top Bar with Drag Handle
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(onCollapse) {
                        detectVerticalDragGestures(
                            onDragStart = { topBarDragDownPx = 0f },
                            onVerticalDrag = { change, dragAmount ->
                                if (dragAmount > 0f) {
                                    change.consume()
                                    topBarDragDownPx += dragAmount
                                    if (topBarDragDownPx > 42f) {
                                        topBarDragDownPx = 0f
                                        onCollapse()
                                    }
                                }
                            },
                            onDragEnd = { topBarDragDownPx = 0f },
                            onDragCancel = { topBarDragDownPx = 0f }
                        )
                    }
                    .padding(top = 8.dp, bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(CallBorder)
                        .clickable(onClick = onCollapse)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = onCollapse) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = "ミニバーに縮小",
                            tint = CallTextPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(CallPillSurface)
                            .border(1.dp, CallBorder, CircleShape)
                            .padding(horizontal = 14.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = if (callMode == VoiceCallMode.INCOMING_CALL) {
                                "着信中"
                            } else {
                                track.linkedChat.timestamp.ifBlank { "ボイス通話" }
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = CallTextSecondary
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onDownloadTrack) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = "保存",
                                tint = CallTextSecondary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        IconButton(onClick = onShareTrack) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = "共有",
                                tint = CallTextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Scroll-safe Vertical Call Body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(top = 12.dp, bottom = 16.dp)
                ) {
                    VoiceCallAvatarHalo(
                        track = track,
                        isAnimating = state.isPlayerPlaying || callMode == VoiceCallMode.INCOMING_CALL,
                        accentColor = if (callMode == VoiceCallMode.INCOMING_CALL) CallAnswerGreen else colors.accentPrimary,
                        avatarSize = 142.dp,
                        onSwipeNext = onSkipNext,
                        onSwipePrevious = onSkipPrevious
                    )

                    VoiceCallIdentityBlock(
                        track = track,
                        callMode = callMode,
                        isPlaying = state.isPlayerPlaying,
                        currentPositionSeconds = state.currentPositionSeconds,
                        accentColor = colors.accentPrimary
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    if (callMode == VoiceCallMode.INCOMING_CALL) {
                        IncomingCallActionRow(
                            onAnswer = onAnswerIncomingCall,
                            onDecline = onDeclineIncomingCall
                        )
                    } else {
                        VoiceCallScrubber(
                            trackId = track.id,
                            currentPositionSeconds = state.currentPositionSeconds,
                            totalSeconds = totalSeconds,
                            progress = progress,
                            accentColor = colors.accentPrimary,
                            onSeekFraction = onSeekFraction
                        )

                        VoiceCallTransportRow(
                            speedLabel = speedLabel,
                            isPlaying = state.isPlayerPlaying,
                            isRepeatEnabled = state.isRepeatEnabled,
                            accentColor = colors.accentPrimary,
                            onAccentColor = colors.onPrimary,
                            onCycleSpeed = onCycleSpeed,
                            onSkipPrevious = onSkipPrevious,
                            onTogglePlayPause = onTogglePlayPause,
                            onSkipNext = onSkipNext,
                            onToggleRepeat = onToggleRepeat
                        )

                        VoiceCallSecondaryActionRow(
                            isFavorite = track.isFavorite,
                            favoriteColor = colors.accentFavorite,
                            onToggleFavorite = onToggleFavorite,
                            onHangUp = onDismissPlayer
                        )
                    }

                    VoiceCallLinkedTalkCard(
                        track = track,
                        accentColor = colors.accentPrimary,
                        onOpenLinkedRoom = onOpenLinkedRoom
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceCallAvatarHalo(
    track: PlayerTrack,
    isAnimating: Boolean,
    accentColor: Color,
    avatarSize: Dp,
    onSwipeNext: () -> Unit,
    onSwipePrevious: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "call_ripple")
    val ring1Progress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring1"
    )
    val ring2Progress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, delayMillis = 720, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring2"
    )

    val portraitAsset = remember(track.linkedChat.avatarAsset, track.artworkAsset) {
        val candidate = track.linkedChat.avatarAsset.ifBlank { track.artworkAsset }
        val lower = candidate.lowercase(Locale.ROOT)
        val isUsableImage = candidate.isNotBlank() &&
            !candidate.startsWith("stitch/") &&
            !candidate.startsWith("audio#") &&
            !lower.endsWith(".mp3") &&
            !lower.endsWith(".m4a") &&
            !lower.endsWith(".wav") &&
            !lower.endsWith(".aac") &&
            !lower.endsWith(".ogg") &&
            !lower.endsWith(".mp4")
        if (isUsableImage) candidate else null
    }

    var horizontalDrag by remember(track.id) { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .size(avatarSize + 68.dp)
            .pointerInput(track.id) {
                detectHorizontalDragGestures(
                    onDragStart = { horizontalDrag = 0f },
                    onDragEnd = {
                        if (horizontalDrag < -45f) onSwipeNext()
                        else if (horizontalDrag > 45f) onSwipePrevious()
                        horizontalDrag = 0f
                    },
                    onDragCancel = { horizontalDrag = 0f },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        horizontalDrag += dragAmount
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        if (isAnimating) {
            Box(
                modifier = Modifier
                    .size(avatarSize)
                    .scale(1f + ring1Progress * 0.48f)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = (1f - ring1Progress) * 0.24f))
                    .border(
                        width = 1.5.dp,
                        color = accentColor.copy(alpha = (1f - ring1Progress) * 0.45f),
                        shape = CircleShape
                    )
            )
            Box(
                modifier = Modifier
                    .size(avatarSize)
                    .scale(1f + ring2Progress * 0.48f)
                    .clip(CircleShape)
                    .background(CallTeal.copy(alpha = (1f - ring2Progress) * 0.16f))
                    .border(
                        width = 1.dp,
                        color = CallTeal.copy(alpha = (1f - ring2Progress) * 0.35f),
                        shape = CircleShape
                    )
            )
        } else {
            Box(
                modifier = Modifier
                    .size(avatarSize + 18.dp)
                    .clip(CircleShape)
                    .border(1.dp, CallBorder, CircleShape)
            )
        }

        Box(
            modifier = Modifier
                .size(avatarSize)
                .clip(CircleShape)
                .background(CallPillSurface)
                .border(2.5.dp, if (isAnimating) accentColor.copy(alpha = 0.85f) else CallBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (portraitAsset != null) {
                AssetImage(
                    assetPath = portraitAsset,
                    contentDescription = track.artist,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    maxDim = 512
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = track.artist.take(2),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = CallTextPrimary
                    )
                    Icon(
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = null,
                        tint = CallTeal,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceCallIdentityBlock(
    track: PlayerTrack,
    callMode: VoiceCallMode,
    isPlaying: Boolean,
    currentPositionSeconds: Int,
    accentColor: Color
) {
    val dotPulseTransition = rememberInfiniteTransition(label = "status_dot")
    val dotAlpha by dotPulseTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(750, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot_alpha"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = track.artist.ifBlank { track.linkedChat.senderName },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = CallTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )

        val subtitle = buildList {
            if (track.artistRole.isNotBlank()) add(track.artistRole)
            val cleanTitle = track.title.trim()
            if (cleanTitle.isNotBlank() && cleanTitle != track.artist) add(cleanTitle)
        }.joinToString(" • ")

        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = CallTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }

        // Live Call Status Badge
        Row(
            modifier = Modifier
                .padding(top = 4.dp)
                .clip(CircleShape)
                .background(
                    when {
                        callMode == VoiceCallMode.INCOMING_CALL -> CallAnswerGreen.copy(alpha = 0.18f)
                        isPlaying -> CallTeal.copy(alpha = 0.16f)
                        else -> CallPillSurface
                    }
                )
                .border(
                    width = 1.dp,
                    color = when {
                        callMode == VoiceCallMode.INCOMING_CALL -> CallAnswerGreen.copy(alpha = 0.45f)
                        isPlaying -> CallTeal.copy(alpha = 0.4f)
                        else -> CallBorder
                    },
                    shape = CircleShape
                )
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            callMode == VoiceCallMode.INCOMING_CALL -> CallAnswerGreen.copy(alpha = dotAlpha)
                            isPlaying -> CallTeal.copy(alpha = dotAlpha)
                            else -> CallTextMuted
                        }
                    )
            )
            Text(
                text = when {
                    callMode == VoiceCallMode.INCOMING_CALL -> "ボイスメッセージ着信中..."
                    isPlaying -> "通話中  ${formatDurationSeconds(currentPositionSeconds)}"
                    else -> "一時停止中  ${formatDurationSeconds(currentPositionSeconds)}"
                },
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                fontWeight = FontWeight.SemiBold,
                color = when {
                    callMode == VoiceCallMode.INCOMING_CALL -> Color(0xFF86EFAC)
                    isPlaying -> CallTeal
                    else -> CallTextSecondary
                }
            )
        }
    }
}

@Composable
private fun VoiceCallScrubber(
    trackId: String,
    currentPositionSeconds: Int,
    totalSeconds: Int,
    progress: Float,
    accentColor: Color,
    onSeekFraction: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .pointerInput(trackId, totalSeconds) {
                    detectTapGestures { offset ->
                        onSeekFraction((offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                    }
                }
                .pointerInput(trackId, totalSeconds) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        onSeekFraction((change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            val trackWidth = maxWidth
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF243447))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(accentColor)
                )
            }
            val thumbOffset = (trackWidth - 15.dp) * progress
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(15.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(2.5.dp, accentColor, CircleShape)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatDurationSeconds(currentPositionSeconds),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = CallTextSecondary
            )
            Text(
                text = formatDurationSeconds(totalSeconds),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = CallTextSecondary
            )
        }
    }
}

@Composable
private fun VoiceCallTransportRow(
    speedLabel: String,
    isPlaying: Boolean,
    isRepeatEnabled: Boolean,
    accentColor: Color,
    onAccentColor: Color,
    onCycleSpeed: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onToggleRepeat: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(CallPillSurface)
                .border(1.dp, CallBorder, CircleShape)
                .clickable(onClick = onCycleSpeed)
                .pointerHoverIcon(PointerIcon.Hand)
                .padding(horizontal = 13.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = speedLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = CallTextPrimary
            )
        }

        IconButton(onClick = onSkipPrevious) {
            Icon(
                imageVector = Icons.Filled.SkipPrevious,
                contentDescription = "前のボイス",
                tint = CallTextPrimary,
                modifier = Modifier.size(30.dp)
            )
        }

        Surface(
            onClick = onTogglePlayPause,
            shape = CircleShape,
            color = accentColor,
            shadowElevation = 8.dp,
            modifier = Modifier
                .size(66.dp)
                .pointerHoverIcon(PointerIcon.Hand)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (isPlaying) "一時停止" else "再生",
                    tint = onAccentColor,
                    modifier = Modifier.size(34.dp)
                )
            }
        }

        IconButton(onClick = onSkipNext) {
            Icon(
                imageVector = Icons.Filled.SkipNext,
                contentDescription = "次のボイス",
                tint = CallTextPrimary,
                modifier = Modifier.size(30.dp)
            )
        }

        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(if (isRepeatEnabled) accentColor.copy(alpha = 0.24f) else CallPillSurface)
                .border(
                    width = 1.dp,
                    color = if (isRepeatEnabled) accentColor.copy(alpha = 0.6f) else CallBorder,
                    shape = CircleShape
                )
                .clickable(onClick = onToggleRepeat)
                .pointerHoverIcon(PointerIcon.Hand),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Repeat,
                contentDescription = "リピート",
                tint = if (isRepeatEnabled) accentColor else CallTextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun VoiceCallSecondaryActionRow(
    isFavorite: Boolean,
    favoriteColor: Color,
    onToggleFavorite: () -> Unit,
    onHangUp: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(CircleShape)
                .background(if (isFavorite) favoriteColor.copy(alpha = 0.18f) else CallPillSurface)
                .border(
                    width = 1.dp,
                    color = if (isFavorite) favoriteColor.copy(alpha = 0.5f) else CallBorder,
                    shape = CircleShape
                )
                .clickable(onClick = onToggleFavorite)
                .pointerHoverIcon(PointerIcon.Hand)
                .padding(vertical = 11.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = "お気に入り",
                tint = if (isFavorite) favoriteColor else CallTextSecondary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (isFavorite) "お気に入り済み" else "お気に入り",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = if (isFavorite) Color(0xFFFDA4AF) else CallTextSecondary
            )
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .clip(CircleShape)
                .background(CallHangupRed.copy(alpha = 0.18f))
                .border(1.dp, CallHangupRed.copy(alpha = 0.45f), CircleShape)
                .clickable(onClick = onHangUp)
                .pointerHoverIcon(PointerIcon.Hand)
                .padding(vertical = 11.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.CallEnd,
                contentDescription = "通話を終了",
                tint = Color(0xFFFCA5A5),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "通話を終了",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFFCA5A5)
            )
        }
    }
}

@Composable
private fun IncomingCallActionRow(
    onAnswer: () -> Unit,
    onDecline: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = onDecline,
                shape = CircleShape,
                color = CallHangupRed,
                shadowElevation = 8.dp,
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.CallEnd,
                        contentDescription = "拒否",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Text(
                text = "あとで聴く",
                style = MaterialTheme.typography.labelMedium,
                color = CallTextSecondary
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = onAnswer,
                shape = CircleShape,
                color = CallAnswerGreen,
                shadowElevation = 8.dp,
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Call,
                        contentDescription = "応答",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Text(
                text = "応答する",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF86EFAC)
            )
        }
    }
}

@Composable
private fun VoiceCallLinkedTalkCard(
    track: PlayerTrack,
    accentColor: Color,
    onOpenLinkedRoom: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CallCardSurface)
            .border(1.dp, CallBorder, RoundedCornerShape(16.dp))
            .clickable { onOpenLinkedRoom(track.linkedChat.roomId) }
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "元のトーク",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = accentColor
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "トークを見る",
                    style = MaterialTheme.typography.labelMedium,
                    color = accentColor
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (track.linkedChat.avatarAsset.isNotBlank() && !track.linkedChat.avatarAsset.startsWith("stitch/")) {
                AssetImage(
                    assetPath = track.linkedChat.avatarAsset,
                    contentDescription = track.linkedChat.senderName,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop,
                    maxDim = 120
                )
            }
            Text(
                text = formatArchiveUserNameText(
                    track.linkedChat.excerpt.ifBlank { "${track.artist} からのボイスメッセージ" },
                    LocalArchiveUserName.current
                ),
                style = MaterialTheme.typography.bodySmall,
                color = CallTextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

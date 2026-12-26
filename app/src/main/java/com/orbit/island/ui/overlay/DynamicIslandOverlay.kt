package com.orbit.island.ui.overlay

import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbit.island.core.IslandStateManager
import com.orbit.island.core.IslandUiSnapshot
import com.orbit.island.model.BorderGlowMode
import com.orbit.island.model.GestureAction
import com.orbit.island.model.HapticStyle
import com.orbit.island.model.IslandEvent
import com.orbit.island.model.IslandSettings
import com.orbit.island.model.IslandVisualMode
import com.orbit.island.model.RingerKind
import com.orbit.island.model.WaveformStyle
import com.orbit.island.service.IslandNotificationListener
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun DynamicIslandOverlay(
    snapshot: IslandUiSnapshot,
    settings: IslandSettings,
    isPreview: Boolean = false
) {
    val context = LocalContext.current
    val mode = snapshot.mode
    val primary = snapshot.primaryEvent
    val secondary = snapshot.secondaryEvent

    if (mode == IslandVisualMode.HIDDEN && !isPreview) return

    val accentColor = remember(primary, settings.dynamicAccentFromMedia, settings.customAccentHex) {
        if (settings.dynamicAccentFromMedia && primary?.accentColor != null) {
            Color(primary.accentColor!!)
        } else {
            Color(settings.customAccentHex)
        }
    }

    val springSpec = spring<Dp>(
        dampingRatio = settings.springDampingRatio.coerceIn(0.35f, 1.0f),
        stiffness = settings.springStiffness.coerceIn(120f, 1000f)
    )

    val targetWidth: Dp = when (mode) {
        IslandVisualMode.HIDDEN -> 108.dp
        IslandVisualMode.CAMERA_RING -> (settings.cutoutGapDp + 10f).dp
        IslandVisualMode.COMPACT, IslandVisualMode.SPLIT -> settings.compactWidthDp.dp
        IslandVisualMode.EXPANDED -> settings.expandedWidthDp.dp
    }

    val targetHeight: Dp = when (mode) {
        IslandVisualMode.HIDDEN -> settings.compactHeightDp.dp
        IslandVisualMode.CAMERA_RING -> (settings.cutoutGapDp + 4f).dp
        IslandVisualMode.COMPACT, IslandVisualMode.SPLIT -> settings.compactHeightDp.dp
        IslandVisualMode.EXPANDED -> expandedHeightFor(primary, snapshot.replyInputOpen)
    }

    val targetRadius: Dp = when (mode) {
        IslandVisualMode.EXPANDED -> settings.expandedCornerRadiusDp.dp
        IslandVisualMode.CAMERA_RING -> 99.dp
        else -> settings.compactCornerRadiusDp.dp
    }

    val animWidth by animateDpAsState(targetWidth, animationSpec = springSpec, label = "islandW")
    val animHeight by animateDpAsState(targetHeight, animationSpec = springSpec, label = "islandH")
    val animRadius by animateDpAsState(targetRadius, animationSpec = springSpec, label = "islandR")

    val bgColor = (if (settings.usePureAmoledBlack) Color.Black else Color(0xFF0E121C))
        .copy(alpha = settings.backgroundAlpha.coerceIn(0.75f, 1.0f))

    val shape = RoundedCornerShape(animRadius)
    val glowBrush = rememberIslandBorderBrush(settings, accentColor, mode)

    var swipeDragX by remember { mutableFloatStateOf(0f) }
    var swipeDragY by remember { mutableFloatStateOf(0f) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
    ) {
        // Main morphing Dynamic Island pill / card
        Box(
            modifier = Modifier
                .width(animWidth)
                .height(animHeight)
                .then(
                    if (mode == IslandVisualMode.EXPANDED) {
                        Modifier.shadow(
                            elevation = 20.dp,
                            shape = shape,
                            ambientColor = accentColor.copy(alpha = 0.45f),
                            spotColor = accentColor.copy(alpha = 0.55f)
                        )
                    } else Modifier
                )
                .clip(shape)
                .background(bgColor)
                .then(
                    if (settings.borderGlowMode != BorderGlowMode.NONE) {
                        Modifier.border(
                            width = settings.borderWidthDp.dp,
                            brush = glowBrush,
                            shape = shape
                        )
                    } else Modifier
                )
                .pointerInput(primary, mode, settings) {
                    detectTapGestures(
                        onTap = {
                            performHaptic(context, settings)
                            handleGesture(context, settings.singleTapAction, primary, mode)
                        },
                        onDoubleTap = {
                            performHaptic(context, settings)
                            handleGesture(context, settings.doubleTapAction, primary, mode)
                        },
                        onLongPress = {
                            performHaptic(context, settings)
                            handleGesture(context, settings.longPressAction, primary, mode)
                        }
                    )
                }
                .pointerInput(mode, settings.swipeHorizontalAction) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (kotlin.math.abs(swipeDragX) > 48f) {
                                performHaptic(context, settings)
                                handleGesture(context, settings.swipeHorizontalAction, primary, mode)
                            }
                            swipeDragX = 0f
                        },
                        onHorizontalDrag = { _, dragAmount -> swipeDragX += dragAmount }
                    )
                }
                .pointerInput(mode, settings.swipeUpAction) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (swipeDragY < -36f && mode == IslandVisualMode.EXPANDED) {
                                performHaptic(context, settings)
                                handleGesture(context, settings.swipeUpAction, primary, mode)
                            }
                            swipeDragY = 0f
                        },
                        onVerticalDrag = { _, dragAmount -> swipeDragY += dragAmount }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            // Optional soft ambient radial glow inside expanded card
            if (mode == IslandVisualMode.EXPANDED && settings.showAlbumArtGlow) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    accentColor.copy(alpha = 0.20f),
                                    Color.Transparent
                                ),
                                radius = 520f
                            )
                        )
                )
            }

            AnimatedContent(
                targetState = Triple(mode, primary?.id, primary?.type),
                transitionSpec = {
                    (fadeIn(tween(settings.contentFadeMs)) + scaleIn(initialScale = 0.90f, animationSpec = tween(settings.contentFadeMs)))
                        .togetherWith(
                            fadeOut(tween(settings.contentFadeMs / 2)) + scaleOut(targetScale = 0.92f)
                        ) using SizeTransform(clip = false)
                },
                label = "islandContent"
            ) { (curMode, _, _) ->
                when {
                    curMode == IslandVisualMode.CAMERA_RING -> {
                        // Subtle breathing lens ring
                        Box(modifier = Modifier.fillMaxSize())
                    }
                    curMode == IslandVisualMode.HIDDEN || primary == null -> {
                        // Idle preview dot
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(accentColor.copy(alpha = 0.85f))
                            )
                            Spacer(Modifier.width(settings.cutoutGapDp.dp))
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF22D3EE).copy(alpha = 0.7f))
                            )
                        }
                    }
                    curMode == IslandVisualMode.EXPANDED -> {
                        ExpandedContent(
                            context = context,
                            event = primary,
                            settings = settings,
                            accent = accentColor,
                            replyInputOpen = snapshot.replyInputOpen
                        )
                    }
                    else -> {
                        CompactContent(
                            event = primary,
                            settings = settings,
                            accent = accentColor
                        )
                    }
                }
            }
        }

        // Detached secondary floating bubble in SPLIT mode (Dual Live Activity!)
        if (mode == IslandVisualMode.SPLIT && secondary != null && settings.dualBubbleEnabled) {
            Spacer(Modifier.width(settings.splitBubbleGapDp.dp))
            val bubbleSize = settings.compactHeightDp.dp
            Box(
                modifier = Modifier
                    .size(bubbleSize)
                    .clip(CircleShape)
                    .background(bgColor)
                    .border(
                        width = settings.borderWidthDp.dp,
                        color = (secondary.accentColor?.let { Color(it) } ?: accentColor).copy(alpha = 0.55f),
                        shape = CircleShape
                    )
                    .clickable {
                        performHaptic(context, settings)
                        IslandStateManager.swapPrimaryAndSecondary()
                    },
                contentAlignment = Alignment.Center
            ) {
                SecondaryBubbleGlyph(secondary, settings)
            }
        }
    }
}

private fun expandedHeightFor(event: IslandEvent?, replyOpen: Boolean): Dp = when (event) {
    is IslandEvent.Media -> 166.dp
    is IslandEvent.Call -> if (event.isIncoming) 132.dp else 112.dp
    is IslandEvent.Timer -> 112.dp
    is IslandEvent.Ringer -> 80.dp
    is IslandEvent.Charging -> 90.dp
    is IslandEvent.NotificationItem -> when {
        replyOpen -> 182.dp
        event.actions.isNotEmpty() || event.supportsInlineReply -> 148.dp
        else -> 118.dp
    }
    null -> 90.dp
}

@Composable
private fun rememberIslandBorderBrush(
    settings: IslandSettings,
    accent: Color,
    mode: IslandVisualMode
): Brush {
    val speed = (3200f / settings.glowPulseSpeed.coerceIn(0.4f, 2.5f)).toInt()
    val alpha = settings.borderOpacity.coerceIn(0f, 1f)
    return when (settings.borderGlowMode) {
        BorderGlowMode.NONE -> SolidColor(Color.Transparent)
        BorderGlowMode.SUBTLE_GLASS -> Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.32f * alpha),
                Color.White.copy(alpha = 0.08f * alpha),
                accent.copy(alpha = 0.25f * alpha)
            )
        )
        BorderGlowMode.ACCENT_HALO -> Brush.linearGradient(
            listOf(
                accent.copy(alpha = 0.85f * alpha),
                accent.copy(alpha = 0.30f * alpha),
                Color.White.copy(alpha = 0.35f * alpha)
            )
        )
        BorderGlowMode.LIQUID_AURORA -> {
            val inf = rememberInfiniteTransition(label = "aurora")
            val angle by inf.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(tween(speed, easing = LinearEasing)),
                label = "angle"
            )
            val rad = angle * (PI / 180.0)
            val dx = (cos(rad) * 200f).toFloat()
            val dy = (sin(rad) * 100f).toFloat()
            Brush.linearGradient(
                colors = listOf(
                    accent.copy(alpha = alpha),
                    Color(0xFF22D3EE).copy(alpha = 0.85f * alpha),
                    Color(0xFFA855F7).copy(alpha = 0.85f * alpha),
                    Color.White.copy(alpha = if (mode == IslandVisualMode.EXPANDED) 0.55f * alpha else 0.3f * alpha)
                ),
                start = Offset(100f - dx, 40f - dy),
                end = Offset(100f + dx, 40f + dy)
            )
        }
        BorderGlowMode.BREATHING_PULSE -> {
            val inf = rememberInfiniteTransition(label = "pulse")
            val pulse by inf.animateFloat(
                initialValue = 0.25f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(
                    tween((speed * 0.55f).toInt(), easing = LinearEasing),
                    RepeatMode.Reverse
                ),
                label = "pulseA"
            )
            SolidColor(accent.copy(alpha = pulse * alpha))
        }
    }
}

@Composable
private fun CompactContent(
    event: IslandEvent,
    settings: IslandSettings,
    accent: Color
) {
    val iconSize = (18f * settings.iconScale).dp
    val fontSize = (11.5f * settings.textScale).sp

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Left flank of S23 punch-hole
        Box(contentAlignment = Alignment.CenterStart) {
            when (event) {
                is IslandEvent.Media -> {
                    BitmapOrIcon(
                        bitmap = event.albumArt,
                        fallbackIcon = Icons.Rounded.MusicNote,
                        tint = accent,
                        size = iconSize,
                        round = true
                    )
                }
                is IslandEvent.Call -> {
                    Icon(
                        Icons.Rounded.Call,
                        contentDescription = null,
                        tint = Color(0xFF22C55E),
                        modifier = Modifier.size(iconSize)
                    )
                }
                is IslandEvent.Timer -> {
                    Icon(
                        Icons.Rounded.Timer,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(iconSize)
                    )
                }
                is IslandEvent.Ringer -> {
                    val (ic, col) = ringerVisual(event.mode)
                    Icon(ic, contentDescription = null, tint = col, modifier = Modifier.size(iconSize))
                }
                is IslandEvent.NotificationItem -> {
                    BitmapOrIcon(
                        bitmap = event.largeIcon ?: event.appIcon,
                        fallbackIcon = Icons.Rounded.Notifications,
                        tint = accent,
                        size = iconSize,
                        round = true
                    )
                }
                is IslandEvent.Charging -> {
                    Icon(
                        Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = Color(0xFF22C55E),
                        modifier = Modifier.size(iconSize)
                    )
                }
            }
        }

        // Safe empty gap aligned over Galaxy S23 camera punch-hole
        Spacer(modifier = Modifier.width(settings.cutoutGapDp.dp))

        // Right flank of punch-hole
        Box(contentAlignment = Alignment.CenterEnd) {
            when (event) {
                is IslandEvent.Media -> {
                    LiveWaveform(
                        isActive = event.isPlaying,
                        color = accent,
                        style = settings.waveformStyle,
                        speed = settings.glowPulseSpeed
                    )
                }
                is IslandEvent.Call -> {
                    LiveDurationText(
                        startEpochMs = event.startedAtMs,
                        color = Color(0xFF22C55E),
                        fontSize = fontSize
                    )
                }
                is IslandEvent.Timer -> {
                    LiveTimerText(
                        timer = event,
                        color = if (event.isRinging) Color(0xFFEF4444) else accent,
                        fontSize = fontSize
                    )
                }
                is IslandEvent.Ringer -> {
                    val (_, col) = ringerVisual(event.mode)
                    val label = when (event.mode) {
                        RingerKind.SILENT -> if (settings.languageCode == "ar") "صامت" else "Silent"
                        RingerKind.VIBRATE -> if (settings.languageCode == "ar") "اهتزاز" else "Vibe"
                        RingerKind.NORMAL -> if (settings.languageCode == "ar") "عام" else "Ring"
                    }
                    Text(
                        text = label,
                        color = col,
                        fontSize = fontSize,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
                is IslandEvent.NotificationItem -> {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                }
                is IslandEvent.Charging -> {
                    Text(
                        text = "${event.percent}%",
                        color = Color(0xFF22C55E),
                        fontSize = fontSize,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun SecondaryBubbleGlyph(event: IslandEvent, settings: IslandSettings) {
    val accent = Color(event.accentColor ?: settings.customAccentHex.toInt())
    val sz = (16f * settings.iconScale).dp
    when (event) {
        is IslandEvent.Media -> LiveWaveform(event.isPlaying, accent, WaveformStyle.MINIMAL_RING, settings.glowPulseSpeed)
        is IslandEvent.Timer -> Icon(Icons.Rounded.Timer, null, tint = accent, modifier = Modifier.size(sz))
        is IslandEvent.Call -> Icon(Icons.Rounded.Call, null, tint = Color(0xFF22C55E), modifier = Modifier.size(sz))
        is IslandEvent.NotificationItem -> BitmapOrIcon(event.appIcon, Icons.Rounded.Notifications, accent, sz, true)
        is IslandEvent.Charging -> Icon(Icons.Rounded.Bolt, null, tint = Color(0xFF22C55E), modifier = Modifier.size(sz))
        is IslandEvent.Ringer -> Icon(ringerVisual(event.mode).first, null, tint = ringerVisual(event.mode).second, modifier = Modifier.size(sz))
    }
}

@Composable
private fun ExpandedContent(
    context: Context,
    event: IslandEvent,
    settings: IslandSettings,
    accent: Color,
    replyInputOpen: Boolean
) {
    when (event) {
        is IslandEvent.Media -> ExpandedMediaCard(context, event, settings, accent)
        is IslandEvent.Call -> ExpandedCallCard(context, event, settings)
        is IslandEvent.Timer -> ExpandedTimerCard(context, event, settings, accent)
        is IslandEvent.Ringer -> ExpandedRingerCard(event, settings)
        is IslandEvent.Charging -> ExpandedChargingCard(event, settings)
        is IslandEvent.NotificationItem -> ExpandedNotificationCard(context, event, settings, accent, replyInputOpen)
    }
}

@Composable
private fun ExpandedMediaCard(
    context: Context,
    event: IslandEvent.Media,
    settings: IslandSettings,
    accent: Color
) {
    var posMs by remember(event.id, event.positionMs) { mutableLongStateOf(event.positionMs) }
    var isDragging by remember { mutableStateOf(false) }

    LaunchedEffect(event.isPlaying, event.positionMs, event.isSimulated) {
        posMs = event.positionMs
        while (event.isPlaying) {
            delay(500)
            if (!isDragging) {
                val live = if (!event.isSimulated) {
                    IslandNotificationListener.instance?.getMediaPositionMs() ?: (posMs + 500)
                } else (posMs + 500)
                posMs = if (event.durationMs > 0) live.coerceAtMost(event.durationMs) else live
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.25f))
                    .clickable { sendPending(context, event.contentIntent) },
                contentAlignment = Alignment.Center
            ) {
                BitmapOrIcon(
                    bitmap = event.albumArt,
                    fallbackIcon = Icons.Rounded.MusicNote,
                    tint = accent,
                    size = 48.dp,
                    round = false
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = event.title,
                    color = Color.White,
                    fontSize = (14.5f * settings.textScale).sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = event.artist,
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = (12f * settings.textScale).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            LiveWaveform(
                isActive = event.isPlaying,
                color = accent,
                style = settings.waveformStyle,
                speed = settings.glowPulseSpeed,
                large = true
            )
        }

        // Scrubbable progress bar
        Column {
            val fraction = if (event.durationMs > 0) (posMs.toFloat() / event.durationMs).coerceIn(0f, 1f) else 0.35f
            Slider(
                value = fraction,
                onValueChange = { f ->
                    isDragging = true
                    if (event.durationMs > 0) posMs = (f * event.durationMs).toLong()
                },
                onValueChangeFinished = {
                    isDragging = false
                    if (!event.isSimulated) {
                        IslandNotificationListener.instance?.seekTo(posMs)
                    }
                },
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = accent,
                    inactiveTrackColor = Color.White.copy(alpha = 0.18f)
                ),
                modifier = Modifier.height(20.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(formatTime(posMs), color = Color.White.copy(alpha = 0.55f), fontSize = 10.sp)
                Text(
                    if (event.durationMs > 0) formatTime(event.durationMs) else "--:--",
                    color = Color.White.copy(alpha = 0.55f),
                    fontSize = 10.sp
                )
            }
        }

        // Transport controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    performHaptic(context, settings)
                    if (!event.isSimulated) IslandNotificationListener.instance?.skipPrevious()
                },
                modifier = Modifier.size(38.dp)
            ) {
                Icon(Icons.Rounded.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.width(18.dp))
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable {
                        performHaptic(context, settings)
                        if (event.isSimulated) IslandStateManager.toggleSimulatedMediaPlayback()
                        else IslandNotificationListener.instance?.toggleMediaPlayPause()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (event.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.Black,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(Modifier.width(18.dp))
            IconButton(
                onClick = {
                    performHaptic(context, settings)
                    if (!event.isSimulated) IslandNotificationListener.instance?.skipNext()
                },
                modifier = Modifier.size(38.dp)
            ) {
                Icon(Icons.Rounded.SkipNext, null, tint = Color.White, modifier = Modifier.size(26.dp))
            }
        }
    }
}

@Composable
private fun ExpandedCallCard(
    context: Context,
    event: IslandEvent.Call,
    settings: IslandSettings
) {
    val isAr = settings.languageCode == "ar"
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { sendPending(context, event.contentIntent) },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(Color(if (event.isVoip) 0xFF25D366 else 0xFF22C55E).copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
            ) {
                BitmapOrIcon(
                    bitmap = event.avatar,
                    fallbackIcon = Icons.Rounded.Call,
                    tint = Color(0xFF22C55E),
                    size = 46.dp,
                    round = true
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = event.appLabel,
                    color = Color(if (event.isVoip) 0xFF4ADE80 else 0xFF86EFAC),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = event.callerName,
                    color = Color.White,
                    fontSize = (15f * settings.textScale).sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!event.isIncoming) {
                    LiveDurationText(event.startedAtMs, Color.White.copy(alpha = 0.7f), 11.5.sp)
                } else {
                    Text(
                        text = event.subtitle,
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 11.5.sp,
                        maxLines = 1
                    )
                }
            }
            if (event.isIncoming) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Decline
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFEF4444))
                            .clickable {
                                performHaptic(context, settings)
                                sendPending(context, event.declineIntent)
                                IslandStateManager.removeEvent(event.id)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.CallEnd, null, tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                    // Answer
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF22C55E))
                            .clickable {
                                performHaptic(context, settings)
                                if (event.isSimulated) {
                                    IslandStateManager.postOrUpdateEvent(
                                        event.copy(
                                            isIncoming = false,
                                            startedAtMs = System.currentTimeMillis(),
                                            subtitle = if (isAr) "مكالمة جارية" else "On call"
                                        )
                                    )
                                } else {
                                    sendPending(context, event.answerIntent ?: event.contentIntent)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Call, null, tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (event.muteIntent != null || event.isSimulated) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable {
                                    performHaptic(context, settings)
                                    sendPending(context, event.muteIntent)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.MicOff, null, tint = Color.White, modifier = Modifier.size(19.dp))
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFEF4444))
                            .clickable {
                                performHaptic(context, settings)
                                sendPending(context, event.declineIntent)
                                IslandStateManager.removeEvent(event.id)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.CallEnd, null, tint = Color.White, modifier = Modifier.size(19.dp))
                    }
                }
            }
        }
        if (event.isIncoming) {
            Text(
                text = if (isAr) "اضغط على الاسم لفتح المكالمة • اسحب للأعلى للتصغير" else "Tap name to open • Swipe up to collapse",
                color = Color.White.copy(alpha = 0.45f),
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun ExpandedTimerCard(
    context: Context,
    event: IslandEvent.Timer,
    settings: IslandSettings,
    accent: Color
) {
    val activeColor = if (event.isRinging) Color(0xFFEF4444) else accent
    var progress by remember { mutableFloatStateOf(0.65f) }

    LaunchedEffect(event.baseTimeMs, event.isPaused) {
        while (!event.isPaused && event.isCountDown && event.totalDurationMs > 0) {
            val rem = (event.baseTimeMs - System.currentTimeMillis()).coerceAtLeast(0L)
            progress = (rem.toFloat() / event.totalDurationMs).coerceIn(0f, 1f)
            delay(250)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .clickable { sendPending(context, event.contentIntent) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Circular countdown ring
        Box(modifier = Modifier.size(54.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                drawArc(
                    color = Color.White.copy(alpha = 0.14f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = stroke
                )
                drawArc(
                    color = activeColor,
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    style = stroke
                )
            }
            Icon(Icons.Rounded.Timer, null, tint = activeColor, modifier = Modifier.size(22.dp))
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = event.label,
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            LiveTimerText(
                timer = event,
                color = activeColor,
                fontSize = (24f * settings.textScale).sp,
                bold = true
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(activeColor.copy(alpha = 0.22f))
                    .clickable {
                        performHaptic(context, settings)
                        if (event.isSimulated) IslandStateManager.toggleSimulatedTimerPause()
                        else sendPending(context, event.pauseResumeIntent)
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (event.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    null,
                    tint = activeColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable {
                        performHaptic(context, settings)
                        sendPending(context, event.stopIntent)
                        IslandStateManager.removeEvent(event.id)
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Close, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun ExpandedRingerCard(event: IslandEvent.Ringer, settings: IslandSettings) {
    val (icon, color) = ringerVisual(event.mode)
    val isAr = settings.languageCode == "ar"
    val title = when (event.mode) {
        RingerKind.SILENT -> if (isAr) "الوضع الصامت" else "Silent Mode"
        RingerKind.VIBRATE -> if (isAr) "وضع الاهتزاز" else "Vibrate Mode"
        RingerKind.NORMAL -> if (isAr) "الوضع العام (رنين)" else "Ring Mode"
    }
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = color, modifier = Modifier.size(24.dp))
        }
        Text(
            text = title,
            color = color,
            fontSize = (16f * settings.textScale).sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ExpandedChargingCard(event: IslandEvent.Charging, settings: IslandSettings) {
    val isAr = settings.languageCode == "ar"
    val col = if (event.isCharging) Color(0xFF22C55E) else Color(0xFF94A3B8)
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(col.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.BatteryChargingFull, null, tint = col, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = when {
                        event.isFastCharging -> if (isAr) "شحن فائق السرعة" else "Fast Charging"
                        event.isCharging -> if (isAr) "جاري الشحن" else "Charging"
                        else -> if (isAr) "تم فصل الشاحن" else "Unplugged"
                    },
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (isAr) "حالة البطارية الحالية" else "Current battery level",
                    color = Color.White.copy(alpha = 0.55f),
                    fontSize = 11.sp
                )
            }
        }
        Text(
            text = "${event.percent}%",
            color = col,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ExpandedNotificationCard(
    context: Context,
    event: IslandEvent.NotificationItem,
    settings: IslandSettings,
    accent: Color,
    replyInputOpen: Boolean
) {
    val isAr = settings.languageCode == "ar"
    var replyText by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    sendPending(context, event.contentIntent)
                    IslandStateManager.collapse()
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            BitmapOrIcon(
                bitmap = event.largeIcon ?: event.appIcon,
                fallbackIcon = Icons.Rounded.Notifications,
                tint = accent,
                size = 42.dp,
                round = true
            )
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = event.appLabel,
                    color = accent,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = event.title,
                    color = Color.White,
                    fontSize = (13.5f * settings.textScale).sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (event.text.isNotBlank()) {
                    Text(
                        text = event.text,
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = (12f * settings.textScale).sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = {
                    performHaptic(context, settings)
                    IslandNotificationListener.instance?.dismissNotification(event.notificationKey)
                    IslandStateManager.removeEvent(event.id)
                },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(Icons.Rounded.Close, null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
            }
        }

        if (replyInputOpen && settings.showInlineReply) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.12f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = replyText,
                    onValueChange = { replyText = it },
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                    cursorBrush = SolidColor(accent),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        if (replyText.isEmpty()) {
                            Text(
                                if (isAr) "اكتب ردك هنا..." else "Type a reply...",
                                color = Color.White.copy(alpha = 0.45f),
                                fontSize = 12.5.sp
                            )
                        }
                        inner()
                    }
                )
                IconButton(
                    onClick = {
                        if (replyText.isNotBlank()) {
                            performHaptic(context, settings)
                            event.replyAction?.let { act ->
                                IslandNotificationListener.instance?.sendInlineReply(act, replyText.trim())
                            }
                            replyText = ""
                            IslandStateManager.setReplyInputOpen(false)
                            IslandStateManager.removeEvent(event.id)
                        }
                    },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(Icons.Rounded.Send, null, tint = accent, modifier = Modifier.size(18.dp))
                }
            }
        } else if (settings.showNotificationActions && (event.actions.isNotEmpty() || event.supportsInlineReply)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (event.supportsInlineReply && settings.showInlineReply) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(accent.copy(alpha = 0.22f))
                            .clickable {
                                performHaptic(context, settings)
                                IslandStateManager.setReplyInputOpen(true)
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            if (isAr) "رد سريع" else "Reply",
                            color = accent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                event.actions.take(2).forEach { act ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable {
                                performHaptic(context, settings)
                                sendPending(context, act.intent)
                                IslandStateManager.removeEvent(event.id)
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            act.title,
                            color = Color.White,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveWaveform(
    isActive: Boolean,
    color: Color,
    style: WaveformStyle,
    speed: Float,
    large: Boolean = false
) {
    val barCount = if (style == WaveformStyle.MIRROR_WAVE) 5 else 4
    val heightScale = if (large) 26f else 14f
    val period = (700f / speed.coerceIn(0.4f, 2.5f)).toInt()
    val inf = rememberInfiniteTransition(label = "wave")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(period, easing = LinearEasing)),
        label = "wavePhase"
    )

    if (style == WaveformStyle.MINIMAL_RING) {
        val r = if (large) 22.dp else 14.dp
        Canvas(modifier = Modifier.size(r)) {
            val scale = if (isActive) (0.72f + 0.25f * sin(phase)) else 0.6f
            drawCircle(
                color = color.copy(alpha = 0.3f),
                radius = size.minDimension / 2f
            )
            drawCircle(
                color = color,
                radius = (size.minDimension / 2f) * scale
            )
        }
        return
    }

    val widthDp = if (large) 30.dp else 19.dp
    val heightDp = if (large) 28.dp else 16.dp
    Canvas(modifier = Modifier.size(widthDp, heightDp)) {
        val gap = size.width / (barCount * 2f)
        val barW = gap * 1.15f
        for (i in 0 until barCount) {
            val wave = if (isActive) (0.35f + 0.65f * ((sin(phase + i * 1.35f) + 1f) / 2f)) else 0.24f
            val h = (heightScale * wave * (size.height / (if (large) 26f else 14f))).coerceIn(barW, size.height)
            val x = i * (barW + gap * 0.85f) + barW / 2f
            if (style == WaveformStyle.DOT_EQUALIZER) {
                drawCircle(
                    color = color,
                    radius = (barW * 0.7f),
                    center = Offset(x, size.height - h / 2f)
                )
            } else {
                val top = (size.height - h) / 2f
                drawLine(
                    color = color,
                    start = Offset(x, top),
                    end = Offset(x, top + h),
                    strokeWidth = barW,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
private fun LiveDurationText(
    startEpochMs: Long,
    color: Color,
    fontSize: androidx.compose.ui.unit.TextUnit
) {
    var elapsed by remember(startEpochMs) { mutableLongStateOf(0L) }
    LaunchedEffect(startEpochMs) {
        while (true) {
            elapsed = (System.currentTimeMillis() - startEpochMs).coerceAtLeast(0L)
            delay(1000)
        }
    }
    Text(
        text = formatTime(elapsed),
        color = color,
        fontSize = fontSize,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1
    )
}

@Composable
private fun LiveTimerText(
    timer: IslandEvent.Timer,
    color: Color,
    fontSize: androidx.compose.ui.unit.TextUnit,
    bold: Boolean = false
) {
    var displayMs by remember(timer.baseTimeMs, timer.isPaused, timer.isCountDown) { mutableLongStateOf(0L) }
    LaunchedEffect(timer.baseTimeMs, timer.isPaused, timer.isCountDown) {
        while (true) {
            val now = System.currentTimeMillis()
            displayMs = if (timer.isCountDown) {
                (timer.baseTimeMs - now).coerceAtLeast(0L)
            } else {
                (now - timer.baseTimeMs).coerceAtLeast(0L)
            }
            if (timer.isPaused) break
            delay(500)
        }
    }
    Text(
        text = if (timer.isRinging) "00:00" else formatTime(displayMs),
        color = color,
        fontSize = fontSize,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
        maxLines = 1
    )
}

@Composable
private fun BitmapOrIcon(
    bitmap: Bitmap?,
    fallbackIcon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    size: Dp,
    round: Boolean
) {
    val shape = if (round) CircleShape else RoundedCornerShape(10.dp)
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(shape)
        )
    } else {
        Icon(
            imageVector = fallbackIcon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(if (size > 30.dp) size * 0.56f else size)
        )
    }
}

private fun ringerVisual(mode: RingerKind): Pair<androidx.compose.ui.graphics.vector.ImageVector, Color> {
    return when (mode) {
        RingerKind.SILENT -> Icons.Rounded.NotificationsOff to Color(0xFFEF4444)
        RingerKind.VIBRATE -> Icons.Rounded.Vibration to Color(0xFFF59E0B)
        RingerKind.NORMAL -> Icons.Rounded.NotificationsActive to Color(0xFF10B981)
    }
}

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s)
    else String.format("%02d:%02d", m, s)
}

private fun sendPending(context: Context, intent: PendingIntent?) {
    if (intent == null) return
    runCatching { intent.send() }
}

private fun handleGesture(
    context: Context,
    action: GestureAction,
    event: IslandEvent?,
    mode: IslandVisualMode
) {
    when (action) {
        GestureAction.EXPAND_OR_OPEN -> {
            if (mode == IslandVisualMode.EXPANDED) {
                openEventApp(context, event)
            } else {
                IslandStateManager.expand()
            }
        }
        GestureAction.EXPAND_ONLY -> IslandStateManager.toggleExpanded()
        GestureAction.OPEN_APP -> openEventApp(context, event)
        GestureAction.DISMISS -> IslandStateManager.dismissCurrent()
        GestureAction.COLLAPSE -> IslandStateManager.collapse()
        GestureAction.CYCLE_OR_DISMISS -> {
            if (IslandStateManager.snapshot.value.allEvents.size > 1) {
                IslandStateManager.cyclePrimary()
            } else {
                IslandStateManager.dismissCurrent()
            }
        }
        GestureAction.TOGGLE_PLAY_OR_DISMISS -> {
            if (event is IslandEvent.Media) {
                if (event.isSimulated) IslandStateManager.toggleSimulatedMediaPlayback()
                else IslandNotificationListener.instance?.toggleMediaPlayPause()
            } else {
                IslandStateManager.dismissCurrent()
            }
        }
        GestureAction.NONE -> Unit
    }
}

private fun openEventApp(context: Context, event: IslandEvent?) {
    val pending = when (event) {
        is IslandEvent.Media -> event.contentIntent
        is IslandEvent.Call -> event.contentIntent
        is IslandEvent.Timer -> event.contentIntent
        is IslandEvent.NotificationItem -> event.contentIntent
        else -> null
    }
    if (pending != null) {
        sendPending(context, pending)
        IslandStateManager.collapse()
        return
    }
    val pkg = event?.packageName ?: return
    val launch = context.packageManager.getLaunchIntentForPackage(pkg) ?: return
    launch.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(launch) }
    IslandStateManager.collapse()
}

private fun performHaptic(context: Context, settings: IslandSettings) {
    if (!settings.hapticEnabled || settings.hapticStyle == HapticStyle.OFF) return
    runCatching {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        val (ms, amp) = when (settings.hapticStyle) {
            HapticStyle.SOFT -> 10L to 65
            HapticStyle.CRISP -> 14L to 145
            HapticStyle.HEAVY -> 22L to 220
            HapticStyle.OFF -> return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(ms, amp))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(ms)
        }
    }
}

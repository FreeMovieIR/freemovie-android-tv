package ir.freemovie.tv.ui.mobile

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.media.AudioManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.tv.material3.Text
import ir.freemovie.tv.core.designsystem.components.PersianFormatters
import ir.freemovie.tv.core.designsystem.theme.FmColors
import kotlinx.coroutines.delay

private fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

/**
 * Automatically locks mobile player to sensor-landscape with immersive sticky system bars,
 * restoring the previous orientation and bars on exit.
 */
@Composable
fun MobilePlayerOrientationEffect() {
    val context = LocalContext.current
    DisposableEffect(context) {
        val activity = context.findActivity()
        val previousOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        if (activity != null) {
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        controller?.apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            if (activity != null) {
                activity.requestedOrientation = previousOrientation
            }
        }
    }
}

private enum class GestureHudKind { BRIGHTNESS, VOLUME, SEEK }

/**
 * Touch gesture surface for mobile video playback:
 * - Single tap: toggle controls overlay
 * - Double tap left/right third: seek -10s / +10s
 * - Vertical drag on left half: screen brightness
 * - Vertical drag on right half: media volume
 */
@Composable
fun MobilePlayerGestureLayer(
    onToggleControls: () -> Unit,
    onSeekByMs: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val maxVolume = remember(audioManager) {
        audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    }

    var hudKind by remember { mutableStateOf<GestureHudKind?>(null) }
    var hudFraction by remember { mutableFloatStateOf(0.5f) }
    var hudText by remember { mutableStateOf("") }
    var hudEventToken by remember { mutableLongStateOf(0L) }

    LaunchedEffect(hudEventToken) {
        if (hudEventToken > 0L) {
            delay(900L)
            hudKind = null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onToggleControls() },
                    onDoubleTap = { offset ->
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        when {
                            offset.x < width * 0.35f -> {
                                onSeekByMs(-10_000L)
                                hudKind = GestureHudKind.SEEK
                                hudText = "−۱۰ ثانیه"
                                hudEventToken++
                            }
                            offset.x > width * 0.65f -> {
                                onSeekByMs(10_000L)
                                hudKind = GestureHudKind.SEEK
                                hudText = "+۱۰ ثانیه"
                                hudEventToken++
                            }
                            else -> onToggleControls()
                        }
                    },
                )
            }
            .pointerInput(Unit) {
                var isLeftSide = true
                var startBrightness = 0.5f
                var startVolume = 0f
                var accumulatedDelta = 0f
                detectVerticalDragGestures(
                    onDragStart = { startOffset ->
                        isLeftSide = startOffset.x < size.width / 2f
                        accumulatedDelta = 0f
                        val currentBrightness = activity?.window?.attributes?.screenBrightness ?: -1f
                        startBrightness = if (currentBrightness in 0f..1f) currentBrightness else 0.5f
                        startVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        val height = size.height.toFloat().coerceAtLeast(1f)
                        accumulatedDelta += (-dragAmount / (height * 0.7f))
                        if (isLeftSide) {
                            val next = (startBrightness + accumulatedDelta).coerceIn(0.05f, 1f)
                            activity?.window?.let { win ->
                                val params = win.attributes
                                params.screenBrightness = next
                                win.attributes = params
                            }
                            hudKind = GestureHudKind.BRIGHTNESS
                            hudFraction = next
                            hudText = "روشنایی ${PersianFormatters.toPersianDigits((next * 100).toInt().toString())}٪"
                            hudEventToken++
                        } else {
                            val nextFraction = (startVolume + accumulatedDelta).coerceIn(0f, 1f)
                            val targetVol = (nextFraction * maxVolume).toInt().coerceIn(0, maxVolume)
                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                            hudKind = GestureHudKind.VOLUME
                            hudFraction = nextFraction
                            hudText = "صدا ${PersianFormatters.toPersianDigits((nextFraction * 100).toInt().toString())}٪"
                            hudEventToken++
                        }
                    },
                )
            },
    ) {
        AnimatedVisibility(
            visible = hudKind != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xD9020617))
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = hudText,
                    color = FmColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (hudKind == GestureHudKind.BRIGHTNESS || hudKind == GestureHudKind.VOLUME) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .width(120.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0x66FFFFFF)),
                    ) {
                        Box(
                            modifier = Modifier
                                .width((120f * hudFraction.coerceIn(0f, 1f)).dp)
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(FmColors.Accent),
                        )
                    }
                }
            }
        }
    }
}

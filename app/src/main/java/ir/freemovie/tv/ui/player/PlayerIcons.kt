package ir.freemovie.tv.ui.player

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun BufferingSpinner(
    color: Color,
    trackColor: Color = Color(0x33FFFFFF),
    size: Dp = 24.dp,
    strokeWidth: Dp = 3.dp,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "fmBuffering")
    val startAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "fmBufferingAngle",
    )
    Canvas(modifier = modifier.size(size)) {
        val strokePx = strokeWidth.toPx()
        val inset = strokePx / 2f
        val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
        drawArc(
            color = trackColor,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = strokePx),
        )
        drawArc(
            color = color,
            startAngle = startAngle,
            sweepAngle = 95f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
        )
    }
}

@Composable
fun PlayIcon(color: Color, size: Dp = 22.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.28f, h * 0.16f)
            lineTo(w * 0.84f, h * 0.50f)
            lineTo(w * 0.28f, h * 0.84f)
            close()
        }
        drawPath(path = path, color = color)
    }
}

@Composable
fun PauseIcon(color: Color, size: Dp = 22.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val barW = w * 0.22f
        val barH = h * 0.66f
        val top = h * 0.17f
        val radius = CornerRadius(w * 0.06f, w * 0.06f)
        drawRoundRect(color = color, topLeft = Offset(w * 0.22f, top), size = Size(barW, barH), cornerRadius = radius)
        drawRoundRect(color = color, topLeft = Offset(w * 0.56f, top), size = Size(barW, barH), cornerRadius = radius)
    }
}

@Composable
fun SeekBackIcon(color: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val p1 = Path().apply {
            moveTo(w * 0.48f, h * 0.22f)
            lineTo(w * 0.14f, h * 0.50f)
            lineTo(w * 0.48f, h * 0.78f)
            close()
        }
        val p2 = Path().apply {
            moveTo(w * 0.86f, h * 0.22f)
            lineTo(w * 0.52f, h * 0.50f)
            lineTo(w * 0.86f, h * 0.78f)
            close()
        }
        drawPath(p1, color = color)
        drawPath(p2, color = color)
    }
}

@Composable
fun SeekForwardIcon(color: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val p1 = Path().apply {
            moveTo(w * 0.14f, h * 0.22f)
            lineTo(w * 0.48f, h * 0.50f)
            lineTo(w * 0.14f, h * 0.78f)
            close()
        }
        val p2 = Path().apply {
            moveTo(w * 0.52f, h * 0.22f)
            lineTo(w * 0.86f, h * 0.50f)
            lineTo(w * 0.52f, h * 0.78f)
            close()
        }
        drawPath(p1, color = color)
        drawPath(p2, color = color)
    }
}

@Composable
fun SubtitlesIcon(color: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.09f
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.10f, h * 0.20f),
            size = Size(w * 0.80f, h * 0.60f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
            style = Stroke(width = stroke),
        )
        drawLine(color, Offset(w * 0.24f, h * 0.50f), Offset(w * 0.52f, h * 0.50f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.62f, h * 0.50f), Offset(w * 0.76f, h * 0.50f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.24f, h * 0.65f), Offset(w * 0.38f, h * 0.65f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.48f, h * 0.65f), Offset(w * 0.76f, h * 0.65f), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

@Composable
fun AudioTrackIcon(color: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.10f
        drawLine(color, Offset(w * 0.20f, h * 0.42f), Offset(w * 0.20f, h * 0.58f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.40f, h * 0.24f), Offset(w * 0.40f, h * 0.76f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.60f, h * 0.34f), Offset(w * 0.60f, h * 0.66f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.80f, h * 0.20f), Offset(w * 0.80f, h * 0.80f), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

@Composable
fun SpeedIcon(color: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.09f
        drawArc(
            color = color,
            startAngle = 140f,
            sweepAngle = 260f,
            useCenter = false,
            topLeft = Offset(w * 0.14f, h * 0.18f),
            size = Size(w * 0.72f, h * 0.72f),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        drawLine(
            color = color,
            start = Offset(w * 0.50f, h * 0.56f),
            end = Offset(w * 0.70f, h * 0.36f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawCircle(color = color, radius = w * 0.07f, center = Offset(w * 0.50f, h * 0.56f))
    }
}

@Composable
fun AspectRatioIcon(color: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.09f
        val d = w * 0.22f
        // Top-left corner
        val tl = Path().apply {
            moveTo(w * 0.14f, h * 0.18f + d)
            lineTo(w * 0.14f, h * 0.18f)
            lineTo(w * 0.14f + d, h * 0.18f)
        }
        // Top-right corner
        val tr = Path().apply {
            moveTo(w * 0.86f - d, h * 0.18f)
            lineTo(w * 0.86f, h * 0.18f)
            lineTo(w * 0.86f, h * 0.18f + d)
        }
        // Bottom-left corner
        val bl = Path().apply {
            moveTo(w * 0.14f, h * 0.82f - d)
            lineTo(w * 0.14f, h * 0.82f)
            lineTo(w * 0.14f + d, h * 0.82f)
        }
        // Bottom-right corner
        val br = Path().apply {
            moveTo(w * 0.86f - d, h * 0.82f)
            lineTo(w * 0.86f, h * 0.82f)
            lineTo(w * 0.86f, h * 0.82f - d)
        }
        val style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(tl, color, style = style)
        drawPath(tr, color, style = style)
        drawPath(bl, color, style = style)
        drawPath(br, color, style = style)
    }
}

@Composable
fun ExternalPlayerIcon(color: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.09f
        val boxPath = Path().apply {
            moveTo(w * 0.56f, h * 0.20f)
            lineTo(w * 0.22f, h * 0.20f)
            lineTo(w * 0.22f, h * 0.80f)
            lineTo(w * 0.80f, h * 0.80f)
            lineTo(w * 0.80f, h * 0.46f)
        }
        drawPath(boxPath, color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(color, Offset(w * 0.48f, h * 0.52f), Offset(w * 0.84f, h * 0.16f), strokeWidth = stroke, cap = StrokeCap.Round)
        val arrow = Path().apply {
            moveTo(w * 0.62f, h * 0.16f)
            lineTo(w * 0.84f, h * 0.16f)
            lineTo(w * 0.84f, h * 0.38f)
        }
        drawPath(arrow, color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun BackArrowRtlIcon(color: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.10f
        drawLine(color, Offset(w * 0.22f, h * 0.50f), Offset(w * 0.78f, h * 0.50f), strokeWidth = stroke, cap = StrokeCap.Round)
        val head = Path().apply {
            moveTo(w * 0.54f, h * 0.24f)
            lineTo(w * 0.80f, h * 0.50f)
            lineTo(w * 0.54f, h * 0.76f)
        }
        drawPath(head, color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun ReplayIcon(color: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.10f
        drawArc(
            color = color,
            startAngle = -55f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = Offset(w * 0.18f, h * 0.18f),
            size = Size(w * 0.64f, h * 0.64f),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        val arrow = Path().apply {
            moveTo(w * 0.52f, h * 0.10f)
            lineTo(w * 0.76f, h * 0.22f)
            lineTo(w * 0.56f, h * 0.36f)
        }
        drawPath(arrow, color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun CheckIcon(color: Color, size: Dp = 18.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.12f
        val path = Path().apply {
            moveTo(w * 0.18f, h * 0.52f)
            lineTo(w * 0.42f, h * 0.76f)
            lineTo(w * 0.82f, h * 0.26f)
        }
        drawPath(path, color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun EpisodesIcon(color: Color, size: Dp = 18.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.10f
        drawLine(color, Offset(w * 0.18f, h * 0.28f), Offset(w * 0.82f, h * 0.28f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.18f, h * 0.50f), Offset(w * 0.82f, h * 0.50f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.18f, h * 0.72f), Offset(w * 0.62f, h * 0.72f), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

@Composable
fun NextEpisodeIcon(color: Color, size: Dp = 18.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val triangle = Path().apply {
            moveTo(w * 0.18f, h * 0.20f)
            lineTo(w * 0.64f, h * 0.50f)
            lineTo(w * 0.18f, h * 0.80f)
            close()
        }
        drawPath(triangle, color = color)
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.70f, h * 0.20f),
            size = Size(w * 0.12f, h * 0.60f),
            cornerRadius = CornerRadius(w * 0.05f, w * 0.05f),
        )
    }
}

@Composable
fun SleepMoonIcon(color: Color, size: Dp = 18.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.10f
        val path = Path().apply {
            moveTo(w * 0.62f, h * 0.18f)
            cubicTo(w * 0.34f, h * 0.22f, w * 0.18f, h * 0.44f, w * 0.22f, h * 0.68f)
            cubicTo(w * 0.27f, h * 0.84f, w * 0.46f, h * 0.90f, w * 0.68f, h * 0.82f)
            cubicTo(w * 0.50f, h * 0.78f, w * 0.40f, h * 0.62f, w * 0.44f, h * 0.42f)
            cubicTo(w * 0.46f, h * 0.32f, w * 0.52f, h * 0.24f, w * 0.62f, h * 0.18f)
            close()
        }
        drawPath(path, color = color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun InfoIcon(color: Color, size: Dp = 18.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.09f
        drawCircle(color = color, radius = w * 0.38f, center = Offset(w * 0.50f, h * 0.50f), style = Stroke(width = stroke))
        drawCircle(color = color, radius = w * 0.055f, center = Offset(w * 0.50f, h * 0.33f))
        drawLine(color, Offset(w * 0.50f, h * 0.46f), Offset(w * 0.50f, h * 0.70f), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

@Composable
fun QualityIcon(color: Color, size: Dp = 18.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.09f
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.10f, h * 0.22f),
            size = Size(w * 0.80f, h * 0.56f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
            style = Stroke(width = stroke),
        )
        drawLine(color, Offset(w * 0.28f, h * 0.36f), Offset(w * 0.28f, h * 0.64f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.44f, h * 0.36f), Offset(w * 0.44f, h * 0.64f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.28f, h * 0.50f), Offset(w * 0.44f, h * 0.50f), strokeWidth = stroke, cap = StrokeCap.Round)
        val d = Path().apply {
            moveTo(w * 0.56f, h * 0.36f)
            lineTo(w * 0.66f, h * 0.36f)
            cubicTo(w * 0.78f, h * 0.36f, w * 0.78f, h * 0.64f, w * 0.66f, h * 0.64f)
            lineTo(w * 0.56f, h * 0.64f)
            close()
        }
        drawPath(d, color = color, style = Stroke(width = stroke, join = StrokeJoin.Round))
    }
}

@Composable
fun BookmarkIcon(color: Color, size: Dp = 18.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.09f
        val path = Path().apply {
            moveTo(w * 0.26f, h * 0.16f)
            lineTo(w * 0.74f, h * 0.16f)
            lineTo(w * 0.74f, h * 0.84f)
            lineTo(w * 0.50f, h * 0.66f)
            lineTo(w * 0.26f, h * 0.84f)
            close()
        }
        drawPath(path, color = color, style = Stroke(width = stroke, join = StrokeJoin.Round))
    }
}

@Composable
fun TrashIcon(color: Color, size: Dp = 16.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.09f
        drawLine(color, Offset(w * 0.20f, h * 0.28f), Offset(w * 0.80f, h * 0.28f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.38f, h * 0.18f), Offset(w * 0.62f, h * 0.18f), strokeWidth = stroke, cap = StrokeCap.Round)
        val body = Path().apply {
            moveTo(w * 0.28f, h * 0.30f)
            lineTo(w * 0.32f, h * 0.82f)
            lineTo(w * 0.68f, h * 0.82f)
            lineTo(w * 0.72f, h * 0.30f)
        }
        drawPath(body, color = color, style = Stroke(width = stroke, join = StrokeJoin.Round))
    }
}

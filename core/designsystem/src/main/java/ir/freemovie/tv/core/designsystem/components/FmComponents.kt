package ir.freemovie.tv.core.designsystem.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import ir.freemovie.tv.core.designsystem.theme.FmColors
import ir.freemovie.tv.core.designsystem.theme.LocalCompactLayout

object FmSpacing {
    val SafeHorizontal: Dp = 48.dp
    val SafeVertical: Dp = 28.dp
    val MobileHorizontal: Dp = 16.dp
    val MobileVertical: Dp = 14.dp
    val CardRadius: Dp = 14.dp
    val FocusBorderWidth: Dp = 2.5.dp

    @Composable
    fun horizontalSafe(): Dp = if (LocalCompactLayout.current) MobileHorizontal else SafeHorizontal

    @Composable
    fun verticalSafe(): Dp = if (LocalCompactLayout.current) MobileVertical else SafeVertical
}

/**
 * Shared focusable TV surface matching FreeMovie's slate/amber identity:
 * - 1.05x scale on focus over 150ms
 * - 2.5dp #F59E0B focus border
 * - Hairline border at rest
 */
@Composable
fun FmFocusableCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = FmColors.Surface,
    content: @Composable BoxScope.(isFocused: Boolean) -> Unit,
) {
    val isCompact = LocalCompactLayout.current
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (!isCompact && isFocused) 1.05f else 1.0f,
        animationSpec = tween(durationMillis = 150),
        label = "fmCardScale",
    )
    val shape = RoundedCornerShape(FmSpacing.CardRadius)
    val borderColor = if (isFocused) FmColors.Accent else FmColors.Hairline
    val borderWidth = if (isFocused) FmSpacing.FocusBorderWidth else 1.dp

    Box(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .background(containerColor)
            .border(BorderStroke(borderWidth, borderColor), shape)
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = if (isCompact) ripple(color = FmColors.Accent) else null,
                onClick = onClick,
            ),
    ) {
        content(isFocused)
    }
}

@Composable
fun FmQualityBadge(
    quality: String,
    modifier: Modifier = Modifier,
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier
                .widthIn(min = 58.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(FmColors.Accent)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = quality,
                style = MaterialTheme.typography.labelMedium,
                color = FmColors.OnAccent,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun FmActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
) {
    val isCompact = LocalCompactLayout.current
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (!isCompact && isFocused) 1.05f else 1.0f,
        animationSpec = tween(durationMillis = 150),
        label = "fmButtonScale",
    )
    val bg = when {
        primary && isFocused -> FmColors.Accent2
        primary -> FmColors.Accent
        isFocused -> FmColors.Surface
        else -> FmColors.Surface.copy(alpha = 0.85f)
    }
    val fg = if (primary) FmColors.OnAccent else FmColors.TextPrimary
    val borderColor = if (isFocused) FmColors.Accent else FmColors.Border
    val shape = RoundedCornerShape(10.dp)

    Box(
        modifier = modifier
            .scale(scale)
            .heightIn(min = if (isCompact) 42.dp else 0.dp)
            .clip(shape)
            .background(bg)
            .border(if (isFocused) FmSpacing.FocusBorderWidth else 1.dp, borderColor, shape)
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = if (isCompact) ripple(color = if (primary) FmColors.OnAccent else FmColors.Accent) else null,
                onClick = onClick,
            )
            .padding(
                horizontal = if (isCompact) 14.dp else 20.dp,
                vertical = if (isCompact) 8.dp else 10.dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = if (isCompact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun FmLoadingView(
    message: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = FmColors.Accent)
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = FmColors.TextMuted,
            )
        }
    }
}

@Composable
fun FmMessageState(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    isError: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = FmSpacing.SafeHorizontal),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = if (isError) FmColors.Error else FmColors.TextPrimary,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = FmColors.TextMuted,
                )
            }
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                Spacer(modifier = Modifier.height(6.dp))
                FmActionButton(label = actionLabel, onClick = onAction, primary = true)
            }
        }
    }
}

@Composable
fun FmOfflineBanner(
    text: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(FmColors.Surface)
            .border(1.dp, FmColors.Accent.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = FmColors.Accent2,
        )
    }
}

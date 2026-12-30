package ir.freemovie.tv.ui.player.interactive

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import ir.freemovie.tv.R
import ir.freemovie.tv.core.designsystem.theme.FmColors
import ir.freemovie.tv.core.designsystem.theme.VazirmatnFontFamily

/**
 * Native Compose overlay for interactive branching films (Black Mirror: Bandersnatch).
 * Works with both Android TV D-pad remote focus and mobile touch input.
 */
@Composable
fun InteractiveChoiceOverlay(
    moment: BandersnatchMoment?,
    progressFraction: Float,
    choiceLanguage: ChoiceLanguage,
    phoneDigits: String,
    onSelectChoice: (BandersnatchChoice) -> Unit,
    onPhoneDigit: (Int) -> Unit,
    onPhoneBackspace: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = moment != null,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier.fillMaxWidth(),
    ) {
        val active = moment ?: return@AnimatedVisibility
        val firstChoiceFocus = remember(active.momentKey) { FocusRequester() }

        LaunchedEffect(active.momentKey) {
            runCatching { firstChoiceFocus.requestFocus() }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xD90A0A0C),
                            Color(0xF20A0A0C),
                        ),
                    ),
                )
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Depleting countdown bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0x33FFFFFF)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressFraction.coerceIn(0f, 1f))
                        .height(4.dp)
                        .align(Alignment.Center)
                        .background(FmColors.Accent),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (!active.caption.isNullOrBlank()) {
                Text(
                    text = active.caption,
                    color = Color(0xFFD4D4D8),
                    fontFamily = VazirmatnFontFamily,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            if (active.isPhoneKeypad) {
                PhoneKeypadRow(
                    digits = phoneDigits,
                    firstDigitFocus = firstChoiceFocus,
                    onDigit = onPhoneDigit,
                    onBackspace = onPhoneBackspace,
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    active.choices.forEachIndexed { index, choice ->
                        val isDefault = index == active.defaultChoiceIndex
                        val focusMod = if (index == 0) {
                            Modifier.focusRequester(firstChoiceFocus)
                        } else {
                            Modifier
                        }
                        InteractiveChoiceButton(
                            label = choice.label(choiceLanguage),
                            isDefault = isDefault,
                            onClick = { onSelectChoice(choice) },
                            modifier = focusMod.weight(1f, fill = false),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InteractiveChoiceButton(
    label: String,
    isDefault: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val bg = if (focused) FmColors.Accent else Color(0xE61C1C22)
    val ink = if (focused) Color(0xFF0A0A0C) else Color(0xFFF4F4F5)
    val borderColor = when {
        focused -> FmColors.Accent2
        isDefault -> FmColors.Accent.copy(alpha = 0.7f)
        else -> Color(0x40FFFFFF)
    }

    Box(
        modifier = modifier
            .height(58.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(BorderStroke(if (focused) 2.dp else 1.dp, borderColor), RoundedCornerShape(8.dp))
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = ink,
            fontFamily = VazirmatnFontFamily,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PhoneKeypadRow(
    digits: String,
    firstDigitFocus: FocusRequester,
    onDigit: (Int) -> Unit,
    onBackspace: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(5) { idx ->
                val ch = digits.getOrNull(idx)?.toString() ?: "-"
                Box(
                    modifier = Modifier
                        .size(width = 44.dp, height = 50.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xE60A0A0C))
                        .border(1.dp, Color(0x66F59E0B), RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = ch,
                        color = FmColors.Accent2,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (d in 0..9) {
                var focused by remember { mutableStateOf(false) }
                Box(
                    modifier = Modifier
                        .then(if (d == 0) Modifier.focusRequester(firstDigitFocus) else Modifier)
                        .size(42.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (focused) FmColors.Accent else Color(0xE61C1C22))
                        .border(1.dp, if (focused) FmColors.Accent2 else Color(0x40FFFFFF), RoundedCornerShape(6.dp))
                        .onFocusChanged { focused = it.isFocused }
                        .focusable()
                        .clickable { onDigit(d) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = d.toString(),
                        color = if (focused) Color(0xFF0A0A0C) else Color(0xFFF4F4F5),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Spacer(modifier = Modifier.width(4.dp))
            var backFocused by remember { mutableStateOf(false) }
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (backFocused) FmColors.Accent else Color(0xE61C1C22))
                    .border(1.dp, if (backFocused) FmColors.Accent2 else Color(0x40FFFFFF), RoundedCornerShape(6.dp))
                    .onFocusChanged { backFocused = it.isFocused }
                    .focusable()
                    .clickable(onClick = onBackspace),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "⌫",
                    color = if (backFocused) Color(0xFF0A0A0C) else Color(0xFFF4F4F5),
                    fontSize = 18.sp,
                )
            }
        }
    }
}

/**
 * Compact pill shown inside the player top bar when playing an interactive film.
 */
@Composable
fun InteractiveControlBar(
    enabled: Boolean,
    segmentId: String?,
    choiceLanguage: ChoiceLanguage,
    onToggleEnabled: () -> Unit,
    onToggleLanguage: () -> Unit,
    onResetBranches: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xCC0A0A0C))
            .border(1.dp, if (enabled) FmColors.Accent.copy(alpha = 0.65f) else Color(0x40FFFFFF), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InteractiveMiniChip(
            label = if (enabled) stringResource(R.string.interactive_mode_on) else stringResource(R.string.interactive_mode_off),
            active = enabled,
            onClick = onToggleEnabled,
        )
        if (enabled && !segmentId.isNullOrBlank()) {
            Text(
                text = segmentId,
                color = FmColors.Accent2,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
            InteractiveMiniChip(
                label = if (choiceLanguage == ChoiceLanguage.PERSIAN) "FA" else "EN",
                active = false,
                onClick = onToggleLanguage,
            )
            InteractiveMiniChip(
                label = stringResource(R.string.interactive_reset),
                active = false,
                onClick = onResetBranches,
            )
        }
    }
}

@Composable
private fun InteractiveMiniChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val bg = when {
        focused -> FmColors.Accent
        active -> FmColors.Accent.copy(alpha = 0.22f)
        else -> Color(0x33FFFFFF)
    }
    val ink = when {
        focused -> Color(0xFF0A0A0C)
        active -> FmColors.Accent2
        else -> Color(0xFFF4F4F5)
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(1.dp, if (focused) FmColors.Accent2 else Color.Transparent, RoundedCornerShape(6.dp))
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = ink,
            fontFamily = VazirmatnFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

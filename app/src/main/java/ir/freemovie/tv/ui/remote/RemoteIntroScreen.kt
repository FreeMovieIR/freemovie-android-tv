package ir.freemovie.tv.ui.remote

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import ir.freemovie.tv.R
import ir.freemovie.tv.core.designsystem.components.FmActionButton
import ir.freemovie.tv.core.designsystem.components.FmSpacing
import ir.freemovie.tv.core.designsystem.theme.FmColors
import ir.freemovie.tv.remote.RemoteQrHelper

const val REMOTE_APP_DOWNLOAD_URL =
    "https://github.com/FreeMovieIR/freemovie-android-tv-remote/releases/latest"

private const val REMOTE_APP_SHORT_URL =
    "github.com/FreeMovieIR/freemovie-android-tv-remote"

@Composable
fun RemoteIntroScreen(
    onBack: () -> Unit,
) {
    val qrBitmap = remember {
        RemoteQrHelper.generateBitmap(REMOTE_APP_DOWNLOAD_URL, sizePx = 440)
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(FmColors.Background)
            .padding(horizontal = FmSpacing.SafeHorizontal, vertical = FmSpacing.SafeVertical),
        horizontalArrangement = Arrangement.spacedBy(32.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Primary intro & feature column
        Column(
            modifier = Modifier
                .weight(1.35f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(FmColors.Accent.copy(alpha = 0.16f))
                    .border(1.dp, FmColors.Accent.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Text(
                    text = stringResource(R.string.remote_intro_badge),
                    style = MaterialTheme.typography.labelLarge,
                    color = FmColors.Accent2,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = stringResource(R.string.remote_intro_title),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = FmColors.TextPrimary,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = stringResource(R.string.remote_intro_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = FmColors.TextMuted,
            )

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                FeatureCard(
                    title = stringResource(R.string.remote_intro_feat_search_title),
                    description = stringResource(R.string.remote_intro_feat_search_desc),
                    modifier = Modifier.weight(1f),
                )
                FeatureCard(
                    title = stringResource(R.string.remote_intro_feat_dpad_title),
                    description = stringResource(R.string.remote_intro_feat_dpad_desc),
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                FeatureCard(
                    title = stringResource(R.string.remote_intro_feat_pair_title),
                    description = stringResource(R.string.remote_intro_feat_pair_desc),
                    modifier = Modifier.weight(1f),
                )
                FeatureCard(
                    title = stringResource(R.string.remote_intro_feat_sub_title),
                    description = stringResource(R.string.remote_intro_feat_sub_desc),
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FmActionButton(
                    label = stringResource(R.string.remote_intro_back),
                    primary = true,
                    onClick = onBack,
                )
            }
        }

        // QR Download card
        Column(
            modifier = Modifier
                .width(300.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(FmColors.Surface)
                .border(1.dp, FmColors.Accent.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.remote_intro_qr_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = FmColors.Accent2,
                textAlign = TextAlign.Center,
            )

            if (qrBitmap != null) {
                Image(
                    bitmap = qrBitmap.asImageBitmap(),
                    contentDescription = stringResource(R.string.remote_intro_qr_label),
                    modifier = Modifier
                        .size(216.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .padding(10.dp),
                )
            }

            Text(
                text = stringResource(R.string.remote_intro_qr_desc),
                style = MaterialTheme.typography.bodySmall,
                color = FmColors.TextMuted,
                textAlign = TextAlign.Center,
            )

            Text(
                text = REMOTE_APP_SHORT_URL,
                style = MaterialTheme.typography.labelMedium,
                color = FmColors.TextPrimary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun FeatureCard(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(FmSpacing.CardRadius))
            .background(FmColors.Surface)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = FmColors.Accent,
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = FmColors.TextMuted,
        )
    }
}

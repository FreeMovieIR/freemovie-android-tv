package ir.freemovie.tv.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import ir.freemovie.tv.R
import ir.freemovie.tv.core.datastore.UserPreferences
import ir.freemovie.tv.core.datastore.UserPreferencesRepository
import ir.freemovie.tv.core.designsystem.components.FmActionButton
import ir.freemovie.tv.core.designsystem.components.FmQualityBadge
import ir.freemovie.tv.core.designsystem.components.FmSpacing
import ir.freemovie.tv.core.designsystem.theme.FmColors
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@Composable
fun SettingsScreen(
    prefsRepository: UserPreferencesRepository = koinInject(),
) {
    val prefs by prefsRepository.preferences.collectAsState(initial = UserPreferences())
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FmColors.Background)
            .padding(horizontal = FmSpacing.SafeHorizontal, vertical = FmSpacing.SafeVertical),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineMedium,
            color = FmColors.TextPrimary,
        )

        SettingsRow(
            title = stringResource(R.string.settings_quality),
            trailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    FmQualityBadge(quality = prefs.preferredQuality)
                    FmActionButton(
                        label = stringResource(R.string.refresh),
                        onClick = {
                            val next = when (prefs.preferredQuality) {
                                "1080p" -> "720p"
                                "720p" -> "auto"
                                else -> "1080p"
                            }
                            scope.launch { prefsRepository.setPreferredQuality(next) }
                        },
                    )
                }
            },
        )

        SettingsRow(
            title = stringResource(R.string.settings_autoplay),
            trailing = {
                FmActionButton(
                    label = stringResource(if (prefs.autoPlayNext) R.string.settings_on else R.string.settings_off),
                    primary = prefs.autoPlayNext,
                    onClick = { scope.launch { prefsRepository.setAutoPlayNext(!prefs.autoPlayNext) } },
                )
            },
        )

        SettingsRow(
            title = stringResource(R.string.settings_subtitles),
            trailing = {
                FmActionButton(
                    label = stringResource(if (prefs.subtitleEnabled) R.string.settings_on else R.string.settings_off),
                    primary = prefs.subtitleEnabled,
                    onClick = { scope.launch { prefsRepository.setSubtitleEnabled(!prefs.subtitleEnabled) } },
                )
            },
        )

        SettingsRow(
            title = stringResource(R.string.settings_wifi_only),
            trailing = {
                FmActionButton(
                    label = stringResource(if (prefs.downloadOnWifiOnly) R.string.settings_on else R.string.settings_off),
                    primary = prefs.downloadOnWifiOnly,
                    onClick = { scope.launch { prefsRepository.setDownloadOnWifiOnly(!prefs.downloadOnWifiOnly) } },
                )
            },
        )

        Spacer(modifier = Modifier.height(12.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(FmSpacing.CardRadius))
                .background(FmColors.Surface)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_about_title),
                style = MaterialTheme.typography.titleMedium,
                color = FmColors.Accent,
            )
            Text(
                text = stringResource(R.string.settings_about_body),
                style = MaterialTheme.typography.bodyMedium,
                color = FmColors.TextMuted,
            )
        }
    }
}

@Composable
private fun SettingsRow(
    title: String,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(FmSpacing.CardRadius))
            .background(FmColors.Surface)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = FmColors.TextPrimary,
        )
        trailing()
    }
}

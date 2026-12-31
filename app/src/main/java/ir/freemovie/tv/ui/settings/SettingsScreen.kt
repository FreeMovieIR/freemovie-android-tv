package ir.freemovie.tv.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import ir.freemovie.tv.BuildConfig
import ir.freemovie.tv.R
import ir.freemovie.tv.core.datastore.MetadataLanguage
import ir.freemovie.tv.core.datastore.PreferredQuality
import ir.freemovie.tv.core.datastore.UserPreferences
import ir.freemovie.tv.core.datastore.UserPreferencesRepository
import ir.freemovie.tv.core.designsystem.components.FmActionButton
import ir.freemovie.tv.core.designsystem.components.FmSpacing
import ir.freemovie.tv.core.designsystem.theme.FmColors
import ir.freemovie.tv.core.designsystem.theme.LocalCompactLayout
import ir.freemovie.tv.remote.RemoteCommandBus
import ir.freemovie.tv.remote.RemoteManager
import ir.freemovie.tv.remote.RemoteQrHelper
import ir.freemovie.tv.remote.TvConnectManager
import ir.freemovie.tv.stremio.StremioManager
import ir.freemovie.tv.tvi.TviSyncManager
import ir.freemovie.tv.update.AppUpdateManager
import ir.freemovie.tv.update.UpdateCheckStatus
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@Composable
fun SettingsScreen(
    prefsRepository: UserPreferencesRepository = koinInject(),
    remoteManager: RemoteManager = koinInject(),
    tvConnectManager: TvConnectManager = koinInject(),
    updateManager: AppUpdateManager = koinInject(),
    tviSyncManager: TviSyncManager = koinInject(),
    stremioManager: StremioManager = koinInject(),
    onOpenRemoteIntro: () -> Unit = {},
    onOpenTvConnect: () -> Unit = {},
) {
    val prefs by prefsRepository.preferences.collectAsState(initial = UserPreferences())
    val remoteStatus by RemoteCommandBus.status.collectAsState()
    val tvConnState by tvConnectManager.state.collectAsState()
    val updateState by updateManager.state.collectAsState()
    val tviState by tviSyncManager.state.collectAsState()
    val stremioState by stremioManager.state.collectAsState()
    val scope = rememberCoroutineScope()
    var tviTokenInput by remember { mutableStateOf("") }
    var showTviToken by remember { mutableStateOf(false) }
    var stremioAddonInput by remember { mutableStateOf("") }
    var stremioEmailInput by remember { mutableStateOf("") }
    var stremioPasswordInput by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        stremioManager.hydrate()
    }

    LaunchedEffect(prefs.tviMcpToken) {
        if (tviTokenInput.isEmpty() && prefs.tviMcpToken.isNotEmpty()) {
            tviTokenInput = prefs.tviMcpToken
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FmColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = FmSpacing.horizontalSafe(), vertical = FmSpacing.verticalSafe()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineMedium,
            color = FmColors.TextPrimary,
        )

        if (BuildConfig.IS_MOBILE) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(FmSpacing.CardRadius))
                    .background(FmColors.Surface)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "اتصال به تلویزیون (همراه سینمایی)",
                            style = MaterialTheme.typography.titleMedium,
                            color = FmColors.Accent,
                        )
                        Text(
                            text = when {
                                tvConnState.isConnected -> "متصل به ${tvConnState.pairedTv?.tvName}"
                                tvConnState.pairedTv != null -> "جفت‌شده با ${tvConnState.pairedTv?.tvName} (در انتظار اتصال)"
                                else -> "کنترل پخش، انتقال تصویر و همگام‌سازی ادامه تماشا روی وای‌فای"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = FmColors.TextMuted,
                        )
                    }
                    FmActionButton(
                        label = if (tvConnState.isConnected) "مدیریت اتصال" else "اتصال",
                        primary = tvConnState.isConnected,
                        onClick = onOpenTvConnect,
                    )
                }
            }
        }

        if (!BuildConfig.IS_MOBILE) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(FmSpacing.CardRadius))
                    .background(FmColors.Surface)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.settings_remote_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = FmColors.Accent,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FmActionButton(
                        label = stringResource(R.string.settings_remote_intro_button),
                        onClick = onOpenRemoteIntro,
                    )
                    FmActionButton(
                        label = stringResource(R.string.settings_remote_regenerate),
                        onClick = { remoteManager.regeneratePin() },
                    )
                    FmActionButton(
                        label = stringResource(if (remoteStatus.running) R.string.settings_on else R.string.settings_off),
                        primary = remoteStatus.running,
                        onClick = {
                            if (remoteStatus.running) remoteManager.stop() else remoteManager.start()
                        },
                    )
                }
            }
            if (remoteStatus.running) {
                val addr = if (remoteStatus.ipAddress.isNotBlank()) {
                    "http://${remoteStatus.ipAddress}:${remoteStatus.port}"
                } else {
                    stringResource(R.string.settings_remote_no_ip)
                }
                val qrBitmap = remember(remoteStatus.ipAddress, remoteStatus.port, remoteStatus.pin, remoteStatus.tvName) {
                    if (remoteStatus.ipAddress.isNotBlank() && remoteStatus.pin.isNotBlank()) {
                        val uri = RemoteQrHelper.buildPairUri(
                            host = remoteStatus.ipAddress,
                            port = remoteStatus.port,
                            pin = remoteStatus.pin,
                            tvName = remoteStatus.tvName,
                        )
                        RemoteQrHelper.generateBitmap(uri, sizePx = 360)
                    } else {
                        null
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_remote_address, addr),
                            style = MaterialTheme.typography.bodyMedium,
                            color = FmColors.TextPrimary,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                            Text(
                                text = stringResource(R.string.settings_remote_pin, remoteStatus.pin),
                                style = MaterialTheme.typography.titleMedium,
                                color = FmColors.Accent2,
                            )
                            Text(
                                text = stringResource(R.string.settings_remote_paired, remoteStatus.pairedCount),
                                style = MaterialTheme.typography.bodyMedium,
                                color = FmColors.TextMuted,
                            )
                        }
                        Text(
                            text = stringResource(R.string.settings_remote_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = FmColors.TextMuted,
                        )
                    }
                    if (qrBitmap != null) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = stringResource(R.string.settings_remote_title),
                            modifier = Modifier
                                .size(136.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White)
                                .padding(6.dp),
                        )
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.settings_remote_stopped),
                    style = MaterialTheme.typography.bodyMedium,
                    color = FmColors.TextMuted,
                )
            }
        }
        }

        MetadataLanguageCard(
            selectedLanguage = prefs.metadataLanguage,
            onSelectLanguage = { lang ->
                scope.launch { prefsRepository.setMetadataLanguage(lang) }
            },
        )

        QualitySettingsCard(
            selectedQuality = prefs.preferredQuality,
            onSelectQuality = { quality ->
                scope.launch { prefsRepository.setPreferredQuality(quality) }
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
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_update_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = FmColors.Accent,
                    )
                    Text(
                        text = stringResource(R.string.settings_update_current, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.bodyMedium,
                        color = FmColors.TextPrimary,
                    )
                    val statusText = when (updateState.status) {
                        UpdateCheckStatus.CHECKING -> stringResource(R.string.settings_update_checking)
                        UpdateCheckStatus.UP_TO_DATE -> stringResource(R.string.settings_update_up_to_date)
                        UpdateCheckStatus.UPDATE_AVAILABLE -> updateState.latestUpdate?.let {
                            stringResource(R.string.settings_update_available, it.tagName)
                        } ?: stringResource(R.string.settings_update_up_to_date)
                        UpdateCheckStatus.FAILED -> stringResource(R.string.settings_update_failed)
                        UpdateCheckStatus.IDLE -> stringResource(R.string.settings_update_weekly_note)
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = FmColors.TextMuted,
                    )
                    Text(
                        text = stringResource(R.string.settings_update_direct_link, "https://freemovieir.github.io/dl/"),
                        style = MaterialTheme.typography.bodySmall,
                        color = FmColors.Accent,
                    )
                    if (!BuildConfig.IS_MOBILE) {
                        Text(
                            text = stringResource(R.string.settings_update_remote_link, "https://github.com/FreeMovieIR/freemovie-android-tv-remote/releases/latest"),
                            style = MaterialTheme.typography.bodySmall,
                            color = FmColors.Accent,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val available = updateState.latestUpdate
                    if (available != null) {
                        FmActionButton(
                            label = stringResource(R.string.update_install_action),
                            primary = true,
                            onClick = { updateManager.openDownload(available.downloadUrl) },
                        )
                    }
                    FmActionButton(
                        label = stringResource(R.string.settings_update_open_page),
                        onClick = { updateManager.openDownload("https://freemovieir.github.io/dl/") },
                    )
                    FmActionButton(
                        label = stringResource(
                            if (updateState.checking) R.string.settings_update_checking
                            else R.string.settings_update_check,
                        ),
                        onClick = {
                            if (!updateState.checking) {
                                updateManager.checkInBackground(force = true)
                            }
                        },
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(FmSpacing.CardRadius))
                .background(FmColors.Surface)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.tvi_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = FmColors.Accent,
                )
                val connected = tviState.isConnected || prefs.tviMcpConnected
                Text(
                    text = stringResource(
                        if (connected) R.string.tvi_status_connected else R.string.tvi_status_disconnected,
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (connected) FmColors.Accent2 else FmColors.TextMuted,
                )
            }
            Text(
                text = stringResource(R.string.tvi_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = FmColors.TextMuted,
            )
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                BasicTextField(
                    value = tviTokenInput,
                    onValueChange = { tviTokenInput = it },
                    singleLine = true,
                    textStyle = TextStyle(color = FmColors.TextPrimary, fontSize = 14.sp),
                    cursorBrush = SolidColor(FmColors.Accent),
                    visualTransformation = if (showTviToken) VisualTransformation.None else PasswordVisualTransformation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(FmColors.Background)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    decorationBox = { innerTextField ->
                        if (tviTokenInput.isEmpty()) {
                            Text(
                                text = stringResource(R.string.tvi_token_placeholder),
                                style = MaterialTheme.typography.bodyMedium,
                                color = FmColors.TextMuted,
                            )
                        }
                        innerTextField()
                    },
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FmActionButton(
                    label = stringResource(
                        if (tviState.isBusy) R.string.tvi_connecting else R.string.tvi_connect_test,
                    ),
                    primary = true,
                    onClick = {
                        if (!tviState.isBusy) {
                            scope.launch { tviSyncManager.connectAndTest(tviTokenInput) }
                        }
                    },
                )
                FmActionButton(
                    label = stringResource(
                        if (showTviToken) R.string.tvi_hide_token else R.string.tvi_show_token,
                    ),
                    onClick = { showTviToken = !showTviToken },
                )
                if (prefs.tviMcpToken.isNotEmpty() || tviState.isConnected) {
                    FmActionButton(
                        label = stringResource(R.string.tvi_sync_now),
                        onClick = {
                            if (!tviState.isBusy) {
                                scope.launch { tviSyncManager.syncNow() }
                            }
                        },
                    )
                    FmActionButton(
                        label = stringResource(R.string.tvi_disconnect),
                        onClick = {
                            scope.launch {
                                tviSyncManager.disconnect()
                                tviTokenInput = ""
                            }
                        },
                    )
                }
            }
            tviState.statusMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (tviState.isError) FmColors.Error else FmColors.Accent2,
                )
            }
            if (tviState.watchlistCount != null || tviState.favoritesCount != null) {
                Text(
                    text = stringResource(
                        R.string.tvi_stats_summary,
                        tviState.watchlistCount?.toString() ?: "—",
                        tviState.favoritesCount?.toString() ?: "—",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = FmColors.TextMuted,
                )
            }
            Text(
                text = stringResource(R.string.tvi_local_only_hint),
                style = MaterialTheme.typography.bodySmall,
                color = FmColors.TextMuted,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(FmSpacing.CardRadius))
                .background(FmColors.Surface)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.stremio_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = FmColors.Accent,
                )
                val stremioConnected = stremioState.isAccountConnected || prefs.stremioConnected
                Text(
                    text = if (stremioConnected) {
                        val email = stremioState.accountEmail.ifBlank { prefs.stremioEmail }
                        if (email.isNotBlank()) stringResource(R.string.stremio_account_connected, email)
                        else stringResource(R.string.stremio_account_connected_no_email)
                    } else {
                        stringResource(R.string.stremio_account_disconnected)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = if (stremioConnected) FmColors.Accent2 else FmColors.TextMuted,
                )
            }
            Text(
                text = stringResource(R.string.stremio_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = FmColors.TextMuted,
            )

            // 1) Local Stremio Addon Provider Server
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.stremio_server_title),
                    style = MaterialTheme.typography.bodyLarge,
                    color = FmColors.TextPrimary,
                )
                FmActionButton(
                    label = stringResource(
                        if (prefs.stremioServerEnabled) R.string.stremio_server_enabled else R.string.stremio_server_disabled,
                    ),
                    primary = prefs.stremioServerEnabled,
                    onClick = {
                        val next = !prefs.stremioServerEnabled
                        remoteManager.setStremioAddonEnabled(next)
                        scope.launch { prefsRepository.setStremioServerEnabled(next) }
                    },
                )
            }
            if (remoteStatus.running && remoteStatus.ipAddress.isNotBlank() && prefs.stremioServerEnabled) {
                val manifestUrl = "http://${remoteStatus.ipAddress}:${remoteStatus.port}/stremio/manifest.json"
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = stringResource(R.string.stremio_server_url, manifestUrl),
                        style = MaterialTheme.typography.bodySmall,
                        color = FmColors.Accent2,
                    )
                }
            } else if (!remoteStatus.running) {
                Text(
                    text = stringResource(R.string.stremio_server_stopped),
                    style = MaterialTheme.typography.bodySmall,
                    color = FmColors.TextMuted,
                )
            }

            // 2) Installed Stremio Addons Client
            Text(
                text = stringResource(R.string.stremio_addons_title),
                style = MaterialTheme.typography.bodyLarge,
                color = FmColors.TextPrimary,
            )
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                BasicTextField(
                    value = stremioAddonInput,
                    onValueChange = { stremioAddonInput = it },
                    singleLine = true,
                    textStyle = TextStyle(color = FmColors.TextPrimary, fontSize = 14.sp),
                    cursorBrush = SolidColor(FmColors.Accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(FmColors.Background)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    decorationBox = { innerTextField ->
                        if (stremioAddonInput.isEmpty()) {
                            Text(
                                text = stringResource(R.string.stremio_addon_placeholder),
                                style = MaterialTheme.typography.bodyMedium,
                                color = FmColors.TextMuted,
                            )
                        }
                        innerTextField()
                    },
                )
            }
            FmActionButton(
                label = stringResource(R.string.stremio_addon_add),
                primary = true,
                onClick = {
                    if (!stremioState.isBusy && stremioAddonInput.isNotBlank()) {
                        scope.launch {
                            val ok = stremioManager.addAddon(stremioAddonInput)
                            if (ok) stremioAddonInput = ""
                        }
                    }
                },
            )
            if (stremioState.addons.isEmpty()) {
                Text(
                    text = stringResource(R.string.stremio_addon_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = FmColors.TextMuted,
                )
            } else {
                stremioState.addons.forEach { addon ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(FmColors.Background)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${addon.name} (v${addon.version})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = FmColors.TextPrimary,
                            )
                            Text(
                                text = addon.resources.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = FmColors.TextMuted,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FmActionButton(
                                label = stringResource(if (addon.enabled) R.string.settings_on else R.string.settings_off),
                                primary = addon.enabled,
                                onClick = { scope.launch { stremioManager.toggleAddon(addon.id) } },
                            )
                            FmActionButton(
                                label = stringResource(R.string.stremio_addon_remove),
                                onClick = { scope.launch { stremioManager.removeAddon(addon.id) } },
                            )
                        }
                    }
                }
            }

            // 3) Optional Stremio Account Sync
            Text(
                text = stringResource(R.string.stremio_account_title),
                style = MaterialTheme.typography.bodyLarge,
                color = FmColors.TextPrimary,
            )
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BasicTextField(
                        value = stremioEmailInput,
                        onValueChange = { stremioEmailInput = it },
                        singleLine = true,
                        textStyle = TextStyle(color = FmColors.TextPrimary, fontSize = 14.sp),
                        cursorBrush = SolidColor(FmColors.Accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(FmColors.Background)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        decorationBox = { innerTextField ->
                            if (stremioEmailInput.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.stremio_email_placeholder),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = FmColors.TextMuted,
                                )
                            }
                            innerTextField()
                        },
                    )
                    BasicTextField(
                        value = stremioPasswordInput,
                        onValueChange = { stremioPasswordInput = it },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        textStyle = TextStyle(color = FmColors.TextPrimary, fontSize = 14.sp),
                        cursorBrush = SolidColor(FmColors.Accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(FmColors.Background)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        decorationBox = { innerTextField ->
                            if (stremioPasswordInput.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.stremio_password_placeholder),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = FmColors.TextMuted,
                                )
                            }
                            innerTextField()
                        },
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FmActionButton(
                    label = stringResource(R.string.stremio_login_button),
                    primary = true,
                    onClick = {
                        if (!stremioState.isBusy) {
                            scope.launch {
                                val ok = stremioManager.loginWithPassword(stremioEmailInput, stremioPasswordInput)
                                if (ok) stremioPasswordInput = ""
                            }
                        }
                    },
                )
                if (prefs.stremioConnected || stremioState.isAccountConnected) {
                    FmActionButton(
                        label = stringResource(R.string.stremio_sync_now),
                        onClick = {
                            if (!stremioState.isBusy) {
                                scope.launch { stremioManager.syncLibrary() }
                            }
                        },
                    )
                    FmActionButton(
                        label = stringResource(R.string.stremio_disconnect),
                        onClick = {
                            scope.launch {
                                stremioManager.disconnectAccount()
                                stremioPasswordInput = ""
                            }
                        },
                    )
                }
            }
            stremioState.statusMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (stremioState.isError) FmColors.Error else FmColors.Accent2,
                )
            }
            stremioState.libraryCount?.let { count ->
                Text(
                    text = stringResource(R.string.stremio_library_count, count.toString()),
                    style = MaterialTheme.typography.bodySmall,
                    color = FmColors.TextMuted,
                )
            }
            Text(
                text = stringResource(R.string.stremio_local_only_hint),
                style = MaterialTheme.typography.bodySmall,
                color = FmColors.TextMuted,
            )
        }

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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QualitySettingsCard(
    selectedQuality: String,
    onSelectQuality: (String) -> Unit,
) {
    val isCompact = LocalCompactLayout.current
    val autoLabel = stringResource(R.string.settings_quality_auto)

    if (isCompact) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(FmSpacing.CardRadius))
                .background(FmColors.Surface)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_quality),
                style = MaterialTheme.typography.titleMedium,
                color = FmColors.TextPrimary,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PreferredQuality.OPTIONS.forEach { option ->
                    val label = if (option == PreferredQuality.AUTO) autoLabel else option
                    val isSelected = selectedQuality == option
                    CompositionLocalProvider(
                        LocalLayoutDirection provides if (option == PreferredQuality.AUTO) LayoutDirection.Rtl else LayoutDirection.Ltr,
                    ) {
                        FmActionButton(
                            label = label,
                            primary = isSelected,
                            onClick = { onSelectQuality(option) },
                        )
                    }
                }
            }
        }
    } else {
        SettingsRow(
            title = stringResource(R.string.settings_quality),
            trailing = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PreferredQuality.OPTIONS.forEach { option ->
                        val label = if (option == PreferredQuality.AUTO) autoLabel else option
                        val isSelected = selectedQuality == option
                        CompositionLocalProvider(
                            LocalLayoutDirection provides if (option == PreferredQuality.AUTO) LayoutDirection.Rtl else LayoutDirection.Ltr,
                        ) {
                            FmActionButton(
                                label = label,
                                primary = isSelected,
                                onClick = { onSelectQuality(option) },
                            )
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun MetadataLanguageCard(
    selectedLanguage: String,
    onSelectLanguage: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(FmSpacing.CardRadius))
            .background(FmColors.Surface)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "زبان عنوان و پوستر فیلم‌ها",
            style = MaterialTheme.typography.titleMedium,
            color = FmColors.TextPrimary,
        )
        Text(
            text = "پیش‌فرض انگلیسی است؛ با انتخاب فارسی عنوان و پوستر فارسی بارگذاری می‌شود.",
            style = MaterialTheme.typography.bodySmall,
            color = FmColors.TextMuted,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FmActionButton(
                label = "انگلیسی (پیش‌فرض)",
                primary = selectedLanguage == MetadataLanguage.EN,
                onClick = { onSelectLanguage(MetadataLanguage.EN) },
            )
            FmActionButton(
                label = "فارسی",
                primary = selectedLanguage == MetadataLanguage.FA,
                onClick = { onSelectLanguage(MetadataLanguage.FA) },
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

package ir.freemovie.tv.ui.connect

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import ir.freemovie.tv.core.designsystem.components.PersianFormatters
import ir.freemovie.tv.core.designsystem.theme.FmColors
import ir.freemovie.tv.core.designsystem.theme.VazirmatnFontFamily
import ir.freemovie.tv.remote.DiscoveredTv
import ir.freemovie.tv.remote.RemotePlaybackRequest
import ir.freemovie.tv.remote.RemoteQrHelper
import ir.freemovie.tv.remote.RemoteServer
import ir.freemovie.tv.remote.TvConnectManager
import ir.freemovie.tv.remote.TvConnectionState
import org.koin.compose.koinInject

private val ConnectedGreen = Color(0xFF34D399)
private val WarningAmber = Color(0xFFF59E0B)
private val SurfaceAlt = Color(0xFF0F172A)

@Composable
fun TvConnectScreen(
    onBack: () -> Unit,
    onPullToPhone: (titleId: String, title: String, url: String, season: Int?, episode: Int?, positionMs: Long) -> Unit,
    tvConnectManager: TvConnectManager = koinInject(),
) {
    val state by tvConnectManager.state.collectAsState()
    val discovered by tvConnectManager.discoveredDevices.collectAsState()
    val isScanning by tvConnectManager.isScanning.collectAsState()
    var showQrScanner by remember { mutableStateOf(false) }
    var qrError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(state.pairedTv) {
        if (state.pairedTv == null) {
            tvConnectManager.startDiscovery()
        } else {
            tvConnectManager.stopDiscovery()
        }
        onDispose {
            tvConnectManager.stopDiscovery()
        }
    }

    if (showQrScanner) {
        QrScannerOverlay(
            onQrScanned = { raw ->
                showQrScanner = false
                val parsed = RemoteQrHelper.parsePairUri(raw)
                if (parsed != null) {
                    qrError = null
                    tvConnectManager.pair(parsed.host, parsed.port, parsed.pin)
                } else {
                    qrError = "این کد QR مربوط به FreeMovie TV نیست."
                }
            },
            onClose = { showQrScanner = false },
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FmColors.Background)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SmallPillButton(label = "بازگشت", onClick = onBack)
                Column {
                    Text(
                        text = "اتصال به تلویزیون",
                        color = FmColors.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (state.pairedTv != null) {
                            if (state.isConnected) "متصل به ${state.pairedTv?.tvName}" else "در حال تلاش برای اتصال به ${state.pairedTv?.tvName}…"
                        } else {
                            "همراه سینمایی روی شبکه وای‌فای"
                        },
                        color = if (state.isConnected) ConnectedGreen else FmColors.TextMuted,
                        fontSize = 11.sp,
                    )
                }
            }
            if (state.pairedTv != null) {
                StatusDot(connected = state.isConnected)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Feedback banners
        state.noticeMessage?.let { msg ->
            BannerCard(text = msg, color = ConnectedGreen, onDismiss = { tvConnectManager.clearMessages() })
            Spacer(modifier = Modifier.height(8.dp))
        }
        qrError?.let { err ->
            BannerCard(text = err, color = FmColors.Error, onDismiss = { qrError = null })
            Spacer(modifier = Modifier.height(8.dp))
        }
        state.lastError?.let { err ->
            BannerCard(text = err, color = FmColors.Error, onDismiss = { tvConnectManager.clearMessages() })
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (state.pairedTv == null) {
            PairingView(
                discovered = discovered,
                isScanning = isScanning,
                isPairing = state.isPairing,
                onOpenQrScanner = {
                    qrError = null
                    showQrScanner = true
                },
                onRescan = {
                    tvConnectManager.stopDiscovery()
                    tvConnectManager.startDiscovery()
                },
                onPair = { host, port, pin -> tvConnectManager.pair(host, port, pin) },
            )
        } else {
            ConnectedCompanionView(
                state = state,
                manager = tvConnectManager,
                onPullToPhone = {
                    tvConnectManager.pullNowPlayingToPhone(onPullToPhone)
                },
            )
        }
    }
}

@Composable
private fun PairingView(
    discovered: List<DiscoveredTv>,
    isScanning: Boolean,
    isPairing: Boolean,
    onOpenQrScanner: () -> Unit,
    onRescan: () -> Unit,
    onPair: (host: String, port: Int, pin: String) -> Unit,
) {
    var hostInput by remember { mutableStateOf("") }
    var portInput by remember { mutableStateOf(RemoteServer.DEFAULT_PORT.toString()) }
    var pinInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // One-tap QR pairing card
        SectionCard(title = "اتصال فوری با QR کد") {
            Text(
                text = "سریع‌ترین روش: دوربین را روبه‌روی QR کد صفحه «تنظیمات ← ریموت موبایل» تلویزیون بگیرید تا بدون وارد کردن هیچ کدی متصل شوید.",
                color = FmColors.TextMuted,
                fontSize = 12.sp,
                lineHeight = 19.sp,
            )
            PrimaryActionButton(
                label = "اسکن QR کد تلویزیون",
                enabled = !isPairing,
                onClick = onOpenQrScanner,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Discovered TVs card
        SectionCard(title = "تلویزیون‌های پیدا شده در شبکه") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isScanning) "در حال جستجوی خودکار روی وای‌فای…" else "جستجو متوقف شده است",
                    color = FmColors.TextMuted,
                    fontSize = 12.sp,
                )
                SmallPillButton(label = "جستجوی مجدد", onClick = onRescan)
            }
            if (discovered.isEmpty()) {
                Text(
                    text = "اگر تلویزیون نمایش داده نشد، مطمئن شوید گوشی و تلویزیون روی یک وای‌فای هستند یا آدرس IP را دستی وارد کنید.",
                    color = FmColors.TextMuted,
                    fontSize = 12.sp,
                )
            } else {
                discovered.forEach { tv ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SurfaceAlt)
                            .border(
                                width = 1.dp,
                                color = if (hostInput == tv.host) FmColors.Accent else FmColors.Border,
                                shape = RoundedCornerShape(12.dp),
                            )
                            .clickable {
                                hostInput = tv.host
                                portInput = tv.port.toString()
                            }
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tv.name, color = FmColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("${tv.host}:${tv.port}", color = FmColors.TextMuted, fontSize = 11.sp)
                        }
                        Text(
                            text = if (hostInput == tv.host) "انتخاب شد" else "انتخاب",
                            color = if (hostInput == tv.host) FmColors.Accent else FmColors.TextMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        // Manual IP + PIN card
        SectionCard(title = "اتصال با کد ۶ رقمی") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FmTextInput(
                    value = hostInput,
                    onValueChange = { hostInput = it },
                    placeholder = "IP تلویزیون (مثلاً 192.168.1.10)",
                    keyboardType = KeyboardType.Uri,
                    modifier = Modifier.weight(2f),
                )
                FmTextInput(
                    value = portInput,
                    onValueChange = { portInput = it.filter(Char::isDigit).take(5) },
                    placeholder = "8765",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(0.9f),
                )
            }
            FmTextInput(
                value = pinInput,
                onValueChange = { pinInput = it.filter(Char::isDigit).take(6) },
                placeholder = "کد اتصال ۶ رقمی نمایش‌داده‌شده روی تلویزیون",
                keyboardType = KeyboardType.NumberPassword,
                imeAction = ImeAction.Done,
                onDone = {
                    val port = portInput.toIntOrNull() ?: RemoteServer.DEFAULT_PORT
                    onPair(hostInput, port, pinInput)
                },
            )
            PrimaryActionButton(
                label = if (isPairing) "در حال اتصال…" else "اتصال به تلویزیون",
                enabled = !isPairing && hostInput.isNotBlank() && pinInput.length == 6,
                onClick = {
                    val port = portInput.toIntOrNull() ?: RemoteServer.DEFAULT_PORT
                    onPair(hostInput, port, pinInput)
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Quick guide
        SectionCard(title = "راهنمای سریع") {
            Text(
                text = "۱. روی تلویزیون وارد FreeMovie TV شوید.\n۲. به بخش «تنظیمات ← ریموت موبایل» بروید.\n۳. کد ۶ رقمی و IP نمایش داده شده را اینجا وارد کنید.\n۴. از این به بعد، گوشی شما به‌صورت خودکار به تلویزیون متصل می‌شود!",
                color = FmColors.TextMuted,
                fontSize = 12.sp,
                lineHeight = 20.sp,
            )
        }
    }
}

@Composable
private fun ConnectedCompanionView(
    state: TvConnectionState,
    manager: TvConnectManager,
    onPullToPhone: () -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("در حال پخش", "کنترل و کیبورد", "همگام‌سازی")

    Column(modifier = Modifier.fillMaxSize()) {
        // Tab bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(FmColors.Surface)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            tabs.forEachIndexed { idx, label ->
                val active = selectedTab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) FmColors.Accent else Color.Transparent)
                        .clickable { selectedTab = idx }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        color = if (active) Color(0xFF0B0F19) else FmColors.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (selectedTab) {
                0 -> NowPlayingTab(state, manager, onPullToPhone)
                1 -> RemoteControlTab(manager)
                else -> SyncTab(state, manager)
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NowPlayingTab(
    state: TvConnectionState,
    manager: TvConnectManager,
    onPullToPhone: () -> Unit,
) {
    val np = state.tvState.nowPlaying
    val haptics = LocalHapticFeedback.current
    var showXray by remember { mutableStateOf(false) }

    SectionCard(title = if (np.active) "در حال پخش روی تلویزیون" else "پخش‌کننده آماده است") {
        if (!np.active) {
            Text(
                text = "هر فیلم یا سریالی را در موبایل باز کنید و دکمه «پخش روی تلویزیون» را بزنید تا همان لحظه روی صفحه بزرگ پخش شود.",
                color = FmColors.TextMuted,
                fontSize = 13.sp,
                lineHeight = 20.sp,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SmallPillButton(label = "باز کردن خانه روی TV", onClick = { manager.navigateTv("home") })
                SmallPillButton(label = "امشب چی ببینم؟", onClick = { manager.navigateTv("roulette") })
            }
        } else {
            Text(
                text = np.title.ifBlank { "در حال پخش" },
                color = FmColors.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (np.season != null && np.episode != null) {
                Text(
                    text = "فصل ${PersianFormatters.toPersianDigits(np.season.toString())} • قسمت ${PersianFormatters.toPersianDigits(np.episode.toString())}",
                    color = FmColors.Accent2,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }

            // Progress bar
            val progress = if (np.durationMs > 0L) (np.positionMs.toFloat() / np.durationMs.toFloat()).coerceIn(0f, 1f) else 0f
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(SurfaceAlt),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(FmColors.Accent),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(formatMs(np.positionMs), color = FmColors.TextMuted, fontSize = 11.sp)
                Text(formatMs(np.durationMs), color = FmColors.TextMuted, fontSize = 11.sp)
            }

            // Main transport controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SmallPillButton(label = "-۳۰ث", onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    manager.sendPlayback(RemotePlaybackRequest(action = "seek_by", valueMs = -30_000L))
                })
                SmallPillButton(label = "-۱۰ث", onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    manager.sendPlayback(RemotePlaybackRequest(action = "seek_by", valueMs = -10_000L))
                })
                PrimaryActionButton(
                    label = if (np.isPlaying) "توقف" else "پخش",
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        manager.sendPlayback(RemotePlaybackRequest(action = "toggle"))
                    },
                )
                SmallPillButton(label = "+۱۰ث", onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    manager.sendPlayback(RemotePlaybackRequest(action = "seek_by", valueMs = 10_000L))
                })
                SmallPillButton(label = "+۳۰ث", onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    manager.sendPlayback(RemotePlaybackRequest(action = "seek_by", valueMs = 30_000L))
                })
            }

            // Handoff to phone
            if (np.url.startsWith("http://") || np.url.startsWith("https://")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SmallPillButton(
                        label = "ادامه روی گوشی",
                        highlighted = true,
                        onClick = onPullToPhone,
                        modifier = Modifier.weight(1f),
                    )
                    SmallPillButton(
                        label = "رد کردن تیتراژ",
                        onClick = { manager.sendPlayback(RemotePlaybackRequest(action = "skip_intro")) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Episode navigation
            if (np.hasPrevEpisode || np.hasNextEpisode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (np.hasPrevEpisode) {
                        SmallPillButton(
                            label = "قسمت قبل",
                            onClick = { manager.sendPlayback(RemotePlaybackRequest(action = "prev_episode")) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (np.hasNextEpisode) {
                        SmallPillButton(
                            label = "قسمت بعد",
                            highlighted = true,
                            onClick = { manager.sendPlayback(RemotePlaybackRequest(action = "next_episode")) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }

    // Volume control
    SectionCard(title = "صدا و سرعت پخش") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SmallPillButton(label = "کاهش صدا", onClick = {
                manager.sendPlayback(RemotePlaybackRequest(action = "volume_down"))
            })
            Text(
                text = if (state.tvState.isMuted) "بی‌صدا" else "${PersianFormatters.toPersianDigits(state.tvState.volume.toString())}/${PersianFormatters.toPersianDigits(state.tvState.maxVolume.toString())}",
                color = FmColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            SmallPillButton(label = if (state.tvState.isMuted) "وصل صدا" else "بی‌صدا", onClick = {
                manager.sendPlayback(RemotePlaybackRequest(action = "mute_toggle"))
            })
            SmallPillButton(label = "افزایش صدا", onClick = {
                manager.sendPlayback(RemotePlaybackRequest(action = "volume_up"))
            })
        }

        if (np.active) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { spd ->
                    SmallPillButton(
                        label = "${spd}x",
                        highlighted = kotlin.math.abs(np.speed - spd) < 0.05f,
                        onClick = { manager.sendPlayback(RemotePlaybackRequest(action = "speed", valueFloat = spd)) },
                    )
                }
            }
        }
    }

    // Cinephile controls: subtitles, bookmark, X-Ray
    if (np.active) {
        SectionCard(title = "ابزار فیلم‌باز (صفحه دوم)") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SmallPillButton(
                    label = if (np.subtitlesEnabled) "زیرنویس: روشن" else "زیرنویس: خاموش",
                    highlighted = np.subtitlesEnabled,
                    onClick = { manager.sendPlayback(RemotePlaybackRequest(action = "subtitle_toggle")) },
                )
                SmallPillButton(
                    label = "زیرنویس -۲۵۰ms",
                    onClick = { manager.sendPlayback(RemotePlaybackRequest(action = "subtitle_delay", valueMs = -250L)) },
                )
                SmallPillButton(
                    label = "زیرنویس +۲۵۰ms",
                    onClick = { manager.sendPlayback(RemotePlaybackRequest(action = "subtitle_delay", valueMs = 250L)) },
                )
                SmallPillButton(
                    label = "نسبت تصویر",
                    onClick = { manager.sendPlayback(RemotePlaybackRequest(action = "aspect_next")) },
                )
                SmallPillButton(
                    label = "نشانه‌گذاری لحظه",
                    onClick = { manager.sendPlayback(RemotePlaybackRequest(action = "bookmark_add")) },
                )
                SmallPillButton(
                    label = if (showXray) "بستن اکس‌ری" else "اکس‌ری روی گوشی",
                    highlighted = showXray,
                    onClick = { showXray = !showXray },
                )
            }
            if (showXray) {
                Spacer(modifier = Modifier.height(6.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceAlt)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (np.xray.director.isNotBlank()) {
                        Text("کارگردان: ${np.xray.director}", color = FmColors.Accent2, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (np.xray.cast.isNotEmpty()) {
                        Text("بازیگران: ${np.xray.cast.take(6).joinToString("، ")}", color = FmColors.TextPrimary, fontSize = 12.sp)
                    }
                    if (np.xray.overview.isNotBlank()) {
                        Text(np.xray.overview, color = FmColors.TextMuted, fontSize = 12.sp, lineHeight = 18.sp)
                    } else if (np.xray.cast.isEmpty() && np.xray.director.isBlank()) {
                        Text("اطلاعات اکس‌ری برای این عنوان در دسترس نیست.", color = FmColors.TextMuted, fontSize = 12.sp)
                    }
                }
            }
        }
    }

    // Watch Queue card
    val queue = state.tvState.queue
    SectionCard(title = "صف پخش تلویزیون (${PersianFormatters.toPersianDigits(queue.size.toString())})") {
        if (queue.isEmpty()) {
            Text(
                text = "صف خالی است. از صفحه جزئیات هر فیلم یا قسمت، گزینه «افزودن به صف TV» را بزنید.",
                color = FmColors.TextMuted,
                fontSize = 12.sp,
            )
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallPillButton(label = "پخش مورد بعدی", highlighted = true, onClick = { manager.modifyQueue("play_next") })
                SmallPillButton(label = "پاک کردن صف", onClick = { manager.modifyQueue("clear") })
            }
            queue.forEach { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(SurfaceAlt)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, color = FmColors.TextPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (item.season != null && item.episode != null) {
                            Text("فصل ${item.season} قسمت ${item.episode}", color = FmColors.TextMuted, fontSize = 11.sp)
                        }
                    }
                    SmallPillButton(label = "حذف", onClick = { manager.modifyQueue("remove", item.id) })
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RemoteControlTab(manager: TvConnectManager) {
    val haptics = LocalHapticFeedback.current
    var searchText by remember { mutableStateOf("") }

    // Keyboard box to TV search
    SectionCard(title = "تایپ سریع در جستجوی تلویزیون") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FmTextInput(
                value = searchText,
                onValueChange = { searchText = it },
                placeholder = "نام فیلم یا سریال را تایپ کنید…",
                imeAction = ImeAction.Search,
                onDone = {
                    if (searchText.isNotBlank()) {
                        manager.sendText(searchText, submit = true)
                    }
                },
                modifier = Modifier.weight(1f),
            )
            PrimaryActionButton(
                label = "ارسال",
                onClick = {
                    if (searchText.isNotBlank()) {
                        manager.sendText(searchText, submit = true)
                    }
                },
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallPillButton(label = "پاک کردن", onClick = {
                searchText = ""
                manager.sendText("", submit = false, keyAction = "clear")
            })
            SmallPillButton(label = "باز کردن صفحه جستجو", onClick = { manager.navigateTv("search") })
        }
    }

    // Tactile D-Pad
    SectionCard(title = "دکمه‌های ناوبری") {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(210.dp)
                    .clip(CircleShape)
                    .background(SurfaceAlt)
                    .border(1.dp, FmColors.Border, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                DpadButton("▲", Modifier.align(Alignment.TopCenter).padding(top = 14.dp)) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    manager.sendDpad("up")
                }
                DpadButton("▼", Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp)) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    manager.sendDpad("down")
                }
                DpadButton("◀", Modifier.align(Alignment.CenterStart).padding(start = 14.dp)) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    manager.sendDpad("left")
                }
                DpadButton("▶", Modifier.align(Alignment.CenterEnd).padding(end = 14.dp)) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    manager.sendDpad("right")
                }
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(FmColors.Accent)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            manager.sendDpad("ok")
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("OK", color = Color(0xFF0B0F19), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                SmallPillButton(label = "بازگشت", onClick = { manager.sendDpad("back") })
                SmallPillButton(label = "خانه", onClick = { manager.sendDpad("home") })
                SmallPillButton(label = "منو", onClick = { manager.sendDpad("menu") })
            }
        }
    }

    // Quick route jumps
    SectionCard(title = "پرش سریع در تلویزیون") {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                "home" to "خانه",
                "search" to "جستجو",
                "library" to "لیست من",
                "downloads" to "دانلودها",
                "roulette" to "امشب چی ببینم؟",
                "passport" to "سینماپاس",
                "settings" to "تنظیمات",
            ).forEach { (route, label) ->
                SmallPillButton(label = label, onClick = { manager.navigateTv(route) })
            }
        }
    }
}

@Composable
private fun SyncTab(
    state: TvConnectionState,
    manager: TvConnectManager,
) {
    SectionCard(title = "همگام‌سازی ادامه تماشا و لیست من") {
        Text(
            text = "بدون نیاز به اکانت یا کلود! ادامه تماشا و لیست من مستقیماً روی شبکه وای‌فای بین گوشی و تلویزیون همگام‌سازی می‌شود.",
            color = FmColors.TextMuted,
            fontSize = 12.sp,
            lineHeight = 19.sp,
        )
        state.lastSync?.let { sync ->
            Text(
                text = "آخرین همگام‌سازی: ${PersianFormatters.toPersianDigits(sync.progressCount.toString())} ادامه تماشا • ${PersianFormatters.toPersianDigits(sync.myListCount.toString())} عنوان در لیست من",
                color = ConnectedGreen,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        PrimaryActionButton(
            label = if (state.isSyncing) "در حال همگام‌سازی…" else "همگام‌سازی همین حالا",
            enabled = !state.isSyncing && state.isConnected,
            onClick = { manager.syncNow(silent = false) },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    state.pairedTv?.let { tv ->
        SectionCard(title = "اطلاعات دستگاه متصل") {
            Text("نام: ${tv.tvName}", color = FmColors.TextPrimary, fontSize = 13.sp)
            Text("آدرس: ${tv.host}:${tv.port}", color = FmColors.TextMuted, fontSize = 12.sp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SmallPillButton(
                    label = "اتصال مجدد",
                    onClick = { manager.reconnectNow() },
                    modifier = Modifier.weight(1f),
                )
                SmallPillButton(
                    label = "قطع اتصال",
                    onClick = { manager.disconnect() },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(FmColors.Surface)
            .border(1.dp, FmColors.Border.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = title,
            color = FmColors.Accent2,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
        content()
    }
}

@Composable
private fun BannerCard(
    text: String,
    color: Color,
    onDismiss: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .clickable { onDismiss() }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = text, color = FmColors.TextPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Text("×", color = color, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun FmTextInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    onDone: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceAlt)
            .border(1.dp, FmColors.Border, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 11.dp),
    ) {
        if (value.isEmpty()) {
            Text(text = placeholder, color = FmColors.TextMuted, fontSize = 13.sp)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(
                color = FmColors.TextPrimary,
                fontSize = 14.sp,
                fontFamily = VazirmatnFontFamily,
            ),
            cursorBrush = SolidColor(FmColors.Accent),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
            keyboardActions = KeyboardActions(onDone = { onDone() }, onSearch = { onDone() }),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PrimaryActionButton(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (enabled) FmColors.Accent else SurfaceAlt)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (enabled) Color(0xFF0B0F19) else FmColors.TextMuted,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SmallPillButton(
    label: String,
    onClick: () -> Unit,
    highlighted: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (highlighted) FmColors.Accent.copy(alpha = 0.2f) else SurfaceAlt)
            .border(
                width = 1.dp,
                color = if (highlighted) FmColors.Accent else FmColors.Border.copy(alpha = 0.8f),
                shape = RoundedCornerShape(10.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (highlighted) FmColors.Accent2 else FmColors.TextPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DpadButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = FmColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun StatusDot(connected: Boolean) {
    Box(
        modifier = Modifier
            .size(12.dp)
            .clip(CircleShape)
            .background(if (connected) ConnectedGreen else WarningAmber),
    )
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L).toInt()
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    val raw = if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    return PersianFormatters.toPersianDigits(raw)
}

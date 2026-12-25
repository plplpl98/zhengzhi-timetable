package cn.edu.zzy.timetable

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cn.edu.zzy.timetable.ui.components.UpdateDialog
import cn.edu.zzy.timetable.ui.screens.AppearanceScreen
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import cn.edu.zzy.timetable.ui.screens.ExamsScreen
import cn.edu.zzy.timetable.ui.screens.LifeScreen
import cn.edu.zzy.timetable.ui.screens.LoginScreen
import cn.edu.zzy.timetable.ui.screens.SettingsScreen
import cn.edu.zzy.timetable.ui.screens.TimetableScreen
import cn.edu.zzy.timetable.ui.theme.ZzyTimetableTheme
import com.alipay.sdk.app.PayTask
import java.nio.charset.StandardCharsets
import kotlin.concurrent.thread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.runtime.produceState
import androidx.navigation.compose.*
import cn.edu.zzy.timetable.ui.screens.StatsScreen
import cn.edu.zzy.timetable.ui.theme.spacing
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private val viewModel: AppViewModel by viewModels()
    private val nfcAdapter: NfcAdapter? by lazy { NfcAdapter.getDefaultAdapter(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AppRoot(viewModel)
        }
        handleNfcIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNfcIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.checkLocalTerm()
        val adapter = nfcAdapter ?: return
        runCatching {
            adapter.enableReaderMode(
                this,
                { tag -> handleTag(tag) },
                NfcAdapter.FLAG_READER_NFC_A or
                    NfcAdapter.FLAG_READER_NFC_B or
                    NfcAdapter.FLAG_READER_NFC_F or
                    NfcAdapter.FLAG_READER_NFC_V,
                null,
            )
        }
    }

    override fun onPause() {
        super.onPause()
        runCatching { nfcAdapter?.disableReaderMode(this) }
    }

    @Suppress("DEPRECATION")
    private fun handleNfcIntent(intent: Intent?) {
        val tag = intent?.getParcelableExtra(NfcAdapter.EXTRA_TAG) as? Tag ?: return
        handleTag(tag)
    }

    /**
     * 标签里通常写着 `nfc.html?q=<卡号>`（官方 App 的写法），也可能只有 UID。
     * 先尝试系统已缓存的 NDEF 消息；没有缓存再连一次标签读取。
     * 第二次回调会带上卡号，ViewModel 会据此解析沐浴/饮水/洗衣设备。
     */
    private fun handleTag(tag: Tag) {
        val cached = readNdefUri(tag)
        viewModel.onNfcTag(tag.id, cached)
        if (cached != null) return
        thread(name = "nfc-ndef") {
            val uri = readNdefUriFromTech(tag)
            if (uri != null) runOnUiThread { viewModel.onNfcTag(tag.id, uri) }
        }
    }

    private fun readNdefUri(tag: Tag): String? = runCatching {
        Ndef.get(tag)?.cachedNdefMessage?.let(::parseNdefUri)
    }.getOrNull()

    private fun readNdefUriFromTech(tag: Tag): String? = runCatching {
        val ndef = Ndef.get(tag) ?: return@runCatching null
        ndef.connect()
        try {
            ndef.ndefMessage?.let(::parseNdefUri)
        } finally {
            runCatching { ndef.close() }
        }
    }.getOrNull()

    private fun parseNdefUri(message: NdefMessage): String? {
        for (record in message.records) {
            when (record.tnf) {
                NdefRecord.TNF_WELL_KNOWN -> {
                    if (record.type.contentEquals(NdefRecord.RTD_URI)) {
                        val payload = record.payload
                        if (payload.isEmpty()) continue
                        val prefix = URI_PREFIXES.getOrNull(payload[0].toInt() and 0xFF).orEmpty()
                        return prefix + String(
                            payload,
                            1,
                            payload.size - 1,
                            StandardCharsets.UTF_8,
                        )
                    }
                    if (record.type.contentEquals(NdefRecord.RTD_TEXT)) {
                        val payload = record.payload
                        if (payload.isEmpty()) continue
                        val status = payload[0].toInt() and 0xFF
                        val start = 1 + (status and 0x3F)
                        if (start <= payload.size) {
                            val charset = if (status and 0x80 != 0) {
                                StandardCharsets.UTF_16
                            } else {
                                StandardCharsets.UTF_8
                            }
                            return String(payload, start, payload.size - start, charset)
                        }
                    }
                }

                NdefRecord.TNF_ABSOLUTE_URI -> {
                    return String(record.payload, StandardCharsets.UTF_8)
                }
            }
        }
        return null
    }

    companion object {
        /** NFC URI 记录的标准前缀表（NFC Forum URI RTD）。 */
        private val URI_PREFIXES = arrayOf(
            "", "http://www.", "https://www.", "http://", "https://",
            "tel:", "mailto:", "ftp://anonymous:anonymous@", "ftp://ftp.", "ftps://",
            "sftp://", "smb://", "nfs://", "ftp://", "dav://", "news:",
            "telnet://", "imap:", "rtsp://", "urn:", "pop:", "sip:", "sips:",
            "tftp:", "btspp://", "btl2cap://", "btgoep://", "tcpobex://",
            "irdaobex://", "file://", "urn:epc:id:", "urn:epc:tag:",
            "urn:epc:pat:", "urn:epc:raw:", "urn:epc:", "urn:nfc:",
        )
    }
}

internal enum class Page(val label: String, val icon: ImageVector? = null) {
    WEEK("课程表", Icons.Outlined.CalendarMonth),
    DAY("日程", Icons.Outlined.EventNote),
    STATS("统计", Icons.Outlined.BarChart),
    PROFILE("我的", Icons.Outlined.Person),
    EXAMS("考试"), APPEARANCE("外观"), LIFE("生活");

    val primary get() = icon != null
}

internal val tabs = Page.entries.filter { it.primary }

@Composable
private fun AppRoot(viewModel: AppViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    LaunchedEffect(state.loggedIn, state.message?.id) {
        val message = state.message
        if (state.loggedIn && message != null) {
            snackbarHostState.showSnackbar(
                message = message.text,
                duration = if (message.isError) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            viewModel.consumeMessage(message.id)
        }
    }

    // 充值下单成功后，把服务端返回的 orderInfo 交给支付宝 SDK。
    LaunchedEffect(state.ilife.pendingAlipay) {
        val orderInfo = state.ilife.pendingAlipay ?: return@LaunchedEffect
        val activity = context.findActivity() ?: return@LaunchedEffect
        viewModel.launchAlipay(orderInfo) {
            withContext(Dispatchers.IO) {
                val result = PayTask(activity).payV2(orderInfo, true)
                result?.get("resultStatus").orEmpty() to result?.get("memo")
            }
        }
    }

    BackHandler(enabled = state.binding) {
        viewModel.cancelBinding()
    }

    ZzyTimetableTheme(
        mode = state.themeMode,
        palette = state.themePalette,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            val useRail = maxWidth >= 600.dp
            when {
                state.booting -> BootScreen()

                !state.loggedIn || state.binding -> LoginScreen(
                    state = state,
                    onLogin = viewModel::login,
                    onRefreshCaptcha = viewModel::refreshCaptcha,
                    onSkip = viewModel::skipLogin,
                    onBackToLocal = viewModel::cancelBinding,
                )

                else -> MainShell(state, viewModel, snackbarHostState, useRail)
            }
            if (state.updateDialogVisible && state.updateAvailable != null) {
                UpdateDialog(
                    info = state.updateAvailable!!,
                    onDownload = viewModel::downloadUpdate,
                    onOpenLink = viewModel::openUpdateLink,
                    downloading = state.updateDownloading,
                    progress = state.updateProgress,
                    installMessage = state.updateInstallMessage,
                    onDismiss = viewModel::dismissUpdate,
                )
            }
        }
    }
}

@Composable
private fun MainShell(state: MainUiState, viewModel: AppViewModel, snackbarHostState: SnackbarHostState, useRail: Boolean) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val page = entry?.destination?.route?.let { Page.valueOf(it) } ?: Page.WEEK
    val today by produceState(LocalDate.now()) {
        while (true) {
            value = LocalDate.now()
            delay(60_000)
        }
    }
    var day by rememberSaveable(today.toEpochDay()) { mutableStateOf(today.dayOfWeek.value) }
    fun open(target: Page) {
        if (target == page) return
        nav.navigate(target.name) {
            launchSingleTop = true
            if (target.primary) {
                popUpTo(Page.WEEK.name) { saveState = true }
                restoreState = true
            }
        }
    }
    val haptics = LocalHapticFeedback.current
    // NFC can request the device screen even when it isn't a navigation tab.
    LaunchedEffect(state.tab) {
        if (state.tab == MainTab.LIFE) {
            open(Page.LIFE)
            viewModel.navigate(MainTab.TIMETABLE)
        }
    }
    val scheme = MaterialTheme.colorScheme
    val space = MaterialTheme.spacing
    Scaffold(
        containerColor = scheme.background,
        topBar = {
            Row(
                Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(horizontal = space.screen, vertical = space.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!page.primary) IconButton(onClick = { nav.popBackStack() }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "返回")
                }
                Column(Modifier.weight(1f)) {
                    Text(if (page == Page.WEEK) "我的课程" else page.label, style = MaterialTheme.typography.titleLarge)
                    if (page == Page.WEEK) {
                        Text(today.format(DateTimeFormatter.ofPattern("M月d日  EEEE", Locale.CHINA)) + "  ·  第${state.currentWeek}周",
                            style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                    }
                }
                if (page == Page.WEEK) IconButton(onClick = { open(Page.PROFILE) }) {
                    Icon(Icons.Outlined.Settings, "打开设置")
                }
            }
        },
        bottomBar = {
            if (!useRail && page.primary) NavigationBar(containerColor = scheme.surface, tonalElevation = 0.dp) {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = page == tab, onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            open(tab)
                        },
                        icon = { NavIcon(requireNotNull(tab.icon), page == tab) },
                        label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = scheme.primary,
                            selectedTextColor = scheme.primary, indicatorColor = scheme.primaryContainer),
                    )
                }
            }
        },
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                val error = state.message?.isError == true
                Snackbar(
                    snackbarData = data,
                    containerColor = if (error) MaterialTheme.colorScheme.errorContainer
                    else MaterialTheme.colorScheme.inverseSurface,
                    contentColor = if (error) MaterialTheme.colorScheme.onErrorContainer
                    else MaterialTheme.colorScheme.inverseOnSurface,
                    actionColor = if (error) MaterialTheme.colorScheme.onErrorContainer
                    else MaterialTheme.colorScheme.inversePrimary,
                )
            }
        },
    ) { padding ->
        Row(Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize()) {
            if (useRail && page.primary) NavigationRail(containerColor = scheme.surface) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    tabs.forEach { tab ->
                        NavigationRailItem(selected = page == tab, onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            open(tab)
                        },
                            icon = { NavIcon(requireNotNull(tab.icon), page == tab) }, label = { Text(tab.label) },
                            colors = NavigationRailItemDefaults.colors(selectedIconColor = scheme.primary,
                                selectedTextColor = scheme.primary, indicatorColor = scheme.primaryContainer))
                    }
                }
            }
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                NavHost(nav, startDestination = Page.WEEK.name,
                    modifier = Modifier.widthIn(max = if (page == Page.WEEK) 1080.dp else 720.dp).fillMaxSize(),
                    enterTransition = { fadeIn(tween(150)) }, exitTransition = { fadeOut(tween(100)) },
                ) {
                    listOf(Page.WEEK, Page.DAY).forEach { destination ->
                        composable(destination.name) {
                            TimetableScreen(
                                agenda = destination == Page.DAY,
                                selectedDay = day, onSelectDay = { day = it }, onOpenAgenda = { open(Page.DAY) },
                                state = state,
                                onPreviousWeek = viewModel::previousWeek,
                                onNextWeek = viewModel::nextWeek,
                                onCurrentWeek = viewModel::goToCurrentWeek,
                                onRefresh = viewModel::refresh,
                                onSelectWeek = viewModel::selectWeek,
                                onSaveCourse = viewModel::saveCourse,
                                onDeleteCourse = viewModel::deleteCourse,
                            )
                        }
                    }
                    composable(Page.STATS.name) { StatsScreen(state, viewModel::selectWeek) }
                    composable(Page.APPEARANCE.name) {
                        AppearanceScreen(state.themeMode, state.themePalette, viewModel::setThemeMode, viewModel::setThemePalette)
                    }
                    composable(Page.EXAMS.name) {
                        ExamsScreen(state, viewModel::saveExam, viewModel::deleteExam)
                    }
                    composable(Page.LIFE.name) {
                        LifeScreen(
                            state = state,
                            onRefresh = viewModel::refreshLife,
                            onRefreshCaptcha = viewModel::refreshLifeCaptcha,
                            onSendSms = viewModel::sendLifeSms,
                            onLogin = viewModel::loginLife,
                            onToggleDevice = viewModel::toggleLifeDevice,
                            onStopActiveDevice = viewModel::stopActiveLifeDevice,
                            onForgetActiveDevice = viewModel::forgetActiveLifeDevice,
                            onToggleNfcDevice = viewModel::toggleNfcDevice,
                            onScannedDevice = viewModel::onScannedDevice,
                            onRefreshProducts = viewModel::refreshLifeProducts,
                            onSelectProduct = viewModel::selectLifeProduct,
                            onCreateOrder = viewModel::createLifeOrder,
                            onVerifyOrder = viewModel::verifyLifeOrder,
                            onCancelOrder = viewModel::cancelLifeOrder,
                            onOpenOfficial = viewModel::openOfficialIlife,
                            onClearNfc = viewModel::clearNfc,
                            onLogout = viewModel::logoutLife,
                        )
                    }
                    composable(Page.PROFILE.name) {
                        SettingsScreen(
                            state = state,
                            onSelectTerm = viewModel::selectTerm,
                            onDownloadTerm = viewModel::downloadTerm,
                            onSetStartDate = viewModel::setStartDate,
                            onToggleWeekend = viewModel::toggleWeekend,
                            onRefresh = viewModel::refresh,
                            onCheckUpdates = { viewModel.checkForUpdates(manual = true) },
                            onLogout = viewModel::logout,
                            onBindAccount = viewModel::bindAccount,
                            onForgetPassword = viewModel::forgetPassword,
                            onSaveClassTimes = viewModel::saveClassTimes,
                            onSaveWeeks = viewModel::saveWeeksInTerm,
                            onRestoreCourse = viewModel::restoreCourse,
                            onOpenAppearance = { open(Page.APPEARANCE) },
                            onOpenExams = { open(Page.EXAMS) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BootScreen() {
    val pulse by rememberInfiniteTransition(label = "载入").animateFloat(
        initialValue = 0.30f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "载入骨架透明度",
    )
    val skeleton = MaterialTheme.colorScheme.surfaceContainerHigh
    Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(72.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Image(
                        painter = painterResource(R.drawable.ic_brand_mark),
                        contentDescription = null,
                        modifier = Modifier.size(54.dp),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "郑职课表",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(18.dp))
            Column(Modifier.fillMaxWidth(0.72f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(3) { Box(Modifier.weight(1f).height(16.dp).background(skeleton.copy(alpha = pulse), RoundedCornerShape(6.dp))) }
                }
                repeat(2) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(3) { Box(Modifier.weight(1f).height(52.dp).background(skeleton.copy(alpha = pulse), RoundedCornerShape(10.dp))) }
                    }
                }
            }
        }
    }
}
/** 底部导航 / 侧边导航图标：选中时轻微放大，配合触感确认。 */
@Composable
private fun NavIcon(icon: ImageVector, selected: Boolean) {
    val scale by animateFloatAsState(if (selected) 1.10f else 1f, tween(180), label = "导航图标缩放")
    Icon(icon, null, Modifier.graphicsLayer { scaleX = scale; scaleY = scale })
}
/** 从 Compose 的 Context 包装链里取出 Activity，供支付宝 SDK 调起收银台。 */
private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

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
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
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
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cn.edu.zzy.timetable.ui.components.UpdateDialog
import cn.edu.zzy.timetable.ui.components.GlassNavigationBar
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

private enum class MainDestination(
    val tab: MainTab,
    val label: String,
    val icon: ImageVector,
    val title: String = label,
) {
    TIMETABLE(MainTab.TIMETABLE, "课表", Icons.Rounded.CalendarMonth, "郑职课表"),
    EXAMS(MainTab.EXAMS, "考试", Icons.Rounded.Event),
    // 生活模块暂时隐藏，保留 MainTab.LIFE 与 LifeScreen 以便后续恢复。
    SETTINGS(MainTab.SETTINGS, "我的", Icons.Rounded.Person),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppRoot(viewModel: AppViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val tabState = rememberSaveableStateHolder()
    var appearanceOpen by rememberSaveable { mutableStateOf(false) }
    val showAppearance = state.loggedIn && !state.binding && state.tab == MainTab.SETTINGS && appearanceOpen
    LaunchedEffect(state.loggedIn, state.tab) {
        if (!state.loggedIn || state.tab != MainTab.SETTINGS) appearanceOpen = false
    }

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

    BackHandler(enabled = state.loggedIn && !showAppearance && state.tab != MainTab.TIMETABLE) {
        viewModel.navigate(MainTab.TIMETABLE)
    }
    BackHandler(enabled = showAppearance) { appearanceOpen = false }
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

                else -> Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    topBar = {
                        TopAppBar(
                            navigationIcon = {
                                if (showAppearance) IconButton(onClick = { appearanceOpen = false }) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回我的")
                                }
                            },
                            title = {
                                Column {
                                    Text(
                                        text = if (showAppearance) "外观" else
                                            MainDestination.entries.firstOrNull { it.tab == state.tab }?.title ?: "郑职课表",
                                        style = MaterialTheme.typography.titleLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (state.tab == MainTab.TIMETABLE) {
                                        Text(
                                            text = if (state.localMode) {
                                                "手动模式"
                                            } else {
                                                state.session?.studentName?.takeIf { it.isNotBlank() }
                                                    ?: "已登录教务"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            },
                            actions = {
                                if (state.tab == MainTab.TIMETABLE) {
                                    when {
                                        state.syncing -> Box(
                                            modifier = Modifier.size(48.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(22.dp),
                                                strokeWidth = 2.dp,
                                            )
                                        }
                                        state.localMode -> IconButton(onClick = viewModel::bindAccount) {
                                            Icon(
                                                Icons.AutoMirrored.Rounded.Login,
                                                contentDescription = "登录教务同步",
                                            )
                                        }
                                        else -> IconButton(onClick = viewModel::refresh) {
                                            Icon(Icons.Rounded.Refresh, contentDescription = "同步课表")
                                        }
                                    }
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background,
                            ),
                        )
                    },
                    bottomBar = {
                        if (!useRail && !showAppearance) {
                            val destinations = MainDestination.entries
                            GlassNavigationBar(
                                labels = destinations.map { it.label },
                                icons = destinations.map { it.icon },
                                selectedIndex = destinations.indexOfFirst { it.tab == state.tab }.coerceAtLeast(0),
                                onSelect = { viewModel.navigate(destinations[it].tab) },
                            )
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
                    Row(Modifier.padding(padding).fillMaxSize()) {
                        if (useRail && !showAppearance) {
                            NavigationRail(
                                modifier = Modifier.fillMaxHeight(),
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    MainDestination.entries.forEach { destination ->
                                        NavigationRailItem(
                                            selected = state.tab == destination.tab,
                                            onClick = { viewModel.navigate(destination.tab) },
                                            icon = { Icon(destination.icon, contentDescription = null) },
                                            label = { Text(destination.label, maxLines = 1) },
                                        )
                                    }
                                }
                            }
                        }
                        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                            val contentWidth = if (state.tab == MainTab.TIMETABLE) 1080.dp else 680.dp
                            Box(Modifier.widthIn(max = contentWidth).fillMaxSize()) {
                                if (showAppearance) {
                                    AppearanceScreen(state.themeMode, state.themePalette, viewModel::setThemeMode, viewModel::setThemePalette)
                                } else tabState.SaveableStateProvider(state.tab.name) {
                                        when (state.tab) {
                                            MainTab.TIMETABLE -> TimetableScreen(
                                                state = state,
                                                onPreviousWeek = viewModel::previousWeek,
                                                onNextWeek = viewModel::nextWeek,
                                                onCurrentWeek = viewModel::goToCurrentWeek,
                                                onRefresh = viewModel::refresh,
                                                onSelectWeek = viewModel::selectWeek,
                                                onSaveCourse = viewModel::saveCourse,
                                                onDeleteCourse = viewModel::deleteCourse,
                                            )

                                            MainTab.EXAMS -> ExamsScreen(
                                                state = state,
                                                onSaveExam = viewModel::saveExam,
                                                onDeleteExam = viewModel::deleteExam,
                                            )

                                            MainTab.AFFAIRS -> Unit

                                            MainTab.LIFE -> LifeScreen(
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

                                            MainTab.SETTINGS -> SettingsScreen(
                                                state = state,
                                                onSelectTerm = viewModel::selectTerm,
                                                onSetStartDate = viewModel::setStartDate,
                                                onToggleWeekend = viewModel::toggleWeekend,
                                                onRefresh = viewModel::refresh,
                                                onCheckUpdates = { viewModel.checkForUpdates(manual = true) },
                                                onLogout = viewModel::logout,
                                                onBindAccount = viewModel::bindAccount,
                                                onSaveClassTimes = viewModel::saveClassTimes,
                                                onSaveWeeks = viewModel::saveWeeksInTerm,
                                                onRestoreCourse = viewModel::restoreCourse,
                                                onOpenAppearance = { appearanceOpen = true },
                                            )
                                        }
                                }
                            }
                        }
                    }
                }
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
private fun BootScreen() {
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
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                strokeWidth = 2.5.dp,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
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

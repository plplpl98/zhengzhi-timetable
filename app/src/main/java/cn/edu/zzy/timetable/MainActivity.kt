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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import cn.edu.zzy.timetable.ui.screens.AffairsScreen
import cn.edu.zzy.timetable.ui.screens.ExamsScreen
import cn.edu.zzy.timetable.ui.screens.LeaveFormDialog
import cn.edu.zzy.timetable.ui.screens.LeaveFormPreviewDialog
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
    AFFAIRS(MainTab.AFFAIRS, "学工", Icons.Rounded.School),
    LIFE(MainTab.LIFE, "生活", Icons.Rounded.Wallet, "惠生活798"),
    SETTINGS(MainTab.SETTINGS, "我的", Icons.Rounded.Person),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppRoot(viewModel: AppViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    // 仅 Debug 构建用于请假表单 UI 自检，正式包不会走到这里。
    var debugPreview by remember { mutableStateOf(BuildConfig.DEBUG) }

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
        val result = withContext(Dispatchers.IO) {
            runCatching { PayTask(activity).payV2(orderInfo, true) }.getOrNull()
        }
        viewModel.onAlipayResult(
            orderInfo,
            result?.get("resultStatus").orEmpty(),
            result?.get("memo"),
        )
    }

    BackHandler(enabled = state.loggedIn && state.tab != MainTab.TIMETABLE) {
        viewModel.navigate(MainTab.TIMETABLE)
    }
    BackHandler(enabled = state.binding) {
        viewModel.cancelBinding()
    }

    ZzyTimetableTheme(
        mode = state.themeMode,
        palette = state.themePalette,
    ) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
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
                        title = {
                            Column {
                                Text(
                                    text = MainDestination.entries.first { it.tab == state.tab }.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (state.tab == MainTab.TIMETABLE) {
                                    Text(
                                        text = listOfNotNull(
                                            if (state.localMode) "本地模式" else
                                                state.session?.studentName?.takeIf { it.isNotBlank() },
                                            "第 ${state.selectedWeek} 周",
                                        ).joinToString(" · "),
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
                    val colors = MaterialTheme.colorScheme
                    val itemColors = NavigationBarItemDefaults.colors(
                        selectedIconColor = colors.onPrimaryContainer,
                        selectedTextColor = colors.onSurface,
                        indicatorColor = colors.primaryContainer,
                        unselectedIconColor = colors.onSurfaceVariant,
                        unselectedTextColor = colors.onSurfaceVariant,
                    )
                    NavigationBar(containerColor = colors.surfaceContainer) {
                        MainDestination.entries.forEach { destination ->
                            NavigationBarItem(
                                selected = state.tab == destination.tab,
                                onClick = { viewModel.navigate(destination.tab) },
                                icon = { Icon(destination.icon, contentDescription = null) },
                                label = {
                                    Text(
                                        text = destination.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                colors = itemColors,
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
                Box(Modifier.padding(padding).fillMaxSize()) {
                    when (state.tab) {
                        MainTab.TIMETABLE -> TimetableScreen(
                            state = state,
                            onPreviousWeek = viewModel::previousWeek,
                            onNextWeek = viewModel::nextWeek,
                            onCurrentWeek = viewModel::goToCurrentWeek,
                            onRefresh = viewModel::refresh,
                            onSelectWeek = viewModel::selectWeek,
                            onBindAccount = viewModel::bindAccount,
                            onSaveCourse = viewModel::saveCourse,
                            onDeleteCourse = viewModel::deleteCourse,
                        )

                        MainTab.EXAMS -> ExamsScreen(
                            state = state,
                            onSaveExam = viewModel::saveExam,
                            onDeleteExam = viewModel::deleteExam,
                        )

                        MainTab.AFFAIRS -> AffairsScreen(
                            state = state,
                            onLogin = viewModel::loginAffairs,
                            onRefresh = viewModel::refreshAffairs,
                            onOpenForm = viewModel::openLeaveForm,
                            onSubmit = viewModel::submitLeave,
                            onCloseForm = viewModel::closeLeaveForm,
                            onLogout = viewModel::logoutAffairs,
                        )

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
                            onSetThemeMode = viewModel::setThemeMode,
                            onSetThemePalette = viewModel::setThemePalette,
                        )
                    }
                }
            }
        }

        // 请假申请表单放在最外层 Box 里当作全屏浮层渲染（不是 Dialog 窗口），
        // 这样它能盖住底部导航栏，并使用 Activity 窗口的 inset 正常留出系统栏间距。
        val affairsForm = state.affairs.form
        if (affairsForm != null) {
            LeaveFormDialog(
                form = affairsForm,
                submitting = state.affairs.submitting,
                submitError = state.affairs.error,
                onDismiss = viewModel::closeLeaveForm,
                onSubmit = viewModel::submitLeave,
            )
        }

        if (debugPreview) {
            LeaveFormPreviewDialog(onDismiss = { debugPreview = false })
        }

        if (state.updateDialogVisible && state.updateAvailable != null) {
            UpdateDialog(
                info = state.updateAvailable!!,
                onDownload = viewModel::downloadUpdate,
                onDismiss = viewModel::dismissUpdate,
            )
        }
    }
    }
}

@Composable
private fun BootScreen() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(72.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(40.dp),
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

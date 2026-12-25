package cn.edu.zzy.timetable

import cn.edu.zzy.timetable.data.TermSync

import android.app.Application
import android.provider.Settings
import cn.edu.zzy.timetable.net.UpdateInstaller
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cn.edu.zzy.timetable.data.affairs.AffairsAuthException
import cn.edu.zzy.timetable.data.affairs.AffairsClient
import cn.edu.zzy.timetable.data.affairs.AffairsRepository
import cn.edu.zzy.timetable.data.affairs.AffairsUiState
import cn.edu.zzy.timetable.data.affairs.LeaveForm
import cn.edu.zzy.timetable.data.ClassTimeDefaults
import cn.edu.zzy.timetable.data.Course
import cn.edu.zzy.timetable.data.Exam
import cn.edu.zzy.timetable.data.SectionTime
import cn.edu.zzy.timetable.data.SessionInfo
import cn.edu.zzy.timetable.data.TermCalendar
import cn.edu.zzy.timetable.data.TermOption
import cn.edu.zzy.timetable.data.ThemeMode
import cn.edu.zzy.timetable.data.ThemePalette
import cn.edu.zzy.timetable.data.Timetable
import cn.edu.zzy.timetable.data.TimetableRepository
import cn.edu.zzy.timetable.data.UpdateInfo
import cn.edu.zzy.timetable.data.ilife.DeviceIdParser
import cn.edu.zzy.timetable.data.ilife.IlifeDevice
import cn.edu.zzy.timetable.data.ilife.IlifeProduct
import cn.edu.zzy.timetable.data.ilife.IlifeRepository
import cn.edu.zzy.timetable.data.ilife.IlifeTagDevice
import cn.edu.zzy.timetable.data.ilife.IlifeUiState
import cn.edu.zzy.timetable.net.UpdateChecker
import cn.edu.zzy.timetable.net.UpdateResult
import cn.edu.zzy.timetable.net.ZfClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate

enum class MainTab { TIMETABLE, EXAMS, AFFAIRS, LIFE, SETTINGS }

data class UiMessage(
    val id: Long = System.nanoTime(),
    val text: String,
    val isError: Boolean = false,
)

data class MainUiState(
    val booting: Boolean = true,
    val loggedIn: Boolean = false,
    /** 跳过登录，只使用本地手动课表。 */
    val localMode: Boolean = false,
    /** 正在从本地模式进入登录页绑定教务账号。 */
    val binding: Boolean = false,
    val session: SessionInfo? = null,
    val passwordSaved: Boolean = false,
    val cachedTerms: Set<TermOption> = emptySet(),
    val timetable: Timetable? = null,
    val selectedYear: Int = 0,
    val selectedTerm: Int = 0,
    val selectedWeek: Int = 1,
    val showWeekend: Boolean = false,
    /** 自定义作息时间。 */
    val classTimes: List<SectionTime> = ClassTimeDefaults.times,
    /** 当前学期手动记录的考试。 */
    val exams: List<Exam> = emptyList(),
    val syncing: Boolean = false,
    val loginBusy: Boolean = false,
    val loginError: String? = null,
    val captchaImage: ByteArray? = null,
    val message: UiMessage? = null,
    val tab: MainTab = MainTab.TIMETABLE,
    val updateChecking: Boolean = false,
    val updateDownloading: Boolean = false,
    val updateProgress: Int? = null,
    val updateInstallMessage: String? = null,
    val updateAvailable: UpdateInfo? = null,
    val updateDialogVisible: Boolean = false,
    /** 惠生活798 页面状态。 */
    val ilife: IlifeUiState = IlifeUiState(),
    /** 学工（请假等）页面状态。 */
    val affairs: AffairsUiState = AffairsUiState(),
    /** 明暗模式与主题色。 */
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themePalette: ThemePalette = ThemePalette.INDIGO,
) {
    val maxWeek: Int get() = timetable?.maxWeek ?: 20
    val currentWeek: Int
        get() = TermCalendar.currentWeek(timetable?.startDate, maxWeek)
}

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = TimetableRepository(application)
    private val ilifeRepository = IlifeRepository(application)
    private val affairsRepository by lazy { AffairsRepository(application) }
    private val initialTerm = TermSync.active(LocalDate.now(), emptyList())

    private val _state = MutableStateFlow(
        MainUiState(
            selectedYear = initialTerm.year,
            selectedTerm = initialTerm.term,
            selectedWeek = 1,
        ),
    )
    val state: StateFlow<MainUiState> = _state.asStateFlow()

    private var pendingLogin: TimetableRepository.PendingLogin? = null
    private var syncJob: Job? = null
    private var lastLocalCheck: LocalDate? = null
    private var skippedUpdateVersion: Long = 0L
    private var lifeSession = 0L
    private var lifeTagRequest = 0L

    init {
        boot()
    }

    private fun boot() {
        viewModelScope.launch {
            val stored = repository.preferences.load()
            val current = TermSync.active(LocalDate.now(), stored.termTimetables.values)
            val year = stored.selectedYear.takeIf { it > 0 } ?: current.year
            val term = stored.selectedTerm.takeIf { it > 0 } ?: current.term
            val localMode = stored.localMode
            val timetable = stored.timetable
                ?: if (localMode) repository.ensureLocalTimetable(year, term) else null
            val loggedIn = stored.canOpenTimetable
            skippedUpdateVersion = stored.skippedUpdateVersion

            val selectedWeek = timetable?.let {
                TermCalendar.currentWeek(it.startDate, it.maxWeek)
            } ?: 1

            _state.value = _state.value.copy(
                booting = false,
                loggedIn = loggedIn,
                passwordSaved = stored.hasCredentials,
                cachedTerms = stored.cachedTerms,
                localMode = localMode,
                binding = false,
                session = if (loggedIn && !localMode) {
                    SessionInfo(
                        username = stored.username,
                        studentName = stored.studentName,
                        baseUrl = stored.baseUrl.ifBlank { BuildConfig.DEFAULT_SCHOOL_URL },
                    )
                } else null,
                timetable = timetable,
                selectedYear = year,
                selectedTerm = term,
                selectedWeek = selectedWeek,
                showWeekend = stored.showWeekend,
                classTimes = stored.classTimes,
                exams = stored.examsFor(year, term),
                ilife = IlifeUiState(
                    loggedIn = stored.ilife.loggedIn,
                    phone = stored.ilife.phone,
                    uid = stored.ilife.uid,
                    name = stored.ilife.name,
                    activeDevice = stored.ilife.activeDevice,
                    rechargeBillId = stored.ilife.pendingRecharge?.orderId.orEmpty(),
                    rechargeAmount = stored.ilife.pendingRecharge?.amount ?: 0.0,
                ),
                themeMode = stored.themeMode,
                themePalette = stored.themePalette,
            )

            checkLocalTerm()
            maybeAutoCheckUpdates(stored.lastUpdateCheckAt)
        }
    }

    /**
     * 启动时静默检查更新：距上次检查超过 [AUTO_UPDATE_INTERVAL_MS] 才请求，
     * 失败不打扰用户，发现新版本才弹更新对话框。
     */
    private fun maybeAutoCheckUpdates(lastCheckAt: Long) {
        if (lastCheckAt > 0 && System.currentTimeMillis() - lastCheckAt < AUTO_UPDATE_INTERVAL_MS) return
        checkForUpdates(manual = false)
    }

    fun navigate(tab: MainTab) {
        if (tab == MainTab.AFFAIRS) return // Hidden in 2.0; keep stored data intact.
        _state.value = _state.value.copy(tab = tab)
        if (tab == MainTab.LIFE) loadLifeIfNeeded()
    }

    fun consumeMessage(id: Long) {
        if (_state.value.message?.id == id) {
            _state.value = _state.value.copy(message = null)
        }
    }

    /** 跳过登录，进入本地手动排课。 */
    fun skipLogin() {
        if (_state.value.loginBusy) return
        viewModelScope.launch {
            val current = TermOption.current()
            val s = _state.value
            val year = s.selectedYear.takeIf { it > 0 } ?: current.year
            val term = s.selectedTerm.takeIf { it > 0 } ?: current.term
            val timetable = repository.ensureLocalTimetable(year, term)
            repository.setLocalMode(true)
            repository.saveSelection(year, term)
            val week = TermCalendar.currentWeek(timetable.startDate, timetable.maxWeek)
            _state.value = s.copy(
                booting = false,
                loggedIn = true,
                localMode = true,
                binding = false,
                session = null,
                timetable = timetable,
                selectedYear = year,
                selectedTerm = term,
                selectedWeek = week,
                exams = repository.examsFor(year, term),
                loginBusy = false,
                loginError = null,
                captchaImage = null,
                tab = MainTab.TIMETABLE,
                message = UiMessage(text = "已进入手动模式，点 + 添加课程"),
            )
        }
    }

    /** 从本地模式打开登录页，绑定教务账号。 */
    fun bindAccount() {
        val s = _state.value
        if (s.loginBusy || s.syncing || s.booting) return
        _state.value = s.copy(
            binding = true,
            loggedIn = false,
            loginError = null,
            captchaImage = null,
        )
    }

    /** 放弃绑定，回到本地课表。 */
    fun cancelBinding() {
        val s = _state.value
        if (s.loginBusy) return
        _state.value = s.copy(
            binding = false,
            loggedIn = s.session != null || s.timetable != null || s.localMode,
            loginError = null,
            captchaImage = null,
        )
    }

    fun forgetPassword() {
        viewModelScope.launch {
            repository.preferences.forgetPassword()
            _state.update { it.copy(passwordSaved = false, message = UiMessage(text = "已删除本机教务密码，已缓存课表不受影响")) }
        }
    }

    fun login(baseUrl: String, username: String, password: String, captcha: String?, rememberPassword: Boolean) {
        if (_state.value.loginBusy) return
        val user = username.trim()
        val base = baseUrl.trim().ifBlank { BuildConfig.DEFAULT_SCHOOL_URL }
        if (user.isBlank() || password.isBlank()) {
            _state.value = _state.value.copy(loginError = "请输入学号和密码")
            return
        }

        val existing = _state.value.session
        if (existing != null && (user != existing.username ||
                runCatching { ZfClient.normalizeBaseUrl(base) }.getOrNull() != existing.baseUrl)) {
            _state.update { it.copy(loginError = "重新认证须使用原账号和学校地址。如需更换账号，请先退出并清除原账号数据。") }
            return
        }
        _state.value = _state.value.copy(loginBusy = true, loginError = null)
        viewModelScope.launch {
            val outcome = repository.signIn(
                baseUrl = base,
                username = user,
                password = password,
                rememberPassword = rememberPassword,
                captcha = captcha,
                pending = pendingLogin,
                year = _state.value.selectedYear,
                term = _state.value.selectedTerm,
                previous = _state.value.timetable,
            )
            when (outcome) {
                is TimetableRepository.SignInOutcome.NeedCaptcha -> {
                    pendingLogin = outcome.pending
                    _state.value = _state.value.copy(
                        loginBusy = false,
                        loginError = outcome.message,
                        captchaImage = outcome.image,
                    )
                }

                is TimetableRepository.SignInOutcome.Success -> {
                    pendingLogin = null
                    completeLogin(base, user, outcome, rememberPassword)
                }

                is TimetableRepository.SignInOutcome.Failed -> {
                    pendingLogin = null
                    _state.value = _state.value.copy(
                        loginBusy = false,
                        loginError = outcome.message,
                        captchaImage = null,
                    )
                }
            }
        }
    }

    fun refreshCaptcha() {
        val pending = pendingLogin ?: return
        viewModelScope.launch {
            val image = repository.refreshCaptcha(pending)
            _state.value = _state.value.copy(
                captchaImage = image,
                loginError = if (image == null) "验证码加载失败，请重试" else _state.value.loginError,
            )
        }
    }

    fun refresh() {
        if (_state.value.syncing) return
        if (_state.value.localMode) {
            _state.value = _state.value.copy(
                message = UiMessage(text = "当前为手动模式，登录教务后即可自动同步", isError = true),
            )
            return
        }
        val current = _state.value
        syncWith(current.selectedYear, current.selectedTerm, userInitiated = true)
    }

    fun checkLocalTerm() {
        val current = _state.value
        if (!current.loggedIn || current.localMode || current.booting || current.binding || current.syncing) return
        val today = LocalDate.now()
        if (lastLocalCheck == today) return
        lastLocalCheck = today
        openLocalTerm(null)
    }

    fun selectTerm(option: TermOption) = openLocalTerm(option)

    // Only called by the explicit network confirmation in the semester picker.
    fun downloadTerm(option: TermOption) {
        val current = _state.value
        if (!current.loggedIn || current.localMode || current.syncing || current.binding || current.booting) return
        _state.value = current.copy(syncing = true)
        syncJob = viewModelScope.launch {
            val stored = repository.preferences.load()
            val result = repository.sync(stored, option.year, option.term)
            if (result is TimetableRepository.SyncOutcome.Success) {
                val active = TermSync.active(LocalDate.now(), stored.termTimetables.values)
                repository.preferences.pinTerm(option.takeUnless { it == active })
            }
            applySyncOutcome(result, userInitiated = true, resetWeek = true)
        }
    }

    private fun openLocalTerm(requested: TermOption?) {
        val current = _state.value
        if (current.syncing) return
        _state.value = current.copy(syncing = true)
        syncJob = viewModelScope.launch {
            val stored = repository.preferences.load()
            val today = LocalDate.now()
            val option = requested ?: TermSync.cachedTarget(stored, today) ?: run {
                _state.update { it.copy(syncing = false) }
                return@launch
            }
            val switching = option.year != current.selectedYear || option.term != current.selectedTerm
            val cached = stored.timetableFor(option.year, option.term)
            if (cached != null && !current.localMode) {
                val active = TermSync.active(today, stored.termTimetables.values)
                repository.preferences.pinTerm(option.takeUnless { it == active })
            }
            if (switching && (cached != null || current.localMode)) {
                val timetable = cached ?: repository.ensureLocalTimetable(option.year, option.term)
                repository.saveSelection(option.year, option.term)
                _state.value = _state.value.copy(
                    syncing = false,
                    cachedTerms = stored.cachedTerms + option,
                    timetable = timetable,
                    selectedYear = option.year,
                    selectedTerm = option.term,
                    selectedWeek = TermCalendar.currentWeek(timetable.startDate, timetable.maxWeek),
                    exams = stored.examsFor(option.year, option.term),
                    message = UiMessage(text = "已切换到${option.label}"),
                )
            } else {
                _state.update { it.copy(syncing = false) }
            }
        }
    }

    fun setStartDate(date: LocalDate) {
        val timetable = _state.value.timetable ?: return
        viewModelScope.launch {
            val updated = repository.saveStartDate(timetable, date)
            _state.value = _state.value.copy(
                timetable = updated,
                selectedWeek = TermCalendar.currentWeek(updated.startDate, updated.maxWeek),
                message = UiMessage(text = "开学日期已校准为 ${TermCalendar.formatChinese(date)}"),
            )
        }
    }

    fun toggleWeekend(show: Boolean) {
        _state.value = _state.value.copy(showWeekend = show)
        viewModelScope.launch { repository.saveShowWeekend(show) }
    }

    fun setThemeMode(mode: ThemeMode) {
        _state.value = _state.value.copy(themeMode = mode)
        viewModelScope.launch { repository.preferences.saveThemeMode(mode) }
    }

    fun setThemePalette(palette: ThemePalette) {
        _state.value = _state.value.copy(themePalette = palette)
        viewModelScope.launch { repository.preferences.saveThemePalette(palette) }
    }

    /** 新增或编辑课程；编辑教务同步来的课程会转成本地课程。 */
    fun saveCourse(original: Course?, draft: Course) {
        viewModelScope.launch {
            val s = _state.value
            val current = TermOption.current()
            val year = s.selectedYear.takeIf { it > 0 } ?: current.year
            val term = s.selectedTerm.takeIf { it > 0 } ?: current.term
            val timetable = s.timetable ?: repository.ensureLocalTimetable(year, term)
            val updated = repository.saveCourse(timetable, original, draft)
            _state.value = s.copy(
                timetable = updated,
                selectedYear = updated.year,
                selectedTerm = updated.term,
                selectedWeek = s.selectedWeek.coerceIn(1, updated.maxWeek),
                message = UiMessage(
                    text = if (original == null) "已添加「${draft.name}」" else "已保存「${draft.name}」",
                ),
            )
        }
    }

    fun deleteCourse(course: Course) {
        viewModelScope.launch {
            val s = _state.value
            val timetable = s.timetable ?: return@launch
            val updated = repository.removeCourse(timetable, course)
            _state.value = s.copy(
                timetable = updated,
                selectedWeek = s.selectedWeek.coerceIn(1, updated.maxWeek),
                message = UiMessage(text = "已删除「${course.name}」"),
            )
        }
    }

    fun selectWeek(week: Int) {
        val s = _state.value
        val target = week.coerceIn(1, s.maxWeek)
        if (target != s.selectedWeek) _state.value = s.copy(selectedWeek = target)
    }

    fun saveClassTimes(times: List<SectionTime>) {
        val normalized = ClassTimeDefaults.normalize(times)
        _state.value = _state.value.copy(
            classTimes = normalized,
            message = UiMessage(text = "作息时间已保存"),
        )
        viewModelScope.launch { repository.saveClassTimes(normalized) }
    }

    fun saveWeeksInTerm(weeks: Int) {
        val s = _state.value
        val timetable = s.timetable
        if (timetable == null) {
            _state.value = s.copy(
                message = UiMessage(text = "还没有课表，先添加课程或登录同步", isError = true),
            )
            return
        }
        viewModelScope.launch {
            val updated = repository.saveWeeks(timetable, weeks)
            _state.value = _state.value.copy(
                timetable = updated,
                selectedWeek = _state.value.selectedWeek.coerceIn(1, updated.maxWeek),
                message = UiMessage(text = "学期总周数已设为 ${updated.weeksInTerm} 周"),
            )
        }
    }

    fun restoreCourse(course: Course) {
        viewModelScope.launch {
            val s = _state.value
            val timetable = s.timetable ?: return@launch
            val updated = repository.restoreCourse(timetable, course)
            _state.value = s.copy(
                timetable = updated,
                message = UiMessage(text = "已恢复「${course.name}」"),
            )
        }
    }

    fun saveExam(exam: Exam) {
        val s = _state.value
        val year = s.selectedYear.takeIf { it > 0 } ?: TermOption.current().year
        val term = s.selectedTerm.takeIf { it > 0 } ?: TermOption.current().term
        viewModelScope.launch {
            val exams = repository.saveExam(year, term, exam)
            _state.value = _state.value.copy(
                selectedYear = year,
                selectedTerm = term,
                exams = exams,
                message = UiMessage(text = "已保存考试「${exam.name}」"),
            )
        }
    }

    fun deleteExam(id: String) {
        val s = _state.value
        val year = s.selectedYear.takeIf { it > 0 } ?: TermOption.current().year
        val term = s.selectedTerm.takeIf { it > 0 } ?: TermOption.current().term
        val name = s.exams.firstOrNull { it.id == id }?.name.orEmpty()
        viewModelScope.launch {
            val exams = repository.deleteExam(year, term, id)
            _state.value = _state.value.copy(
                exams = exams,
                message = UiMessage(text = "已删除考试「$name」"),
            )
        }
    }

    // ------------------------------------------------------------- 惠生活798

    private fun loadLifeIfNeeded() {
        val life = _state.value.ilife
        if (life.loggedIn) {
            // 每次启动只自动拉取一次，之后由用户手动刷新，避免频繁请求。
            if (life.lastLoadedAt == 0L && !life.loading) refreshLife()
        } else if (life.captcha == null && life.captchaKey.isBlank()) {
            refreshLifeCaptcha()
        }
    }

    fun refreshLifeCaptcha() {
        viewModelScope.launch {
            val captcha = ilifeRepository.captcha()
            _state.value = _state.value.copy(
                ilife = _state.value.ilife.copy(
                    captchaKey = captcha.key,
                    captcha = captcha.image,
                    error = if (captcha.image == null) "图形验证码加载失败，请重试" else null,
                ),
            )
        }
    }

    fun sendLifeSms(phone: String, graphicCode: String) {
        val s = _state.value.ilife
        if (s.smsBusy) return
        val mobile = phone.trim()
        val code = graphicCode.trim()
        if (!mobile.matches(Regex("1\\d{10}"))) {
            _state.value = _state.value.copy(ilife = s.copy(error = "请输入 11 位手机号"))
            return
        }
        if (code.isBlank()) {
            _state.value = _state.value.copy(ilife = s.copy(error = "请输入图形验证码"))
            return
        }
        if (s.captchaKey.isBlank()) {
            refreshLifeCaptcha()
            return
        }
        _state.value = _state.value.copy(ilife = s.copy(smsBusy = true, error = null))
        viewModelScope.launch {
            val error = ilifeRepository.sendSms(mobile, code, s.captchaKey)
            _state.value = _state.value.copy(
                ilife = _state.value.ilife.copy(
                    smsBusy = false,
                    phone = mobile,
                    error = error,
                ),
            )
            if (error == null) {
                _state.value = _state.value.copy(
                    message = UiMessage(text = "短信验证码已发送"),
                )
            } else {
                refreshLifeCaptcha()
            }
        }
    }

    fun loginLife(phone: String, smsCode: String) {
        val s = _state.value.ilife
        if (s.loginBusy || s.loggedIn) return
        val mobile = phone.trim()
        val code = smsCode.trim()
        if (!mobile.matches(Regex("1\\d{10}"))) {
            _state.value = _state.value.copy(ilife = s.copy(error = "请输入 11 位手机号"))
            return
        }
        if (code.length < 4) {
            _state.value = _state.value.copy(ilife = s.copy(error = "请输入短信验证码"))
            return
        }
        _state.value = _state.value.copy(ilife = s.copy(loginBusy = true, error = null))
        viewModelScope.launch {
            val result = ilifeRepository.login(mobile, code)
            result.onSuccess { stored ->
                lifeSession++
                _state.value = _state.value.copy(
                    ilife = _state.value.ilife.copy(
                        loggedIn = true,
                        loginBusy = false,
                        phone = stored.phone,
                        uid = stored.uid,
                        name = stored.name,
                        activeDevice = stored.activeDevice,
                        rechargeBillId = stored.pendingRecharge?.orderId.orEmpty(),
                        rechargeAmount = stored.pendingRecharge?.amount ?: 0.0,
                        error = null,
                        captcha = null,
                    ),
                    message = UiMessage(text = "惠生活798 登录成功"),
                )
                refreshLife()
                // 登录前若已经扫码 / 贴卡，登录成功后自动补一次设备识别。
                val pending = _state.value.ilife.nfcTagId
                if (pending.isNotBlank()) resolveNfcDevice(pending)
            }.onFailure {
                _state.value = _state.value.copy(
                    ilife = _state.value.ilife.copy(
                        loginBusy = false,
                        error = it.message ?: "登录失败，请重试",
                        captcha = null,
                    ),
                )
                refreshLifeCaptcha()
            }
        }
    }

    fun refreshLife() {
        val life = _state.value.ilife
        if (!life.loggedIn || life.loading) return
        val session = lifeSession
        _state.value = _state.value.copy(ilife = life.copy(loading = true, error = null))
        viewModelScope.launch {
            val stored = ilifeRepository.stored()
            if (session != lifeSession) return@launch
            if (!stored.loggedIn) {
                lifeSession++
                _state.value = _state.value.copy(
                    ilife = IlifeUiState(),
                )
                return@launch
            }
            val snapshot = ilifeRepository.refresh(stored)
            if (session != lifeSession) return@launch
            if (snapshot.authExpired) {
                lifeSession++
                val text = snapshot.error ?: "登录状态已过期，请重新登录"
                _state.value = _state.value.copy(
                    ilife = IlifeUiState(error = text, loginBusy = true),
                    message = UiMessage(text = text, isError = true),
                )
                ilifeRepository.logout()
                _state.value = _state.value.copy(ilife = _state.value.ilife.copy(loginBusy = false))
                refreshLifeCaptcha()
                return@launch
            }
            _state.value = _state.value.copy(
                ilife = _state.value.ilife.copy(
                    loggedIn = true,
                    uid = stored.uid.ifBlank { _state.value.ilife.uid },
                    name = snapshot.account?.name ?: _state.value.ilife.name,
                    loading = false,
                    wallet = snapshot.wallet ?: _state.value.ilife.wallet,
                    devices = if (snapshot.devices.isNotEmpty() || snapshot.error == null) {
                        snapshot.devices
                    } else {
                        _state.value.ilife.devices
                    },
                    bills = if (snapshot.bills.isNotEmpty()) snapshot.bills else _state.value.ilife.bills,
                    products = if (snapshot.products.isNotEmpty()) {
                        snapshot.products
                    } else {
                        _state.value.ilife.products
                    },
                    error = snapshot.error,
                    lastLoadedAt = if (snapshot.error == null) {
                        System.currentTimeMillis()
                    } else {
                        _state.value.ilife.lastLoadedAt
                    },
                ),
            )
        }
    }

    fun toggleLifeDevice(device: IlifeDevice) {
        val life = _state.value.ilife
        val current = life.devices.firstOrNull { it.id == device.id } ?: return
        commandLifeDevice(current, start = !current.running && life.activeDevice?.id != current.id)
    }

    fun stopActiveLifeDevice() {
        val active = _state.value.ilife.activeDevice ?: return
        commandLifeDevice(IlifeDevice(active.id, active.name, running = true), start = false)
    }

    fun forgetActiveLifeDevice() {
        val life = _state.value.ilife
        val active = life.activeDevice ?: return
        if (!life.loggedIn || life.deviceBusyId.isNotBlank()) return
        val session = lifeSession
        _state.value = _state.value.copy(ilife = life.copy(deviceBusyId = active.id))
        viewModelScope.launch {
            val saved = try {
                repository.preferences.clearIlifeActiveDevice(life.phone, active)
                true
            } catch (_: IOException) {
                false
            }
            if (session != lifeSession) return@launch
            _state.value = _state.value.copy(
                ilife = _state.value.ilife.copy(
                    deviceBusyId = "",
                    activeDevice = active.takeUnless { saved },
                ),
                message = UiMessage(
                    text = if (saved) "已清除本机设备记录" else "未能清除本机设备记录，请重试",
                    isError = !saved,
                ),
            )
        }
    }

    private fun commandLifeDevice(device: IlifeDevice, start: Boolean) {
        val life = _state.value.ilife
        if (!life.loggedIn || life.deviceBusyId.isNotBlank() || device.id.isBlank()) return
        if (start && life.activeDevice != null) {
            _state.value = _state.value.copy(
                message = UiMessage(text = "请先结束上次启动的设备", isError = true),
            )
            return
        }
        val session = lifeSession
        _state.value = _state.value.copy(ilife = life.copy(deviceBusyId = device.id, error = null))
        viewModelScope.launch {
            val stored = ilifeRepository.stored()
            if (session != lifeSession) return@launch
            val result = ilifeRepository.toggleDevice(stored, device, start, life.activeDevice)
            if (session != lifeSession) return@launch
            val current = _state.value.ilife
            val text = if (!result.saved) "${result.message}，但设备记录未能保存到本机" else result.message
            _state.value = _state.value.copy(
                ilife = current.copy(
                    deviceBusyId = "",
                    activeDevice = result.activeDevice,
                    error = text.takeIf { !result.acknowledged || !result.saved },
                    devices = if (result.acknowledged) current.devices.map {
                        if (it.id == device.id) it.copy(running = start) else it
                    } else current.devices,
                    nfcDevice = current.nfcDevice?.let {
                        if (result.acknowledged && it.id == device.id) it.copy(running = start) else it
                    },
                ),
                message = UiMessage(text = "${device.name}：$text", isError = !result.acknowledged || !result.saved),
            )
            if (result.acknowledged && result.saved) refreshLife()
        }
    }

    /** 重新拉取充值产品（固定面额）。 */
    fun refreshLifeProducts() {
        val life = _state.value.ilife
        if (!life.loggedIn || life.productsBusy) return
        _state.value = _state.value.copy(ilife = life.copy(productsBusy = true))
        viewModelScope.launch {
            val stored = ilifeRepository.stored()
            val products = ilifeRepository.products(stored)
            _state.value = _state.value.copy(
                ilife = _state.value.ilife.copy(
                    productsBusy = false,
                    products = products.ifEmpty { _state.value.ilife.products },
                    rechargeNote = if (products.isEmpty()) {
                        "未获取到充值产品，请稍后刷新或点「官方 App」完成充值"
                    } else {
                        _state.value.ilife.rechargeNote
                    },
                ),
            )
        }
    }

    /** 选择充值产品。 */
    fun selectLifeProduct(productId: String) {
        _state.value = _state.value.copy(
            ilife = _state.value.ilife.copy(selectedProductId = productId),
        )
    }

    /**
     * 创建充值订单并申请支付宝预支付。
     * 成功后把 orderInfo 放进 [IlifeUiState.pendingAlipay]，由界面调起支付宝。
     */
    fun createLifeOrder(productId: String) {
        val life = _state.value.ilife
        if (!life.loggedIn || life.orderBusy || life.rechargeBusy || life.rechargeBillId.isNotBlank()) return
        val session = lifeSession
        val product = life.products.firstOrNull { it.id == productId }
        if (product == null) {
            _state.value = _state.value.copy(
                ilife = life.copy(rechargeNote = "请先选择充值金额"),
            )
            return
        }
        _state.value = _state.value.copy(
            ilife = life.copy(
                orderBusy = true,
                selectedProductId = productId,
                rechargeBillId = "",
                rechargeAmount = product.price,
                rechargeNote = null,
                pendingAlipay = null,
                error = null,
            ),
        )
        viewModelScope.launch {
            val stored = ilifeRepository.stored()
            if (session != lifeSession || stored.phone != life.phone) return@launch
            val order = ilifeRepository.createOrder(stored, product)
            if (session != lifeSession) return@launch
            if (!order.ok) {
                val pending = ilifeRepository.stored().pendingRecharge
                if (session != lifeSession) return@launch
                _state.value = _state.value.copy(
                    ilife = _state.value.ilife.copy(
                        orderBusy = false,
                        rechargeBillId = pending?.orderId ?: order.orderId,
                        rechargeAmount = pending?.amount ?: product.price.takeIf { order.orderId.isNotBlank() } ?: 0.0,
                        rechargeNote = order.message,
                    ),
                    message = UiMessage(text = order.message, isError = true),
                )
                return@launch
            }
            val orderId = order.orderId
            val pay = ilifeRepository.prepayAlipay(stored, orderId)
            if (session != lifeSession) return@launch
            if (!pay.ok || pay.paymentString.isNullOrBlank()) {
                _state.value = _state.value.copy(
                    ilife = _state.value.ilife.copy(
                        orderBusy = false,
                        rechargeBillId = orderId,
                        rechargeAmount = product.price,
                        rechargeNote = pay.message,
                    ),
                    message = UiMessage(text = pay.message, isError = true),
                )
                return@launch
            }
            _state.value = _state.value.copy(
                ilife = _state.value.ilife.copy(
                    orderBusy = false,
                    rechargeBillId = orderId,
                    rechargeAmount = product.price,
                    rechargeNote = "正在打开支付宝…",
                    pendingAlipay = pay.paymentString,
                ),
                message = UiMessage(text = "充值订单已创建"),
            )
        }
    }

    private var alipayLaunch: Job? = null

    fun launchAlipay(orderInfo: String, pay: suspend () -> Pair<String, String?>) {
        if (_state.value.ilife.pendingAlipay != orderInfo || alipayLaunch?.isActive == true) return
        alipayLaunch = viewModelScope.launch {
            val (status, memo) = try {
                pay()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                "6004" to null
            }
            onAlipayResult(orderInfo, status, memo)
        }
    }

    /** 支付宝 SDK 返回结果后回调：清空待支付参数并查询订单状态。 */
    private fun onAlipayResult(orderInfo: String, resultStatus: String, memo: String? = null) {
        val life = _state.value.ilife
        if (life.pendingAlipay != orderInfo) return
        val orderId = life.rechargeBillId
        val success = resultStatus == "9000"
        val processing = resultStatus == "8000" || resultStatus == "6004"
        val message = when {
            success -> "支付宝支付成功，等待惠生活798确认充值"
            processing -> "支付结果确认中，请稍后刷新余额"
            resultStatus == "6001" -> "已取消支付"
            memo.isNullOrBlank() -> "支付失败"
            else -> "支付失败：$memo"
        }
        _state.value = _state.value.copy(
            ilife = life.copy(pendingAlipay = null, rechargeNote = message),
            message = UiMessage(text = message, isError = !success && !processing),
        )
        if (success || processing) {
            if (orderId.isNotBlank()) verifyLifeOrder(orderId) else refreshLife()
        }
    }

    /** 主动查询充值订单；已付款（status=3）则刷新钱包。 */
    fun verifyLifeOrder(orderId: String = _state.value.ilife.rechargeBillId) {
        val life = _state.value.ilife
        if (!life.loggedIn || orderId.isBlank() || life.rechargeBillId != orderId ||
            life.orderBusy || life.rechargeBusy || life.pendingAlipay != null
        ) return
        val session = lifeSession
        _state.value = _state.value.copy(ilife = life.copy(rechargeBusy = true))
        viewModelScope.launch {
            val stored = ilifeRepository.stored()
            if (session != lifeSession || stored.phone != life.phone) return@launch
            val status = ilifeRepository.billStatus(stored, orderId)
            val cleared = status == 3 && ilifeRepository.clearPendingRecharge(stored, orderId)
            if (session != lifeSession) return@launch
            if (cleared) {
                _state.value = _state.value.copy(
                    ilife = _state.value.ilife.copy(
                        rechargeBusy = false,
                        rechargeNote = "充值订单已付款",
                        rechargeBillId = "",
                        rechargeAmount = 0.0,
                        pendingAlipay = null,
                    ),
                    message = UiMessage(text = "充值成功"),
                )
                refreshLife()
            } else {
                _state.value = _state.value.copy(
                    ilife = _state.value.ilife.copy(
                        rechargeBusy = false,
                        rechargeNote = when (status) {
                            3 -> "充值订单已付款，但未能清除本机记录，请重试"
                            null -> "暂未查询到订单状态，请稍后重试"
                            else -> "订单状态：$status，若已付款请稍后查询订单"
                        },
                    ),
                )
            }
        }
    }

    fun cancelLifeOrder() {
        val life = _state.value.ilife
        val orderId = life.rechargeBillId
        if (!life.loggedIn || orderId.isBlank() || life.orderBusy || life.rechargeBusy ||
            life.pendingAlipay != null
        ) return
        val session = lifeSession
        _state.value = _state.value.copy(ilife = life.copy(rechargeBusy = true))
        viewModelScope.launch {
            val stored = ilifeRepository.stored()
            if (session != lifeSession || stored.phone != life.phone) return@launch
            val closed = ilifeRepository.closeOrder(stored, orderId)
            val cleared = closed && ilifeRepository.clearPendingRecharge(stored, orderId)
            if (session != lifeSession) return@launch
            _state.value = _state.value.copy(
                ilife = _state.value.ilife.copy(
                    rechargeBusy = false,
                    rechargeBillId = if (cleared) "" else orderId,
                    rechargeAmount = if (cleared) 0.0 else life.rechargeAmount,
                    rechargeNote = when {
                        cleared -> "订单已取消"
                        closed -> "订单已取消，但未能清除本机记录，请重试"
                        else -> "未能确认订单已取消，请查询订单或重试"
                    },
                ),
            )
        }
    }

    fun openPayUrl(url: String) {
        val uri = runCatching { Uri.parse(url) }.getOrNull()
        val scheme = uri?.scheme?.lowercase()
        if (uri == null || (scheme != "http" && scheme != "https")) {
            _state.value = _state.value.copy(
                message = UiMessage(text = "支付链接格式不受支持", isError = true),
            )
            return
        }
        val intent = Intent(Intent.ACTION_VIEW, uri)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val launched = runCatching { getApplication<Application>().startActivity(intent) }.isSuccess
        if (!launched) {
            _state.value = _state.value.copy(
                message = UiMessage(text = "没有可用的应用打开支付链接", isError = true),
            )
        }
    }

    /** 跳转到已安装的官方 App 完成充值。 */
    fun openOfficialIlife() {
        val context = getApplication<Application>()
        val launch = runCatching {
            context.packageManager.getLaunchIntentForPackage(OFFICIAL_ILIFE_PACKAGE)
        }.getOrNull()
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(launch) }
        } else {
            _state.value = _state.value.copy(
                message = UiMessage(text = "未安装惠生活798，无法跳转", isError = true),
            )
        }
    }

    /**
     * NFC 读到标签后更新状态并跳到生活页。
     *
     * 标签里通常写着 `nfc.html?q=<卡号>`；优先使用这个卡号，解析不到时退回标签 UID。
     */
    fun onNfcTag(tagId: ByteArray, uri: String? = null) {
        if (tagId.isEmpty()) return
        val hex = tagId.joinToString("") { "%02X".format(it.toInt() and 0xFF) }
        val code = nfcCodeFrom(uri) ?: hex
        val life = _state.value.ilife
        _state.value = _state.value.copy(
            ilife = life.copy(
                nfcTagId = code,
                nfcNote = "已读取卡号：$code",
                nfcDevice = null,
                nfcBusy = false,
            ),
            tab = MainTab.LIFE,
            message = UiMessage(text = "检测到 NFC 卡片 $code"),
        )
        if (life.loggedIn) {
            resolveNfcDevice(code)
            if (life.lastLoadedAt == 0L) refreshLife()
        } else if (life.captcha == null) {
            refreshLifeCaptcha()
        }
    }

    private fun nfcCodeFrom(uri: String?): String? {
        if (uri.isNullOrBlank()) return null
        val raw = runCatching { Uri.parse(uri).getQueryParameter("q") }.getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: Regex("[?&]q=([A-Za-z0-9]+)").find(uri)?.groupValues?.getOrNull(1)
            ?: return null
        return raw.trim().take(64).ifBlank { null }
    }

    /**
     * 扫码得到设备二维码后，按与 NFC 相同的方式解析设备。
     *
     * 扫描内容可能是纯设备编号，也可能是带 `did` 参数的链接，先交给
     * [DeviceIdParser] 归一化。登录后即可直接识别并一键启停；未登录时
     * 只记录编号，登录成功后自动补一次识别。
     */
    fun onScannedDevice(raw: String) {
        val code = DeviceIdParser.normalize(raw)
        if (code.isBlank()) {
            _state.value = _state.value.copy(
                message = UiMessage(text = "二维码中未识别到有效设备编号", isError = true),
            )
            return
        }
        val life = _state.value.ilife
        lifeTagRequest++
        val known = life.devices.firstOrNull { it.id.equals(code, ignoreCase = true) }
        val prefilled = known?.let {
            IlifeTagDevice(id = it.id, name = it.name, kind = "设备", running = it.running)
        }
        _state.value = _state.value.copy(
            ilife = life.copy(
                nfcTagId = code,
                nfcDevice = prefilled,
                nfcBusy = false,
                nfcNote = known?.let { "已扫描设备：${it.name}" } ?: "已扫描设备编号：$code",
                error = null,
            ),
            tab = MainTab.LIFE,
            message = UiMessage(text = "已扫描设备 $code"),
        )
        if (!life.loggedIn) {
            _state.value = _state.value.copy(
                ilife = _state.value.ilife.copy(nfcNote = "已扫描设备 $code，登录后即可使用"),
                message = UiMessage(
                    text = "请先登录惠生活798，登录后可直接用扫码 / 贴卡控制设备",
                    isError = true,
                ),
            )
            if (life.captcha == null) refreshLifeCaptcha()
            return
        }
        // 已绑定设备可直接展示，未绑定的交给服务端按设备编号查询。
        if (known == null) resolveNfcDevice(code)
    }

    private fun resolveNfcDevice(code: String) {
        if (code.isBlank()) return
        val request = ++lifeTagRequest
        val session = lifeSession
        _state.value = _state.value.copy(ilife = _state.value.ilife.copy(nfcBusy = true))
        viewModelScope.launch {
            val stored = ilifeRepository.stored()
            val device = ilifeRepository.resolveTagDevice(stored, code)
            if (session != lifeSession || request != lifeTagRequest) return@launch
            val current = _state.value.ilife
            _state.value = _state.value.copy(
                ilife = current.copy(
                    nfcBusy = false,
                    nfcDevice = device,
                    nfcNote = if (device != null) {
                        "已识别为${device.kind}设备：${device.name}"
                    } else {
                        "已读取卡号 $code，但服务端未返回对应设备；可先在官方 App 绑定卡片后重试。"
                    },
                ),
            )
        }
    }

    /** 启动/结束 NFC 识别到的设备（沐浴、饮水、洗衣等）。 */
    fun toggleNfcDevice() {
        val life = _state.value.ilife
        val device = life.nfcDevice ?: return
        if (life.activeDevice?.id == device.id) {
            stopActiveLifeDevice()
        } else {
            commandLifeDevice(IlifeDevice(device.id, device.name, device.running), start = !device.running)
        }
    }

    fun clearNfc() {
        val life = _state.value.ilife
        lifeTagRequest++
        if (life.nfcTagId.isNotBlank() || life.nfcNote != null || life.nfcDevice != null) {
            _state.value = _state.value.copy(
                ilife = life.copy(nfcTagId = "", nfcNote = null, nfcDevice = null, nfcBusy = false),
            )
        }
    }

    fun logoutLife() {
        val life = _state.value.ilife
        if (life.orderBusy || life.rechargeBusy || life.pendingAlipay != null) {
            _state.value = _state.value.copy(
                message = UiMessage(text = "请等待充值操作完成后再退出", isError = true),
            )
            return
        }
        if (life.deviceBusyId.isNotBlank()) {
            _state.value = _state.value.copy(
                message = UiMessage(text = "请等待设备操作完成后再退出", isError = true),
            )
            return
        }
        lifeSession++
        _state.value = _state.value.copy(ilife = IlifeUiState(loginBusy = true))
        viewModelScope.launch {
            ilifeRepository.logout()
            _state.value = _state.value.copy(
                ilife = IlifeUiState(),
                message = UiMessage(text = "已退出惠生活798"),
            )
            refreshLifeCaptcha()
        }
    }

    fun clearLifeError() {
        if (_state.value.ilife.error != null) {
            _state.value = _state.value.copy(ilife = _state.value.ilife.copy(error = null))
        }
    }

    // ------------------------------------------------------------- 学工

    private fun affairsLoginState() = _state.value.affairs.let { affairs ->
        AffairsUiState(storedAccount = affairs.storedAccount, storedPassword = affairs.storedPassword)
    }

    private var forgetAffairsPasswordJob: Job? = null

    fun forgetAffairsPassword() {
        val affairs = _state.value.affairs
        if (affairs.loggingIn || affairs.storedPassword.isEmpty()) return
        if (forgetAffairsPasswordJob?.isActive == true) return
        forgetAffairsPasswordJob = viewModelScope.launch {
            try {
                affairsRepository.clearSavedPassword()
                _state.value = _state.value.copy(affairs = _state.value.affairs.copy(storedPassword = ""))
            } catch (e: IOException) {
                _state.value = _state.value.copy(affairs = _state.value.affairs.copy(error = "删除已保存的学工密码失败，请重试"))
            }
        }
    }

    fun loginAffairs(account: String, password: String, savePassword: Boolean) {
        val affairs = _state.value.affairs
        if (affairs.loggingIn) return
        val name = account.trim()
        if (name.isBlank() || password.isBlank()) {
            _state.value = _state.value.copy(affairs = affairs.copy(error = "请输入学号和密码"))
            return
        }
        _state.value = _state.value.copy(affairs = affairs.copy(loggingIn = true, error = null))
        viewModelScope.launch {
            try {
                forgetAffairsPasswordJob?.join()
                if (!savePassword) {
                    affairsRepository.clearSavedPassword()
                    _state.value = _state.value.copy(affairs = _state.value.affairs.copy(storedPassword = ""))
                }
                val stored = affairsRepository.login(name, password, savePassword)
                _state.value = _state.value.copy(
                    affairs = _state.value.affairs.copy(
                        loggedIn = true,
                        loggingIn = false,
                        storedAccount = stored.account,
                        storedPassword = if (savePassword) password else "",
                        studentName = stored.studentName,
                        lastSyncAt = stored.lastSyncAt,
                        error = null,
                    ),
                    message = UiMessage(text = "学工平台登录成功"),
                )
                refreshAffairs()
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    affairs = _state.value.affairs.copy(
                        loggedIn = false,
                        loggingIn = false,
                        error = e.message ?: "登录失败，请重试",
                    ),
                )
            }
        }
    }

    fun refreshAffairs() {
        val affairs = _state.value.affairs
        if (!affairs.loggedIn || affairs.loading) return
        _state.value = _state.value.copy(affairs = affairs.copy(loading = true, error = null))
        viewModelScope.launch {
            try {
                val snapshot = affairsRepository.refresh()
                _state.value = _state.value.copy(
                    affairs = _state.value.affairs.copy(
                        loading = false,
                        records = snapshot.records,
                        applyUrl = snapshot.applyUrl,
                        diagnosis = snapshot.diagnosis,
                        lastSyncAt = System.currentTimeMillis(),
                        error = null,
                    ),
                )
            } catch (e: AffairsAuthException) {
                affairsRepository.logout()
                _state.value = _state.value.copy(
                    affairs = affairsLoginState(),
                    message = UiMessage(text = e.message ?: "登录状态已失效，请重新登录", isError = true),
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    affairs = _state.value.affairs.copy(
                        loading = false,
                        error = e.message ?: "加载请假记录失败",
                    ),
                )
            }
        }
    }

    fun openLeaveForm() {
        val affairs = _state.value.affairs
        val url = affairs.applyUrl ?: AffairsClient.LEAVE_APPLY_URL
        if (affairs.formLoading) return
        _state.value = _state.value.copy(affairs = affairs.copy(formLoading = true, error = null))
        viewModelScope.launch {
            try {
                val form: LeaveForm = affairsRepository.openForm(url)
                _state.value = _state.value.copy(
                    affairs = _state.value.affairs.copy(formLoading = false, form = form),
                )
            } catch (e: AffairsAuthException) {
                affairsRepository.logout()
                _state.value = _state.value.copy(
                    affairs = affairsLoginState(),
                    message = UiMessage(text = e.message ?: "登录状态已失效，请重新登录", isError = true),
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    affairs = _state.value.affairs.copy(
                        formLoading = false,
                        error = e.message ?: "打开请假申请失败",
                    ),
                )
            }
        }
    }

    fun closeLeaveForm() {
        val affairs = _state.value.affairs
        if (affairs.form != null && !affairs.submitting) {
            _state.value = _state.value.copy(affairs = affairs.copy(form = null, error = null))
        }
    }

    fun submitLeave(values: Map<String, String>) {
        val affairs = _state.value.affairs
        val form = affairs.form ?: return
        if (affairs.submitting) return
        _state.value = _state.value.copy(affairs = affairs.copy(submitting = true, error = null))
        viewModelScope.launch {
            try {
                val result = affairsRepository.submit(form, values)
                val current = _state.value
                if (current.affairs.form !== form) return@launch
                if (result.ok == true) {
                    _state.value = current.copy(
                        affairs = current.affairs.copy(form = null, submitting = false, error = null),
                        message = UiMessage(text = result.message),
                    )
                    refreshAffairs()
                } else {
                    _state.value = current.copy(
                        affairs = current.affairs.copy(submitting = false, error = result.message),
                    )
                }
            } catch (e: AffairsAuthException) {
                if (_state.value.affairs.form !== form) return@launch
                affairsRepository.logout()
                _state.value = _state.value.copy(
                    affairs = affairsLoginState(),
                    message = UiMessage(text = e.message ?: "登录状态已失效，请重新登录", isError = true),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val current = _state.value
                if (current.affairs.form !== form) return@launch
                _state.value = current.copy(
                    affairs = current.affairs.copy(
                        submitting = false,
                        error = "暂时无法确认提交结果，请先到请假记录核对后再试。",
                    ),
                )
            }
        }
    }

    fun logoutAffairs() {
        viewModelScope.launch {
            affairsRepository.logout()
            _state.value = _state.value.copy(
                affairs = affairsLoginState(),
                message = UiMessage(text = "已退出学工平台"),
            )
        }
    }

    fun previousWeek() {
        val s = _state.value
        _state.value = s.copy(selectedWeek = (s.selectedWeek - 1).coerceAtLeast(1))
    }

    fun nextWeek() {
        val s = _state.value
        _state.value = s.copy(selectedWeek = (s.selectedWeek + 1).coerceAtMost(s.maxWeek))
    }

    fun goToCurrentWeek() {
        _state.value = _state.value.copy(selectedWeek = _state.value.currentWeek)
    }

    fun logout() {
        val current = _state.value
        if (current.booting || current.loginBusy) return
        _state.value = current.copy(booting = true)
        viewModelScope.launch {
            pendingLogin = null
            syncJob?.cancelAndJoin()
            repository.logout()
            val current = TermSync.active(LocalDate.now(), emptyList())
            _state.value = MainUiState(
                booting = false,
                selectedYear = current.year,
                selectedTerm = current.term,
                selectedWeek = 1,
            )
        }
    }

    private suspend fun completeLogin(
        baseUrl: String,
        username: String,
        outcome: TimetableRepository.SignInOutcome.Success,
        rememberPassword: Boolean,
    ) {
        val synced = outcome.timetable
        val timetable = synced ?: _state.value.timetable
        val normalized = runCatching { ZfClient.normalizeBaseUrl(baseUrl) }
            .getOrDefault(baseUrl.trim().trimEnd('/'))
        val year = timetable?.year ?: _state.value.selectedYear
        val term = timetable?.term ?: _state.value.selectedTerm
        val week = timetable?.let {
            TermCalendar.currentWeek(it.startDate, it.maxWeek)
        } ?: 1
        val studentName = synced?.studentName?.takeIf { it.isNotBlank() }
            ?: outcome.studentName
        repository.setLocalMode(false)
        repository.saveSelection(year, term)
        val exams = repository.examsFor(year, term)

        _state.value = _state.value.copy(
            loggedIn = true,
            localMode = false,
            passwordSaved = rememberPassword,
            binding = false,
            session = SessionInfo(
                username = username,
                studentName = studentName,
                baseUrl = normalized,
            ),
            timetable = timetable,
            selectedYear = year,
            selectedTerm = term,
            selectedWeek = week,
            loginBusy = false,
            loginError = null,
            captchaImage = null,
            syncing = false,
            tab = MainTab.TIMETABLE,
            exams = exams,
            message = outcome.warning?.let { UiMessage(text = it, isError = true) }
                ?: UiMessage(text = "课表已同步"),
        )
    }

    private fun syncWith(
        year: Int,
        term: Int,
        userInitiated: Boolean,
        resetWeek: Boolean = false,
    ) {
        val current = _state.value
        if (current.syncing || current.binding || current.booting) return
        _state.value = current.copy(syncing = true)
        syncJob = viewModelScope.launch {
            val stored = repository.preferences.load()
            val outcome = repository.sync(stored, year, term)
            applySyncOutcome(outcome, userInitiated, resetWeek)
        }
    }

    private suspend fun applySyncOutcome(
        outcome: TimetableRepository.SyncOutcome,
        userInitiated: Boolean,
        resetWeek: Boolean,
    ) {
        val syncedTimetable = (outcome as? TimetableRepository.SyncOutcome.Success)?.timetable
        val exams = syncedTimetable?.let { repository.examsFor(it.year, it.term) }
        val current = _state.value
        when (outcome) {
            is TimetableRepository.SyncOutcome.Success -> {
                val timetable = outcome.timetable
                val week = if (!resetWeek && current.timetable?.year == timetable.year &&
                    current.timetable.term == timetable.term &&
                    current.selectedWeek in 1..timetable.maxWeek
                ) {
                    current.selectedWeek
                } else {
                    TermCalendar.currentWeek(timetable.startDate, timetable.maxWeek)
                }
                val session = current.session?.copy(
                    studentName = timetable.studentName.ifBlank { current.session?.studentName.orEmpty() },
                )
                _state.value = current.copy(
                    syncing = false,
                    timetable = timetable,
                    cachedTerms = current.cachedTerms + listOfNotNull(
                        current.timetable?.let { TermOption(it.year, it.term) }, TermOption(timetable.year, timetable.term),
                    ),
                    selectedYear = timetable.year,
                    selectedTerm = timetable.term,
                    selectedWeek = week,
                    session = session,
                    exams = exams.orEmpty(),
                    message = if (userInitiated) UiMessage(text = "课表已更新") else null,
                )
            }

            TimetableRepository.SyncOutcome.NoCredentials -> {
                _state.value = current.copy(
                    syncing = false,
                    message = UiMessage(text = "登录状态已失效，请在设置中重新认证", isError = true),
                )
            }

            TimetableRepository.SyncOutcome.NeedCaptcha -> {
                _state.value = current.copy(
                    syncing = false,
                    message = UiMessage(text = "学校要求验证码，请在设置中重新认证", isError = true),
                )
            }

            is TimetableRepository.SyncOutcome.Failed -> {
                val prefix = if (current.timetable != null) "同步失败，当前显示上次同步的课表：" else "同步失败："
                _state.value = current.copy(
                    syncing = false,
                    message = if (userInitiated || current.timetable == null) {
                        UiMessage(text = prefix + outcome.message, isError = true)
                    } else {
                        null
                    },
                )
            }
        }
    }

    fun checkForUpdates(manual: Boolean = true) {
        if (_state.value.updateChecking || _state.value.updateDownloading) return
        val url = UpdateChecker.manifestUrl()
        if (url.isBlank()) {
            if (manual) {
                _state.value = _state.value.copy(
                    message = UiMessage(text = "当前版本未配置更新源", isError = true),
                )
            }
            return
        }
        _state.value = _state.value.copy(updateChecking = true)
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { UpdateChecker.check(url) }
            _state.value = _state.value.copy(updateChecking = false)
            when (result) {
                is UpdateResult.Available -> {
                    val info = result.info
                    val alreadySkipped = !manual && info.latestVersionCode == skippedUpdateVersion
                    _state.value = _state.value.copy(
                        updateAvailable = info,
                        updateInstallMessage = null,
                        updateDialogVisible = !alreadySkipped,
                    )
                }

                UpdateResult.UpToDate -> {
                    _state.update { it.copy(updateAvailable = null, updateDialogVisible = false, updateInstallMessage = null) }
                    if (manual) {
                        _state.value = _state.value.copy(
                            message = UiMessage(text = "已是最新版本 ${BuildConfig.VERSION_NAME}"),
                        )
                    }
                }

                is UpdateResult.Failed -> {
                    if (manual) {
                        _state.value = _state.value.copy(
                            message = UiMessage(text = result.message, isError = true),
                        )
                    }
                }
            }
            repository.preferences.saveUpdateCheckTime(System.currentTimeMillis())
        }
    }

    fun dismissUpdate() {
        val info = _state.value.updateAvailable ?: return
        if (info.force || _state.value.updateDownloading) return
        skippedUpdateVersion = info.latestVersionCode
        _state.value = _state.value.copy(updateDialogVisible = false)
        viewModelScope.launch { repository.preferences.saveSkippedUpdate(info.latestVersionCode) }
    }

    fun downloadUpdate() {
        val info = _state.value.updateAvailable ?: return
        if (_state.value.updateDownloading) return
        if (!UpdateInstaller.isOfficialApk(info.downloadUrl)) {
            openUpdateLink(info)
            return
        }
        val context = getApplication<Application>()
        if (!context.packageManager.canRequestPackageInstalls()) {
            val settings = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val opened = runCatching { context.startActivity(settings) }.isSuccess
            _state.value = _state.value.copy(updateInstallMessage = if (opened) {
                "请允许从本应用安装，然后返回再次点击下载并安装。"
            } else "无法打开安装授权设置，请在系统设置中手动授权。")
            return
        }
        _state.value = _state.value.copy(updateDownloading = true, updateProgress = null, updateInstallMessage = null)
        viewModelScope.launch {
            try {
                val install = withContext(Dispatchers.IO) {
                    UpdateInstaller.prepare(context, info) { percent ->
                        _state.update { it.copy(updateProgress = percent) }
                    }
                }
                context.startActivity(install)
                _state.value = _state.value.copy(updateDialogVisible = false)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.value = _state.value.copy(updateInstallMessage = "下载、校验或安装启动失败，请重试，或使用浏览器下载。")
            } finally {
                _state.value = _state.value.copy(updateDownloading = false, updateProgress = null)
            }
        }
    }

    fun openUpdateLink() {
        _state.value.updateAvailable?.let { openUpdateLink(it) }
    }

    private fun openUpdateLink(info: cn.edu.zzy.timetable.data.UpdateInfo) {
        if (_state.value.updateDownloading) return
        val address = Uri.parse(info.downloadUrl)
        if (address.scheme != "https" || address.host.isNullOrBlank()) {
            _state.value = _state.value.copy(updateInstallMessage = "更新链接无效，需要 HTTPS 下载地址。")
            return
        }
        val intent = Intent(Intent.ACTION_VIEW, address)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val launched = runCatching { getApplication<Application>().startActivity(intent) }.isSuccess
        if (launched) {
            if (!info.force) {
                skippedUpdateVersion = info.latestVersionCode
                viewModelScope.launch { repository.preferences.saveSkippedUpdate(info.latestVersionCode) }
            }
            _state.value = _state.value.copy(updateDialogVisible = false)
        } else {
            _state.value = _state.value.copy(
                message = UiMessage(text = "没有可用的浏览器打开下载地址", isError = true),
            )
        }
    }

    companion object {
        const val OFFICIAL_ILIFE_PACKAGE = "com.cloudora.android"

        /** 自动检查更新的最小间隔：6 小时。 */
        private const val AUTO_UPDATE_INTERVAL_MS = 6L * 60 * 60 * 1000
    }
}

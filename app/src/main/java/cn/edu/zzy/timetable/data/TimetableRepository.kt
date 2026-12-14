package cn.edu.zzy.timetable.data

import android.content.Context
import cn.edu.zzy.timetable.net.ZfAuthException
import cn.edu.zzy.timetable.net.ZfClient
import cn.edu.zzy.timetable.net.ZfException
import cn.edu.zzy.timetable.widget.TodayWidgetProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

class TimetableRepository(context: Context) {

    private val appContext = context.applicationContext
    val preferences = PreferencesRepository(appContext)

    data class PendingLogin(
        val client: ZfClient,
        val page: ZfClient.LoginPage,
        val baseUrl: String,
        val username: String,
    )

    sealed interface SignInOutcome {
        data class NeedCaptcha(
            val pending: PendingLogin,
            val image: ByteArray?,
            val message: String? = null,
        ) : SignInOutcome

        data class Success(
            val timetable: Timetable?,
            val sessionCookie: String,
            val studentName: String,
            val warning: String? = null,
        ) : SignInOutcome

        data class Failed(val message: String) : SignInOutcome
    }

    sealed interface SyncOutcome {
        data class Success(val timetable: Timetable) : SyncOutcome
        data object NeedCaptcha : SyncOutcome
        data class Failed(val message: String) : SyncOutcome
        data object NoCredentials : SyncOutcome
    }

    suspend fun signIn(
        baseUrl: String,
        username: String,
        password: String,
        captcha: String?,
        pending: PendingLogin?,
        year: Int,
        term: Int,
        previous: Timetable?,
    ): SignInOutcome = withContext(Dispatchers.IO) {
        val normalizedBase = try {
            ZfClient.normalizeBaseUrl(baseUrl)
        } catch (e: ZfException) {
            return@withContext SignInOutcome.Failed(e.message.orEmpty())
        }

        val activePending = pending?.takeIf {
            it.baseUrl == normalizedBase && it.username == username
        }
        var client = activePending?.client
        var page = activePending?.page

        try {
            if (client == null || page == null) {
                client = ZfClient(normalizedBase)
                page = client.openLoginPage()
            }

            if (page.needCaptcha && captcha.isNullOrBlank()) {
                return@withContext SignInOutcome.NeedCaptcha(
                    pending = PendingLogin(client, page, normalizedBase, username),
                    image = runCatching { client.loadCaptcha() }.getOrNull(),
                    message = "学校要求输入验证码",
                )
            }

            client.login(username, password, captcha, page)
            val cookie = client.sessionCookie

            var timetable: Timetable? = null
            var warning: String? = null
            try {
                val prior = preferences.timetableFor(year, term)
                    ?: previous?.takeIf { it.year == year && it.term == term }
                timetable = client.fetchTimetable(year, term)
                    .withStartDatePreserving(year, term, prior)
                    .mergeCustoms(prior)
            } catch (e: CancellationException) {
                throw e
            } catch (e: ZfAuthException) {
                throw e
            } catch (e: Exception) {
                warning = "登录成功，但课表获取失败：${e.message ?: "请稍后重试"}"
            }

            // 只要登录成功就先落盘，这样课表接口临时故障时不用再登录一次。
            preferences.saveLogin(
                username = username,
                password = password,
                baseUrl = normalizedBase,
                sessionCookie = cookie,
                studentName = timetable?.studentName.orEmpty(),
            )
            if (timetable != null) {
                preferences.saveTimetable(timetable, markSynced = true)
                TodayWidgetProvider.update(appContext)
            }

            SignInOutcome.Success(
                timetable = timetable,
                sessionCookie = cookie,
                studentName = timetable?.studentName.orEmpty(),
                warning = warning,
            )
        } catch (e: ZfAuthException) {
            // 验证码错误时登录页会换发新的 csrftoken，重新打开登录页再试。
            val activeClient = client
            if (page?.needCaptcha == true && activeClient != null) {
                val freshPage = runCatching { activeClient.openLoginPage() }.getOrNull()
                if (freshPage != null) {
                    SignInOutcome.NeedCaptcha(
                        pending = PendingLogin(activeClient, freshPage, normalizedBase, username),
                        image = runCatching { client.loadCaptcha() }.getOrNull(),
                        message = e.message,
                    )
                } else {
                    SignInOutcome.Failed(e.message.orEmpty())
                }
            } else {
                SignInOutcome.Failed(e.message.orEmpty())
            }
        } catch (e: ZfException) {
            SignInOutcome.Failed(e.message.orEmpty())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SignInOutcome.Failed("登录失败：${e.message ?: "网络不可用"}")
        }
    }

    suspend fun refreshCaptcha(pending: PendingLogin): ByteArray? = withContext(Dispatchers.IO) {
        runCatching { pending.client.loadCaptcha() }.getOrNull()
    }

    /**
     * 复用 Cookie 静默同步；Cookie 失效时自动用已保存的账号密码重新登录。
     * 更新课表成功后会写入本地缓存，不会把数据发往任何第三方服务器。
     */
    suspend fun sync(
        stored: StoredState,
        year: Int,
        term: Int,
    ): SyncOutcome = withContext(Dispatchers.IO) {
        if (!stored.hasCredentials && stored.sessionCookie.isBlank()) {
            return@withContext SyncOutcome.NoCredentials
        }
        val normalizedBase = try {
            ZfClient.normalizeBaseUrl(stored.baseUrl)
        } catch (e: ZfException) {
            return@withContext SyncOutcome.Failed(e.message.orEmpty())
        }

        val client = ZfClient(normalizedBase, stored.sessionCookie)
        var usedPasswordLogin = false

        try {
            var timetable: Timetable? = null

            if (client.sessionCookie.isNotBlank()) {
                timetable = try {
                    client.fetchTimetable(year, term)
                } catch (_: ZfAuthException) {
                    null
                }
            }

            if (timetable == null) {
                if (!stored.hasCredentials) {
                    return@withContext SyncOutcome.NoCredentials
                }
                val page = client.openLoginPage()
                if (page.needCaptcha) {
                    return@withContext SyncOutcome.NeedCaptcha
                }
                client.login(stored.username, stored.password, null, page)
                usedPasswordLogin = true
                timetable = client.fetchTimetable(year, term)
            }

            val prior = preferences.timetableFor(year, term)
                ?: stored.timetable?.takeIf { it.year == year && it.term == term }
            val finalTimetable = timetable
                .withStartDatePreserving(year, term, prior)
                .mergeCustoms(prior)
            val cookie = client.sessionCookie
            if (usedPasswordLogin) {
                preferences.saveLogin(
                    username = stored.username,
                    password = stored.password,
                    baseUrl = normalizedBase,
                    sessionCookie = cookie,
                    studentName = finalTimetable.studentName,
                )
            } else {
                preferences.saveSession(
                    baseUrl = normalizedBase,
                    sessionCookie = cookie,
                    studentName = finalTimetable.studentName,
                )
            }
            preferences.saveTimetable(finalTimetable, markSynced = true)
            TodayWidgetProvider.update(appContext)
            SyncOutcome.Success(finalTimetable)
        } catch (e: ZfAuthException) {
            SyncOutcome.Failed(e.message ?: "登录已过期，请重新登录")
        } catch (e: ZfException) {
            SyncOutcome.Failed(e.message ?: "同步失败")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SyncOutcome.Failed("同步失败：${e.message ?: "网络不可用"}")
        }
    }

    suspend fun saveSelection(year: Int, term: Int) {
        preferences.saveSelection(year, term)
        TodayWidgetProvider.update(appContext)
    }

    suspend fun saveStartDate(timetable: Timetable, date: LocalDate): Timetable {
        val monday = TermCalendar.mondayOf(date)
        val updated = timetable.withStartDate(monday)
        preferences.saveTimetable(updated)
        TodayWidgetProvider.update(appContext)
        return updated
    }

    suspend fun saveShowWeekend(show: Boolean) = preferences.saveShowWeekend(show)

    suspend fun setLocalMode(enabled: Boolean) = preferences.saveLocalMode(enabled)

    /** 本地模式：没有本地课表时创建一份空白学期课表。 */
    suspend fun ensureLocalTimetable(year: Int, term: Int): Timetable {
        preferences.timetableFor(year, term)?.let { return it }
        val local = Timetable(
            courses = emptyList(),
            year = year,
            term = term,
            startDate = TermCalendar.estimateStartDate(year, term).toString(),
            weeksInTerm = 20,
        )
        preferences.saveTimetable(local)
        TodayWidgetProvider.update(appContext)
        return local
    }

    suspend fun saveCourse(
        timetable: Timetable,
        original: Course?,
        draft: Course,
    ): Timetable {
        val updated = timetable.upsertCourse(original, draft)
        preferences.saveTimetable(updated)
        TodayWidgetProvider.update(appContext)
        return updated
    }

    suspend fun removeCourse(timetable: Timetable, course: Course): Timetable {
        val updated = timetable.removeCourse(course)
        preferences.saveTimetable(updated)
        TodayWidgetProvider.update(appContext)
        return updated
    }

    suspend fun restoreCourse(timetable: Timetable, course: Course): Timetable {
        val updated = timetable.restoreCourse(course)
        preferences.saveTimetable(updated)
        TodayWidgetProvider.update(appContext)
        return updated
    }

    suspend fun saveClassTimes(times: List<SectionTime>) {
        preferences.saveClassTimes(times)
        TodayWidgetProvider.update(appContext)
    }

    suspend fun saveWeeks(timetable: Timetable, weeks: Int): Timetable {
        val updated = timetable.copy(weeksInTerm = weeks.coerceIn(1, 30))
        preferences.saveTimetable(updated)
        TodayWidgetProvider.update(appContext)
        return updated
    }

    suspend fun examsFor(year: Int, term: Int): List<Exam> =
        preferences.load().examsFor(year, term)

    suspend fun saveExam(year: Int, term: Int, exam: Exam): List<Exam> {
        val current = examsFor(year, term)
        val next = (current.filterNot { it.id == exam.id } + exam)
            .sortedBy { it.sortKey }
        preferences.saveExams(year, term, next)
        return next
    }

    suspend fun deleteExam(year: Int, term: Int, id: String): List<Exam> {
        val next = examsFor(year, term).filterNot { it.id == id }
        preferences.saveExams(year, term, next)
        return next
    }

    suspend fun logout() {
        preferences.clearAll()
        TodayWidgetProvider.update(appContext)
    }

    private fun Timetable.withStartDatePreserving(
        year: Int,
        term: Int,
        previous: Timetable?,
    ): Timetable {
        val start = TermCalendar.startDateFor(year, term, previous)
        val weeks = previous?.takeIf { it.year == year && it.term == term }?.weeksInTerm
        return copy(startDate = start.toString(), weeksInTerm = weeks ?: weeksInTerm)
    }
}
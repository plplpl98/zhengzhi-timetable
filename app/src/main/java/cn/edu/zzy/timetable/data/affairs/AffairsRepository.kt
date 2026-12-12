package cn.edu.zzy.timetable.data.affairs

import android.content.Context
import cn.edu.zzy.timetable.data.PreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 学工模块的本地状态与网络会话。
 *
 * 密码只在登录那一次用于换取 Cookie，不落盘；Cookie 加密后保存，App 重启
 * 或升级安装后仍可续用，直到平台会话过期（此时会自动回到登录页）。
 */
class AffairsRepository(context: Context) {

    private val appContext = context.applicationContext
    private val preferences = PreferencesRepository(appContext)
    private val dumpDir = File(appContext.filesDir, "affairs")
    private var client: AffairsClient? = null

    suspend fun stored(): AffairsStored = preferences.load().affairs

    /** 之前保存过会话 Cookie，可以尝试免登录恢复。 */
    suspend fun hasStoredSession(): Boolean = preferences.loadAffairsCookies().isNotBlank()

    private suspend fun ensureClient(): AffairsClient {
        client?.let { return it }
        val saved = preferences.loadAffairsCookies()
        return AffairsClient(dumpDir = dumpDir, savedCookies = saved).also { client = it }
    }

    suspend fun login(account: String, password: String): AffairsStored = withContext(Dispatchers.IO) {
        val fresh = AffairsClient(dumpDir = dumpDir)
        val result = fresh.login(account, password)
        client = fresh
        val stored = AffairsStored(
            account = account.trim(),
            studentName = result.studentName,
            lastSyncAt = System.currentTimeMillis(),
        )
        preferences.saveAffairs(stored)
        preferences.saveAffairsCookies(fresh.cookieHeader())
        stored
    }

    suspend fun refresh(): LeaveSnapshot = withContext(Dispatchers.IO) {
        val active = ensureClient()
        val snapshot = active.loadLeaveHome()
        preferences.saveAffairsCookies(active.cookieHeader())
        val stored = preferences.load().affairs
        if (stored.account.isNotBlank()) {
            preferences.saveAffairs(stored.copy(lastSyncAt = System.currentTimeMillis()))
        }
        snapshot
    }

    suspend fun openForm(url: String): LeaveForm = withContext(Dispatchers.IO) {
        val active = ensureClient()
        val form = active.loadForm(url)
        preferences.saveAffairsCookies(active.cookieHeader())
        form
    }

    suspend fun submit(form: LeaveForm, values: Map<String, String>): SubmitResult =
        withContext(Dispatchers.IO) {
            val active = ensureClient()
            val result = active.submit(form, values)
            preferences.saveAffairsCookies(active.cookieHeader())
            result
        }

    suspend fun logout() = withContext(Dispatchers.IO) {
        client = null
        preferences.clearAffairsCookies()
        val stored = preferences.load().affairs
        preferences.saveAffairs(stored.copy(lastSyncAt = 0L))
    }

    fun hasSession(): Boolean = client != null
}

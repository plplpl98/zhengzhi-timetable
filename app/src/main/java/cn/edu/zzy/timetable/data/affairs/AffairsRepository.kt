package cn.edu.zzy.timetable.data.affairs

import android.content.Context
import cn.edu.zzy.timetable.data.PreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 学工模块的本地状态与网络会话。
 *
 * Cookie 加密保存以恢复平台会话。用户选择保存密码时，密码也会加密保存，
 * 供下次在登录页预填。
 */
class AffairsRepository(context: Context) {

    private val appContext = context.applicationContext
    private val preferences = PreferencesRepository(appContext)
    private val dumpDir = File(appContext.filesDir, "affairs")
    private var client: AffairsClient? = null

    suspend fun stored(): AffairsStored = preferences.load().affairs

    suspend fun loadSavedPassword(): String = preferences.loadAffairsPassword()

    suspend fun clearSavedPassword() = preferences.clearAffairsPassword()

    /** 之前保存过会话 Cookie，可以尝试免登录恢复。 */
    suspend fun hasStoredSession(): Boolean = preferences.loadAffairsCookies().isNotBlank()

    private suspend fun ensureClient(): AffairsClient {
        client?.let { return it }
        val saved = preferences.loadAffairsCookies()
        return AffairsClient(dumpDir = dumpDir, savedCookies = saved).also { client = it }
    }

    suspend fun login(account: String, password: String, savePassword: Boolean): AffairsStored = withContext(Dispatchers.IO) {
        val fresh = AffairsClient(dumpDir = dumpDir)
        val result = fresh.login(account, password)
        val stored = AffairsStored(
            account = account.trim(),
            studentName = result.studentName,
            lastSyncAt = System.currentTimeMillis(),
        )
        preferences.saveAffairsLogin(stored, if (savePassword) password else "", fresh.cookieHeader())
        client = fresh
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

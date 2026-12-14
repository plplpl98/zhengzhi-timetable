package cn.edu.zzy.timetable.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import cn.edu.zzy.timetable.data.affairs.AffairsStored
import cn.edu.zzy.timetable.data.ilife.IlifeActiveDevice
import cn.edu.zzy.timetable.data.ilife.IlifePendingRecharge
import cn.edu.zzy.timetable.data.ilife.IlifeStored
import cn.edu.zzy.timetable.data.ilife.ilifePendingRechargeKey
import cn.edu.zzy.timetable.data.ilife.ilifeActiveDeviceKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException

private val Context.appDataStore by preferencesDataStore(name = "zzy_timetable")

class PreferencesRepository(context: Context) {

    private val appContext = context.applicationContext
    private val secureStore = SecureStore()

    suspend fun load(): StoredState = withContext(Dispatchers.IO) {
        val raw = try {
            appContext.appDataStore.data.first()
        } catch (_: IOException) {
            emptyPreferences()
        }
        val timetables = parseTimetables(raw[Keys.TIMETABLES_JSON])
        val selectedYear = raw[Keys.SELECTED_YEAR] ?: 0
        val selectedTerm = raw[Keys.SELECTED_TERM] ?: 0
        val current = raw[Keys.TIMETABLE_JSON].orEmpty()
            .takeIf { it.isNotBlank() }
            ?.let(Timetable::fromJson)
        val timetable = current
            ?.takeIf { it.year == selectedYear && it.term == selectedTerm }
            ?: timetables[TermOption(selectedYear, selectedTerm).storageKey]
            ?: current

        val ilifePhone = raw[Keys.ILIFE_PHONE].orEmpty()
        val ilifeToken = secureStore.decrypt(raw[Keys.ILIFE_TOKEN].orEmpty()).orEmpty()
        val ilifeActiveDevice = if (ilifeToken.isBlank()) null else {
            ilifeActiveDeviceKey(ilifePhone)?.let { key ->
                raw[stringPreferencesKey(key)]?.let { parseIlifeActiveDevice(it) }
            }
        }

        StoredState(
            username = raw[Keys.USERNAME].orEmpty(),
            password = secureStore.decrypt(raw[Keys.PASSWORD].orEmpty()).orEmpty(),
            baseUrl = raw[Keys.BASE_URL].orEmpty(),
            sessionCookie = secureStore.decrypt(raw[Keys.SESSION_COOKIE].orEmpty()).orEmpty(),
            studentName = raw[Keys.STUDENT_NAME].orEmpty(),
            selectedYear = selectedYear,
            selectedTerm = selectedTerm,
            timetable = timetable,
            showWeekend = raw[Keys.SHOW_WEEKEND] ?: false,
            lastSyncAt = raw[Keys.LAST_SYNC_AT] ?: 0L,
            lastUpdateCheckAt = raw[Keys.LAST_UPDATE_CHECK_AT] ?: 0L,
            skippedUpdateVersion = raw[Keys.SKIPPED_UPDATE_VERSION] ?: 0L,
            localMode = raw[Keys.LOCAL_MODE] ?: false,
            termTimetables = timetables,
            classTimes = ClassTimeDefaults.normalize(
                SectionTime.listFromJson(raw[Keys.CLASS_TIMES_JSON]).orEmpty(),
            ),
            exams = Exam.mapFromJson(raw[Keys.EXAMS_JSON]),
            affairs = AffairsStored(
                account = raw[Keys.AFFAIRS_ACCOUNT].orEmpty(),
                studentName = raw[Keys.AFFAIRS_NAME].orEmpty(),
                lastSyncAt = raw[Keys.AFFAIRS_LAST_SYNC] ?: 0L,
            ),
            ilife = IlifeStored(
                token = ilifeToken,
                phone = ilifePhone,
                uid = raw[Keys.ILIFE_UID].orEmpty(),
                name = raw[Keys.ILIFE_NAME].orEmpty(),
                ep = raw[Keys.ILIFE_EP].orEmpty(),
                lastSyncAt = raw[Keys.ILIFE_LAST_SYNC] ?: 0L,
                activeDevice = ilifeActiveDevice,
                pendingRecharge = if (ilifeToken.isBlank()) null else {
                    ilifePendingRechargeKey(ilifePhone)?.let { key ->
                        raw[stringPreferencesKey(key)]?.let(IlifePendingRecharge::fromJson)
                    }
                },
            ),
            themeMode = ThemeMode.fromKey(raw[Keys.THEME_MODE]),
            themePalette = ThemePalette.fromKey(raw[Keys.THEME_PALETTE]),
        )
    }

    suspend fun timetableFor(year: Int, term: Int): Timetable? = withContext(Dispatchers.IO) {
        val prefs = try {
            appContext.appDataStore.data.first()
        } catch (_: IOException) {
            emptyPreferences()
        }
        val key = TermOption(year, term).storageKey
        parseTimetables(prefs[Keys.TIMETABLES_JSON])[key]
            ?: prefs[Keys.TIMETABLE_JSON].orEmpty()
                .takeIf { it.isNotBlank() }
                ?.let(Timetable::fromJson)
                ?.takeIf { it.year == year && it.term == term }
    }

    suspend fun saveLogin(
        username: String,
        password: String,
        baseUrl: String,
        sessionCookie: String,
        studentName: String,
    ) = edit {
        it[Keys.USERNAME] = username
        it[Keys.PASSWORD] = secureStore.encrypt(password)
        it[Keys.BASE_URL] = baseUrl
        it[Keys.SESSION_COOKIE] = secureStore.encrypt(sessionCookie)
        if (studentName.isNotBlank()) it[Keys.STUDENT_NAME] = studentName
    }

    suspend fun saveSession(
        baseUrl: String,
        sessionCookie: String,
        studentName: String,
    ) = edit {
        it[Keys.BASE_URL] = baseUrl
        it[Keys.SESSION_COOKIE] = secureStore.encrypt(sessionCookie)
        if (studentName.isNotBlank()) it[Keys.STUDENT_NAME] = studentName
    }

    suspend fun saveTimetable(timetable: Timetable, markSynced: Boolean = false) = edit { prefs ->
        val map = parseTimetables(prefs[Keys.TIMETABLES_JSON])
        map[TermOption(timetable.year, timetable.term).storageKey] = timetable
        prefs[Keys.TIMETABLES_JSON] = encodeTimetables(map)
        prefs[Keys.TIMETABLE_JSON] = timetable.toJson().toString()
        prefs[Keys.SELECTED_YEAR] = timetable.year
        prefs[Keys.SELECTED_TERM] = timetable.term
        if (markSynced) prefs[Keys.LAST_SYNC_AT] = System.currentTimeMillis()
        if (timetable.studentName.isNotBlank()) {
            prefs[Keys.STUDENT_NAME] = timetable.studentName
        }
    }

    suspend fun saveSelection(year: Int, term: Int) = edit {
        it[Keys.SELECTED_YEAR] = year
        it[Keys.SELECTED_TERM] = term
    }

    suspend fun saveShowWeekend(show: Boolean) = edit {
        it[Keys.SHOW_WEEKEND] = show
    }

    suspend fun saveLocalMode(enabled: Boolean) = edit {
        it[Keys.LOCAL_MODE] = enabled
    }

    suspend fun saveClassTimes(times: List<SectionTime>) = edit {
        it[Keys.CLASS_TIMES_JSON] = SectionTime.listToJson(ClassTimeDefaults.normalize(times))
    }

    suspend fun saveExams(year: Int, term: Int, exams: List<Exam>) = edit { prefs ->
        val map = Exam.mapFromJson(prefs[Keys.EXAMS_JSON]).toMutableMap()
        map[TermOption(year, term).storageKey] = exams.sortedBy { it.sortKey }
        prefs[Keys.EXAMS_JSON] = Exam.mapToJson(map)
    }

    suspend fun saveUpdateCheckTime(time: Long) = edit {
        it[Keys.LAST_UPDATE_CHECK_AT] = time
    }

    suspend fun saveThemeMode(mode: ThemeMode) = edit {
        it[Keys.THEME_MODE] = mode.key
    }

    suspend fun saveThemePalette(palette: ThemePalette) = edit {
        it[Keys.THEME_PALETTE] = palette.key
    }

    suspend fun saveAffairs(stored: AffairsStored) = edit {
        it[Keys.AFFAIRS_ACCOUNT] = stored.account
        it[Keys.AFFAIRS_NAME] = stored.studentName
        it[Keys.AFFAIRS_LAST_SYNC] = stored.lastSyncAt
    }

    suspend fun saveAffairsLogin(stored: AffairsStored, password: String, cookies: String) = edit {
        it[Keys.AFFAIRS_ACCOUNT] = stored.account
        it[Keys.AFFAIRS_NAME] = stored.studentName
        it[Keys.AFFAIRS_LAST_SYNC] = stored.lastSyncAt
        if (password.isEmpty()) it.remove(Keys.AFFAIRS_PASSWORD)
        else it[Keys.AFFAIRS_PASSWORD] = secureStore.encrypt(password)
        if (cookies.isBlank()) it.remove(Keys.AFFAIRS_COOKIES)
        else it[Keys.AFFAIRS_COOKIES] = secureStore.encrypt(cookies)
    }

    suspend fun loadAffairsPassword(): String = withContext(Dispatchers.IO) {
        val prefs = try {
            appContext.appDataStore.data.first()
        } catch (_: IOException) {
            emptyPreferences()
        }
        secureStore.decrypt(prefs[Keys.AFFAIRS_PASSWORD].orEmpty()).orEmpty()
    }

    suspend fun clearAffairsPassword() = edit { it.remove(Keys.AFFAIRS_PASSWORD) }

    suspend fun clearAffairs() = edit {
        it.remove(Keys.AFFAIRS_ACCOUNT)
        it.remove(Keys.AFFAIRS_NAME)
        it.remove(Keys.AFFAIRS_LAST_SYNC)
        it.remove(Keys.AFFAIRS_PASSWORD)
        it.remove(Keys.AFFAIRS_COOKIES)
    }

    suspend fun loadAffairsCookies(): String = withContext(Dispatchers.IO) {
        val prefs = try {
            appContext.appDataStore.data.first()
        } catch (_: IOException) {
            emptyPreferences()
        }
        secureStore.decrypt(prefs[Keys.AFFAIRS_COOKIES].orEmpty()).orEmpty()
    }

    suspend fun saveAffairsCookies(cookies: String) = edit {
        if (cookies.isBlank()) {
            it.remove(Keys.AFFAIRS_COOKIES)
        } else {
            it[Keys.AFFAIRS_COOKIES] = secureStore.encrypt(cookies)
        }
    }

    suspend fun clearAffairsCookies() = edit { it.remove(Keys.AFFAIRS_COOKIES) }

    suspend fun saveIlife(stored: IlifeStored) = edit {
        it[Keys.ILIFE_TOKEN] = secureStore.encrypt(stored.token)
        it[Keys.ILIFE_PHONE] = stored.phone
        it[Keys.ILIFE_UID] = stored.uid
        it[Keys.ILIFE_NAME] = stored.name
        it[Keys.ILIFE_EP] = stored.ep
        it[Keys.ILIFE_LAST_SYNC] = stored.lastSyncAt
    }

    suspend fun updateIlifeProfile(stored: IlifeStored) = edit {
        if (secureStore.decrypt(it[Keys.ILIFE_TOKEN].orEmpty()) == stored.token &&
            it[Keys.ILIFE_PHONE] == stored.phone
        ) {
            it[Keys.ILIFE_UID] = stored.uid
            it[Keys.ILIFE_NAME] = stored.name
            it[Keys.ILIFE_EP] = stored.ep
            it[Keys.ILIFE_LAST_SYNC] = stored.lastSyncAt
        }
    }

    suspend fun saveIlifeActiveDevice(phone: String, active: IlifeActiveDevice?) {
        val key = stringPreferencesKey(requireNotNull(ilifeActiveDeviceKey(phone)))
        edit { prefs ->
            if (active == null) prefs.remove(key)
            else prefs[key] = JSONObject().put("id", active.id).put("name", active.name).toString()
        }
    }

    suspend fun clearIlifeActiveDevice(phone: String, expected: IlifeActiveDevice) {
        val key = stringPreferencesKey(requireNotNull(ilifeActiveDeviceKey(phone)))
        edit {
            if (it[key]?.let(::parseIlifeActiveDevice) == expected) it.remove(key)
        }
    }

    private fun parseIlifeActiveDevice(value: String): IlifeActiveDevice? = runCatching {
        val obj = JSONObject(value)
        val id = obj.getString("id").takeIf { it.isNotBlank() } ?: return null
        IlifeActiveDevice(id, obj.getString("name"))
    }.getOrNull()

    suspend fun saveIlifePendingRecharge(phone: String, pending: IlifePendingRecharge): Boolean {
        val key = stringPreferencesKey(requireNotNull(ilifePendingRechargeKey(phone)))
        val prefs = appContext.appDataStore.edit {
            if (it[key]?.let(IlifePendingRecharge::fromJson) == null) {
                it[key] = pending.toJson()
            }
        }
        return prefs[key]?.let(IlifePendingRecharge::fromJson) == pending
    }

    suspend fun clearIlifePendingRecharge(phone: String, orderId: String) {
        val key = stringPreferencesKey(requireNotNull(ilifePendingRechargeKey(phone)))
        edit {
            if (it[key]?.let(IlifePendingRecharge::fromJson)?.orderId == orderId) it.remove(key)
        }
    }

    // Keep account-scoped records for the same account's next login.
    suspend fun clearIlife() = edit {
        it.remove(Keys.ILIFE_TOKEN)
        it.remove(Keys.ILIFE_PHONE)
        it.remove(Keys.ILIFE_UID)
        it.remove(Keys.ILIFE_NAME)
        it.remove(Keys.ILIFE_EP)
        it.remove(Keys.ILIFE_LAST_SYNC)
    }

    suspend fun saveSkippedUpdate(versionCode: Long) = edit {
        it[Keys.SKIPPED_UPDATE_VERSION] = versionCode
    }

    suspend fun clearAll() = edit { it.clear() }

    private suspend fun edit(block: (MutablePreferences) -> Unit) {
        appContext.appDataStore.edit { prefs -> block(prefs) }
    }

    private fun parseTimetables(text: String?): MutableMap<String, Timetable> {
        if (text.isNullOrBlank()) return mutableMapOf()
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return mutableMapOf()
        val result = mutableMapOf<String, Timetable>()
        root.keys().forEach { key ->
            root.optJSONObject(key)?.let { Timetable.fromJson(it.toString()) }?.let { result[key] = it }
        }
        return result
    }

    private fun encodeTimetables(map: Map<String, Timetable>): String {
        val root = JSONObject()
        map.forEach { (key, timetable) -> root.put(key, timetable.toJson()) }
        return root.toString()
    }

    private object Keys {
        val USERNAME = stringPreferencesKey("username")
        val PASSWORD = stringPreferencesKey("password_encrypted")
        val BASE_URL = stringPreferencesKey("base_url")
        val SESSION_COOKIE = stringPreferencesKey("session_cookie_encrypted")
        val STUDENT_NAME = stringPreferencesKey("student_name")
        val SELECTED_YEAR = intPreferencesKey("selected_year")
        val SELECTED_TERM = intPreferencesKey("selected_term")
        val TIMETABLE_JSON = stringPreferencesKey("timetable_json")
        val TIMETABLES_JSON = stringPreferencesKey("timetables_json")
        val SHOW_WEEKEND = booleanPreferencesKey("show_weekend")
        val LOCAL_MODE = booleanPreferencesKey("local_mode")
        val LAST_SYNC_AT = longPreferencesKey("last_sync_at")
        val LAST_UPDATE_CHECK_AT = longPreferencesKey("last_update_check_at")
        val SKIPPED_UPDATE_VERSION = longPreferencesKey("skipped_update_version")
        val CLASS_TIMES_JSON = stringPreferencesKey("class_times_json")
        val EXAMS_JSON = stringPreferencesKey("exams_json")
        val ILIFE_TOKEN = stringPreferencesKey("ilife_token_encrypted")
        val ILIFE_PHONE = stringPreferencesKey("ilife_phone")
        val ILIFE_UID = stringPreferencesKey("ilife_uid")
        val ILIFE_NAME = stringPreferencesKey("ilife_name")
        val ILIFE_EP = stringPreferencesKey("ilife_ep")
        val ILIFE_LAST_SYNC = longPreferencesKey("ilife_last_sync")
        val AFFAIRS_ACCOUNT = stringPreferencesKey("affairs_account")
        val AFFAIRS_NAME = stringPreferencesKey("affairs_name")
        val AFFAIRS_LAST_SYNC = longPreferencesKey("affairs_last_sync")
        val AFFAIRS_COOKIES = stringPreferencesKey("affairs_cookies_encrypted")
        val AFFAIRS_PASSWORD = stringPreferencesKey("affairs_password_encrypted")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_PALETTE = stringPreferencesKey("theme_palette")
    }
}
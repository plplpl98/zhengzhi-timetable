package cn.edu.zzy.timetable.data.ilife

import android.content.Context
import cn.edu.zzy.timetable.data.PreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.util.UUID

class IlifeRepository(context: Context) {

    private val appContext = context.applicationContext
    private val preferences = PreferencesRepository(appContext)
    private val client = IlifeClient()

    data class RemoteSnapshot(
        val account: IlifeAccount?,
        val devices: List<IlifeDevice>,
        val wallet: IlifeWallet?,
        val bills: List<IlifeBill>,
        val products: List<IlifeProduct> = emptyList(),
        val error: String? = null,
        /** 服务端判定 token 失效，需要重新登录。 */
        val authExpired: Boolean = false,
    )

    data class Captcha(val key: String, val image: ByteArray?)

    suspend fun stored(): IlifeStored = withContext(Dispatchers.IO) { preferences.load().ilife }

    suspend fun captcha(): Captcha = withContext(Dispatchers.IO) {
        val key = UUID.randomUUID().toString().replace("-", "")
        Captcha(key, client.captcha(key))
    }

    suspend fun sendSms(phone: String, graphicCode: String, key: String): String? =
        withContext(Dispatchers.IO) { client.sendSms(phone, graphicCode, key) }

    suspend fun login(phone: String, smsCode: String): Result<IlifeStored> =
        withContext(Dispatchers.IO) {
            val existing = preferences.load().ilife
            client.login(phone, smsCode).map { fresh ->
                val merged = fresh.copy(
                    name = existing.name,
                    ep = existing.ep,
                    lastSyncAt = System.currentTimeMillis(),
                )
                preferences.saveIlife(merged)
                merged
            }
        }

    suspend fun refresh(stored: IlifeStored): RemoteSnapshot = withContext(Dispatchers.IO) {
        val token = stored.token
        if (token.isBlank()) {
            return@withContext RemoteSnapshot(
                null, emptyList(), null, emptyList(), emptyList(), "未登录",
            )
        }
        try {
            // master 失败（含 token 失效）需要让上层感知，因此不吞异常。
            val (account, devices) = client.master(token)
            coroutineScope {
                val wallet = async { runCatching { client.wallet(token) }.getOrNull() }
                val bills = async { client.bills(token) }
                val walletValue = wallet.await()
                val billList = bills.await()
                val accountUid = account?.id?.takeIf { it.isNotBlank() } ?: stored.uid
                val name = account?.name.orEmpty()
                var ep = account?.ep?.takeIf { it.isNotBlank() }
                    ?: walletValue?.ep.orEmpty()
                // master / wallet 没给学校编号时补一次，否则充值下单会报系统错误。
                if (ep.isBlank()) {
                    ep = client.enterpriseList(token).orEmpty()
                }
                if (account != null &&
                    (name != stored.name ||
                        accountUid != stored.uid ||
                        (ep.isNotBlank() && ep != stored.ep))
                ) {
                    preferences.saveIlife(
                        stored.copy(
                            uid = accountUid,
                            name = name,
                            ep = ep,
                            lastSyncAt = System.currentTimeMillis(),
                        ),
                    )
                }
                val productList = client.products(token, ep)
                RemoteSnapshot(
                    account = account,
                    devices = devices,
                    wallet = walletValue,
                    bills = billList,
                    products = productList,
                )
            }
        } catch (e: IlifeAuthException) {
            RemoteSnapshot(
                null, emptyList(), null, emptyList(), emptyList(),
                e.message ?: "登录状态已过期",
                authExpired = true,
            )
        } catch (e: Exception) {
            RemoteSnapshot(
                null, emptyList(), null, emptyList(), emptyList(),
                "刷新失败：${e.message ?: "网络不可用"}",
            )
        }
    }

    suspend fun toggleDevice(
        stored: IlifeStored,
        device: IlifeDevice,
        start: Boolean,
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val message = if (start) {
            client.startDevice(stored.token, device.id)
        } else {
            client.stopDevice(stored.token, device.id)
        }
        if (message == null) true to (if (start) "已启动" else "已结束") else false to message
    }

    /** 创建充值订单，返回服务端订单号。 */
    suspend fun createOrder(
        stored: IlifeStored,
        productId: String,
    ): IlifeRechargeResult = withContext(Dispatchers.IO) {
        if (stored.token.isBlank()) {
            return@withContext IlifeRechargeResult(false, "未登录")
        }
        // uid 即 account.id，也就是钱包的 owner.id。
        client.createRechargeOrder(stored.token, stored.ep, stored.uid, productId)
    }

    /** 用 NFC 卡号解析设备；未登录或无匹配时返回 null。 */
    suspend fun resolveTagDevice(stored: IlifeStored, code: String): IlifeTagDevice? =
        withContext(Dispatchers.IO) {
            if (stored.token.isBlank() || code.isBlank()) null
            else client.tagDevice(stored.token, code)
        }

    /** 申请支付宝预支付，返回 SDK 需要的 orderInfo。 */
    suspend fun prepayAlipay(
        stored: IlifeStored,
        orderId: String,
    ): IlifeRechargeResult = withContext(Dispatchers.IO) {
        if (stored.token.isBlank()) {
            return@withContext IlifeRechargeResult(false, "未登录")
        }
        client.prepayAlipay(stored.token, orderId)
    }

    /** 查询充值订单状态；3 表示已完成。 */
    suspend fun billStatus(stored: IlifeStored, orderId: String): Int? =
        withContext(Dispatchers.IO) {
            if (stored.token.isBlank()) null else client.billStatus(stored.token, orderId)
        }

    /** 重新拉取充值产品。 */
    suspend fun products(stored: IlifeStored): List<IlifeProduct> =
        withContext(Dispatchers.IO) {
            if (stored.token.isBlank()) emptyList()
            else client.products(stored.token, stored.ep)
        }

    suspend fun closeOrder(stored: IlifeStored, billId: String) =
        withContext(Dispatchers.IO) {
            if (stored.token.isNotBlank()) client.closeOrder(stored.token, billId)
        }

    suspend fun logout() {
        withContext(Dispatchers.IO) { preferences.clearIlife() }
    }
}
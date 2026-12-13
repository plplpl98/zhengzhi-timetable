package cn.edu.zzy.timetable.data.ilife

import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs

/** 惠生活798 在本机保存的登录状态（token 加密存储）。 */
data class IlifeStored(
    val token: String = "",
    val phone: String = "",
    val uid: String = "",
    val name: String = "",
    /** 服务端下发的学校/企业编号，充值下单时可能需要。 */
    val ep: String = "",
    val lastSyncAt: Long = 0L,
    val activeDevice: IlifeActiveDevice? = null,
    val pendingRecharge: IlifePendingRecharge? = null,
) {
    val loggedIn: Boolean get() = token.isNotBlank()
}

/** A start acknowledged for this account; the device's current usage is not verified. */
data class IlifeActiveDevice(val id: String, val name: String) {
    fun afterCommand(deviceId: String, start: Boolean, acknowledged: Boolean): IlifeActiveDevice? =
        if (acknowledged && !start && id == deviceId) null else this
}

// The verified login phone is always available at SMS login, unlike the optional UID.
private fun ilifeAccountPhone(phone: String): String? = phone.trim()
    .takeIf { it.length == 11 && it.first() == '1' && it.all { c -> c in '0'..'9' } }

internal fun ilifeActiveDeviceKey(phone: String): String? =
    ilifeAccountPhone(phone)?.let { "ilife_active_device_$it" }

internal fun ilifePendingRechargeKey(phone: String): String? =
    ilifeAccountPhone(phone)?.let { "ilife_pending_recharge_$it" }

data class IlifePendingRecharge(val orderId: String, val amount: Double) {
    init {
        require(orderId.isNotBlank() && amount.isFinite() && amount > 0)
    }

    internal fun toJson(): String = JSONObject().put("orderId", orderId).put("amount", amount).toString()

    internal companion object {
        fun fromJson(value: String): IlifePendingRecharge? = runCatching {
            val obj = JSONObject(value)
            IlifePendingRecharge(obj.getString("orderId"), obj.getDouble("amount"))
        }.getOrNull()
    }
}

data class IlifeAccount(
    val id: String,
    val name: String,
    val phone: String = "",
    val ep: String = "",
)

data class IlifeDevice(
    val id: String,
    val name: String,
    /** 设备运行状态，1 视为正在使用。 */
    val running: Boolean,
) {
    val statusText: String get() = if (running) "正在使用" else "空闲"
}

data class IlifeWallet(
    val cash: Double,
    val gift: Double,
    val total: Double,
    val auth: Boolean,
    /** 钱包所属学校/企业编号（`ep.id`），充值接口的 `ep` 字段。 */
    val ep: String = "",
    /** 钱包所属用户编号（`owner.id`），充值接口的 `owner.id` / `contact.id`。 */
    val ownerId: String = "",
    /** 学校/企业名称，展示用。 */
    val name: String = "",
)

/** 服务端下发的充值产品（固定面额，官方 App 也是选商品而非自由填金额）。 */
data class IlifeProduct(
    val id: String,
    val name: String,
    val price: Double,
    val originalPrice: Double? = null,
    val desc: String = "",
) {
    val hasDiscount: Boolean get() = originalPrice != null && originalPrice > price
}

data class IlifeBill(
    val id: String,
    val title: String,
    val amount: Double,
    val time: Long,
    val isCredit: Boolean,
) {
    internal fun amountText(locale: Locale = Locale.getDefault(Locale.Category.FORMAT)): String =
        String.format(locale, "%+.2f", if (isCredit) abs(amount) else -abs(amount))
}

/** 官方充值支付渠道（微信、支付宝等，由服务端下发）。 */
data class IlifePayChannel(
    val id: String,
    val name: String,
    val type: String = "",
)

/** 通过 NFC 卡号解析到的设备（沐浴 / 饮水 / 洗衣等）。 */
data class IlifeTagDevice(
    val id: String,
    val name: String,
    /** 设备类别：沐浴、饮水、洗衣、门禁或设备。 */
    val kind: String,
    val running: Boolean = false,
    /** 服务端下发的原始设备类型，仅用于展示/调试。 */
    val deviceType: String = "",
) {
    val statusText: String get() = if (running) "正在使用" else "空闲"
}

/** 一次充值下单的结果。ok 表示服务端已受理，不一定代表已支付。 */
data class IlifeRechargeResult(
    val ok: Boolean,
    val message: String,
    val payUrl: String? = null,
    val orderId: String = "",
    /** 支付宝 SDK 需要的 orderInfo 字符串（`/trans/prepay/21` 返回）。 */
    val paymentString: String? = null,
    /** 服务端只下发了 App SDK 支付参数，需跳转官方 App 完成付款。 */
    val needsOfficialApp: Boolean = false,
)

/** 生活页面的 UI 状态。 */
data class IlifeUiState(
    val loggedIn: Boolean = false,
    val phone: String = "",
    val uid: String = "",
    val name: String = "",
    val captchaKey: String = "",
    val captcha: ByteArray? = null,
    val loginBusy: Boolean = false,
    val smsBusy: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null,
    val wallet: IlifeWallet? = null,
    val devices: List<IlifeDevice> = emptyList(),
    val bills: List<IlifeBill> = emptyList(),
    val deviceBusyId: String = "",
    val activeDevice: IlifeActiveDevice? = null,
    /** 服务端下发的充值产品（固定面额）。 */
    val products: List<IlifeProduct> = emptyList(),
    /** 正在加载充值产品。 */
    val productsBusy: Boolean = false,
    /** 当前选中的充值产品。 */
    val selectedProductId: String = "",
    /** 正在创建充值订单。 */
    val orderBusy: Boolean = false,
    /** 已创建、等待支付的充值订单号。 */
    val rechargeBillId: String = "",
    /** 已创建订单的金额（元）。 */
    val rechargeAmount: Double = 0.0,
    /** 正在提交预支付。 */
    val rechargeBusy: Boolean = false,
    /** 充值下单后的提示。 */
    val rechargeNote: String? = null,
    /** 待交给支付宝 SDK 的 orderInfo；非空时由界面调起支付宝。 */
    val pendingAlipay: String? = null,
    /** 最近一次 NFC 读到的卡号（十六进制）。 */
    val nfcTagId: String = "",
    /** NFC 读取提示。 */
    val nfcNote: String? = null,
    /** 正在通过卡号解析设备。 */
    val nfcBusy: Boolean = false,
    /** 卡号解析到的设备。 */
    val nfcDevice: IlifeTagDevice? = null,
    /** 最近一次成功拉取远端数据的时间，用于节流。 */
    val lastLoadedAt: Long = 0L,
)
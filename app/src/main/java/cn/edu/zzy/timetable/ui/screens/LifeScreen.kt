package cn.edu.zzy.timetable.ui.screens

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.edu.zzy.timetable.MainUiState
import cn.edu.zzy.timetable.QrScanActivity
import cn.edu.zzy.timetable.data.ilife.IlifeBill
import cn.edu.zzy.timetable.data.ilife.IlifeDevice
import cn.edu.zzy.timetable.data.ilife.IlifeProduct
import cn.edu.zzy.timetable.data.ilife.IlifeTagDevice
import cn.edu.zzy.timetable.data.ilife.IlifeWallet
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun LifeScreen(
    state: MainUiState,
    onRefresh: () -> Unit,
    onRefreshCaptcha: () -> Unit,
    onSendSms: (String, String) -> Unit,
    onLogin: (String, String) -> Unit,
    onToggleDevice: (IlifeDevice) -> Unit,
    onToggleNfcDevice: () -> Unit,
    onStopActiveDevice: () -> Unit,
    onForgetActiveDevice: () -> Unit,
    onScannedDevice: (String) -> Unit,
    onRefreshProducts: () -> Unit,
    onSelectProduct: (String) -> Unit,
    onCreateOrder: (String) -> Unit,
    onVerifyOrder: () -> Unit,
    onCancelOrder: () -> Unit,
    onOpenOfficial: () -> Unit,
    onClearNfc: () -> Unit,
    onLogout: () -> Unit,
) {
    val life = state.ilife
    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        result.contents?.takeIf { it.isNotBlank() }?.let(onScannedDevice)
    }
    val onScan: () -> Unit = {
        scanLauncher.launch(
            ScanOptions().apply {
                setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                setCaptureActivity(QrScanActivity::class.java)
                setPrompt("将设备二维码放入框内")
                setBeepEnabled(false)
                setBarcodeImageEnabled(false)
            },
        )
    }
    if (!life.loggedIn) {
        LifeLogin(
            state = state,
            onRefreshCaptcha = onRefreshCaptcha,
            onSendSms = onSendSms,
            onLogin = onLogin,
            onClearNfc = onClearNfc,
            onScan = onScan,
        )
        return
    }
    LifeContent(
        state = state,
        onRefresh = onRefresh,
        onToggleDevice = onToggleDevice,
        onToggleNfcDevice = onToggleNfcDevice,
        onStopActiveDevice = onStopActiveDevice,
        onForgetActiveDevice = onForgetActiveDevice,
        onScan = onScan,
        onRefreshProducts = onRefreshProducts,
        onSelectProduct = onSelectProduct,
        onCreateOrder = onCreateOrder,
        onVerifyOrder = onVerifyOrder,
        onCancelOrder = onCancelOrder,
        onOpenOfficial = onOpenOfficial,
        onClearNfc = onClearNfc,
        onLogout = onLogout,
    )
}

// ---------------------------------------------------------------- 登录

@Composable
private fun LifeLogin(
    state: MainUiState,
    onRefreshCaptcha: () -> Unit,
    onSendSms: (String, String) -> Unit,
    onLogin: (String, String) -> Unit,
    onClearNfc: () -> Unit,
    onScan: () -> Unit,
) {
    val life = state.ilife
    var phone by rememberSaveable { mutableStateOf(life.phone) }
    var graphic by rememberSaveable { mutableStateOf("") }
    var sms by rememberSaveable { mutableStateOf("") }
    val colors = MaterialTheme.colorScheme
    val formBusy = life.smsBusy || life.loginBusy
    val validPhone = phone.length == 11 && phone.startsWith('1') && phone.all { it in '0'..'9' }

    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            color = Color.Transparent,
            shadowElevation = 1.dp,
        ) {
            Box(
                Modifier
                    .background(
                        Brush.linearGradient(
                            listOf(
                                colors.tertiaryContainer,
                                colors.tertiaryContainer.copy(alpha = 0.75f),
                                colors.primaryContainer.copy(alpha = 0.5f),
                            ),
                        ),
                    )
                    .padding(20.dp),
            ) {
                Column {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surface.copy(alpha = 0.55f),
                        modifier = Modifier.size(50.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.Wallet,
                                contentDescription = null,
                                tint = colors.onTertiaryContainer,
                                modifier = Modifier.size(27.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "惠生活798",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.onTertiaryContainer,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "登录后可查看校园卡余额、洗衣设备并进入充值。账号信息只保存在本机。",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onTertiaryContainer.copy(alpha = 0.8f),
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        NfcCard(
            tagId = life.nfcTagId,
            note = life.nfcNote,
            device = life.nfcDevice,
            busy = life.nfcBusy,
            onToggle = null,
            onClear = onClearNfc,
            onScan = onScan,
        )

        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            value = phone,
            onValueChange = { input ->
                phone = input.filter { it.isDigit() }.take(11)
            },
            label = { Text("手机号") },
            leadingIcon = {
                Icon(Icons.Rounded.Person, contentDescription = null, tint = colors.onSurfaceVariant)
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(10.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = graphic,
                onValueChange = { graphic = it.take(6) },
                label = { Text("图形验证码") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(10.dp))
            Surface(
                onClick = {
                    graphic = ""
                    onRefreshCaptcha()
                },
                enabled = !formBusy,
                shape = MaterialTheme.shapes.medium,
                color = colors.surfaceContainerHigh,
                modifier = Modifier
                    .width(112.dp)
                    .height(56.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    val image = life.captcha
                    if (image != null) {
                        val bitmap = remember(image) {
                            runCatching { BitmapFactory.decodeByteArray(image, 0, image.size) }.getOrNull()
                        }
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = "图形验证码，点击刷新",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(6.dp),
                            )
                        } else {
                            Text("点击刷新", style = MaterialTheme.typography.labelSmall)
                        }
                    } else {
                        Text("点击刷新", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = sms,
                onValueChange = { sms = it.filter { ch -> ch.isDigit() }.take(8) },
                label = { Text("短信验证码") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(10.dp))
            OutlinedButton(
                onClick = { onSendSms(phone, graphic) },
                enabled = !formBusy && validPhone && graphic.isNotBlank(),
                modifier = Modifier.heightIn(min = 56.dp),
            ) {
                if (life.smsBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text("获取验证码")
                }
            }
        }

        if (life.error != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = life.error,
                style = MaterialTheme.typography.labelMedium,
                color = colors.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

        Spacer(Modifier.height(16.dp))

        Button(
            onClick = { onLogin(phone, sms) },
            enabled = !formBusy && validPhone && sms.length >= 4,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp),
        ) {
            if (life.loginBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = colors.onPrimary,
                )
            } else {
                Text("登录", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            }
        }

        Spacer(Modifier.height(12.dp))
        Text(
            text = "登录请求只发送到 i.ilife798.com；token 使用 Android Keystore 加密后保存在本机，不会上传到其它服务器。",
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant.copy(alpha = 0.75f),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// ---------------------------------------------------------------- 已登录

@Composable
private fun LifeContent(
    state: MainUiState,
    onRefresh: () -> Unit,
    onToggleDevice: (IlifeDevice) -> Unit,
    onToggleNfcDevice: () -> Unit,
    onStopActiveDevice: () -> Unit,
    onForgetActiveDevice: () -> Unit,
    onRefreshProducts: () -> Unit,
    onSelectProduct: (String) -> Unit,
    onCreateOrder: (String) -> Unit,
    onVerifyOrder: () -> Unit,
    onCancelOrder: () -> Unit,
    onOpenOfficial: () -> Unit,
    onClearNfc: () -> Unit,
    onScan: () -> Unit,
    onLogout: () -> Unit,
) {
    val life = state.ilife
    var logoutDialog by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        life.activeDevice?.let { active ->
            item(key = "active-device") {
                var forgetDialog by remember(life.phone, active) { mutableStateOf(false) }
                if (forgetDialog) {
                    AlertDialog(
                        onDismissRequest = { forgetDialog = false },
                        title = { Text("清除本机设备记录？") },
                        text = { Text("请先确认设备已结束使用。清除记录不会停止设备或结束计费。") },
                        confirmButton = {
                            TextButton(
                                enabled = life.deviceBusyId.isBlank(),
                                onClick = {
                                    forgetDialog = false
                                    onForgetActiveDevice()
                                },
                            ) { Text("清除记录") }
                        },
                        dismissButton = {
                            TextButton(onClick = { forgetDialog = false }) { Text("取消") }
                        },
                    )
                }
                Surface(shape = RoundedCornerShape(18.dp), color = colors.primaryContainer) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Text("上次启动：${active.name}", style = MaterialTheme.typography.titleSmall)
                        Text("当前使用状态未确认。")
                        OutlinedButton(
                            onClick = onStopActiveDevice,
                            enabled = life.deviceBusyId.isBlank(),
                        ) {
                            Text(if (life.deviceBusyId == active.id) "正在处理…" else "结束使用")
                        }
                        TextButton(
                            onClick = { forgetDialog = true },
                            enabled = life.deviceBusyId.isBlank(),
                        ) { Text("清除本机记录") }
                    }
                }
            }
        }
        item {
            NfcCard(
                tagId = life.nfcTagId,
                note = life.nfcNote,
                device = life.nfcDevice,
                statusUnconfirmed = life.activeDevice != null && life.activeDevice.id == life.nfcDevice?.id,
                busy = life.nfcBusy || (life.nfcDevice != null && life.deviceBusyId == life.nfcDevice.id),
                onToggle = onToggleNfcDevice.takeIf { life.activeDevice == null },
                onClear = onClearNfc,
                onScan = onScan,
            )
        }

        item {
            LifeHeader(
                name = life.name.ifBlank { "798 用户" },
                phone = life.phone,
                uid = life.uid,
                updatedAt = life.lastLoadedAt,
                loading = life.loading,
                onRefresh = onRefresh,
                onLogout = { logoutDialog = true },
            )
        }

        if (life.error != null) {
            item { HintCard(life.error, isError = true) }
        }

        item {
            WalletCard(life.wallet)
        }

        item {
            RechargeCard(
                products = life.products,
                productsBusy = life.productsBusy,
                selectedProductId = life.selectedProductId,
                orderBusy = life.orderBusy,
                rechargeBusy = life.rechargeBusy,
                billId = life.rechargeBillId,
                amount = life.rechargeAmount,
                note = life.rechargeNote,
                pendingAlipay = life.pendingAlipay,
                onRefreshProducts = onRefreshProducts,
                onSelectProduct = onSelectProduct,
                onCreateOrder = onCreateOrder,
                onVerifyOrder = onVerifyOrder,
                onCancelOrder = onCancelOrder,
                onOpenOfficial = onOpenOfficial,
            )
        }

        item {
            SectionTitle(
                icon = { Icon(Icons.Rounded.Devices, contentDescription = null, modifier = Modifier.size(17.dp)) },
                title = "我的设备",
                trailing = "${life.devices.size} 台",
            )
        }

        if (life.devices.isEmpty()) {
            item { HintCard("还没有绑定设备，可先在惠生活798 App 中添加。") }
        } else {
            items(life.devices, key = { it.id }) { device ->
                DeviceRow(
                    device = device,
                    busy = life.deviceBusyId == device.id,
                    enabled = life.deviceBusyId.isBlank() && life.activeDevice == null,
                    statusUnconfirmed = life.activeDevice?.id == device.id,
                    onToggle = { onToggleDevice(device) },
                )
            }
        }

        item {
            SectionTitle(
                icon = { Icon(Icons.Rounded.CardGiftcard, contentDescription = null, modifier = Modifier.size(17.dp)) },
                title = "最近账单",
                trailing = if (life.bills.size > 10) "最近 10 笔" else "",
            )
        }

        if (life.bills.isEmpty()) {
            item { HintCard("暂无消费记录。") }
        } else {
            items(life.bills.take(10), key = { it.id }) { bill ->
                BillRow(bill)
            }
        }

        item {
            Text(
                text = "充值与支付请求只发往 i.ilife798.com，最终扣款以官方服务端返回为准；本应用不保存支付密码或银行卡信息。",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            )
        }
    }

    if (logoutDialog) {
        AlertDialog(
            onDismissRequest = { logoutDialog = false },
            title = { Text("退出惠生活798？") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("下次需要重新用短信验证码登录。")
                    if (life.activeDevice != null) {
                        Text("退出不会结束设备使用。再次登录同一账号后可继续操作上次启动的设备。")
                    }
                    if (life.rechargeBillId.isNotBlank()) {
                        Text("再次登录同一账号后可继续查询或取消待处理充值订单。")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        logoutDialog = false
                        onLogout()
                    },
                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                        contentColor = colors.error,
                    ),
                ) { Text("退出") }
            },
            dismissButton = {
                TextButton(onClick = { logoutDialog = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun LifeHeader(
    name: String,
    phone: String,
    uid: String,
    updatedAt: Long,
    loading: Boolean,
    onRefresh: () -> Unit,
    onLogout: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        shadowElevation = 1.dp,
    ) {
        Box(
            Modifier
                .background(
                    Brush.linearGradient(
                        listOf(
                            colors.tertiaryContainer,
                            colors.tertiaryContainer.copy(alpha = 0.7f),
                            colors.secondaryContainer.copy(alpha = 0.55f),
                        ),
                    ),
                )
                .padding(horizontal = 16.dp, vertical = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = colors.surface.copy(alpha = 0.6f),
                    modifier = Modifier.size(50.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.AccountCircle,
                            contentDescription = null,
                            tint = colors.onTertiaryContainer,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onTertiaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildString {
                            if (phone.isNotBlank()) append(phone)
                            if (uid.isNotBlank()) {
                                if (isNotEmpty()) append(" · ")
                                append("UID $uid")
                            }
                            if (updatedAt > 0L) {
                                if (isNotEmpty()) append(" · ")
                                append(
                                    runCatching {
                                        Instant.ofEpochMilli(updatedAt)
                                            .atZone(ZoneId.systemDefault())
                                            .format(DateTimeFormatter.ofPattern("HH:mm"))
                                    }.getOrDefault(""),
                                )
                                append(" 更新")
                            }
                        }.ifBlank { "惠生活798" },
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onTertiaryContainer.copy(alpha = 0.75f),
                    )
                }
                IconButton(onClick = onRefresh, enabled = !loading) {
                    if (loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = colors.onTertiaryContainer,
                        )
                    } else {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = "刷新",
                            tint = colors.onTertiaryContainer,
                        )
                    }
                }
                IconButton(onClick = onLogout) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = "退出",
                        tint = colors.onTertiaryContainer,
                    )
                }
            }
        }
    }
}

@Composable
private fun WalletCard(wallet: IlifeWallet?) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colors.surface,
        shadowElevation = 1.dp,
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Wallet,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "校园卡余额",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = wallet?.let { "¥ %.2f".format(it.total) } ?: "—",
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
            )
            if (wallet != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "现金 %.2f · 赠送 %.2f".format(wallet.cash, wallet.gift),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun RechargeCard(
    products: List<IlifeProduct>,
    productsBusy: Boolean,
    selectedProductId: String,
    orderBusy: Boolean,
    rechargeBusy: Boolean,
    billId: String,
    amount: Double,
    note: String?,
    pendingAlipay: String?,
    onRefreshProducts: () -> Unit,
    onSelectProduct: (String) -> Unit,
    onCreateOrder: (String) -> Unit,
    onVerifyOrder: () -> Unit,
    onCancelOrder: () -> Unit,
    onOpenOfficial: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val hasOrder = billId.isNotBlank()
    val selected = products.firstOrNull { it.id == selectedProductId }
        ?: products.firstOrNull()
    val busy = orderBusy || rechargeBusy || pendingAlipay != null

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colors.surface,
        shadowElevation = 1.dp,
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.AddCard,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "校园卡充值",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = onRefreshProducts,
                    enabled = !busy && !productsBusy,
                ) {
                    if (productsBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text("刷新")
                    }
                }
            }

            if (hasOrder) {
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "订单号 $billId",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "¥ %.2f".format(amount),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.primary,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "订单已创建，请在支付宝中完成付款；付款后可点「查询支付结果」。",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
            } else if (products.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "选择充值金额",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
                Column(Modifier.selectableGroup()) {
                    products.forEach { product ->
                        val isSelected = selected?.id == product.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .selectable(
                                    selected = isSelected,
                                    enabled = !busy,
                                    role = Role.RadioButton,
                                    onClick = { onSelectProduct(product.id) },
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = isSelected, enabled = !busy, onClick = null)
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = product.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                val descText = product.desc.trim()
                                val normalizedName = product.name.trim()
                                    .replace(" ", "")
                                    .replace("充值", "")
                                    .replace("元", "")
                                val normalizedDesc = descText
                                    .replace(" ", "")
                                    .replace("充值", "")
                                    .replace("元", "")
                                if (descText.isNotBlank() && normalizedDesc != normalizedName) {
                                    Text(
                                        text = descText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant,
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "¥ %.2f".format(product.price),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.primary,
                                )
                                if (product.hasDiscount && product.originalPrice != null) {
                                    Text(
                                        text = "原价 ¥ %.2f".format(product.originalPrice),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (productsBusy) {
                        "正在获取充值金额…"
                    } else {
                        "暂未获取到充值金额，可刷新重试或点「官方 App」完成充值。"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(10.dp))
            if (!hasOrder) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = { selected?.let { onCreateOrder(it.id) } },
                        enabled = !busy && selected != null,
                        modifier = Modifier.weight(1f),
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = colors.onPrimary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("提交中…")
                        } else {
                            Text(
                                selected?.let { "充值 ¥%.2f".format(it.price) }
                                    ?: "请选择金额",
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = onOpenOfficial) {
                        Icon(
                            Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text("官方 App")
                    }
                }
            } else {
                Button(
                    onClick = onVerifyOrder,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (busy) "正在处理…" else "查询支付结果")
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(onClick = onOpenOfficial, modifier = Modifier.weight(1f)) {
                        Icon(
                            Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text("官方 App")
                    }
                    TextButton(onClick = onCancelOrder, enabled = !busy) { Text("取消订单") }
                }
            }

            if (note != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = note,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
            }
            if (pendingAlipay != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "正在唤起支付宝…",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.tertiary,
                )
            }
        }
    }
}

@Composable
private fun NfcCard(
    tagId: String,
    note: String?,
    device: IlifeTagDevice?,
    busy: Boolean,
    onToggle: (() -> Unit)?,
    onClear: () -> Unit,
    onScan: (() -> Unit)? = null,
    statusUnconfirmed: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        shadowElevation = 1.dp,
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = colors.primaryContainer,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (device == null) Icons.Rounded.QrCodeScanner else Icons.Rounded.Nfc,
                            contentDescription = null,
                            tint = colors.onPrimaryContainer,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (device != null) "NFC · ${device.kind}设备" else "扫码 / 贴卡使用",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = when {
                            device != null -> {
                                buildString {
                                    append(device.name)
                                    append(" · ")
                                    append(if (statusUnconfirmed) "使用状态未确认" else device.statusText)
                                    if (tagId.isNotBlank()) append(" · $tagId")
                                }
                            }
                            note != null -> note
                            tagId.isNotBlank() -> "已读取设备编号：$tagId"
                            else -> "扫描设备二维码，或把校园卡贴近手机 NFC 区域，即可识别沐浴 / 饮水 / 洗衣设备。NFC 只读不写卡；启动后由学校服务端正常计费。"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                if (tagId.isNotBlank() || device != null) {
                    TextButton(onClick = onClear, enabled = !busy) { Text("取消") }
                }
            }
            val canToggle = device != null && onToggle != null
            val canScan = onScan != null
            if (canToggle || canScan) {
                Spacer(Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (canScan && onScan != null) {
                        OutlinedButton(
                            onClick = onScan,
                            enabled = !busy,
                            modifier = if (canToggle) Modifier.weight(1f) else Modifier.fillMaxWidth(),
                        ) {
                            Icon(
                                Icons.Rounded.QrCodeScanner,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (device != null || tagId.isNotBlank()) "重新扫码" else "扫描设备二维码")
                        }
                    }
                    if (device != null && onToggle != null) {
                        if (busy) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (device.running) "正在结束…" else "正在启动…",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant,
                            )
                        } else if (device.running) {
                            OutlinedButton(onClick = onToggle, modifier = Modifier.weight(1f)) {
                                Text("结束使用")
                            }
                        } else {
                            FilledTonalButton(onClick = onToggle, modifier = Modifier.weight(1f)) {
                                Text("启动设备")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(
    icon: @Composable () -> Unit,
    title: String,
    trailing: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .semantics { heading() },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Spacer(Modifier.width(6.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.weight(1f))
        if (trailing.isNotBlank()) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DeviceRow(
    device: IlifeDevice,
    busy: Boolean,
    enabled: Boolean,
    statusUnconfirmed: Boolean,
    onToggle: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        shadowElevation = 1.dp,
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = if (device.running) colors.primaryContainer else colors.surfaceContainerHigh,
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.Devices,
                        contentDescription = null,
                        tint = if (device.running) colors.onPrimaryContainer else colors.onSurfaceVariant,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (statusUnconfirmed) "使用状态未确认" else device.statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (device.running) colors.primary else colors.onSurfaceVariant,
                )
            }
            if (busy) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                if (device.running) {
                    OutlinedButton(onClick = onToggle, enabled = enabled) { Text("结束") }
                } else {
                    FilledTonalButton(onClick = onToggle, enabled = enabled) { Text("启动") }
                }
            }
        }
    }
}

@Composable
private fun BillRow(bill: IlifeBill) {
    val colors = MaterialTheme.colorScheme
    val time = remember(bill.time) {
        runCatching {
            Instant.ofEpochMilli(bill.time)
                .atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))
        }.getOrDefault("")
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = bill.title,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = time,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant.copy(alpha = 0.7f),
            )
        }
        Text(
            text = (if (bill.refund) "+" else "-") + "%.2f".format(bill.amount),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = if (bill.refund) colors.primary else colors.onSurface,
        )
    }
}

@Composable
private fun HintCard(text: String, isError: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = if (isError) colors.errorContainer.copy(alpha = 0.5f) else colors.surfaceContainerHigh,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = if (isError) colors.onErrorContainer else colors.onSurfaceVariant,
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 11.dp)
                .then(if (isError) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier),
        )
    }
}
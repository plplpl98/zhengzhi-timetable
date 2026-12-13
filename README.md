# 郑职课表

面向郑州职业技术学院（及同类正方教务部署）的纯本地 Android 课表应用。Kotlin + Jetpack Compose + Material 3。

- 登录 `https://jw.zzy.edu.cn`（正方 ZFSOFT N4 教务系统），自动同步当前学期课表
- 支持学期切换、周次切换、周末显示、开学日期校准、课程详情
- 课表滑动翻周 + 日视图，当前课程高亮，可自定义作息时间（默认 10 节）/ 学期总周数
- 周课表优先展示课名和教室；同一时段撞课可点开选择课程详情
- 点周课表空白格可按当前周、星期和节次添加本地课程；也可从工具栏添加。隐藏的教务课程可恢复，多学期课表分开缓存
- 考试安排手动记录（科目、时间、考场、座位、倒计时），随时增删改
- 桌面「今日课程」小组件，数据取自本机课表
- 主题设置：跟随系统 / 浅色 / 深色，四套强调色（墨蓝、青碧、暖橙、紫罗兰）
- 启动时不再自动联网刷新课表，只有本机没有课表时才补一次同步，其余由手动刷新控制
- 教务密码与会话 Cookie 使用 Android Keystore AES-256-GCM 加密，课表缓存使用本机 DataStore
- 无账号云同步、无广告。各功能访问对应的教务、学工、惠生活或更新服务
- 可选接入惠生活798（校园卡余额、设备、账单），登录 token 同样本机加密保存
- 惠生活充值：选择金额后创建订单并申请支付宝预支付，可在应用内查询支付结果
- 扫码 / NFC 快速使用：扫描设备二维码或贴卡读取卡号（NDEF `nfc.html?q=` 或 UID），解析沐浴 / 饮水 / 洗衣设备后可直接启动或结束；启动后按学校惠生活服务端规则正常计费扣款，NFC 只读不写卡片
- App 确认启动的设备会按惠生活账号在本机记录，重新打开后可在生活页继续结束。扫描或取消选择不会清除记录；记录不代表设备端实时状态
- 设备二维码兼容纯编号与带 `did` 参数的链接，参考 [life-798](https://github.com/nocookies111/life-798) 的归一化逻辑
- 学工一体化服务平台（`xg.zzy.edu.cn`）：原生登录，原生展示请假记录、填写并提交请假申请，不创建 WebView、不跳转浏览器
- 请假记录可导出「请假条」PDF 并直接分享（`PdfDocument` 生成 A4 假条，`FileProvider` 分享，临时文件只放在应用缓存目录）
- 进入生活页每次启动只自动加载一次，其余由页内刷新按钮控制
- 更新检测支持自定义 JSON / GitHub Release API，按 ABI 选择下载地址
- 仅打包 `arm64-v8a` 与 `armeabi-v7a`

> `xg.zzy.edu.cn/student/` 是学校的「学工一体化服务平台」（迎新 / 学工业务），不提供教务课表接口。学工业务由 App 用原生 HTTP 会话直接访问该平台，页面在应用内解析为原生列表和表单，不会打开浏览器。学校课表接口在 `jw.zzy.edu.cn/jwglxt`，本项目对接的是后者。若你所在学校的地址不同，可在登录页“高级”中修改。

## 构建

环境要求：JDK 17+、Android SDK Platform 35、Gradle 8.9（仓库已附带 Wrapper）。
当前工程使用 AGP 8.7.3、Kotlin 2.0.21、Compose BOM 2024.12.01，`minSdk 26`、`targetSdk 35`。

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

产物在 `app/build/outputs/apk/debug/`，会按 ABI 拆成两个 APK，每个 APK 内只包含自己架构的原生库：

- `app-armeabi-v7a-debug.apk`
- `app-arm64-v8a-debug.apk`

发布版本为 `1.1.4`（`versionCode 15`）。维护者用本机签名配置构建发布 APK，再汇总两个 ARM ABI 的 APK、源码 ZIP 和校验和。

```bash
./gradlew assembleRelease
bash scripts/package_release.sh 1.1.4 15
```

签名私钥和配置文件保存在维护者本机。没有签名配置时，Gradle 会生成未签名的 APK。工具要求与校验步骤见[本机发布流程](docs/release.md)。

## 更新检测

构建时通过 `gradle.properties` 或命令行传入清单地址：

```properties
UPDATE_MANIFEST_URL=https://your-host.example/update.json
```

```bash
./gradlew assembleRelease -PUPDATE_MANIFEST_URL=https://your-host.example/update.json
```

清单格式见 [`docs/update.json.example`](docs/update.json.example)。App 会按设备 ABI 优先读取：

- `downloadUrlArm64`（arm64-v8a）
- `downloadUrlArm32`（armeabi-v7a）
- `downloadUrl`（通用兜底）

字段：

| 字段 | 说明 |
| --- | --- |
| `versionCode` | 必填，整数，必须大于当前 APK 的 versionCode |
| `versionName` | 展示版本号 |
| `downloadUrl*` | APK 或下载页地址 |
| `releaseNotes` / `notes` | 更新说明 |
| `force` | 为 `true` 时弹窗不可跳过 |
| `versionCode` 缺失但存在 `tag_name` | 按 GitHub Release API 解析，比较语义化版本号 |

留空 `UPDATE_MANIFEST_URL` 时，“检查更新”会提示未配置，不影响其他功能。

## 已验证的接口流程

1. `GET /jwglxt/xtgl/login_slogin.html` 获取 `csrftoken`，同时探测部署前缀（`/jwglxt` 或根路径）
2. `GET /jwglxt/xtgl/login_getPublicKey.html` 获取 RSA modulus / exponent
3. 密码使用 `RSA/ECB/PKCS1Padding` 加密并 Base64 编码；提交 `csrftoken`、`yhm`、`mm`（两次，模拟网页隐藏字段）、`yzm`（如需要）
4. `POST /jwglxt/kbcx/xskbcx_cxXsKb.html?gnmkdm=N2151`，表单 `xnm=<学年起始年>&xqm=<3|12|16>`
5. 解析 `kbList` 的 `kcmc` / `xm` / `cdmc` / `xqj` / `jcs` / `zcd`

登录页出现图形验证码时，登录页会显示验证码输入框和图片，可点击刷新。若学校启用了统一身份认证、滑块或额外身份确认，可能需要按学校定制登录流程。

## 目录

```
app/src/main/java/cn/edu/zzy/timetable/
├── MainActivity.kt            入口、主题、底部导航
├── AppViewModel.kt            登录/同步/周次/考试/更新状态
├── data/
│   ├── Models.kt              课程、课表、学期、考试、作息、缓存模型
│   ├── CourseParser.kt        正方 zcd/jcs 解析
│   ├── TermCalendar.kt        第 1 周、当前周计算
│   ├── LiveSchedule.kt        当前课程计算
│   ├── SecureStore.kt         Keystore AES-GCM 加密
│   ├── PreferencesRepository.kt
│   ├── TimetableRepository.kt 登录、Cookie 复用、静默同步
│   └── ilife/                 惠生活798 客户端与状态
├── net/
│   ├── ZfClient.kt            正方登录与课表 API
│   └── UpdateChecker.kt       版本清单检查
├── widget/                    今日课程桌面小组件
└── ui/
    ├── screens/               登录、课表、考试、生活、设置
    └── components/            课表网格、作息/考试/隐藏课程弹窗
```

## 隐私说明

各功能的数据用途、本机保存方式、NFC 设备识别与请假条分享见[隐私说明](docs/privacy.md)。

## 惠生活798 充值与生活页

选择服务端提供的充值金额后，应用创建订单、申请支付宝预支付，并调用支付宝 SDK 完成付款。可在订单页点击「查询支付结果」，已付款时应用会刷新钱包余额。取消待付款订单时，应用会向惠生活请求关闭订单。付款状态和实际扣款以服务端及支付渠道回执为准。

生活页的其他能力（替代官方 App 中的广告页）：

- 校园卡余额（现金 / 赠送）与最近账单，支持手动刷新，进入页面每次启动只自动拉取一次
- 已绑定洗衣 / 洗浴设备的启动、结束
- 服务端返回 `-99`（登录状态过期）时会自动清除本机 token 并回到登录页，不会继续展示过期数据
- 官方 App 未安装时，「官方 App」按钮会给出提示，不会崩溃

## 扫码 / NFC 快速使用

生活页顶部的「扫码 / 贴卡使用」卡片是主要入口，登录一次后即可直接扫码或贴卡控制设备。

### 扫描设备二维码

- 点击「扫描设备二维码」会打开竖屏取景框（CameraX + zxing，仅申请相机权限），对准设备上的二维码即可
- 二维码可以是纯设备编号，也可以是带 `did` / `deviceId` 参数的 h5、ilife 链接；`DeviceIdParser` 会统一取出编号
- 扫描成功后自动识别设备，已绑定设备直接显示「启动设备 / 结束使用」；首次使用会先提示登录
- 未登录时扫码会保留编号，登录成功后自动补一次设备识别

### NFC 贴卡

- 应用前台时把校园卡贴近手机 NFC 区域即可；优先读取标签 NDEF 里的 `nfc.html?q=<卡号>`，没有 NDEF 时退回标签 UID
- 用卡号依次尝试「卡号绑定设备 → 设备状态 → 附近设备」接口，识别为沐浴 / 饮水 / 洗衣 / 门禁设备后显示卡片
- 识别成功后需手动点「启动设备 / 结束使用」；启动后学校惠生活服务端按实际用量正常计费扣款，结束使用时结算
- 若服务端未返回对应设备，会保留卡号并提示先在官方 App 绑定卡片

### 学工系统

底部「学工」标签提供原生登录、请假记录查看与请假申请提交，全程不创建 WebView、不跳转系统浏览器。

- 平台：`https://xg.zzy.edu.cn/student/`（「学工一体化服务平台」，苏迪 SoFree JSP 门户）
- 登录：`POST /student/website/login`，表单字段 `uname`、`pd_mm`；`pd_mm` 按平台前端 `getPW()` 规则对密码做 MD5 变形（第 5、10 位插入 `a`、`b` 后去掉末 2 位），明文密码不会离开设备
- 会话：学号、姓名与加密的会话 Cookie 保存在本机，Cookie 仍有效时可恢复会话；需要重新登录时输入密码
- 请假：登录后读取你的落地页菜单，自动寻找「请假」相关入口，把记录表格解析成原生卡片；申请页的 `form` 会解析成原生输入框 / 下拉框，提交仍以表单方式发回平台
- 申请表单：开始/结束时间用原生「先选日期再选时间」两步选择器（与平台一致：开始最多 90 天、结束最多 365 天），自动计算并在页面显示请假时长，可选 1/2/3/7 天快捷填充；离校 / 出市 / 出省 / 回宿舍为开关，离校去向、详细地址、备注只在离校时出现；无静态选项的下拉（如本清单不存在的「实践指导老师」）自动隐藏；提交前按平台规则做必填、时间先后、手机号校验
- 假条导出：请假记录卡片上的「导出假条」会生成 A4 PDF（姓名、学号、类别、起止时间、时长、事由、状态），直接调起系统分享面板；PDF 放在应用缓存目录，通过 `FileProvider` 授权读取，不写公共存储
- 兼容性：学校没有公开的请假接口，页面结构随平台版本变化。若入口、表格或表单识别失败，App 会显示具体诊断（落地页、页面标题、识别到的菜单），不会伪造记录或提示“提交成功”
- 附件：需要上传证明材料的申请暂不支持在 App 内选文件，会明确提示改用电脑端
- 审批结果、销假等仍以平台为准，可在记录页刷新查看最新状态

## 已知限制

- 本项目仍是课表工具，不属于学校官方应用；账号使用风险由使用者自行承担
- 正方各校版本差异较大，接口失败时优先确认地址、学期和学校是否启用统一认证
- 课表默认按秋季 9 月 1 日 / 春季 2 月 24 日估算开学周，可在“我的 → 开学日期”中校准
- APK 只包含 `arm64-v8a` / `armeabi-v7a` 原生库，x86/x86_64 模拟器无法直接安装，请使用 ARM 真机
- 默认作息为 10 节（08:10–20:20），可在“我的 → 上课时间”中逐节修改
- 教务系统不提供考试接口，考试安排由用户手动录入，只保存在本机
- NFC 只读取标签，不做写卡/圈存；设备启动后的计费与扣款由学校惠生活服务端完成，以服务端账单为准
- 充值接口的字段随学校部署不同可能变化；若下单失败，请以页面显示的服务端提示为准，或改用官方 App
- 学工请假页依赖平台页面结构识别：学校升级平台后若字段或菜单变化，可能暂时只显示诊断信息；此时请用电脑端办理，等待适配
- 调试充值流程时可用 `adb logcat -s IlifeApi` 查看接口诊断。分享日志前应检查服务端消息并移除账号、订单及其他个人信息
# 郑职课表

郑州职业技术学院非官方 Android 课表工具。支持教务同步，也可跳过登录，在本机手动管理课表。

[下载正式版](https://github.com/plplpl98/zhengzhi-timetable/releases/latest) · [更新记录](CHANGELOG.md) · [参与贡献](CONTRIBUTING.md)

| 周课表 | 深色 | 横屏 |
| --- | --- | --- |
| ![周课表](docs/media/timetable.png) | ![深色课表](docs/media/dark.png) | ![横屏课表](docs/media/landscape.png) |

## 功能

- 周课表与日课表：点击「第 N 周」直接跳周，下拉即可同步，左右滑动换周并带触感反馈。
- 课程搜索：按课程名、教师、教室或课程代码查找，点结果跳到对应周与日并展开详情。
- 课程编辑、自定义学期与上课时间、冲突提示、今日倒计时与时间轴、周课时统计。
- 手动记录考试，导出 `.ics` 课程日历，导出整周高清 PNG，桌面小组件显示今日课程。
- 浅色、深色及跟随系统模式；内置配色与 Android 12 以上壁纸取色。
- 校园生活：设备绑定、扫码登录、充值订单与 NFC 刷卡（以学校实际开放的服务为准）。

学工（请假等）模块仍在打磨中，暂未在界面开放；需要办理请使用学校官方服务。

## 安装与构建

多数现代手机请选择 `arm64-v8a`；仅支持 32 位 ARM 的设备选择 `armeabi-v7a`。手机浏览器下载后按提示安装即可覆盖同名应用。

开发需要 JDK 17 或兼容版本、Android SDK Platform 35。日常校验运行 `./gradlew testDebugUnitTest lintDebug assembleDebug`（Windows 使用 `gradlew.bat`）；正式发布见 [发布指南](docs/release.md)，界面约定见 [设计文档](docs/design-system.md)。

## 数据与反馈

课表与设置保存在设备上；主动同步时应用连接所配置的教务服务，账号密码与 Cookie 经 Android Keystore 加密后才落盘。请勿在公开反馈中附带学号、密码、Cookie 或真实课表；安全问题见 [SECURITY.md](SECURITY.md)。
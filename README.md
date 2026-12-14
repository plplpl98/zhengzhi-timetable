# 郑职课表

郑州职业技术学院非官方 Android 课表工具。支持教务同步，也可跳过登录，在本机手动管理课表。

[下载正式版](https://github.com/plplpl98/zhengzhi-timetable/releases/latest) · [更新记录](CHANGELOG.md) · [参与贡献](CONTRIBUTING.md)

## 功能

- 周课表和日课表、课程编辑、自定义学期与上课时间。
- 手动记录考试，导出 `.ics` 课程日历，桌面小组件显示今日课程。
- 浅色、深色及跟随系统模式；支持内置配色及 Android 12 以上的壁纸取色。

首个公开版本暂不开放学工和惠生活，请使用学校官方服务。

## 安装与构建

多数现代手机请选择 `arm64-v8a`；仅支持 32 位 ARM 的设备选择 `armeabi-v7a`。已安装测试发布 2.0 的用户可下载同架构 APK 手动覆盖安装。

开发需要 JDK 17 或兼容版本、Android SDK Platform 35。运行 `./gradlew testDebugUnitTest lintRelease assembleDebug`（Windows 使用 `gradlew.bat`）。正式发布见 [发布指南](docs/release.md)，界面约定见 [设计文档](docs/design-system.md)。

## 数据与反馈

课表与设置保存在设备上；主动同步时应用连接所配置的教务服务。请勿在公开反馈中附带学号、密码、Cookie 或真实课表；安全问题见 [SECURITY.md](SECURITY.md)。

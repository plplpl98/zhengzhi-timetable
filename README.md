# 郑职课表

郑州职业技术学院非官方 Android 课表工具。默认打开今日课表，支持教务同步，也可跳过登录，在本机手动管理课表与考试。

[下载 v1.0](https://github.com/plplpl98/zhengzhi-timetable/releases/latest) · [更新记录](CHANGELOG.md) · [参与贡献](CONTRIBUTING.md) · [发布与签名](docs/release.md)

| 周课表 | 深色 | 横屏 | 品牌 |
| --- | --- | --- | --- |
| ![周课表](docs/media/timetable.png) | ![深色课表](docs/media/dark.png) | ![横屏课表](docs/media/landscape.png) | ![品牌](docs/media/logo.png) |

## 功能

- 今日课表：打开即看今天要上什么，下一节课带倒计时，空教室与整周概览一屏可读。
- 周课表：点「第 N 周」展开周次网格直接跳周，下拉同步，左右滑动换周并带触感反馈。
- 课程搜索：按课程名、教师、教室或课程代码查找，点结果跳到对应周与日并展开详情。
- 课程编辑、自定义学期与上课时间、冲突提示、周课时统计与整周概览。
- 手动记录考试，导出整周高清 PNG；桌面小组件显示今日课程，并跟随明暗主题切换配色。
- 浅色、深色及跟随系统模式；内置八套强调色与 Android 12 以上壁纸取色。
- 应用内更新：读本仓库 GitHub Release，自动挑选匹配 ABI 的安装包并校验包名、版本号与签名。

学工（请假等）模块仍在打磨中，暂未在界面开放；需要办理请使用学校官方服务。

## 安装

到 [Releases](https://github.com/plplpl98/zhengzhi-timetable/releases/latest) 下载 `arm64-v8a`（多数现代手机）或 `armeabi-v7a`（仅支持 32 位 ARM 的设备）安装包，手机浏览器下载后按提示安装，可直接覆盖旧版同名应用。`SHA256SUMS.txt` 可用于核对下载完整性。

## 构建

需要 JDK 17 或兼容版本、Android SDK Platform 35。日常校验：

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

Windows 使用 `gradlew.bat`。签名发布见 [发布指南](docs/release.md)，界面约定见 [设计文档](docs/design-system.md)。

## 数据与更新

课表、考试与设置保存在设备上；主动同步时连接所配置的教务服务，账号密码与 Cookie 经 Android Keystore 加密后才落盘。更新检查默认请求 `https://api.github.com/repos/plplpl98/zhengzhi-timetable/releases/latest`，也可用构建参数 `-PGITHUB_REPO`、`-PUPDATE_MANIFEST_URL` 覆盖。

请勿在公开反馈中附带学号、密码、Cookie 或真实课表；安全问题见 [SECURITY.md](SECURITY.md)。

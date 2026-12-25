# 参与贡献

欢迎报告课表解析、日期换算、无障碍和设备兼容问题。提交问题时请写明应用版本、Android 版本、操作步骤、期望结果和实际结果。涉及课表或表单解析时，可使用自己编造的最小样本，移除学生姓名、学号、课表、凭据、Cookie、设备号和支付订单。

1. 安装 JDK 17 和 Android SDK Platform 35，然后用 Android Studio 打开仓库。
2. 在独立分支修改，保留现有应用 ID、持久化格式和用户数据。需要修改数据格式时，补充存量格式兼容测试。
3. 运行 `./gradlew testDebugUnitTest lintDebug assembleDebug`。Windows 命令为 `gradlew.bat testDebugUnitTest lintDebug assembleDebug`。
4. UI 变更请附浅色、深色及相关屏幕尺寸的实际截图。涉及校方服务时，写明验证范围和跳过的场景。
5. 仓库不使用 GitHub Actions；如改动更新逻辑，请同步本地 `update.json` 与 `UpdateInstaller` 的仓库白名单。

发布构建、签名与上传步骤见[发布流程](docs/release.md)。

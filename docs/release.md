# 本机发布流程

1. 发布版本为 `1.1.0`（`versionCode 11`），应用 ID 为 `cn.edu.zzy.timetable`。APK 分为 `arm64-v8a` 与 `armeabi-v7a`，升级安装须使用上一版的签名证书。
2. 在维护者的本机准备 JDK 17、Android SDK Platform 35 和签名配置。源码使用 Gradle Wrapper。将 Android SDK Build Tools 的 `aapt`、`apksigner` 和 `7z`、`sha256sum` 加入 PATH。在 Windows 可使用 Git Bash 和 7-Zip 的默认安装路径，也可以用 `SEVEN_ZIP`、`AAPT`、`APKSIGNER` 指定工具。
3. 仅在本机使用 `keystore.properties` 和发布密钥。更新源需使用可公开获取的 HTTPS 地址，凭据不得写入源码、构建参数、URL 或更新清单。`UPDATE_MANIFEST_URL` 可留空。
4. 等两份已签名的 release APK 构建完成后执行打包命令。

```bash
./gradlew assembleRelease
bash scripts/package_release.sh 1.1.0 11
(cd release/1.1.0 && sha256sum -c SHA256SUMS.txt)
```

Windows 也可用 `./gradlew.bat assembleRelease` 构建。打包脚本会校验两份 APK 的应用 ID、实际版本、ABI 和签名，并要求签名证书一致。覆盖安装前，将脚本打印的证书 SHA-256 与上一版发布证书核对。若要同版本重打包，先移走原发布目录。

| 本机产物 | 用途 |
| --- | --- |
| `zzy-timetable-1.1.0-arm64-v8a-release.apk` | ARM 64 位 APK |
| `zzy-timetable-1.1.0-armeabi-v7a-release.apk` | ARM 32 位 APK |
| `zzy-timetable-1.1.0-source.zip` | 工程源码、Gradle Wrapper 和公开文档 |
| `SHA256SUMS.txt` | 上述三份文件的 SHA-256 |

发布源码前查看 ZIP 条目和源码改动，再检查是否误把本机标识、账号、登录凭据、真实课表或诊断页面写入允许打包的文件。`.scratch/`、签名材料、SDK 本机配置及构建产物均应留在本机。源码 ZIP 使用明确的文件清单和应用源码类型，新增公开文件时应同步复核清单。如果之后用 Git 提交源码，也应复核待提交文件和历史，因为忽略规则仅对未跟踪文件生效。

如采用 GitHub Release，标题或标签可使用 `v1.1.0`，两份 APK 的文件名保留 ABI。自托管更新清单可参考 `docs/update.json.example`，上传前将示例下载地址替换为实际公开地址。

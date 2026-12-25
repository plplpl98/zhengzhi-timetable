# 发布指南

发布产物放在 `release/<版本号>/`：两个 ABI 的签名 APK、源码 ZIP 和 `SHA256SUMS.txt`。

## 1. 准备版本号

在 `app/build.gradle.kts` 修改 `versionCode` 与 `versionName`（两者必须同时递增，`versionCode` 只增不减），然后同步四处：

1. 根目录 `update.json`：`versionCode`、`versionName`、`downloadUrl` 及两个 ABI 的下载地址、`releaseNotes`。
2. `CHANGELOG.md` 顶部新增同版本小节。
3. `scripts/package_release.sh`（Git Bash / Linux）与 `scripts/package_release.ps1`（Windows）的默认参数。
4. 本指南第 2 步命令里的版本号。

## 2. 校验、构建与打包

```bash
./gradlew testDebugUnitTest lintRelease assembleRelease
bash scripts/package_release.sh 3.2 34       # Windows 用: powershell -File scripts/package_release.ps1 -Version 3.2 -VersionCode 34
```

脚本会核对：Gradle 版本号与参数一致、`aapt2` 读到的包名/版本/native-code 符合预期、两个 APK 签名证书 SHA-256 相同，最后生成源码 ZIP、`SHA256SUMS.txt`，并复算一遍校验和。

## 3. 提交并打标签

```bash
git add -A
git commit -m "Release 3.2"
git tag -a v3.2 -m "郑职课表 3.2"
git push origin main --tags
```

## 4. 发布到 GitHub

清单地址来自构建参数 `-PUPDATE_MANIFEST_URL=<URL>`，指向本仓库 `main` 分支的 `update.json`；未传参时应用使用内置默认值。应用先读 `raw.githubusercontent.com`，不可达时自动切 `cdn.jsdelivr.net` 镜像，两者内容都取自本仓库同一份 `update.json`。

```bash
gh release create v3.2 release/3.2/*.apk release/3.2/*-source.zip release/3.2/SHA256SUMS.txt \
  --title "郑职课表 3.2" --notes-file release/3.2/RELEASE_NOTES.md
```

发布后确认 `update.json` 里的两个下载地址与 Release 资产名逐字一致，否则应用内下载会 404。

## 5. 应用内更新的边界

`UpdateInstaller` 仅接受指向本仓库 Release 资产、且包名、递增的 `versionCode`、签名证书都与已安装版本一致的 APK。把 `update.json` 换到其他仓库或自建域名时，应用仍能检查并提示新版本，但会拒绝安装，属于预期行为；要支持自建分发，需同时修改 `UpdateInstaller` 的仓库白名单与 `UpdateChecker` 的主源。

## 6. 发布后核验

```bash
# 匿名下载（不带浏览器 Cookie），确认公开可访问
curl -fL -o /tmp/a.apk "https://github.com/plplpl98/zhengzhi-timetable/releases/download/v3.2/zzy-timetable-3.2-arm64-v8a-release.apk"
sha256sum -c <(grep arm64 release/3.2/SHA256SUMS.txt)
```

再在真机上确认：设置页版本号为 3.2、覆盖安装后课表与设置仍在、更新提示不再出现。
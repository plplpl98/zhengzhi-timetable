# 发布指南

本仓库不使用 GitHub Actions，也没有远端构建服务：校验、打包、上传都在本地一条命令完成。发布产物放在 `release/<版本号>/`：两个 ABI 的签名 APK、源码 ZIP 和 `SHA256SUMS.txt`。

## 1. 准备版本号

在 `app/build.gradle.kts` 修改 `versionCode` 与 `versionName`（`versionCode` 只增不减），然后同步：

1. 根目录 `update.json`：`versionCode`、`versionName`、`downloadUrl` 及两个 ABI 的下载地址、`releaseNotes`。
2. `CHANGELOG.md` 顶部新增同版本小节。
3. 本指南第 2、3、4 步命令里的版本号与 `versionCode`。

`GITHUB_REPO`（默认 `plplpl98/zhengzhi-timetable`）决定更新源与安装白名单，换仓库时改 `app/build.gradle.kts` 里的默认值，或用 `-PGITHUB_REPO=<owner>/<repo>` 覆盖。

## 2. 校验、构建与打包

```bash
./gradlew testDebugUnitTest lintRelease assembleRelease
bash scripts/package_release.sh 1.0 100       # Windows: powershell -File scripts/package_release.ps1 -Version 1.0 -VersionCode 100
```

脚本会核对：Gradle 版本号与参数一致、`aapt2` 读到的包名/版本/native-code 符合预期、两个 APK 签名证书 SHA-256 相同，最后生成源码 ZIP、`SHA256SUMS.txt`，并复算一遍校验和。

## 3. 提交并打标签

```bash
git add -A
git commit -m "Release 1.0"
git tag -a v1.0 -m "郑职课表 1.0"
git push origin main --tags
```

## 4. 发布到 GitHub

应用默认把 `https://api.github.com/repos/plplpl98/zhengzhi-timetable/releases/latest` 当作更新清单；也可以用构建参数 `-PUPDATE_MANIFEST_URL=<URL>` 指向自建的 `update.json`（同结构，见 `docs/update.json.example`）。手动 `update.json` 只需 `browser_download_url` 与资产名一致，应用优先按 ABI 匹配资产。

```bash
gh release create v1.0 release/1.0/*.apk release/1.0/*-source.zip release/1.0/SHA256SUMS.txt \
  --title "郑职课表 1.0" --notes-file release/1.0/RELEASE_NOTES.md
```

## 5. 应用内更新的边界

`UpdateInstaller` 仅接受 `https://github.com/<GITHUB_REPO>/releases/download/<tag>/<file>.apk`、且包名、递增的 `versionCode`、签名证书都与已安装版本一致的 APK。换仓库或自建分发域名时，应用仍能检查并提示新版本，但会拒绝安装，属于预期行为；要支持自建分发，需同时修改 `UpdateInstaller` 的仓库白名单与 `UpdateChecker` 的清单地址。

## 6. 发布后核验

```bash
# 1) 确认 Release 资产公开可下载
curl -fL -o /tmp/a.apk "https://github.com/plplpl98/zhengzhi-timetable/releases/download/v1.0/zzy-timetable-1.0-arm64-v8a-release.apk"

# 2) 确认更新接口返回本版本与两个资产
curl -s https://api.github.com/repos/plplpl98/zhengzhi-timetable/releases/latest | grep -E '"tag_name"|browser_download_url'

# 3) 核对校验和
sha256sum -c --ignore-missing release/1.0/SHA256SUMS.txt
```

再在真机上确认：设置页显示 `v1.0`、覆盖安装后课表与设置仍在、更新检查不再提示新版本。
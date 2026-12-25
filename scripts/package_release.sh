#!/usr/bin/env bash
# 汇总本地已签名的 APK、源码 ZIP 和 SHA-256。
set -euo pipefail
cd -- "$(dirname -- "$0")/.."

fail() {
  printf '%s\n' "$*" >&2
  exit 1
}

(( $# <= 2 )) || fail '用法：bash scripts/package_release.sh [版本号] [versionCode]'
version=${1:-3.0.3}
version_code=${2:-33}
[[ $version =~ ^[0-9]+\.[0-9]+(\.[0-9]+)?(-r[1-9][0-9]*)?$ ]] || fail '版本号必须为数字点分格式，可选追加 -rN。'
app_version=${version%%-r*}
[[ $version_code =~ ^[1-9][0-9]*$ ]] || fail 'versionCode 必须为正整数。'

# 源码与 APK 必须对应同一个版本。
[[ $(awk '$1 == "versionName" && $2 == "=" { gsub(/["\r]/, "", $3); print $3 }' app/build.gradle.kts) == "$app_version" ]] ||
  fail "app/build.gradle.kts 的 versionName 与 $app_version 不符。"
[[ $(awk '$1 == "versionCode" && $2 == "=" { gsub(/\r/, "", $3); print $3 }' app/build.gradle.kts) == "$version_code" ]] ||
  fail "app/build.gradle.kts 的 versionCode 与 $version_code 不符。"

seven_zip=${SEVEN_ZIP:-7z}
if [[ -z ${SEVEN_ZIP:-} ]] && ! command -v "$seven_zip" >/dev/null 2>&1; then
  seven_zip='C:/Program Files/7-Zip/7z.exe'
fi
signer_cmd=("${APKSIGNER:-apksigner}")
if [[ ${APKSIGNER:-} == *.bat && -f ${APKSIGNER%/*}/lib/apksigner.jar ]]; then
  signer_cmd=(java -jar "${APKSIGNER%/*}/lib/apksigner.jar")
fi
for tool in "$seven_zip" "${AAPT:-aapt}" "${signer_cmd[0]}" sha256sum; do
  command -v "$tool" >/dev/null 2>&1 || fail "找不到发布工具：$tool"
done

out="release/$version"
[[ ! -L release ]] || fail 'release/ 必须是工作区内的目录。'
[[ ! -e $out && ! -L $out ]] || fail "输出已存在，请先移走：$out"
mkdir -p -- release
stage=$(mktemp -d "release/.package-$version.XXXXXX")
trap 'rm -rf -- "$stage"' EXIT

# 先复制后校验，最终产物使用通过校验的同一份 APK。
package="zzy-timetable-$version"
abis=(arm64-v8a armeabi-v7a)
artifacts=()
signer=''
for abi in "${abis[@]}"; do
  apk="app/build/outputs/apk/release/app-$abi-release.apk"
  artifact="$package-$abi-release.apk"
  [[ -f $apk && ! -L $apk ]] || fail "找不到已签名的 ABI APK：$apk"
  cp -- "$apk" "$stage/$artifact"

  badging=$("${AAPT:-aapt}" dump badging "$stage/$artifact") || fail "无法读取 APK 元数据：$apk"
  badging=${badging//$'\r'/}
  [[ $badging == *"package: name='cn.edu.zzy.timetable' versionCode='$version_code' versionName='$app_version'"* ]] ||
    fail "APK 应为 cn.edu.zzy.timetable $app_version ($version_code)：$apk"
  [[ $'\n'$badging$'\n' == *$'\n'"native-code: '$abi'"$'\n'* ]] || fail "APK 的原生库 ABI 与 $abi 不符：$apk"

  certificates=$("${signer_cmd[@]}" verify --print-certs "$stage/$artifact") || fail "APK 签名校验失败：$apk"
  digest=$(awk '/certificate SHA-256 digest:/{ gsub(/\r/, "", $NF); print tolower($NF) }' <<< "$certificates" | sort -u)
  [[ $digest =~ ^[0-9a-f]{64}$ ]] || fail "APK 必须有一个可识别的签名证书：$apk"
  [[ -z $signer || $digest == "$signer" ]] || fail '两个 ABI APK 的签名证书必须一致。'
  signer=$digest
  artifacts+=("$artifact")
done

# 用明确的工程文件及应用源码类型构建 ZIP 输入清单。
source_paths=(
  .gitignore README.md build.gradle.kts settings.gradle.kts gradle.properties gradlew gradlew.bat
  gradle/wrapper/gradle-wrapper.jar gradle/wrapper/gradle-wrapper.properties
  app/build.gradle.kts app/proguard-rules.pro
  CONTRIBUTING.md SECURITY.md CHANGELOG.md .github/workflows/android.yml
  .github/pull_request_template.md .github/ISSUE_TEMPLATE/bug_report.yml
  docs/release.md update.json docs/update.json.example docs/design-system.md
  docs/media/logo.png docs/media/social-preview.png docs/media/timetable.png
  docs/media/dark.png docs/media/landscape.png docs/media/demo.gif scripts/package_release.sh
)
[[ -d app/src/main && ! -L app/src && -f app/src/main/AndroidManifest.xml ]] ||
  fail '缺少 app/src 下的 Android 源码。'
find app/src -type f -print0 > "$stage/source-candidates"
while IFS= read -r -d '' path; do
  case "$path" in
    */.*|*/build/*|*/keystore/*|*/captures/*) continue ;;
    *.kt|*.java|*.xml|*.png|*.webp|*.jpg|*.jpeg) source_paths+=("$path") ;;
  esac
done < "$stage/source-candidates"
for path in "${source_paths[@]}"; do
  [[ -f $path && $path != *$'\n'* && $path != *$'\r'* ]] || fail "无效的源码路径：$path"
  # 7-Zip 会读取链接目标，因此也检查各级父目录。
  component=$path
  while :; do
    [[ ! -L $component ]] || fail "源码路径中存在符号链接：$component"
    [[ $component == */* ]] || break
    component=${component%/*}
  done
done
printf '%s\n' "${source_paths[@]}" > "$stage/source-files"
source_zip="$package-source.zip"
"$seven_zip" a -tzip -mx=9 -scsUTF-8 -spd "$stage/$source_zip" "@$stage/source-files" >/dev/null
"$seven_zip" t "$stage/$source_zip" >/dev/null
artifacts+=("$source_zip")
rm -- "$stage/source-files" "$stage/source-candidates"

(
  cd -- "$stage"
  sha256sum -- "${artifacts[@]}" > SHA256SUMS.txt
  sha256sum -c SHA256SUMS.txt
)
mv -nT -- "$stage" "$out"
[[ ! -d $stage ]] || fail "输出已存在，请先移走：$out"
printf '已生成本地发布包：%s\nAPK 签名证书 SHA-256：%s\n' "$out" "$signer"

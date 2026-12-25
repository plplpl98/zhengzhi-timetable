# 打包并校验 3.2 发布产物（Windows 版，替代 scripts/package_release.sh）
# 用法: powershell -ExecutionPolicy Bypass -File scripts/package_release.ps1 -Version 3.2 -VersionCode 34
[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)][string]$Version,
    [Parameter(Mandatory = $true)][int]$VersionCode
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$outDir = Join-Path $root "release\$Version"
$sdk = (Get-Content (Join-Path $root 'local.properties') | Select-String '^sdk\.dir=').Line -replace '^sdk\.dir=', '' -replace '\\:', ':' -replace '\\\\', '\'
$buildTools = Get-ChildItem (Join-Path $sdk 'build-tools') -Directory | Sort-Object Name -Descending | Select-Object -First 1
$aapt2 = Join-Path $buildTools.FullName 'aapt2.exe'
$apksigner = Join-Path $buildTools.FullName 'lib\apksigner.jar'
foreach ($tool in @($aapt2, $apksigner)) {
    if (-not (Test-Path $tool)) { throw "缺少构建工具: $tool" }
}

function Assert-Gradle {
    $text = Get-Content (Join-Path $root 'app\build.gradle.kts') -Raw
    if ($text -notmatch "(?m)^\s*versionCode\s*=\s*$VersionCode\s*$") { throw "app/build.gradle.kts 的 versionCode 不是 $VersionCode" }
    if ($text -notmatch "(?m)^\s*versionName\s*=\s*`"$([regex]::Escape($Version))`"\s*$") { throw "app/build.gradle.kts 的 versionName 不是 $Version" }
}

function Assert-Badging([string]$apk, [string]$abi) {
    # 合并成单个字符串：对数组用 -match 会退化为“筛选元素”，判断结果不可靠
    $badging = (& $aapt2 dump badging $apk) -join "`n"
    if ($LASTEXITCODE -ne 0) { throw "aapt2 读取失败: $apk" }
    $package = ($badging -split "`n" | Select-String '^package: name=').Line
    if ($package -notmatch "versionCode='$VersionCode'" -or $package -notmatch "versionName='$([regex]::Escape($Version))'") {
        throw "$apk 的版本与预期不符: $package"
    }
    if ($package -notmatch "name='cn\.edu\.zzy\.timetable'") { throw "$apk 包名不符: $package" }
    if ($badging -notmatch "native-code:.*'$abi'") { throw "$apk 不含 $abi" }
}

function Get-CertDigest([string]$apk) {
    $args = @('-jar', $apksigner, 'verify', '--print-certs', $apk)
    $lines = & java @args 2>&1
    if ($LASTEXITCODE -ne 0) { throw "apksigner 校验失败: $apk`n$lines" }
    $digest = ($lines | Select-String 'SHA-256 digest:' | Select-Object -First 1).Line
    if (-not $digest) { throw "无法读出签名指纹: $apk" }
    return ($digest -split ':')[-1].Trim()
}

Assert-Gradle

$apks = @(
    @{ Abi = 'arm64-v8a'; Path = Join-Path $root 'app\build\outputs\apk\release\app-arm64-v8a-release.apk' },
    @{ Abi = 'armeabi-v7a'; Path = Join-Path $root 'app\build\outputs\apk\release\app-armeabi-v7a-release.apk' }
)
foreach ($item in $apks) { if (-not (Test-Path $item.Path)) { throw "缺少 APK，先运行 gradlew assembleRelease: $($item.Path)" } }

New-Item -ItemType Directory -Force -Path $outDir | Out-Null
$digests = @()
foreach ($item in $apks) {
    Assert-Badging $item.Path $item.Abi
    $digests += Get-CertDigest $item.Path
    $target = Join-Path $outDir "zzy-timetable-$Version-$($item.Abi)-release.apk"
    Copy-Item $item.Path $target -Force
    Write-Host "已复制 $target"
}
if (($digests | Select-Object -Unique).Count -ne 1) { throw "两个 ABI 的签名证书不一致: $($digests -join ', ')" }

$sourceZip = Join-Path $outDir "zzy-timetable-$Version-source.zip"
& git -C $root archive --format=zip --prefix="zhengzhi-timetable-$Version/" -o $sourceZip HEAD
if ($LASTEXITCODE -ne 0) { throw "git archive 失败，先把工作区提交为 HEAD" }

$sums = Join-Path $outDir 'SHA256SUMS.txt'
$files = Get-ChildItem $outDir -File | Where-Object { $_.Name -ne 'SHA256SUMS.txt' -and $_.Name -ne 'RELEASE_NOTES.md' } | Sort-Object Name
$lines = foreach ($file in $files) {
    $hash = (Get-FileHash $file.FullName -Algorithm SHA256).Hash.ToLower()
    "$hash  $($file.Name)"
}
Set-Content -Path $sums -Value ($lines -join "`n") -Encoding ASCII

# 复算校验和，确认写出的清单与文件一致
foreach ($file in $files) {
    $expected = (Get-FileHash $file.FullName -Algorithm SHA256).Hash.ToLower()
    if (-not (Select-String -Path $sums -SimpleMatch "$expected  $($file.Name)")) { throw "校验和复算失败: $($file.Name)" }
}

Write-Host "签名指纹 SHA-256: $($digests[0])"
Get-ChildItem $outDir -File | Select-Object Name, @{N = 'MB'; E = { [math]::Round($_.Length / 1MB, 2) } } | Format-Table -AutoSize
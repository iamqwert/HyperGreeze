# 本机自检与发版（GitHub Actions 被限制/排队不出 runner 时的兜底）
#
# 复刻 .github/workflows/android.yml 的校验、构建与发布流程，只少了 CI 的
# artifact 中转：APK 直接留在 HyperGreeze/build/outputs/apk/release/。
#
#   仅自检（不打包）：  pwsh scripts/release_local.ps1 -CheckOnly
#   只出包：            pwsh scripts/release_local.ps1
#   出包并装到设备：    pwsh scripts/release_local.ps1 -Install
#   出包并发 Release：  pwsh scripts/release_local.ps1 -Publish
#   附带本地 ROM 校验： pwsh scripts/release_local.ps1 -CheckOnly -VerifyDex
#
# 签名：CI 用 secrets.SIGNING_KEY 里的正式 keystore 签名，所以本地要发布就必须
# 在 local.properties 里配好 storeFile/storePassword/keyAlias/keyPassword 四行。
# 没配时脚本会拒绝 -Publish —— debug 签名包（公开密钥）一旦发出去，任何人都能
# 用同签名包覆盖安装，而且正式签名用户从此无法再升级到正式包。
# 只出内部测试包时加 -AllowDebugSigned 显式放行。
#
# tag / 发行说明的推导与 CI 完全一致：
#   tag = v<versionName.versionCode>（如 v5.0.0.70）
#   发行说明 = compose_release_notes.py 抽取的 CHANGELOG.md 小节 + .github/release-notes.md

#Requires -Version 7
param(
    [switch]$CheckOnly,
    [switch]$Publish,
    [switch]$Install,
    [switch]$SkipTests,
    [switch]$SkipLint,
    [switch]$VerifyDex,
    [switch]$AllowDebugSigned
)

$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

function Fail($msg) {
    Write-Host "✗ $msg" -ForegroundColor Red
    exit 1
}

# ── 版本号（单一来源：HyperGreeze/build.gradle.kts；发版前记得手动 bump）──
$gradleFile = Join-Path $root 'HyperGreeze/build.gradle.kts'
$gradleText = Get-Content $gradleFile -Raw
if ($gradleText -notmatch '(?m)^\s*versionCode\s*=\s*(\d+)') { Fail "读不到 versionCode：$gradleFile" }
$versionCode = $Matches[1]
if ($gradleText -notmatch '(?m)^\s*versionName\s*=\s*"([^"]+)"') { Fail "读不到 versionName：$gradleFile" }
$versionName = $Matches[1]
$fullVersion = "$versionName.$versionCode"
$tag = "v$fullVersion"

# ── 签名条件（与 build.gradle.kts 的判据一致：看 storeFile 键）────────────
$localProps = Join-Path $root 'local.properties'
$hasSigning = (Test-Path $localProps) -and
    ((Get-Content $localProps) -match '^\s*storeFile\s*=')
if (-not $CheckOnly -and $hasSigning) {
    $storeLine = (Get-Content $localProps) -match '^\s*storeFile\s*=' | Select-Object -First 1
    $storeRel = ($storeLine -split '=', 2)[1].Trim().Trim("'", '"')
    $storePath = if ([System.IO.Path]::IsPathRooted($storeRel)) { $storeRel } else { Join-Path $root $storeRel }
    if (-not (Test-Path $storePath)) { Fail "local.properties 指向的 keystore 不存在：$storePath" }
}

Write-Host "版本      : $fullVersion  (tag $tag)"
if (-not $CheckOnly) {
    Write-Host "签名      : $(if ($hasSigning) { '正式 keystore' } else { 'debug（公开密钥）' })"
}

if (-not $CheckOnly -and -not $hasSigning -and $Publish -and -not $AllowDebugSigned) {
    Fail "未配置正式签名，拒绝 -Publish。在 local.properties 补上 storeFile/storePassword/keyAlias/keyPassword，或加 -AllowDebugSigned 只出内部测试包。"
}

# ── 工作区状态（CI 构建的是 commit，本地构建的是工作树；不干净就别发版）────
$dirty = git status --porcelain
if ($dirty) {
    if (-not $CheckOnly -and $Publish) { Fail "工作区有未提交改动，-Publish 会发出与 tag 不一致的包。先提交或 stash。" }
    Write-Host "! 工作区有未提交改动（允许）" -ForegroundColor Yellow
}

# ── 检查 + 单测 + Lint（与 CI 对应）───────────────────────────────────────
Write-Host "`n== 文档与钩子目标检查 ==" -ForegroundColor Cyan
python scripts/check_docs.py
if ($LASTEXITCODE -ne 0) { Fail "check_docs.py 失败" }

$hookArgs = @('scripts/check_hook_targets.py')
if ($VerifyDex) {
    $romDump = Join-Path $root 'rom-dump'
    if (-not (Test-Path $romDump)) { Fail "未找到 rom-dump/ 目录，无法执行 -VerifyDex" }
    $hookArgs += @('--dex', 'rom-dump')
}
python @hookArgs
if ($LASTEXITCODE -ne 0) { Fail "check_hook_targets.py 失败" }

if (-not $SkipTests) {
    Write-Host "`n== 单元测试 ==" -ForegroundColor Cyan
    ./gradlew.bat --no-daemon :HyperGreeze:testDebugUnitTest
    if ($LASTEXITCODE -ne 0) { Fail "单元测试失败" }
}

if (-not $SkipLint) {
    Write-Host "`n== Android Lint ==" -ForegroundColor Cyan
    ./gradlew.bat --no-daemon :HyperGreeze:lintDebug
    if ($LASTEXITCODE -ne 0) { Fail "lintDebug 失败" }
}

if ($CheckOnly) {
    Write-Host "`n自检通过（-CheckOnly，未打包）。" -ForegroundColor Green
    exit 0
}

# ── 构建 ────────────────────────────────────────────────────────────────
Write-Host "`n== assembleRelease ==" -ForegroundColor Cyan
$env:GRADLE_OPTS = '-Xmx4g'
if ($hasSigning) {
    ./gradlew.bat --no-daemon :HyperGreeze:assembleRelease
} else {
    Write-Host "! 未配置 SIGNING_KEY 等价物，产物用 debug 签名" -ForegroundColor Yellow
    ./gradlew.bat --no-daemon -PallowDebugSignedRelease :HyperGreeze:assembleRelease
}
if ($LASTEXITCODE -ne 0) { Fail "构建失败" }

$apkDir = Join-Path $root 'HyperGreeze/build/outputs/apk/release'
$apk = Get-ChildItem $apkDir -Filter *.apk | Select-Object -First 1
if (-not $apk) { Fail "没找到 APK：$apkDir" }
Write-Host "产物      : $($apk.FullName)  ($([math]::Round($apk.Length / 1MB, 2)) MB)"
if ($apk.BaseName -notlike "*$fullVersion*") {
    Write-Host "! APK 文件名里没有 $fullVersion，确认 build.gradle.kts 是否已 bump" -ForegroundColor Yellow
}

# ── 安装 ────────────────────────────────────────────────────────────────
if ($Install) {
    Write-Host "`n== adb install ==" -ForegroundColor Cyan
    adb start-server | Out-Null          # 无线调试：起 server 后约 15 s 才重新发现设备
    adb install -r $apk.FullName
    if ($LASTEXITCODE -ne 0) { Fail "adb install 失败（设备没连上？）" }
}

if (-not $Publish) {
    Write-Host "`n完成（未发布）。要发 Release 加 -Publish。" -ForegroundColor Green
    exit 0
}

# ── 发布（对应 release job）──────────────────────────────────────────────
Write-Host "`n== 发布 $tag ==" -ForegroundColor Cyan
$existing = gh release view $tag --repo iamqwert/HyperGreeze --json url 2>$null
if ($LASTEXITCODE -eq 0) {
    Fail "$tag 已存在：$existing 。同一版本号重复发布会覆盖资产，先 bump 版本或手工处理。"
}

$body = Join-Path ([System.IO.Path]::GetTempPath()) "hypergreeze-release-$tag.md"
$notes = python scripts/compose_release_notes.py $versionName (Join-Path $root 'CHANGELOG.md')
if ($LASTEXITCODE -ne 0) { Fail "compose_release_notes.py 失败" }
if (-not $notes) {
    Write-Host "! CHANGELOG.md 里没有 $versionName 小节，发行说明只剩模板" -ForegroundColor Yellow
}
Set-Content -Path $body -Value ($notes -join "`n") -Encoding utf8
$templatePath = Join-Path $root '.github/release-notes.md'
if (Test-Path $templatePath) {
    Add-Content -Path $body -Value "`n" -Encoding utf8
    Add-Content -Path $body -Value (Get-Content $templatePath -Raw) -Encoding utf8
}

$sha = git rev-parse HEAD
gh release create $tag $apk.FullName `
    --repo iamqwert/HyperGreeze `
    --title "HyperGreeze $fullVersion" `
    --notes-file $body `
    --target $sha `
    --latest
if ($LASTEXITCODE -ne 0) { Fail "gh release create 失败" }

Remove-Item $body -ErrorAction SilentlyContinue
Write-Host "`n已发布 $tag" -ForegroundColor Green

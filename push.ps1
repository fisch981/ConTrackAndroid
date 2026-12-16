param (
    [string]$ChangeSummary = "Automatisches Update",
    [string]$ChangeSummaryEn = "Automatic update",
    [string]$BumpType = "patch"
)

$ErrorActionPreference = "Stop"

$utf8NoBom = [System.Text.UTF8Encoding]::new($false)
$gradleFile = (Resolve-Path "app/build.gradle.kts").Path
$content = [System.IO.File]::ReadAllText($gradleFile, $utf8NoBom)

if ($content -match 'versionCode\s*=\s*(\d+)') {
    $currentCode = [int]$matches[1]
    $newCode = $currentCode + 1
} else {
    $newCode = 2
}

if ($content -match 'versionName\s*=\s*"([^"]+)"') {
    $currentName = $matches[1]
    $parts = $currentName.Split('.')
    $major = [int]$parts[0]
    $minor = [int]$parts[1]
    $patch = [int]$parts[2]

    if ($BumpType -eq "major") {
        $major++; $minor = 0; $patch = 0
    } elseif ($BumpType -eq "minor") {
        $minor++; $patch = 0
    } else {
        $patch++
    }
    $newName = "$major.$minor.$patch"
} else {
    $newName = "1.0.1"
}

Write-Host "==> Erhöhe Version: $currentName (Code $currentCode) -> $newName (Code $newCode)" -ForegroundColor Cyan
$content = $content -replace 'versionCode\s*=\s*\d+', "versionCode = $newCode"
$content = $content -replace 'versionName\s*=\s*"[^"]+"', "versionName = `"$newName`""
[System.IO.File]::WriteAllText($gradleFile, $content, $utf8NoBom)

$changelogFile = (Resolve-Path "CHANGELOG.md").Path
$today = (Get-Date).ToString("yyyy-MM-dd")
$newEntry = @"
## [$newName] - $today

### Deutsch
- $ChangeSummary

### English
- $ChangeSummaryEn

"@

$existingChangelog = [System.IO.File]::ReadAllText($changelogFile, $utf8NoBom)
if ($existingChangelog -match '(?s)(# Changelog.*?---\s*\r?\n\r?\n)(.*)') {
    $updatedChangelog = $matches[1] + $newEntry + "`n" + $matches[2]
    [System.IO.File]::WriteAllText($changelogFile, $updatedChangelog, $utf8NoBom)
}

Write-Host "==> Kompiliere Release-APK v$newName..." -ForegroundColor Cyan
& ".\gradlew.bat" assembleRelease
if ($LASTEXITCODE -ne 0) {
    throw "Gradle assembleRelease fehlgeschlagen!"
}

$apkFile = Join-Path $PSScriptRoot "app\build\outputs\apk\release\DockerNet-release.apk"
if (-not (Test-Path $apkFile)) {
    $fallbackApk = Join-Path $PSScriptRoot "app\build\outputs\apk\release\app-release.apk"
    if (Test-Path $fallbackApk) {
        $apkFile = $fallbackApk
    } else {
        throw "Release APK nicht gefunden unter $apkFile"
    }
}

Write-Host "==> Stage, Commit & Push..." -ForegroundColor Cyan
git add -A
git commit -m "Release v${newName}: $ChangeSummary"
git push origin main

Write-Host "==> Veröffentliche GitHub Release v$newName..." -ForegroundColor Cyan
$prevEap = $ErrorActionPreference
$ErrorActionPreference = "Continue"
gh release view "v$newName" 2>$null | Out-Null
$exists = ($LASTEXITCODE -eq 0)
$ErrorActionPreference = $prevEap

if ($exists) {
    gh release upload "v$newName" "${apkFile}#DockerNet-release.apk" --clobber
} else {
    gh release create "v$newName" "${apkFile}#DockerNet-release.apk" --title "v$newName" --notes "$ChangeSummary / $ChangeSummaryEn"
}

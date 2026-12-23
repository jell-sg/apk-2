$ErrorActionPreference = "Stop"

Write-Host "Ryuza Official - Signing Bundle Setup" -ForegroundColor Cyan
Write-Host "Script ini membuat kunci permanen BARU. Jalankan hanya sekali dan simpan backup dengan aman.`n"

$keytool = $null
$cmd = Get-Command keytool.exe -ErrorAction SilentlyContinue
if ($cmd) { $keytool = $cmd.Source }
if (-not $keytool) {
    $candidates = @(
        "$env:ProgramFiles\Android\Android Studio\jbr\bin\keytool.exe",
        "$env:ProgramFiles\Android\Android Studio\jre\bin\keytool.exe",
        "$env:ProgramFiles\Java\jdk-21\bin\keytool.exe",
        "$env:ProgramFiles\Java\jdk-17\bin\keytool.exe",
        "$env:ProgramFiles\Eclipse Adoptium\jdk-17\bin\keytool.exe"
    )
    foreach ($candidate in $candidates) {
        if (Test-Path $candidate) { $keytool = $candidate; break }
    }
}
if (-not $keytool) {
    Write-Host "Java keytool tidak ditemukan. Install Android Studio atau JDK 17, lalu jalankan ulang script ini." -ForegroundColor Red
    exit 1
}

$projectRoot = Split-Path -Parent $PSScriptRoot
$keystorePath = Join-Path $projectRoot "ryuza-release.jks"
$backupPath = Join-Path $projectRoot "RYUZA-SIGNING-BACKUP-KEEP-PRIVATE.txt"
$alias = "ryuzaofficial"

if (Test-Path $keystorePath) {
    Write-Host "Keystore sudah ada: $keystorePath" -ForegroundColor Yellow
    Write-Host "Demi keamanan, script tidak akan menimpa kunci yang sudah ada. Hapus file tersebut hanya jika Anda benar-benar ingin membuat kunci baru."
    exit 1
}

$random = New-Object byte[] 24
$rng = [Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($random)
$rng.Dispose()
$password = ([BitConverter]::ToString($random) -replace '-', '').ToLowerInvariant()

Write-Host "Membuat keystore permanen..."
& $keytool -genkeypair -v -keystore $keystorePath -storetype JKS -storepass $password -keypass $password -alias $alias -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Ryuza Official, OU=Android, O=Ryuza Official, L=Indonesia, ST=Indonesia, C=ID" -noprompt
if ($LASTEXITCODE -ne 0 -or -not (Test-Path $keystorePath)) {
    Write-Host "Gagal membuat keystore. Periksa instalasi Java." -ForegroundColor Red
    exit 1
}

$keystoreBytes = [IO.File]::ReadAllBytes($keystorePath)
$keystoreBase64 = [Convert]::ToBase64String($keystoreBytes)
$bundle = [ordered]@{
    keystoreBase64 = $keystoreBase64
    storePassword = $password
    alias = $alias
    keyPassword = $password
} | ConvertTo-Json -Compress
$bundleBase64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($bundle))

$clipboardCopied = $false
try {
    Set-Clipboard -Value $bundleBase64
    $clipboardCopied = $true
} catch {
    $bundleFile = Join-Path $projectRoot "RYUZA-SIGNING-BUNDLE-SECRET.txt"
    Set-Content -Path $bundleFile -Value $bundleBase64 -NoNewline -Encoding ASCII
}

$backup = @"
RYUZA OFFICIAL - PRIVATE SIGNING BACKUP
JANGAN upload file ini ke GitHub dan jangan bagikan ke siapa pun.

Keystore file: ryuza-release.jks
Alias: $alias
Store password: $password
Key password: $password

GitHub Actions secret name: RYUZA_SIGNING_BUNDLE
Secret value: bundle Base64 yang sudah disalin ke clipboard (atau file RYUZA-SIGNING-BUNDLE-SECRET.txt jika clipboard gagal).

Simpan file ryuza-release.jks dan backup ini di dua tempat yang aman.
Jika kunci ini hilang, update APK berikutnya tidak bisa menimpa instalasi yang ditandatangani dengan kunci ini.
"@
Set-Content -Path $backupPath -Value $backup -Encoding UTF8

Write-Host "`nSELESAI. Keystore permanen dibuat." -ForegroundColor Green
Write-Host "1. Di GitHub buka Settings > Secrets and variables > Actions > New repository secret."
Write-Host "2. Nama secret: RYUZA_SIGNING_BUNDLE"
if ($clipboardCopied) {
    Write-Host "3. Paste isi clipboard ke Secret value, lalu Save secret."
} else {
    Write-Host "3. Buka RYUZA-SIGNING-BUNDLE-SECRET.txt, salin seluruh isinya, lalu paste ke Secret value."
}
Write-Host "4. Jalankan Actions workflow baru."
Write-Host "5. Simpan keystore dan file backup dengan aman:"
Write-Host "   $keystorePath"
Write-Host "   $backupPath"
Write-Host "`nPENTING: kunci baru ini tidak bisa memperbarui APK lama yang ditandatangani dengan sertifikat berbeda. Instalasi pertama perlu migrasi manual satu kali." -ForegroundColor Yellow

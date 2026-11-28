# Melodify — yeni GitHub reposuna gönder, CI IPA üretsin
#
# KULLANIM (Git CMD veya PowerShell):
#   cd E:\MelodifyApp
#   powershell -ExecutionPolicy Bypass -File .\release.ps1 https://github.com/KULLANICI/melodify.git
#
# Önce GitHub'da boş bir repo aç (README/gitignore EKLEME).

param(
    [Parameter(Mandatory = $true)]
    [string]$RepoUrl
)

$ErrorActionPreference = "Stop"
$git = "C:\Program Files\Git\cmd\git.exe"
if (-not (Test-Path $git)) { $git = "git" }

Set-Location "E:\MelodifyApp"

Write-Host "Repo: $RepoUrl" -ForegroundColor Cyan

# remote'u ayarla
$existing = & $git remote 2>$null
if ($existing -contains "origin") {
    & $git remote set-url origin $RepoUrl
} else {
    & $git remote add origin $RepoUrl
}

Write-Host "Push ediliyor (giriş penceresi açılabilir)..." -ForegroundColor Cyan
& $git push -u origin main --force

Write-Host ""
Write-Host "Bitti." -ForegroundColor Green
Write-Host "Build: repo -> Actions -> 'iOS unsigned IPA'" -ForegroundColor Green
Write-Host "~6 dakika sonra: Actions -> run -> Artifacts -> Melodify-unsigned-ipa" -ForegroundColor Green

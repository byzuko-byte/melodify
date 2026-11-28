# Melodify — değişiklikleri GitHub'a gönder, CI yeni IPA üretsin
# Git CMD'de:  cd E:\MelodifyApp  &&  powershell -ExecutionPolicy Bypass -File .\release.ps1

$ErrorActionPreference = "Stop"
$git = git
if (-not (Get-Command git -ErrorAction SilentlyContinue)) {
    $git = "$env:LOCALAPPDATA\Programs\Git\cmd\git.exe"
}

Set-Location "E:\MelodifyApp"

Write-Host "1/5  Uzak geçmiş alınıyor (giriş penceresi açılabilir)..." -ForegroundColor Cyan
& $git fetch origin main

Write-Host "2/5  Yerel dosyalar uzak geçmişe oturtuluyor..." -ForegroundColor Cyan
& $git reset --mixed origin/main

Write-Host "3/5  Değişiklikler ekleniyor..." -ForegroundColor Cyan
& $git add -A

Write-Host "4/5  Commit..." -ForegroundColor Cyan
& $git commit -m "Mobil düzeltmeleri: safe-area, Ara sekmesi, mp3j indirme" 

Write-Host "5/5  Push..." -ForegroundColor Cyan
& $git push origin main

Write-Host ""
Write-Host "Bitti. Build: https://github.com/farukadiroglu00-debug/melodify/actions" -ForegroundColor Green
Write-Host "Build bitince Artifacts -> Melodify-unsigned-ipa" -ForegroundColor Green

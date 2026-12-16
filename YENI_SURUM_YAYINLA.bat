@echo off
setlocal EnableExtensions
chcp 65001 >nul
cd /d "%~dp0"
title R-Media - Yeni Surum Yayinla

set "EXIT_CODE=0"
set "REPO=rcvs38/-R-Media"
set "APK_SRC=app\build\outputs\apk\release\app-release.apk"
set "APK_DST=RELEASE_PAKETI\R-Media-v1.0-Kurulum.apk"

echo ============================================================
echo   R-Media - Yeni Surum Yayinla (GitHub Releases)
echo ============================================================
echo.

set "NEW_VERSION="
if defined RMEDIA_VERSION set "NEW_VERSION=%RMEDIA_VERSION%"
set "ASK_TRIES=0"
if defined NEW_VERSION goto version_given
:ask_version
set /a ASK_TRIES+=1
if %ASK_TRIES% GTR 5 (
    echo HATA: Gecerli surum numarasi girilmedi.
    goto fail
)
set "NEW_VERSION="
set /p "NEW_VERSION=Yeni surum numarasi (ornek: 1.0.1 veya 1.1.0): "
if not defined NEW_VERSION goto ask_version
:version_given
set "NEW_VERSION=%NEW_VERSION: =%"
if /i "%NEW_VERSION:~0,1%"=="v" set "NEW_VERSION=%NEW_VERSION:~1%"
echo(%NEW_VERSION%| findstr /r /c:"^[0-9][0-9]*\.[0-9][0-9]*\.[0-9][0-9]*$" >nul
if errorlevel 1 (
    echo HATA: Surum numarasi X.Y.Z formatinda olmali ^(ornek: 1.0.1^).
    echo.
    if defined RMEDIA_VERSION goto fail
    goto ask_version
)

set "RELEASE_NOTE="
if defined RMEDIA_NOTE set "RELEASE_NOTE=%RMEDIA_NOTE%"
if not defined RELEASE_NOTE set /p "RELEASE_NOTE=Guncelleme notu (bos = varsayilan): "
if not defined RELEASE_NOTE set "RELEASE_NOTE=Otomatik guncelleme bildirimi ve kararlilik iyilestirmeleri"
echo.

echo [1/5] Surum kodu ve adi guncelleniyor...
powershell -NoProfile -ExecutionPolicy Bypass -Command "$ErrorActionPreference='Stop'; try { $p='app\build.gradle.kts'; $c=[IO.File]::ReadAllText($p); $m=[regex]::Match($c,'versionCode\s*=\s*(\d+)'); if(-not $m.Success){ throw 'versionCode bulunamadi' }; $new=[int]$m.Groups[1].Value+1; $c=[regex]::Replace($c,'versionCode\s*=\s*\d+',('versionCode = '+$new)); $q=[char]34; $rep='versionName = '+$q+$env:NEW_VERSION+$q; $c=[regex]::Replace($c,'versionName\s*=\s*\x22[^\x22]*\x22',$rep); [IO.File]::WriteAllText($p,$c,(New-Object Text.UTF8Encoding($false))); Write-Host ('  versionCode: '+$m.Groups[1].Value+' -> '+$new); Write-Host ('  versionName: '+$env:NEW_VERSION) } catch { Write-Host ('HATA: '+$_.Exception.Message); exit 1 }"
if errorlevel 1 (
    echo HATA: app\build.gradle.kts guncellenemedi.
    goto fail
)

echo.
echo [2/5] Release APK derleniyor ^(gradlew.bat assembleRelease^)...
call gradlew.bat assembleRelease
if errorlevel 1 (
    echo.
    echo HATA: Release derlemesi basarisiz oldu.
    goto fail
)

if not exist "%APK_SRC%" (
    echo HATA: Derlenen APK bulunamadi: %APK_SRC%
    goto fail
)
if not exist "RELEASE_PAKETI" mkdir "RELEASE_PAKETI"
copy /Y "%APK_SRC%" "%APK_DST%" >nul
if errorlevel 1 (
    echo HATA: APK kopyalanamadi: %APK_DST%
    goto fail
)
echo   APK guncellendi: %APK_DST%

echo.
echo [3/5] Git commit ve push...
git add -A
if errorlevel 1 (
    echo HATA: git add basarisiz oldu.
    goto fail
)
git diff --cached --quiet
if errorlevel 1 (
    git commit -m "R-Media v%NEW_VERSION% - Surum yayini"
    if errorlevel 1 (
        echo HATA: git commit basarisiz oldu.
        goto fail
    )
) else (
    echo   Commit edilecek yeni degisiklik yok.
)
git push origin main
if errorlevel 1 (
    echo HATA: git push basarisiz oldu.
    goto fail
)

echo.
echo [4/5] Release notu hazirlaniyor...
set "NOTES_FILE=%TEMP%\rmedia_release_notes_%RANDOM%%RANDOM%.txt"
powershell -NoProfile -ExecutionPolicy Bypass -Command "$ErrorActionPreference='Stop'; try { [IO.File]::WriteAllText($env:NOTES_FILE, $env:RELEASE_NOTE, (New-Object Text.UTF8Encoding($false))) } catch { Write-Host ('HATA: '+$_.Exception.Message); exit 1 }"
if errorlevel 1 (
    echo HATA: Release notu dosyasi olusturulamadi.
    goto fail
)

gh release view "v%NEW_VERSION%" --repo %REPO% >nul 2>&1
if not errorlevel 1 (
    echo HATA: v%NEW_VERSION% surumu GitHub'da zaten yayinlanmis.
    if exist "%NOTES_FILE%" del /q "%NOTES_FILE%" >nul 2>&1
    goto fail
)

echo [5/5] GitHub'a yukleniyor...
gh release create "v%NEW_VERSION%" "%APK_DST%" --repo %REPO% --title "R-Media v%NEW_VERSION%" --notes-file "%NOTES_FILE%" --latest
set "RELEASE_ERR=%ERRORLEVEL%"
if exist "%NOTES_FILE%" del /q "%NOTES_FILE%" >nul 2>&1
if not "%RELEASE_ERR%"=="0" (
    echo HATA: GitHub Release olusturulamadi.
    goto fail
)

echo.
echo ============================================================
echo   TAMAM! R-Media v%NEW_VERSION% yayinlandi.
echo   Tum kullanicilar uygulamayi acinca guncelleme bildirimi alacak.
echo ============================================================
goto end

:fail
set "EXIT_CODE=1"
echo.
echo Islem basarisiz oldu. Yukaridaki hata mesajini kontrol edin.

:end
echo.
if not defined RMEDIA_NO_PAUSE pause
endlocal & exit /b %EXIT_CODE%

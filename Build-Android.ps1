$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
if (!(Test-Path '.\gradlew.bat')) {
    if (!(Get-Command gradle -ErrorAction SilentlyContinue)) { throw 'Install Gradle 8.9 or generate the wrapper in Android Studio first.' }
    & gradle wrapper --gradle-version 8.9
    if ($LASTEXITCODE -ne 0) { throw 'Wrapper creation failed.' }
}
& .\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
if ($LASTEXITCODE -ne 0) { throw 'Android build failed. Check JDK 17 and SDK 35.' }
$apk = Join-Path $PSScriptRoot 'app\build\outputs\apk\debug\app-debug.apk'
if (!(Test-Path $apk)) { throw 'APK not found.' }
Write-Output $apk

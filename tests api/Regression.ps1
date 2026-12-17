# Run from any directory; no deploy, no real transaction API calls.
param([switch]$SkipAndroid)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
Set-Location $root
function Check-Exit($Name) { if ($LASTEXITCODE -ne 0) { throw "$Name failed (exit $LASTEXITCODE)" } }
$oldPythonPath = $env:PYTHONPATH
try {
    $env:PYTHONPATH = (Join-Path $root 'tests api')
    py -m unittest discover -s "tests api/tests" -v
    Check-Exit 'V3 sandbox tests'
    node --check "tests api/static/app.js"
    Check-Exit 'V3 JS syntax'
    node --check 'tests api/static/admin.js'
    Check-Exit 'V3.1 admin JS syntax'
    $env:PYTHONPATH = $oldPythonPath
    npm.cmd test
    Check-Exit 'Legacy Worker tests'
    py -m pip install -r 'tests api/requirements.txt'
    Check-Exit 'Checkout dependencies'
    py -m unittest discover -s tests -p 'test_checkout_history.py' -v
    Check-Exit 'Legacy checkout tests'
    if ($SkipAndroid) { Write-Warning 'Android tests/build explicitly skipped; regression incomplete.' }
    else {
        if (Test-Path '.\gradlew.bat') { & .\gradlew.bat :app:testDebugUnitTest :app:assembleDebug }
        elseif (Get-Command gradle -ErrorAction SilentlyContinue) { & gradle :app:testDebugUnitTest :app:assembleDebug }
        else { throw 'Install Gradle 8.9, JDK 17 and Android SDK 35 or run Build APK in GitHub Actions.' }
        Check-Exit 'Legacy Android tests/build'
    }
    Write-Host 'Requested local checks passed. Real-device and deployed environment not tested.' -ForegroundColor Green
} finally { $env:PYTHONPATH = $oldPythonPath }

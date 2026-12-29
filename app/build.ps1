# Builds TabEFix.apk, one folder up, from this folder.
#   powershell -ExecutionPolicy Bypass -File build.ps1 -Tools <folder>
# README.md lists what the tools folder must contain and where each file comes from.
param([Parameter(Mandatory = $true)][string]$Tools)
$ErrorActionPreference = 'Stop'

$jdk     = (Get-ChildItem "$Tools\jdk" -Directory -Filter 'jdk-*' | Select-Object -First 1).FullName + '\bin'
$android = "$Tools\api\android23.jar"
$aapt2   = "$Tools\aapt2\aapt2.exe"
$work    = Join-Path $env:TEMP 'tab-e-fix-build'
$key     = "$PSScriptRoot\signing.p12"
$result  = Join-Path (Split-Path $PSScriptRoot) 'TabEFix.apk'
$pass    = 'galtogoo'   # no secret: signing.p12 itself is, and it stays out of git

function Invoke-Step([string]$name, [scriptblock]$step) {
    & $step
    if ($LASTEXITCODE -ne 0) { throw "$name failed (exit code $LASTEXITCODE)" }
}

if (Test-Path $work) { Remove-Item $work -Recurse -Force }
New-Item -ItemType Directory -Path "$work\gen", "$work\classes", "$work\dex" | Out-Null
if (-not (Test-Path $aapt2)) {
    Push-Location "$Tools\aapt2"
    try { Invoke-Step 'unpack aapt2' { & "$jdk\jar.exe" xf aapt2.jar aapt2.exe } } finally { Pop-Location }
}

Invoke-Step 'aapt2 compile' { & $aapt2 compile --dir "$PSScriptRoot\res" -o "$work\res.zip" }
Invoke-Step 'aapt2 link' {
    & $aapt2 link -I $android --manifest "$PSScriptRoot\AndroidManifest.xml" -A "$PSScriptRoot\assets" --java "$work\gen" -o "$work\app.apk" "$work\res.zip"
}

$sources = Get-ChildItem "$PSScriptRoot\src", "$work\gen" -Recurse -Filter *.java | ForEach-Object { '"' + $_.FullName.Replace('\', '/') + '"' }
[System.IO.File]::WriteAllLines("$work\sources.txt", [string[]]$sources)
Invoke-Step 'javac' {
    & "$jdk\javac.exe" -encoding UTF-8 --release 8 "-Xlint:all,-options,-serial,-classfile" -classpath $android -d "$work\classes" "@$work\sources.txt"
}

$classes = Get-ChildItem "$work\classes" -Recurse -Filter *.class | ForEach-Object { $_.FullName }
Invoke-Step 'd8' { & "$jdk\java.exe" -cp "$Tools\r8\r8.jar" com.android.tools.r8.D8 --release --min-api 23 --lib (Split-Path $jdk) --lib $android --output "$work\dex" $classes }
Invoke-Step 'add code' { & "$jdk\jar.exe" ufM "$work\app.apk" -C "$work\dex" classes.dex }

if (-not (Test-Path $key)) {
    Invoke-Step 'keytool' {
        & "$jdk\keytool.exe" -genkeypair -keystore $key -storetype PKCS12 -storepass $pass -alias home -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=Gal Togoo Home'
    }
}
Invoke-Step 'sign' { & "$jdk\java.exe" -cp "$Tools\apksig\apksig.jar" "$PSScriptRoot\Sign.java" "$work\app.apk" $result $key $pass home }
Get-Item $result | Select-Object Name, Length

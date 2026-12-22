# Builds Intervals.apk. Needs a JDK 17 and an Android SDK with platform 35 and build-tools 35.0.0.
param([string]$Jdk = $env:JAVA_HOME, [string]$Sdk = $env:ANDROID_HOME)
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$env:JAVA_HOME = $Jdk
$bt = "$Sdk\build-tools\35.0.0"; $jar = "$Sdk\platforms\android-35\android.jar"; $bin = "$Jdk\bin"
function Invoke-Tool { param($Exe, [string[]]$Arguments) & $Exe @Arguments; if ($LASTEXITCODE) { throw "$Exe failed" } }

if (Test-Path build) { Remove-Item -Recurse -Force build }
New-Item -ItemType Directory build\classes, build\test, build\gen, build\dex | Out-Null

Invoke-Tool "$bin\javac.exe" @('-d', 'build\test', 'src\app\intervals\Plan.java', 'src\app\intervals\Synth.java', 'test\PlanTest.java', 'test\SynthTest.java')
Invoke-Tool "$bin\java.exe" @('-cp', 'build\test', 'app.intervals.PlanTest')
Invoke-Tool "$bin\java.exe" @('-cp', 'build\test', 'app.intervals.SynthTest')

Invoke-Tool "$bt\aapt2.exe" @('compile', '--dir', 'res', '-o', 'build\res.zip')
Invoke-Tool "$bt\aapt2.exe" @('link', '-o', 'build\raw.apk', '-I', $jar, '--manifest', 'AndroidManifest.xml', '--java', 'build\gen', 'build\res.zip')
$src = (Get-ChildItem src, build\gen -Recurse -Filter *.java | Resolve-Path -Relative)
Invoke-Tool "$bin\javac.exe" (@('--release', '11', '-encoding', 'UTF-8', '-nowarn', '-XDstringConcat=inline', '-classpath', $jar, '-d', 'build\classes') + $src)
Invoke-Tool "$bin\jar.exe" @('cf', 'build\classes.jar', '-C', 'build\classes', '.')
Invoke-Tool "$bt\d8.bat" @('--release', '--min-api', '26', '--lib', $jar, '--output', 'build\dex', 'build\classes.jar')
Invoke-Tool "$bin\jar.exe" @('uf', 'build\raw.apk', '-C', 'build\dex', 'classes.dex')
Invoke-Tool "$bt\zipalign.exe" @('-f', '4', 'build\raw.apk', 'build\aligned.apk')

# Updates only install over the old version if signed with the same key, so keep signing.jks.
if (-not (Test-Path signing.jks)) {
    Invoke-Tool "$bin\keytool.exe" @('-genkeypair', '-keystore', 'signing.jks', '-storepass', 'intervals', '-alias', 'app', '-keyalg', 'RSA', '-keysize', '2048', '-validity', '20000', '-dname', 'CN=Intervals')
}
Invoke-Tool "$bt\apksigner.bat" @('sign', '--ks', 'signing.jks', '--ks-pass', 'pass:intervals', '--out', 'Intervals.apk', 'build\aligned.apk')
Invoke-Tool "$bt\apksigner.bat" @('verify', 'Intervals.apk')
"Built Intervals.apk ($([math]::Round((Get-Item Intervals.apk).Length / 1KB)) KB)"

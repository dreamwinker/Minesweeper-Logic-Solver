param(
    [Parameter(Mandatory=$true)][string]$KeyDirectory,
    [Parameter(Mandatory=$true)][string]$InputApk,
    [Parameter(Mandatory=$true)][string]$OutputApk,
    [string]$BuildTools = "$env:LOCALAPPDATA\Android\Sdk\build-tools\36.0.0"
)
$ErrorActionPreference = 'Stop'
if (Test-Path -LiteralPath $OutputApk) { throw 'Output APK already exists.' }
$key = Join-Path $KeyDirectory 'screen-release.p12'
$passwordFile = Join-Path $KeyDirectory 'store-password.dpapi'
$pin = (Get-Content -LiteralPath (Join-Path $KeyDirectory 'cert-sha256.txt') -Raw).Trim().ToLowerInvariant()
$secure = Get-Content -LiteralPath $passwordFile -Raw | ConvertTo-SecureString
$ptr = [IntPtr]::Zero
$temp = Join-Path ([System.IO.Path]::GetTempPath()) ([System.IO.Path]::GetRandomFileName())
New-Item -ItemType Directory -Path $temp | Out-Null
$aligned = Join-Path $temp 'aligned.apk'
$signed = Join-Path $temp 'signed.apk'
$cert = Join-Path $temp 'public.der'
try {
    $ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
    $env:MINE_RELEASE_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr)
    $keytool = Join-Path $env:JAVA_HOME 'bin\keytool.exe'
    $signer = Join-Path $BuildTools 'apksigner.bat'
    $aligner = Join-Path $BuildTools 'zipalign.exe'
    $ErrorActionPreference = 'Continue'
    & $keytool -exportcert -alias minesweeper-screen-release -keystore $key '-storepass:env' MINE_RELEASE_PASSWORD -file $cert *> $null
    if ($LASTEXITCODE -ne 0) { throw 'Cannot read release certificate.' }
    if ((Get-FileHash -LiteralPath $cert -Algorithm SHA256).Hash.ToLowerInvariant() -ne $pin) { throw 'Release certificate mismatch.' }
    & $aligner -P 16 -f 4 $InputApk $aligned *> $null
    if ($LASTEXITCODE -ne 0) { throw 'APK alignment failed.' }
    & $signer sign --ks $key --ks-key-alias minesweeper-screen-release --ks-pass 'env:MINE_RELEASE_PASSWORD' --key-pass 'env:MINE_RELEASE_PASSWORD' --out $signed $aligned *> $null
    if ($LASTEXITCODE -ne 0) { throw 'APK signing failed.' }
    $verification = & $signer verify --print-certs $signed 2>&1
    if ($LASTEXITCODE -ne 0 -or ($verification -join "`n") -notmatch $pin) { throw 'APK verification failed.' }
    Copy-Item -LiteralPath $signed -Destination $OutputApk
    Write-Output 'Release APK signed and verified.'
} finally {
    Remove-Item Env:MINE_RELEASE_PASSWORD -ErrorAction SilentlyContinue
    if ($ptr -ne [IntPtr]::Zero) { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
    $secure.Dispose()
    foreach ($file in @($aligned,$signed,$cert)) {
        if (Test-Path -LiteralPath $file) { Remove-Item -LiteralPath $file -Force }
    }
    if (Test-Path -LiteralPath $temp) { Remove-Item -LiteralPath $temp -Force }
}

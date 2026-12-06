# Owner-operated only. Do not run in CI. No secrets in arguments or logs.
[CmdletBinding()]
param(
 [Parameter(Mandatory=$true)][string]$UnsignedApk,
 [Parameter(Mandatory=$true)][string]$OutputApk,
 [Parameter(Mandatory=$true)][string]$Keystore,
 [Parameter(Mandatory=$true)][string]$Alias,
 [Parameter(Mandatory=$true)][ValidatePattern('^[a-fA-F0-9]{64}$')][string]$ExpectedUnsignedSha256,
 [Parameter(Mandatory=$true)][ValidatePattern('^[a-fA-F0-9]{64}$')][string]$ExpectedCertificateSha256,
 [Parameter(Mandatory=$true)][ValidateRange(3,2100000000)][int]$ExpectedVersionCode,
 [string]$SdkRoot = "$env:LOCALAPPDATA\Android\Sdk"
)
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
if ($env:CI -or $env:GITHUB_ACTIONS -or -not [Environment]::UserInteractive) { throw 'Owner interactive terminal only.' }
if ($Alias.StartsWith('-')) { throw 'Invalid alias.' }
$inputPath = (Resolve-Path -LiteralPath $UnsignedApk).ProviderPath
$keyPath = (Resolve-Path -LiteralPath $Keystore).ProviderPath
$outPath = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($OutputApk)
if (-not [IO.File]::Exists($inputPath) -or -not [IO.File]::Exists($keyPath)) { throw 'Missing input or key.' }
if (-not [IO.Directory]::Exists([IO.Path]::GetDirectoryName($outPath))) { throw 'Output directory missing.' }
if ([IO.Path]::GetExtension($outPath) -ine '.apk' -or (Test-Path -LiteralPath $outPath)) { throw 'Output must be a new APK path.' }
$repoRoot = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..')).TrimEnd('\') + '\'
if ($keyPath.StartsWith($repoRoot,[StringComparison]::OrdinalIgnoreCase)) { throw 'Keystore must be outside the repository.' }
$item = Get-Item -LiteralPath $keyPath
while ($null -ne $item) {
 if ($item.Attributes -band [IO.FileAttributes]::ReparsePoint) { throw 'Keystore path traverses a reparse point.' }
 if ($item -is [IO.FileInfo]) { $item = $item.Directory } else { $item = $item.Parent }
}
$tools = Join-Path $SdkRoot 'build-tools\36.0.0'
$signer = Join-Path $tools 'apksigner.bat'
$align = Join-Path $tools 'zipalign.exe'
$aapt = Join-Path $tools 'aapt2.exe'
foreach ($tool in @($signer,$align,$aapt)) {
 if (-not (Test-Path -LiteralPath $tool -PathType Leaf)) { throw 'Required SDK 36.0.0 tool missing.' }
}
function Invoke-Checked([string]$Tool,[string[]]$Arguments) {
 $previous = $ErrorActionPreference
 try {
  $ErrorActionPreference = 'Continue'
  $lines = @(& $Tool @Arguments 2>&1 | ForEach-Object { $_.ToString() })
  $code = $LASTEXITCODE
 } finally { $ErrorActionPreference = $previous }
 if ($code -ne 0) { throw ('Tool verification failed: ' + [IO.Path]::GetFileName($Tool)) }
 return ($lines -join [Environment]::NewLine)
}
function Check-Identity([string]$Path) {
 $badging = Invoke-Checked $aapt @('dump','badging',$Path)
 $line = [regex]::Match($badging,"(?m)^package: name='([^']+)' versionCode='([0-9]+)' versionName='([^']+)'")
 if (-not $line.Success -or $line.Groups[1].Value -cne 'com.printium.consign' -or
     [int]$line.Groups[2].Value -ne $ExpectedVersionCode -or
     $line.Groups[3].Value -notmatch '^\d+\.\d+\.\d+-rc\.\d+$') { throw 'Unexpected package/version.' }
 if ($badging -notmatch "(?m)^application-label:'Consignium'\s*$" -or
     $badging -match '(?m)^application-debuggable\s*$') { throw 'Unexpected brand or debug build.' }
}
function Check-Unsigned([string]$Path) {
 Add-Type -AssemblyName System.IO.Compression.FileSystem
 $z = [IO.Compression.ZipFile]::OpenRead($Path)
 try {
  foreach ($entry in $z.Entries) {
   if ($entry.FullName -match '^META-INF/(?:[^/]+\.(?:SF|RSA|DSA|EC)|SIG-[^/]+)$') { throw 'v1 signature present.' }
  }
 } finally { $z.Dispose() }
 $f = [IO.File]::OpenRead($Path)
 try {
  $length = [int][Math]::Min(65557L,$f.Length)
  [void]$f.Seek(-$length,[IO.SeekOrigin]::End)
  $reader = New-Object IO.BinaryReader($f)
  $tail = $reader.ReadBytes($length)
  $eocd = -1
  for ($i=$tail.Length-22; $i -ge 0; $i--) {
   if ([BitConverter]::ToUInt32($tail,$i) -eq 0x06054b50 -and
       ($i+22+[BitConverter]::ToUInt16($tail,$i+20)) -eq $tail.Length) { $eocd=$i; break }
  }
  if ($eocd -lt 0) { throw 'Invalid APK ZIP.' }
  if ([BitConverter]::ToUInt16($tail,$eocd+4) -ne 0 -or [BitConverter]::ToUInt16($tail,$eocd+6) -ne 0) { throw 'Multidisk ZIP rejected.' }
  $central = [long][BitConverter]::ToUInt32($tail,$eocd+16)
  $size = [long][BitConverter]::ToUInt32($tail,$eocd+12)
  if ($central -lt 16 -or $central+$size -ne $f.Length-$tail.Length+$eocd) { throw 'Invalid central directory.' }
  [void]$f.Seek($central-16,[IO.SeekOrigin]::Begin)
  if ([Text.Encoding]::ASCII.GetString($reader.ReadBytes(16)) -ceq 'APK Sig Block 42') { throw 'APK signing block present.' }
 } finally { $f.Dispose() }
}
if ((Get-FileHash -LiteralPath $inputPath -Algorithm SHA256).Hash -ine $ExpectedUnsignedSha256) { throw 'Unsigned APK hash mismatch.' }
Check-Identity $inputPath
Check-Unsigned $inputPath
[void](Invoke-Checked $align @('-c','4',$inputPath))
$temp = Join-Path ([IO.Path]::GetDirectoryName($outPath)) ('.pc083-' + [Guid]::NewGuid().ToString('N') + '.apk')
try {
 # apksigner prompts locally. No password parameters, environment variables or transcript.
 & $signer sign --ks $keyPath --ks-key-alias $Alias --v4-signing-enabled false --out $temp $inputPath
 if ($LASTEXITCODE -ne 0 -or -not [IO.File]::Exists($temp)) { throw 'Signing failed.' }
 $result = Invoke-Checked $signer @('verify','--verbose','--print-certs',$temp)
 $certs = [regex]::Matches($result,'(?m)^Signer #\d+ certificate SHA-256 digest: ([a-fA-F0-9]{64})\s*$')
 if ($certs.Count -ne 1 -or $certs[0].Groups[1].Value -ine $ExpectedCertificateSha256) { throw 'Unexpected signing certificate.' }
 Check-Identity $temp
 [void](Invoke-Checked $align @('-c','4',$temp))
 $hash = (Get-FileHash -LiteralPath $temp -Algorithm SHA256).Hash.ToLowerInvariant()
 [IO.File]::Move($temp,$outPath)
 Write-Output ('SHA256=' + $hash)
 Write-Output ('CERT_SHA256=' + $ExpectedCertificateSha256.ToLowerInvariant())
 Write-Output ('VERSION_CODE=' + $ExpectedVersionCode)
} finally {
 if (Test-Path -LiteralPath $temp) { Remove-Item -LiteralPath $temp -Force }
}

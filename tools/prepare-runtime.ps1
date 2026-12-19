[CmdletBinding()]
param(
    [string]$BuildDirectory = 'build/cmp-pc-native',
    [string]$SkiaArchive,
    [switch]$WithSqlite,
    [switch]$WithRasterSmoke
)

$ErrorActionPreference = 'Stop'
$build = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($BuildDirectory)
$source = Join-Path (Split-Path -Parent $PSScriptRoot) 'experiments/windows-compose-runtime/skia-bridge'
$archive = Join-Path $build 'Skia-m150-a3f509bf52-windows-Release-x64.zip'
$skia = Join-Path $build 'skia-m150-a3f509bf52'
$checksum = 'B7891ECC225D7D7E890E42E92B9C7F959529DB469F6A052FA95DEF5D92E2D5B6'
New-Item -ItemType Directory -Force $build | Out-Null

if ($SkiaArchive) {
    $archive = (Resolve-Path -LiteralPath $SkiaArchive).Path
    if (!(Test-Path -LiteralPath $archive -PathType Leaf) -or (Get-FileHash -LiteralPath $archive).Hash -ne $checksum) {
        throw 'Use the JetBrains Skia m150-a3f509bf52 Windows Release x64 ZIP with the expected SHA-256.'
    }
} elseif (!(Test-Path -LiteralPath $archive -PathType Leaf) -or (Get-FileHash -LiteralPath $archive).Hash -ne $checksum) {
    $pending = "$archive.part"
    $url = 'https://github.com/JetBrains/skia/releases/download/m150-a3f509bf52/Skia-m150-a3f509bf52-windows-Release-x64.zip'
    curl.exe --fail --location --retry 3 --output $pending $url
    if ($LASTEXITCODE -ne 0) { throw 'Failed to download Windows x64 Skia.' }
    if ((Get-FileHash -LiteralPath $pending).Hash -ne $checksum) { throw 'Skia archive checksum mismatch.' }
    Move-Item -Force -LiteralPath $pending -Destination $archive
}

$extracted = Join-Path $skia '.archive-sha256'
if (!(Test-Path -LiteralPath $extracted) -or (Get-Content -LiteralPath $extracted -Raw).Trim() -ne $checksum) {
    Expand-Archive -LiteralPath $archive -DestinationPath $skia -Force
    Set-Content -LiteralPath $extracted -Value $checksum
}

cmake -S $source -B $build -A x64 -T ClangCL "-DSKIA_ROOT=$skia"
if ($LASTEXITCODE -ne 0) { throw 'CMake could not configure the Windows runtime.' }
$targets = @('CmpWinSkiko')
if ($WithSqlite) { $targets += 'CmpWinSQLite' }
if ($WithRasterSmoke) { $targets += 'CmpWinSkiaBridge' }
cmake --build $build --config Release --target @targets --parallel 2
if ($LASTEXITCODE -ne 0) { throw 'CMake could not build the Windows runtime.' }

Write-Host "Windows x64 runtime and import libraries: $(Join-Path $build 'Release')"

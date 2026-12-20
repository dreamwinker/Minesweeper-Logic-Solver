param([string[]]$Screenshots = @())
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$source = Join-Path $root 'android\app\src\main\java\com\minesweeper\logicsolver\overlay'
$classes = Join-Path $root 'android\app\build\overlay-test-classes'
New-Item -ItemType Directory -Path $classes -Force | Out-Null
if ($env:JAVA_HOME) {
    $javac = Join-Path $env:JAVA_HOME 'bin\javac.exe'
    $java = Join-Path $env:JAVA_HOME 'bin\java.exe'
} else {
    $javac = (Get-Command javac.exe -ErrorAction Stop).Source
    $java = Join-Path (Split-Path -Parent $javac) 'java.exe'
}
& $javac -encoding UTF-8 -d $classes (Join-Path $source 'SafetySolver.java') `
    (Join-Path $source 'BoardVision.java') (Join-Path $source 'BoardTracker.java') `
    (Join-Path $source 'HintMemory.java') (Join-Path $source 'MineCounter.java') `
    (Join-Path $root 'tests\java\OverlayVisionCheck.java')
if ($LASTEXITCODE -ne 0) { throw 'Java compilation failed.' }
$templates = Join-Path $root 'android\app\src\main\assets\minehelper\digits.txt'
& $java -cp $classes OverlayVisionCheck $templates @Screenshots
if ($LASTEXITCODE -ne 0) { throw 'Overlay checks failed.' }

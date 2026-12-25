$ErrorActionPreference='Stop'
if (!$env:JAVA_HOME -and (Test-Path 'C:\Program Files\Java\jdk-21')) {$env:JAVA_HOME='C:\Program Files\Java\jdk-21'}
$maven=(Get-Command mvn.cmd -ErrorAction SilentlyContinue).Source
if (!$maven) {$maven=(Get-ChildItem "$HOME\.m2\wrapper\dists" -Filter mvn.cmd -Recurse -ErrorAction SilentlyContinue | Select-Object -First 1).FullName}
if (!$maven) {throw 'Install Maven 3.9 and add it to PATH.'}
Push-Location "$PSScriptRoot/stock-inventory-backend"
try {
  & $maven -B test
  if ($LASTEXITCODE) {throw 'Backend checks failed.'}
  Set-Location "$PSScriptRoot/frontend"
  foreach ($task in 'test','build','portfolio') {
    & npm.cmd run $task
    if ($LASTEXITCODE) {throw "Frontend step failed ($task)."}
  }
  $file=Join-Path $PSScriptRoot 'Stoq-AI-Portfolio.html'
  Copy-Item -LiteralPath 'portfolio/index.html' -Destination $file
  Get-Item -LiteralPath $file
} finally {Pop-Location}

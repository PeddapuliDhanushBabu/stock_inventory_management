$ErrorActionPreference = 'Stop'
Set-Location "$PSScriptRoot/stock-inventory-backend"
if (!$env:JAVA_HOME -and (Test-Path 'C:\Program Files\Java\jdk-21')) {
  $env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'
}
$maven = (Get-Command mvn.cmd -ErrorAction SilentlyContinue).Source
if (!$maven) {
  $maven = (Get-ChildItem "$HOME\.m2\wrapper\dists" -Filter mvn.cmd -Recurse -ErrorAction SilentlyContinue | Select-Object -First 1).FullName
}
if (!$maven) { throw 'Install Maven 3.9 and add it to PATH.' }
if (Test-Path "$PSScriptRoot/report-local.ps1") { . "$PSScriptRoot/report-local.ps1" }
$bytes = New-Object byte[] 48
[Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
$env:JWT_SECRET = [Convert]::ToBase64String($bytes)
$aiRoot=Join-Path $env:LOCALAPPDATA 'Stoq\ai'
$engine=Get-ChildItem "$aiRoot\runtime" -Recurse -Filter 'llama-server.exe' -ErrorAction SilentlyContinue | Select-Object -First 1
$model=Join-Path $aiRoot 'qwen.gguf'
$chat=$null
$env:STOQ_CHAT_KEY=''
if($engine -and (Test-Path -LiteralPath $model)){
  if(!(Get-NetTCPConnection -LocalPort 18437 -State Listen -ErrorAction SilentlyContinue)){
    $env:STOQ_CHAT_KEY=[guid]::NewGuid().ToString('N')
    $env:LLAMA_API_KEY=$env:STOQ_CHAT_KEY
    try {
      $chat=Start-Process -WindowStyle Hidden -FilePath $engine.FullName -WorkingDirectory $aiRoot -ArgumentList '-m','qwen.gguf','--host','127.0.0.1','--port','18437','-c','8192','-np','1','-t','4','--no-webui','--alias','stoq' -PassThru
    } catch { $env:STOQ_CHAT_KEY=''; Write-Warning 'Chat engine unavailable. Inventory calculations still work.' }
    finally { Remove-Item Env:LLAMA_API_KEY -ErrorAction SilentlyContinue }
  } else {Write-Warning 'Chat port is busy. Using inventory calculations.'}
}
try {
  & $maven spring-boot:run '-Dspring-boot.run.profiles=local'
} finally {
  if($chat -and !$chat.HasExited){ Stop-Process -InputObject $chat }
  Remove-Item Env:STOQ_CHAT_KEY -ErrorAction SilentlyContinue
}

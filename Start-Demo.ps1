$ErrorActionPreference='Stop'
$keys='REPORT_ADMIN','JWT_SECRET','SMTP_USER','SMTP_PASSWORD','STOQ_API','VITE_DEMO','SPRING_DATASOURCE_URL','SERVER_PORT','SERVER_ADDRESS'
$previous=@{}
foreach($key in $keys){ $previous[$key]=[Environment]::GetEnvironmentVariable($key,'Process') }
$web=$null
try {
$env:REPORT_ADMIN='portfolio@example.test'
$env:JWT_SECRET=[guid]::NewGuid().ToString('N')
$env:SMTP_USER=''
$env:SMTP_PASSWORD=''
$env:STOQ_API='http://127.0.0.1:8091'
$env:VITE_DEMO='true'
$env:SPRING_DATASOURCE_URL='jdbc:h2:mem:stoqShowcase;MODE=MySQL;DB_CLOSE_DELAY=-1'
$env:SERVER_PORT='8091'
$env:SERVER_ADDRESS='127.0.0.1'
if (!$env:JAVA_HOME -and (Test-Path 'C:\Program Files\Java\jdk-21')) {$env:JAVA_HOME='C:\Program Files\Java\jdk-21'}
$maven=(Get-Command mvn.cmd -ErrorAction SilentlyContinue).Source
if (!$maven) {$maven=(Get-ChildItem "$HOME\.m2\wrapper\dists" -Filter mvn.cmd -Recurse -ErrorAction SilentlyContinue | Select-Object -First 1).FullName}
if (!$maven) {throw 'Install Maven 3.9 and add it to PATH.'}
Write-Host 'Demo only. Open http://127.0.0.1:5174 after the server starts. Use Explore demo.'
$web=Start-Process -WindowStyle Hidden -FilePath node.exe -WorkingDirectory "$PSScriptRoot/frontend" -ArgumentList 'node_modules/vite/bin/vite.js','--host','127.0.0.1','--port','5174','--strictPort' -PassThru
  Set-Location "$PSScriptRoot/stock-inventory-backend"
  & $maven spring-boot:run '-Dspring-boot.run.profiles=demo'
} finally {
  if ($web -and !$web.HasExited) {Stop-Process -InputObject $web}
  foreach($key in $keys){[Environment]::SetEnvironmentVariable($key,$previous[$key],'Process')}
}

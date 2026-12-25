param([Parameter(Mandatory)][ValidatePattern('^\d{4}-\d{2}-\d{2}$')][string]$Date,[switch]$Apply)
$ErrorActionPreference='Stop'
$folder=Join-Path $PSScriptRoot 'stock-inventory-backend\data'
$db=Join-Path $folder 'inventory.mv.db'
$archive=Join-Path $env:LOCALAPPDATA "Stoq\backups\stoq-$Date.zip"
$stage=Join-Path $folder ("restore-"+[guid]::NewGuid().ToString('N')+".mv.db")
$zip=[IO.Compression.ZipFile]::OpenRead($archive)
try{
  $entry=$zip.GetEntry('inventory.mv.db')
  if(!$entry -or !$entry.Length){throw 'Not a Stoq backup.'}
  [IO.Compression.ZipFileExtensions]::ExtractToFile($entry,$stage)
} finally {$zip.Dispose()}
if(!$Apply){ Write-Output "Extracted a separate copy to $stage. The running database has not changed."; return }
if(Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue){throw 'Stop the API before restoring.'}
$previous=Join-Path $folder ("before-restore-"+[guid]::NewGuid().ToString('N')+".mv.db")
if(Test-Path $db){[IO.File]::Replace($stage,$db,$previous); Write-Output "Previous database retained at $previous"}
else{[IO.File]::Move($stage,$db)}
Write-Output 'Database restored. Restart the local API.'

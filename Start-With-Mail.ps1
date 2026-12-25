param([switch]$AccountMail)
$ErrorActionPreference = 'Stop'
if (Test-Path "$PSScriptRoot/report-local.ps1") { . "$PSScriptRoot/report-local.ps1" }
if (!$env:REPORT_ADMIN) { throw 'Set REPORT_ADMIN in report-local.ps1 first.' }
$env:SMTP_USER = $env:REPORT_ADMIN
$credential = Get-Credential -UserName $env:SMTP_USER -Message 'Enter the SMTP app password locally'
if (!$credential) { throw 'Mail setup cancelled.' }
try {
  if($AccountMail){$env:STOQ_ACCOUNT_MAIL='true'}
  $env:SMTP_PASSWORD = $credential.GetNetworkCredential().Password.Replace(' ','')
  & "$PSScriptRoot/Start-Api.ps1"
} finally {
  Remove-Item Env:SMTP_PASSWORD -ErrorAction SilentlyContinue
  if($AccountMail){Remove-Item Env:STOQ_ACCOUNT_MAIL -ErrorAction SilentlyContinue}
  $credential = $null
}

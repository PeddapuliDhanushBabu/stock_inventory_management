$ErrorActionPreference='Stop'
$dir=New-Item -ItemType Directory -Force "$env:LOCALAPPDATA\Stoq\ai"
Push-Location $dir
try {
  function Get-StoqAsset($url,$file,$hash) {
    if(!(Test-Path $file)){
      curl.exe -fLsS --retry 2 -o "$file.part" $url
      if($LASTEXITCODE -or (Get-FileHash "$file.part").Hash -ne $hash){ throw "Download or checksum failed for $file" }
      Rename-Item -LiteralPath "$file.part" -NewName $file
    }
    if((Get-FileHash $file).Hash -ne $hash){throw "Invalid checksum for $file"}
  }
  Get-StoqAsset 'https://github.com/ggml-org/llama.cpp/releases/download/b13710/llama-b13710-bin-win-cpu-x64.zip' 'runtime.zip' 'bcb60afc6f5d6ef4bb534fc150429d91862a2d1596aa6a7994a03464664593b8'
  Get-StoqAsset 'https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf' 'qwen.gguf' '6a1a2eb6d15622bf3c96857206351ba97e1af16c30d7a74ee38970e434e9407e'
  Expand-Archive -LiteralPath runtime.zip -DestinationPath runtime -Force
  (Get-ChildItem runtime -Filter llama-server.exe -Recurse).FullName
} finally { Pop-Location }

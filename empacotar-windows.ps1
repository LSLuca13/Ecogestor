param([string]$Destino = (Join-Path $PSScriptRoot 'distribuicao'))
$ErrorActionPreference = 'Stop'
if (-not $env:JAVA_HOME) { throw 'Configure JAVA_HOME com o caminho do JDK 21.' }
$jpackage = Join-Path $env:JAVA_HOME 'bin\jpackage.exe'
if (-not (Test-Path -LiteralPath $jpackage)) { throw 'O JDK informado não contém jpackage.' }
Push-Location $PSScriptRoot
try {
    & mvn.cmd clean package
    if ($LASTEXITCODE -ne 0) { throw 'Os testes ou a compilação falharam.' }
    $entrada = Join-Path $PSScriptRoot ('target\pacote-' + (Get-Date -Format 'yyyyMMddHHmmss'))
    New-Item -ItemType Directory -Path $entrada -Force | Out-Null
    Copy-Item -LiteralPath 'target\ecogestor-1.0.0.jar' -Destination $entrada
    Copy-Item -LiteralPath 'target\lib' -Destination $entrada -Recurse
    $destinoFinal = [IO.Path]::GetFullPath($Destino)
    if (Test-Path -LiteralPath (Join-Path $destinoFinal 'EcoGestor')) { throw 'A pasta EcoGestor já existe no destino. Escolha outra pasta para preservar a versão anterior.' }
    & $jpackage --type app-image --name EcoGestor --app-version 1.0.0 --vendor 'Fossas Ecológicas' --input $entrada --main-jar ecogestor-1.0.0.jar --main-class br.com.ecogestor.Main --dest $destinoFinal --java-options '-Dfile.encoding=UTF-8'
    if ($LASTEXITCODE -ne 0) { throw 'Não foi possível empacotar o aplicativo.' }
    Write-Host ('Aplicativo pronto em ' + (Join-Path $destinoFinal 'EcoGestor\EcoGestor.exe'))
} finally { Pop-Location }

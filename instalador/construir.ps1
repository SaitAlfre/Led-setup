# Genera las descargas de Windows de LED Setup, con Java incluido:
#   target\instalador\LED-Setup-Windows-Instalador.exe  (instalador, no pide administrador)
#   target\instalador\LED-Setup-Windows-Portable.zip    (descomprimir y abrir "LED Setup.exe")
#
# Requisitos: JDK 17+ con jpackage, Maven e Inno Setup 6 (winget install JRSoftware.InnoSetup).
# Uso, desde la raíz del proyecto:
#   powershell -ExecutionPolicy Bypass -File instalador\construir.ps1

$ErrorActionPreference = 'Stop'
$raiz = Split-Path -Parent $PSScriptRoot
Set-Location $raiz

$version = ([xml](Get-Content pom.xml)).project.version
$salida = Join-Path $raiz 'target\instalador'
$jar = "led-setup-$version.jar"

Write-Host "== Compilando LED Setup $version"
mvn -q clean package -DskipTests
if ($LASTEXITCODE -ne 0) { throw 'Falló la compilación con Maven' }

New-Item -ItemType Directory -Force "$salida\entrada" | Out-Null
Copy-Item "target\$jar" "$salida\entrada\"

Write-Host '== Creando la app con Java incluido (jpackage)'
jpackage --type app-image `
    --name 'LED Setup' `
    --app-version $version `
    --vendor 'Equipo SaDuJoEr' `
    --description 'Asistente para configurar pantallas LED con tarjetas Novastar' `
    --copyright '© 2026 Equipo SaDuJoEr. Todos los derechos reservados.' `
    --icon 'instalador\icono.ico' `
    --input "$salida\entrada" `
    --main-jar $jar `
    --java-options '-Dfile.encoding=UTF-8' `
    --jlink-options '--strip-debug --no-man-pages --no-header-files --strip-native-commands' `
    --dest "$salida\app"
if ($LASTEXITCODE -ne 0) { throw 'Falló jpackage' }

Write-Host '== Comprimiendo la versión portable'
Add-Type -AssemblyName System.IO.Compression.FileSystem
[System.IO.Compression.ZipFile]::CreateFromDirectory("$salida\app\LED Setup", "$salida\LED-Setup-Windows-Portable.zip",
    [System.IO.Compression.CompressionLevel]::Optimal, $true)

Write-Host '== Creando el instalador (Inno Setup)'
$iscc = @("$env:LOCALAPPDATA\Programs\Inno Setup 6\ISCC.exe", "${env:ProgramFiles(x86)}\Inno Setup 6\ISCC.exe") |
    Where-Object { Test-Path $_ } | Select-Object -First 1
if (-not $iscc) { throw 'No se encontró Inno Setup 6 (winget install JRSoftware.InnoSetup)' }
& $iscc /Q "/DVersion=$version" "/DOrigen=$salida\app\LED Setup" "/O$salida" 'instalador\LED-Setup.iss'
if ($LASTEXITCODE -ne 0) { throw 'Falló Inno Setup' }

Get-ChildItem $salida -File | Select-Object Name, @{ n = 'MB'; e = { [math]::Round($_.Length / 1MB, 1) } }

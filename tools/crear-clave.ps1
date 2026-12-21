# Crea la clave de distribución de OmniDeck FUERA del repositorio y escribe keystore.properties (ignorado por git).
# Uso: .\tools\crear-clave.ps1 -Carpeta "D:\Claves\OmniDeck"
param([Parameter(Mandatory)][string]$Carpeta)
$ErrorActionPreference = 'Stop'
$root = Resolve-Path "$PSScriptRoot\.."
if (Test-Path "$root\keystore.properties") { throw "Ya existe keystore.properties. No se sobrescribe una clave existente." }
New-Item -ItemType Directory -Force $Carpeta | Out-Null
$store = Join-Path $Carpeta 'omnideck-distribucion.jks'
if (Test-Path $store) { throw "Ya existe $store." }
$keytool = if ($env:JAVA_HOME) { "$env:JAVA_HOME\bin\keytool.exe" } else { 'keytool' }
$pass = Read-Host 'Contraseña de la clave (guárdala en tu gestor de contraseñas)' -AsSecureString
$plain = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($pass))
if ($plain.Length -lt 12) { throw 'Usa al menos 12 caracteres.' }
& $keytool -genkeypair -v -keystore $store -alias omnideck -keyalg RSA -keysize 4096 -validity 10000 `
    -storepass $plain -keypass $plain -dname 'CN=OmniDeck'
if ($LASTEXITCODE -ne 0) { throw 'keytool falló.' }
@"
store_file=$($store -replace '\\','/')
store_password=$plain
key_alias=omnideck
key_password=$plain
"@ | Set-Content -Encoding ASCII "$root\keystore.properties"
Write-Host "Clave creada en $store. HAZ COPIA DE SEGURIDAD de ese archivo y de la contraseña: si se pierde, ninguna instalación podrá actualizarse."

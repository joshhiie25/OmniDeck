<#
Mide el rendimiento de la app que está en primer plano en el dispositivo conectado por ADB
(un emulador externo con un juego en marcha, o el propio OmniDeck).

Uso:  .\medir-rendimiento.ps1 [-Segundos 20] [-Paquete com.ejemplo.emu] [-Adb ruta\adb.exe]

1. Abre el juego desde OmniDeck (o desde el emulador) y espera a que esté jugable.
2. Ejecuta este script desde el PC. No toca ni instala nada en el dispositivo: solo lee
   dumpsys/top y reinicia los contadores de fotogramas de ese paquete.
Resultado: CPU media y máxima, memoria, fotogramas e irregulares (si la app los reporta),
temperatura y batería al empezar y al terminar. Se guarda además un .txt junto al script.
#>
param([int]$Segundos=20,[string]$Paquete,[string]$Adb)
$ErrorActionPreference='Stop'
if(-not $Adb){ $Adb=if(Get-Command adb -ErrorAction SilentlyContinue){'adb'}else{Join-Path $env:LOCALAPPDATA 'Android\Sdk\platform-tools\adb.exe'} }
function sh($c){ (& $Adb shell $c) -join "`n" }
if(-not $Paquete){
    $f=sh "dumpsys window displays | grep -E 'mCurrentFocus|mFocusedApp'"
    if($f -match '([a-zA-Z][\w.]+)/[\w.$]+'){ $Paquete=$Matches[1] } else { throw 'No pude saber qué app está en primer plano; usa -Paquete.' }
}
$procId=(sh "pidof $Paquete").Trim().Split(' ')[0]
if(-not $procId){ throw "$Paquete no está en ejecución." }
function Temp{ $b=sh 'dumpsys battery'; "{0:N1} C, bateria {1} %" -f (([int]([regex]::Match($b,'temperature: (\d+)').Groups[1].Value))/10),[regex]::Match($b,'level: (\d+)').Groups[1].Value }
$ini=Temp
sh "dumpsys gfxinfo $Paquete reset" | Out-Null
$cpu=@()
$fin=(Get-Date).AddSeconds($Segundos)
while((Get-Date) -lt $fin){
    # %CPU del proceso (100 % = un núcleo) en una muestra de 1 s
    $t=sh "top -b -n 2 -d 1 -p $procId | tail -n 2"
    $m=[regex]::Match($t,'\s[RSDZTt]\s+(\d+(?:[.,]\d+)?)\s+\d')
    if($m.Success){ $cpu+=[double]($m.Groups[1].Value -replace ',','.') }
}
$fotos=sh "dumpsys gfxinfo $Paquete"
$total=[regex]::Match($fotos,'Total frames rendered: (\d+)').Groups[1].Value
$jank=[regex]::Match($fotos,'Janky frames: (\d+) \(([\d.]+)%\)')
$p50=[regex]::Match($fotos,'50th percentile: (\d+)ms').Groups[1].Value
$p90=[regex]::Match($fotos,'90th percentile: (\d+)ms').Groups[1].Value
$mem=[regex]::Match((sh "dumpsys meminfo $Paquete"),'TOTAL PSS:\s+(\d+)').Groups[1].Value
$fin2=Temp
$ver=(sh "getprop ro.product.model").Trim()
$mediaCpu=if($cpu){($cpu|Measure-Object -Average).Average}else{0}
$maxCpu=if($cpu){($cpu|Measure-Object -Maximum).Maximum}else{0}
$mb=[math]::Round([int]($mem+0)/1024)
$lineaFotos=if($total -and $total -ne '0'){"Fotogramas dibujados por la interfaz: $total, irregulares: $($jank.Groups[1].Value) ($($jank.Groups[2].Value) %), percentil 50/90: $p50/$p90 ms"}else{'Fotogramas: la app no los reporta a gfxinfo (normal en emuladores con SurfaceView/GL); usa la CPU y tu impresion de fluidez.'}
$salida=@(
"Rendimiento de $Paquete en $ver, $Segundos s, $(Get-Date -Format 'yyyy-MM-dd HH:mm')",
('CPU del proceso: media {0:N0} %, maxima {1:N0} % (100 % = un nucleo; {2} muestras)' -f $mediaCpu,$maxCpu,$cpu.Count),
"Memoria (PSS): $mb MB",
$lineaFotos,
"Temperatura al empezar: $ini; al terminar: $fin2",
'Aviso: mide una app y un juego concretos; no compares cifras de dispositivos o juegos distintos.'
)
$salida
$salida | Set-Content -Encoding UTF8 (Join-Path $PSScriptRoot ("rendimiento-$Paquete.txt"))

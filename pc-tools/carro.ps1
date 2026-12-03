<#
  Carro pc-hulpprogramma voor Windows (zelfde werking als carro.py).

    carro server                     Update-server starten: deelt de map 'updates' via wifi.
    carro publish <apk> [notities]   Nieuwe versie klaarzetten (kopieert de APK naar 'updates').
    carro status                     Laat zien welke versie klaarstaat.
    carro install <ip-unit> <apk>    Direct installeren via adb over wifi.
    carro popup-uit <ip-unit>        Junsun-belpopup ('Call Active') uitschakelen via adb.
    carro popup-aan <ip-unit>        Junsun-belpopup weer aanzetten.
    carro overlay <ip-unit>          Carro-belscherm boven alles toestaan via adb.

  APK-namen: CarroLauncher-<versie>-<code>.apk, bijv. CarroLauncher-1.7.0-13.apk.
#>
param([Parameter(Position = 0)][string]$Cmd = "help", [Parameter(Position = 1, ValueFromRemainingArguments = $true)][string[]]$Rest = @())

$ErrorActionPreference = "Stop"
$HttpPort = 8765
$UdpPort = 8766
$Pkg = "nl.carroautomotive.launcher"
$VendorCallUi = "com.autochips.bluetooth"
$NamePattern = '^CarroLauncher-(?<name>[0-9][0-9A-Za-z.\-]*?)-(?<code>\d+)\.apk$'
$Here = Split-Path -Parent $MyInvocation.MyCommand.Path
$Updates = Join-Path $Here "updates"
if (-not (Test-Path $Updates)) { New-Item -ItemType Directory -Path $Updates | Out-Null }

function Get-Newest {
    $best = $null
    foreach ($f in Get-ChildItem -Path $Updates -File) {
        $m = [regex]::Match($f.Name, $NamePattern)
        if ($m.Success -and ($null -eq $best -or [int]$m.Groups['code'].Value -gt $best.Code)) {
            $best = [pscustomobject]@{ File = $f; Code = [int]$m.Groups['code'].Value; Name = $m.Groups['name'].Value }
        }
    }
    return $best
}

$ShaCache = @{}
function Get-Manifest {
    $n = Get-Newest
    if ($null -eq $n) { return $null }
    $key = "$($n.File.Name)|$($n.File.Length)|$($n.File.LastWriteTimeUtc.Ticks)"
    if (-not $ShaCache.ContainsKey($key)) { $ShaCache[$key] = (Get-FileHash -Algorithm SHA256 -Path $n.File.FullName).Hash.ToLower() }
    $notesFile = Join-Path $Updates ($n.File.Name + ".txt")
    $notes = if (Test-Path $notesFile) { (Get-Content -Raw -Encoding UTF8 $notesFile).Trim() } else { "" }
    return [ordered]@{ versionCode = $n.Code; versionName = $n.Name; apk = $n.File.Name; sha256 = $ShaCache[$key]; notes = $notes }
}

function Get-LocalIPs {
    [System.Net.NetworkInformation.NetworkInterface]::GetAllNetworkInterfaces() |
        Where-Object { $_.OperationalStatus -eq 'Up' -and $_.NetworkInterfaceType -ne 'Loopback' } |
        ForEach-Object { $_.GetIPProperties().UnicastAddresses } |
        Where-Object { $_.Address.AddressFamily -eq 'InterNetwork' -and -not $_.Address.ToString().StartsWith('127.') -and -not $_.Address.ToString().StartsWith('169.254.') } |
        ForEach-Object { $_.Address.ToString() } | Sort-Object -Unique
}

function Send-Response($stream, [int]$status, [string]$type, [byte[]]$body, [string]$file) {
    $reason = @{ 200 = "OK"; 404 = "Not Found"; 400 = "Bad Request" }[$status]
    $len = if ($file) { (Get-Item $file).Length } else { $body.Length }
    $head = [Text.Encoding]::ASCII.GetBytes("HTTP/1.1 $status $reason`r`nContent-Type: $type`r`nContent-Length: $len`r`nConnection: close`r`n`r`n")
    $stream.Write($head, 0, $head.Length)
    if ($file) {
        $fs = [System.IO.File]::OpenRead($file)
        try { $fs.CopyTo($stream) } finally { $fs.Dispose() }
    } elseif ($body.Length -gt 0) { $stream.Write($body, 0, $body.Length) }
}

function Start-Server {
    $listener = New-Object System.Net.Sockets.TcpListener([System.Net.IPAddress]::Any, $HttpPort)
    $listener.Start()
    $udp = New-Object System.Net.Sockets.UdpClient
    $udp.EnableBroadcast = $true
    $m = Get-Manifest
    Write-Host "Carro update-server draait." -ForegroundColor Green
    Write-Host "  Map:     $Updates"
    Write-Host ("  Adres:   " + ((Get-LocalIPs | ForEach-Object { "http://$($_):$HttpPort/update.json" }) -join ", "))
    if ($m) { Write-Host "  Versie:  $($m.versionName) (code $($m.versionCode))" } else { Write-Host "  Versie:  nog geen APK - gebruik: carro publish <apk>" }
    Write-Host "Laat dit venster open. Headunits op hetzelfde wifi vinden de server vanzelf (Instellingen > Updates)."
    Write-Host "Vraagt Windows om toegang via de firewall? Kies 'Toestaan' (privé netwerk)." -ForegroundColor Yellow
    $lastAnnounce = [DateTime]::MinValue
    try {
        while ($true) {
            if (([DateTime]::UtcNow - $lastAnnounce).TotalSeconds -ge 2) {
                foreach ($ip in Get-LocalIPs) {
                    $msg = [Text.Encoding]::UTF8.GetBytes("CARRO-UPDATE 1 http://$($ip):$HttpPort/update.json")
                    $subnet = ($ip.Substring(0, $ip.LastIndexOf('.'))) + ".255"
                    foreach ($t in @("255.255.255.255", $subnet)) { try { [void]$udp.Send($msg, $msg.Length, $t, $UdpPort) } catch { } }
                }
                $lastAnnounce = [DateTime]::UtcNow
            }
            if (-not $listener.Pending()) { Start-Sleep -Milliseconds 150; continue }
            $client = $listener.AcceptTcpClient()
            try {
                $client.ReceiveTimeout = 5000
                $stream = $client.GetStream()
                $reader = New-Object System.IO.StreamReader($stream, [Text.Encoding]::ASCII, $false, 4096, $true)
                $requestLine = $reader.ReadLine()
                while (($line = $reader.ReadLine()) -ne $null -and $line -ne "") { }
                $parts = "$requestLine".Split(' ')
                $path = if ($parts.Length -ge 2) { $parts[1].Split('?')[0].TrimStart('/') } else { "" }
                $from = $client.Client.RemoteEndPoint.ToString()
                if ($path -eq "update.json") {
                    $m = Get-Manifest
                    if ($m) { Send-Response $stream 200 "application/json" ([Text.Encoding]::UTF8.GetBytes(($m | ConvertTo-Json -Compress))) $null }
                    else { Send-Response $stream 404 "text/plain" ([Text.Encoding]::UTF8.GetBytes("Nog geen APK")) $null }
                } elseif ($path -match $NamePattern -and (Test-Path (Join-Path $Updates $path) -PathType Leaf)) {
                    Send-Response $stream 200 "application/vnd.android.package-archive" ([byte[]]@()) (Join-Path $Updates $path)
                } else {
                    Send-Response $stream 404 "text/plain" ([Text.Encoding]::UTF8.GetBytes("Niet gevonden")) $null
                }
                Write-Host "  $from  GET /$path"
            } catch {
                Write-Host "  Verbinding afgebroken: $($_.Exception.Message)" -ForegroundColor DarkGray
            } finally { $client.Close() }
        }
    } finally { $listener.Stop(); $udp.Close() }
}

function Invoke-Publish([string]$apk, [string]$notes) {
    if (-not (Test-Path $apk -PathType Leaf)) { throw "Bestand niet gevonden: $apk" }
    $name = Split-Path -Leaf $apk
    if ($name -notmatch $NamePattern) { throw "Naam moet zijn: CarroLauncher-<versie>-<code>.apk (bijv. CarroLauncher-1.7.0-13.apk)" }
    Copy-Item -Path $apk -Destination (Join-Path $Updates $name) -Force
    if ($notes) { Set-Content -Path (Join-Path $Updates ($name + ".txt")) -Value $notes -Encoding UTF8 }
    $m = Get-Manifest
    Write-Host "Klaar: $name staat in $Updates. Nieuwste versie: $($m.versionName) (code $($m.versionCode))." -ForegroundColor Green
    Write-Host "Start de server (carro server) als die nog niet draait; de headunit haalt hem op via Instellingen > Updates."
}

function Invoke-Adb {
    $ip = $args[0]; $rest = @($args | Select-Object -Skip 1)
    $adb = (Get-Command adb.exe -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1).Source
    if (-not $adb) { $local = Join-Path $Here "platform-tools\adb.exe"; if (Test-Path $local) { $adb = $local } else { throw "adb niet gevonden. Zet de map 'platform-tools' naast dit script." } }
    & $adb connect "$($ip):5555" | Out-Host
    & $adb -s "$($ip):5555" @rest | Out-Host
}

switch ($Cmd) {
    "server" { Start-Server }
    "publish" { if ($Rest.Count -lt 1) { throw "Gebruik: carro publish <apk> [notities]" }; Invoke-Publish $Rest[0] (($Rest | Select-Object -Skip 1) -join " ") }
    "status" { $m = Get-Manifest; if ($m) { $m | ConvertTo-Json } else { "Nog geen APK in de map updates." } }
    "install" { Invoke-Adb $Rest[0] "install" "-r" $Rest[1] }
    "popup-uit" { Invoke-Adb $Rest[0] "shell" "pm" "disable-user" "--user" "0" $VendorCallUi }
    "popup-aan" { Invoke-Adb $Rest[0] "shell" "pm" "enable" $VendorCallUi }
    "overlay" { Invoke-Adb $Rest[0] "shell" "appops" "set" $Pkg "SYSTEM_ALERT_WINDOW" "allow" }
    default { Get-Content -Path (Join-Path $Here "carro.ps1") -TotalCount 13 | Select-Object -Skip 1 | ForEach-Object { Write-Host $_ } }
}

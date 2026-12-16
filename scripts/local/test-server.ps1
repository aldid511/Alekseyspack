<#
Local headless test server for a pack, built from a local jar cache (no packwiz download).

  .\scripts\local\test-server.ps1                          # horde pack, keeps the last world
  .\scripts\local\test-server.ps1 -World GravewardenCity   # start from packs\horde\saves\GravewardenCity
  .\scripts\local\test-server.ps1 -NewWorld GravewardenCity  # brand-new world with that save's datapacks
  .\scripts\local\test-server.ps1 -PrepareOnly             # only fill the cache and set up the server

Everything lives in .cache\ (git-ignored):
  .cache\mods\            every server-side jar the pack lists, checked against the hash in its .pw.toml
  .cache\server-<pack>\   NeoForge server + mods + the pack's config, defaultconfigs, kubejs
Jars come from the Prism instance first (same file, same hash), else from Modrinth / CurseForge / the URL
in the .pw.toml, once. Mod jars are never changed; only the pack's own files are copied over them.
The server console is this terminal: type commands, "stop" to quit. Port 25599 on 127.0.0.1, offline mode.
#>
param(
  [string]$Pack = 'horde',
  [string]$World,
  [string]$NewWorld,
  [string]$PrismInstance = "$env:APPDATA\PrismLauncher\instances\Horde pack\minecraft",
  [string]$Memory = '8G',
  [switch]$PrepareOnly
)
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
$Root = (Resolve-Path "$PSScriptRoot\..\..").Path
$PackDir = Join-Path $Root "packs\$Pack"
$Cache = Join-Path $Root '.cache'
$ModCache = Join-Path $Cache 'mods'
$Srv = Join-Path $Cache "server-$Pack"
New-Item -ItemType Directory -Force $ModCache, $Srv | Out-Null

$Java = "$env:APPDATA\PrismLauncher\java\java-runtime-delta\bin\java.exe"
if (-not (Test-Path $Java)) { $Java = 'java' }

function Get-FileHashHex([string]$Path, [string]$Algo) {
  (Get-FileHash -LiteralPath $Path -Algorithm $Algo.ToUpper()).Hash.ToLower()
}
function Get-Field([string]$Text, [string]$Key) {
  $m = [regex]::Match($Text, "(?m)^$Key\s*=\s*`"?([^`"\r\n]*)`"?")
  if ($m.Success) { $m.Groups[1].Value } else { $null }
}

# 1. Mod jar cache
$wanted = @()
foreach ($f in Get-ChildItem (Join-Path $PackDir 'mods') -Filter '*.pw.toml') {
  $t = Get-Content -LiteralPath $f.FullName -Raw
  $side = Get-Field $t 'side'
  if ($side -eq 'client') { continue }
  $name = Get-Field $t 'filename'; $algo = Get-Field $t 'hash-format'; $hash = Get-Field $t 'hash'
  $wanted += $name
  $dst = Join-Path $ModCache $name
  if ((Test-Path -LiteralPath $dst) -and (Get-FileHashHex $dst $algo) -eq $hash) { continue }
  $prism = Join-Path $PrismInstance "mods\$name"
  if ((Test-Path -LiteralPath $prism) -and (Get-FileHashHex $prism $algo) -eq $hash) {
    Copy-Item -LiteralPath $prism $dst -Force; Write-Host "cache <- Prism  $name"; continue
  }
  $url = Get-Field $t 'url'
  if (-not $url) {
    $fid = Get-Field $t 'file-id'
    if (-not $fid) { throw "no download source for $name" }
    $url = "https://edge.forgecdn.net/files/$([int]([int]$fid / 1000))/$([int]$fid % 1000)/$([uri]::EscapeDataString($name))"
  }
  Write-Host "cache <- $url"
  Invoke-WebRequest -UseBasicParsing $url -OutFile $dst
  if ((Get-FileHashHex $dst $algo) -ne $hash) { Remove-Item -LiteralPath $dst; throw "hash mismatch for $name" }
}

# 2. NeoForge server
$neo = Get-Field (Get-Content (Join-Path $PackDir 'pack.toml') -Raw) 'neoforge'
$args_ = "libraries\net\neoforged\neoforge\$neo\win_args.txt"
if (-not (Test-Path (Join-Path $Srv $args_))) {
  Write-Host "installing NeoForge $neo server"
  $inst = Join-Path $Cache "neoforge-$neo-installer.jar"
  if (-not (Test-Path $inst)) {
    Invoke-WebRequest -UseBasicParsing "https://maven.neoforged.net/releases/net/neoforged/neoforge/$neo/neoforge-$neo-installer.jar" -OutFile $inst
  }
  Push-Location $Srv; try { & $Java -jar $inst --installServer | Out-File installer.log } finally { Pop-Location }
}

# 3. Pack files: mods exactly as listed, the pack's own config over the server's
$mods = Join-Path $Srv 'mods'; New-Item -ItemType Directory -Force $mods | Out-Null
Get-ChildItem $mods -File | Where-Object { $wanted -notcontains $_.Name } | Remove-Item
foreach ($n in $wanted) {
  if (-not (Test-Path -LiteralPath (Join-Path $mods $n))) { Copy-Item -LiteralPath (Join-Path $ModCache $n) $mods }
}
foreach ($d in 'config', 'defaultconfigs', 'kubejs') {
  if (Test-Path (Join-Path $PackDir $d)) { Copy-Item (Join-Path $PackDir $d) $Srv -Recurse -Force }
}
Set-Content (Join-Path $Srv 'eula.txt') 'eula=true' -Encoding ascii
Set-Content (Join-Path $Srv 'user_jvm_args.txt') "-Xmx$Memory" -Encoding ascii
$props = Join-Path $Srv 'server.properties'
if (-not (Test-Path $props)) {
  @(
    'level-name=world'
    'level-type=minecraft\:flat'
    'generator-settings={"layers"\:[{"block"\:"minecraft\:bedrock","height"\:1},{"block"\:"minecraft\:stone","height"\:3},{"block"\:"minecraft\:grass_block","height"\:1}],"biome"\:"minecraft\:plains","features"\:false,"lakes"\:false,"structure_overrides"\:[]}'
    'gamemode=creative'
    'difficulty=normal'
    'online-mode=false'
    'spawn-protection=0'
    'server-ip=127.0.0.1'
    'server-port=25599'
  ) | Set-Content $props -Encoding ascii
}

# 4. World
$w = Join-Path $Srv 'world'
if ($World) {
  if (Test-Path $w) { Remove-Item $w -Recurse -Force }
  Copy-Item (Join-Path $PackDir "saves\$World") $w -Recurse
} elseif ($NewWorld) {
  if (Test-Path $w) { Remove-Item $w -Recurse -Force }
  New-Item -ItemType Directory -Force $w | Out-Null
  Copy-Item (Join-Path $PackDir "saves\$NewWorld\datapacks") $w -Recurse
}
if ($Pack -eq 'horde') {
  # The Gravewarden city dimension uses the gwcity profile (see docs/TESTWORLDS.md, lesson 8).
  $common = Join-Path $Srv 'config\lostcities\common.toml'
  if (Test-Path $common) {
    (Get-Content $common) -replace 'lostcities:lostcity=[A-Za-z0-9_]*', 'lostcities:lostcity=gwcity' | Set-Content $common -Encoding ascii
  } else {   # first run: Lost Cities fills in the other keys itself
    New-Item -ItemType Directory -Force (Split-Path $common) | Out-Null
    "[profiles]`n`tdimensionsWithProfiles = [`"lostcities:lostcity=gwcity`", `"lostworlds:abyss=biosphere_caves`"]`n" | Set-Content $common -Encoding ascii
  }
}

Write-Host "ready: $Srv ($($wanted.Count) mods)"
if ($PrepareOnly) { return }
Push-Location $Srv
try { & $Java "@user_jvm_args.txt" "@$args_" nogui } finally { Pop-Location }

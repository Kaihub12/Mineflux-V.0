$ErrorActionPreference='Stop'
$root=Split-Path $PSScriptRoot -Parent
foreach($file in @('MineFluxLauncher.ps1','Test-OpenGL.ps1')){
 $tokens=$null;$errors=$null
 [void][System.Management.Automation.Language.Parser]::ParseFile((Join-Path $PSScriptRoot $file),[ref]$tokens,[ref]$errors)
 if($errors.Count){throw ($errors|Out-String)}
}
. (Join-Path $PSScriptRoot 'MineFluxLauncher.ps1') -Library
$h=[pscustomobject]@{cpu='i5-2500';cores=4;ram=7.89;gl=[pscustomobject]@{version='4.5';core=$true;renderer='llvmpipe'}}
$p=Select-Profile $h 'AUTOMATICO' $true
if($p.mode -ne 'MINIMO' -or $p.heap -ne 3072 -or $p.mods -contains 'sodium'){throw 'Software profile regression'}
$h.gl.renderer='AMD Radeon';$p=Select-Profile $h 'AUTOMATICO' $true
if($p.mode -ne 'MEDIO' -or $p.mods -notcontains 'sodium'){throw 'Native profile regression'}
$h.gl.core=$false;$rejected=$false
try{Select-Profile $h 'AUTOMATICO' $true|Out-Null}catch{$rejected=$true}
if(-not $rejected){throw 'Missing core context not rejected'}
$raw='name=MineFlux'+[Environment]::NewLine+'MaxMemAlloc=6000'
$c=Set-Settings $raw @{MaxMemAlloc=3072}
if($c -notmatch 'name=MineFlux' -or $c -notmatch 'MaxMemAlloc=3072' -or $c -match '6000'){throw 'Settings regression'}
$tmp=Join-Path ([IO.Path]::GetTempPath()) ('mineflux-test-'+[guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $tmp|Out-Null
try{
 Add-Type -AssemblyName System.IO.Compression.FileSystem
 $jar=Join-Path $tmp 'sample.jar'
 $z=[IO.Compression.ZipFile]::Open($jar,[IO.Compression.ZipArchiveMode]::Create)
 try{$e=$z.CreateEntry('META-INF/neoforge.mods.toml');$w=New-Object IO.StreamWriter($e.Open());try{$w.Write('[[mods]]'+[Environment]::NewLine+'modId="mineflux"'+[Environment]::NewLine+'[[dependencies.mineflux]]'+[Environment]::NewLine+'modId="minecraft"')}finally{$w.Dispose()}}finally{$z.Dispose()}
 $ids=@(Get-ModIds $jar)
 if($ids.Count -ne 1 -or $ids[0] -ne 'mineflux'){throw 'JAR id parser regression'}
}finally{Remove-Item -LiteralPath $tmp -Recurse -Force}
Write-Host 'Launcher parser and pure tests passed.'

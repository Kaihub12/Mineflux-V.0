# Windows PowerShell 5.1 x64; no Python runtime.
param([switch]$Library)
$ErrorActionPreference='Stop'
[Net.ServicePointManager]::SecurityProtocol=[Net.SecurityProtocolType]::Tls12
$Project=(Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$Data=Join-Path $env:LOCALAPPDATA 'MineFlux'
$Prism=Join-Path $Data 'prism'
$Instance=Join-Path $Prism 'instances\MineFlux'
$Game=Join-Path $Instance 'minecraft'
$NL=[Environment]::NewLine
$Utf8=New-Object System.Text.UTF8Encoding($false)
$Projects=@{sodium='AANobbMI';lithium='gvQqBUqZ';ferritecore='uXXizFIs'}
$Modes=@{
 MINIMO=@{renderDistance=4;simulationDistance=5;maxFps=30;particles=2;entityShadows='false';entityDistanceScaling='0.5';mipmapLevels=0;graphicsMode=0;biomeBlendRadius=0}
 MEDIO=@{renderDistance=8;simulationDistance=6;maxFps=60;particles=1;entityShadows='true';entityDistanceScaling='0.75';mipmapLevels=2;graphicsMode=1;biomeBlendRadius=2}
 MAXIMO=@{renderDistance=16;simulationDistance=10;maxFps=120;particles=0;entityShadows='true';entityDistanceScaling='1.0';mipmapLevels=4;graphicsMode=1;biomeBlendRadius=5}
}
function Assert-Closed {
 if(Get-Process -Name java,javaw,prismlauncher,MinecraftLauncher -ErrorAction SilentlyContinue){throw 'Feche Minecraft, Java e Prism antes de continuar.'}
}
function Assert-Safe([string]$Path,[string]$Root){
 $p=[IO.Path]::GetFullPath($Path);$r=[IO.Path]::GetFullPath($Root).TrimEnd('\')
 if($p -ne $r -and -not $p.StartsWith($r+'\',[StringComparison]::OrdinalIgnoreCase)){throw 'Caminho fora da instancia.'}
 while($p){if(Test-Path -LiteralPath $p){if((Get-Item -LiteralPath $p -Force).Attributes -band [IO.FileAttributes]::ReparsePoint){throw "Link ou juncao: $p"}};$parent=Split-Path $p -Parent;if($parent -eq $p){break};$p=$parent}
}
function Read-Text($path){if(Test-Path -LiteralPath $path){[IO.File]::ReadAllText($path)}else{''}}
function Write-Text($path,$text){[IO.File]::WriteAllText($path,[string]$text,$Utf8)}
function Set-Settings([string]$Text,[hashtable]$Values,[string]$Separator='='){
 $lines=@($Text -split '\r?\n' | Where-Object {
   if($_ -match '^\s*([^:=]+)[:=]'){ -not $Values.ContainsKey($Matches[1].Trim()) }else{ $_ -ne '' }
 })
 foreach($key in ($Values.Keys | Sort-Object)){$lines+= "$key$Separator$($Values[$key])"}
 ($lines -join $NL)+$NL
}
function Get-Hardware([string]$MesaDir=''){
 $cpu=Get-CimInstance Win32_Processor;$pc=Get-CimInstance Win32_ComputerSystem
 $video=Get-CimInstance Win32_VideoController | Select-Object Name,DriverVersion
 $args=@('-NoProfile','-File',('"{0}"' -f (Join-Path $PSScriptRoot 'Test-OpenGL.ps1')))
 if($MesaDir){$args+=@('-MesaDir',('"{0}"' -f $MesaDir))}
 $out=[IO.Path]::GetTempFileName();$err=[IO.Path]::GetTempFileName()
 try{
  $p=Start-Process -FilePath "$PSHOME\powershell.exe" -ArgumentList $args -WindowStyle Hidden -RedirectStandardOutput $out -RedirectStandardError $err -PassThru
  if(-not $p.WaitForExit(25000)){$p.Kill();throw 'Teste WGL excedeu o limite.'}
  if($p.ExitCode -ne 0){throw ("Teste WGL falhou: "+(Read-Text $err))}
  $gl=(Read-Text $out)|ConvertFrom-Json
 }finally{Remove-Item -LiteralPath $out,$err -Force -ErrorAction SilentlyContinue}
 [pscustomobject]@{cpu=($cpu.Name -join '; ');cores=($cpu|Measure-Object NumberOfCores -Sum).Sum;ram=[math]::Round($pc.TotalPhysicalMemory/1GB,2);gpu=@($video);gl=$gl}
}
function Select-Profile($hardware,[string]$mode,[bool]$sodium){
 $gl=$hardware.gl
 if($gl.version -notmatch '^(\d+)\.(\d+)'){throw 'OpenGL desconhecido.'}
 $match=[regex]::Match($gl.version,'^(\d+)\.(\d+)')
 $version=[version]($match.Groups[1].Value+'.'+$match.Groups[2].Value)
 if(-not $gl.core -or $version -lt [version]'3.2'){throw 'OpenGL 3.2 Core indisponivel. Use driver oficial ou Mesa isolado.'}
 $software=$gl.renderer -match 'llvmpipe|softpipe|GDI Generic|software|swiftshader|d3d12'
 if($software -or ($mode -eq 'AUTOMATICO' -and ($hardware.ram -lt 7 -or $hardware.cores -lt 4 -or $hardware.cpu -match 'celeron|pentium|atom' -or $version -lt [version]'4.5'))){$mode='MINIMO'}
 elseif($mode -eq 'AUTOMATICO'){$mode='MEDIO'}
 if(-not $Modes.ContainsKey($mode)){throw 'Perfil invalido.'}
 $ram=$hardware.ram
 if($ram -lt 3.5){throw 'RAM insuficiente.'}
 $heap=if($ram -lt 5.5){1536}elseif($ram -lt 7.5){2048}elseif($ram -lt 12){3072}elseif($ram -lt 24){4096}else{6144}
 if($mode -eq 'MAXIMO' -and $ram -ge 12){$heap=if($ram -lt 24){5120}else{8192}}
 $mods=@('lithium','ferritecore')
 if($sodium -and -not $software -and $version -ge [version]'4.5'){$mods+='sodium'}
 [pscustomobject]@{mode=$mode;heap=$heap;mods=$mods;software=$software}
}
function Get-ModIds([string]$path){
 Add-Type -AssemblyName System.IO.Compression.FileSystem
 $z=[IO.Compression.ZipFile]::OpenRead($path)
 try{
  foreach($meta in @('META-INF/neoforge.mods.toml','META-INF/mods.toml')){
   $entry=$z.GetEntry($meta)
   if($entry){$r=New-Object IO.StreamReader($entry.Open());try{$t=$r.ReadToEnd()}finally{$r.Dispose()}
    # Only [[mods]] tables, not dependency modId fields.
    $tables=[regex]::Split($t,'(?m)^\s*\[\[|\r?\n\s*\[(?!\[)')
    return @($tables|Where-Object {$_ -match '^mods\]\]'}|ForEach-Object {if($_ -match '(?m)^\s*modId\s*=\s*"([^"]+)"'){$Matches[1]}})
   }
  }
 }finally{$z.Dispose()}
}
function Get-Download([string]$id,[string]$stage){
 $query='loaders=%5B%22neoforge%22%5D&game_versions=%5B%221.21.1%22%5D'
 $headers=@{'User-Agent'='MineFluxLauncher/2.0'}
 $versions=Invoke-RestMethod -Uri ("https://api.modrinth.com/v2/project/"+$Projects[$id]+"/version?"+$query) -Headers $headers -TimeoutSec 40
 $v=$versions|Where-Object {$_.project_id -eq $Projects[$id] -and $_.version_type -eq 'release' -and $_.loaders -contains 'neoforge' -and $_.game_versions -contains '1.21.1'}|Sort-Object date_published -Descending|Select-Object -First 1
 if(-not $v){throw "Sem release compativel: $id"}
 if($v.dependencies|Where-Object {$_.dependency_type -eq 'required'}){throw "Dependencia obrigatoria adicional: $id"}
 $files=@($v.files|Where-Object {$_.primary -and $_.filename.EndsWith('.jar')})
 if($files.Count -ne 1){throw "JAR primario ambiguo: $id"}
 $f=$files[0];$u=[uri]$f.url
 if($u.Scheme -ne 'https' -or $u.Host -ne 'cdn.modrinth.com' -or $f.filename -ne [IO.Path]::GetFileName($f.filename) -or $f.size -gt 83886080){throw 'Download invalido.'}
 $dest=Join-Path $stage $f.filename
 if(Test-Path -LiteralPath $dest){throw 'Colisao no download.'}
 Invoke-WebRequest -UseBasicParsing -Uri $u -Headers $headers -OutFile $dest -TimeoutSec 90 -MaximumRedirection 0
 if((Get-Item -LiteralPath $dest).Length -ne $f.size -or (Get-FileHash -LiteralPath $dest -Algorithm SHA512).Hash -ne $f.hashes.sha512){throw "Integridade invalida: $id"}
 $ids=@(Get-ModIds $dest)
 if($ids.Count -ne 1 -or $ids[0] -ne $id){throw "Identidade de mod invalida: $id"}
 $dest
}
function Get-Prism {
 $paths=@("$env:LOCALAPPDATA\Programs\PrismLauncher\prismlauncher.exe","$env:ProgramFiles\PrismLauncher\prismlauncher.exe")
 $cmd=Get-Command prismlauncher.exe -ErrorAction SilentlyContinue
 if($cmd){$paths+= $cmd.Source}
 $paths|Where-Object {Test-Path -LiteralPath $_ -PathType Leaf}|Select-Object -First 1
}
function Get-ProjectInfo {
 $p=ConvertFrom-StringData (Read-Text (Join-Path $Project 'gradle.properties'))
 if($p.neo_version -notmatch '^21\.1\.\d+$' -or $p.mod_version -notmatch '^\d+\.\d+\.\d+$'){throw 'Versoes invalidas.'}
 $p
}
function Get-HashOrNull($path){if(Test-Path -LiteralPath $path -PathType Leaf){(Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash}else{$null}}
function Restore-Backup([string]$backup,[switch]$Pending){
 Assert-Safe $backup (Join-Path $Instance '.mineflux-backups')
 $mp=Join-Path $backup 'manifest.json';$m=(Read-Text $mp)|ConvertFrom-Json
 if($m.state -ne 'applied' -and (-not $Pending -or $m.state -ne 'pending')){throw 'Backup invalido.'}
 foreach($r in $m.files){
  Assert-Safe $r.path $Instance
  $allowed=@((Join-Path $Instance 'instance.cfg'),(Join-Path $Instance 'mmc-pack.json'),(Join-Path $Game 'options.txt'))
  if($r.path -notin $allowed -and ((Split-Path $r.path -Parent) -ne (Join-Path $Game 'mods') -or [IO.Path]::GetExtension($r.path) -ne '.jar')){throw 'Caminho fora do escopo do backup.'}
  if($r.backup){if($r.backup -notmatch '^\d+\.bak$' -or (Get-HashOrNull (Join-Path $backup $r.backup)) -ne $r.before){throw 'Backup corrompido.'}}
  $now=Get-HashOrNull $r.path
  if($now -ne $r.before -and $now -ne $r.after){throw 'Arquivo alterado depois do backup; restauracao bloqueada.'}
 }
 foreach($r in $m.files){
  if((Get-HashOrNull $r.path) -eq $r.before){continue}
  if($r.backup){Copy-Item -LiteralPath (Join-Path $backup $r.backup) -Destination $r.path -Force}
  elseif(Test-Path -LiteralPath $r.path){Remove-Item -LiteralPath $r.path -Force}
 }
 $m.state='restored';Write-Text $mp ($m|ConvertTo-Json -Depth 6)
}
function Invoke-Transaction([hashtable]$changes){
 $backup=Join-Path $Instance ('.mineflux-backups\'+[guid]::NewGuid().ToString('N'))
 Assert-Safe $backup $Instance
 New-Item -ItemType Directory -Path $backup -Force|Out-Null
 $records=@();$n=0
 foreach($target in $changes.Keys){
  Assert-Safe $target $Instance
  $before=Get-HashOrNull $target;$original=$null
  if($before){$original="$n.bak";Copy-Item -LiteralPath $target -Destination (Join-Path $backup $original)}
  $source=$changes[$target];$after=if($source){Get-HashOrNull $source}else{$null}
  $records+=[pscustomobject]@{path=$target;backup=$original;before=$before;after=$after};$n++
 }
 $manifest=[pscustomobject]@{state='pending';files=$records}
 $mp=Join-Path $backup 'manifest.json';Write-Text $mp ($manifest|ConvertTo-Json -Depth 6)
 try{
  foreach($r in $records){
   if((Get-HashOrNull $r.path) -ne $r.before){throw 'Arquivo alterado durante operacao.'}
   if($changes[$r.path]){
    New-Item -ItemType Directory -Force -Path (Split-Path $r.path -Parent)|Out-Null
    $temp=$r.path+'.mineflux-'+[guid]::NewGuid().ToString('N')
    Copy-Item -LiteralPath $changes[$r.path] -Destination $temp
    try{if(Test-Path -LiteralPath $r.path){[IO.File]::Replace($temp,$r.path,[NullString]::Value)}else{[IO.File]::Move($temp,$r.path)}}finally{if(Test-Path -LiteralPath $temp){Remove-Item -LiteralPath $temp -Force}}
   }elseif(Test-Path -LiteralPath $r.path){Remove-Item -LiteralPath $r.path -Force}
  }
  $manifest.state='applied';Write-Text $mp ($manifest|ConvertTo-Json -Depth 6)
 }catch{Restore-Backup $backup -Pending;throw}
 $backup
}
function New-MesaJava([string]$jdk,[string]$mesa){
 $jdk=(Resolve-Path -LiteralPath $jdk).Path;$mesa=(Resolve-Path -LiteralPath $mesa).Path
 if(-not (Test-Path -LiteralPath (Join-Path $jdk 'bin\java.exe')) -or -not (Test-Path -LiteralPath (Join-Path $jdk 'bin\javaw.exe'))){throw 'Selecione a raiz de um JDK 21.'}
 if((Read-Text (Join-Path $jdk 'release')) -notmatch '(?m)^JAVA_VERSION="21(?:[.\-+]|")' -or (Read-Text (Join-Path $jdk 'release')) -notmatch '(?m)^OS_ARCH="(?:amd64|x86_64)"'){throw 'JDK 21 x64 necessario.'}
 foreach($f in @('opengl32.dll','libgallium_wgl.dll')){if(-not(Test-Path -LiteralPath (Join-Path $mesa $f) -PathType Leaf)){throw "DLL ausente: $f"}}
 $dest=Join-Path $Data ('java-mesa\'+[guid]::NewGuid().ToString('N'))
 Assert-Safe $dest $Data
 foreach($item in Get-ChildItem -LiteralPath $jdk -Recurse -Force){if($item.Attributes -band [IO.FileAttributes]::ReparsePoint){throw 'JDK contem links ou juncoes.'}}
 New-Item -ItemType Directory -Path (Split-Path $dest -Parent) -Force|Out-Null
 Copy-Item -LiteralPath $jdk -Destination $dest -Recurse
 $bin=Join-Path $dest 'bin'
 foreach($name in @('opengl32.dll','libgallium_wgl.dll')){Copy-Item -LiteralPath (Join-Path $mesa $name) -Destination (Join-Path $bin $name) -Force}
 foreach($exe in @('java.exe','javaw.exe')){Write-Text (Join-Path $bin ($exe+'.local')) 'MineFlux isolated Mesa'}
 $probe=Get-Hardware $bin
 if(-not $probe.gl.core -or $probe.gl.renderer -notmatch 'llvmpipe'){throw 'Mesa isolado nao confirmou contexto Core llvmpipe.'}
 [pscustomobject]@{java=Join-Path $bin 'javaw.exe';hardware=$probe}
}
function Prepare-Instance($profile,[string]$javaPath=''){
 Assert-Closed;Assert-Safe $Instance $Data
 $info=Get-ProjectInfo;$jar=Join-Path $Project ("build\libs\mineflux-"+$info.mod_version+'.jar')
 Push-Location $Project
 try{& (Join-Path $Project 'gradlew.bat') --no-daemon --max-workers=2 jar | Out-Host;if($LASTEXITCODE -ne 0){throw 'Build MineFlux falhou.'}}finally{Pop-Location}
 if(-not(Test-Path -LiteralPath $jar)){throw 'JAR ausente.'}
 $ids=@(Get-ModIds $jar)
 if($ids.Count -ne 1 -or $ids[0] -ne 'mineflux'){throw 'JAR MineFlux invalido.'}
 Add-Type -AssemblyName System.IO.Compression.FileSystem
 $z=[IO.Compression.ZipFile]::OpenRead($jar)
 try{$entry=$z.GetEntry('META-INF/MANIFEST.MF');if(-not $entry){throw 'Manifesto ausente.'};$reader=New-Object IO.StreamReader($entry.Open());try{$manifest=$reader.ReadToEnd()}finally{$reader.Dispose()};if($manifest -notmatch ('(?m)^Implementation-Version: '+[regex]::Escape($info.mod_version)+'\r?
 $stage=Join-Path ([IO.Path]::GetTempPath()) ('mineflux-'+[guid]::NewGuid().ToString('N'))
 New-Item -ItemType Directory -Path $stage|Out-Null
 try{
  $cfg=Join-Path $Instance 'instance.cfg';$pack=Join-Path $Instance 'mmc-pack.json'
  if(Test-Path -LiteralPath $pack){
   $old=(Read-Text $pack)|ConvertFrom-Json
   $mc=$old.components|Where-Object {$_.uid -eq 'net.minecraft'};$neo=$old.components|Where-Object {$_.uid -eq 'net.neoforged'}
   if($mc.version -ne '1.21.1' -or $neo.version -ne $info.neo_version){throw 'Loader divergente. Atualize via Prism.'}
  }elseif(Test-Path -LiteralPath $cfg){throw 'Instancia parcial: mmc-pack.json ausente.'}
  $changes=@{}
  if(-not(Test-Path -LiteralPath $pack)){
   $file=Join-Path $stage 'mmc-pack.json'
   Write-Text $file (@{formatVersion=1;components=@(@{uid='net.minecraft';version='1.21.1';important=$true},@{uid='net.neoforged';version=$info.neo_version})}|ConvertTo-Json -Depth 6)
   $changes[$pack]=$file
  }
  $raw=Read-Text $cfg;if(-not $raw){$raw='name=MineFlux'+$NL+'InstanceType=OneSix'+$NL}
  $settings=@{OverrideMemory='true';MinMemAlloc=256;MaxMemAlloc=$profile.heap}
  if($javaPath){$settings.OverrideJavaLocation='true';$settings.AutomaticJava='false';$settings.JavaPath=$javaPath.Replace('\','/')}
  elseif($raw -match '(?m)^JavaPath=.*[/\\]java-mesa[/\\]'){$settings.OverrideJavaLocation='false';$settings.JavaPath=''}
  $file=Join-Path $stage 'instance.cfg';Write-Text $file (Set-Settings $raw $settings);$changes[$cfg]=$file
  $opt=Join-Path $Game 'options.txt';$file=Join-Path $stage 'options.txt';Write-Text $file (Set-Settings (Read-Text $opt) $Modes[$profile.mode] ':');$changes[$opt]=$file
  # MineFlux TOML settings remain controlled by the existing native Java screen.
  $payload=@{mineflux=$jar}
  foreach($id in $profile.mods){$payload[$id]=Get-Download $id $stage}
  $modsDir=Join-Path $Game 'mods'
  foreach($existing in Get-ChildItem -LiteralPath $modsDir -Filter '*.jar' -File -ErrorAction SilentlyContinue){
   Assert-Safe $existing.FullName $Instance
   $ids=@(Get-ModIds $existing.FullName)
   $managed=@($ids|Where-Object {$_ -eq 'mineflux' -or $Projects.ContainsKey($_)})
   if($managed.Count){
    if($ids.Count -ne 1){throw 'JAR combinado nao alterado.'}
    $id=$managed[0]
    if(-not $payload.ContainsKey($id) -or (Split-Path $payload[$id] -Leaf) -ne $existing.Name){$changes[$existing.FullName]=$null}
   }
  }
  foreach($id in $payload.Keys){
   $dest=Join-Path $modsDir (Split-Path $payload[$id] -Leaf)
   if(Test-Path -LiteralPath $dest){$ids=@(Get-ModIds $dest);if($ids.Count -ne 1 -or $ids[0] -ne $id){throw 'Colisao de JAR.'}}
   $changes[$dest]=$payload[$id]
  }
  Assert-Closed
  Invoke-Transaction $changes
 }finally{Remove-Item -LiteralPath $stage -Recurse -Force -ErrorAction SilentlyContinue}
}
function Open-Prism([string]$exe,[bool]$play,[bool]$mesa){
 New-Item -ItemType Directory -Path $Prism -Force|Out-Null
 $args=@('--dir',('"{0}"' -f $Prism));if($play){$args+=@('--launch','MineFlux')}
 $oldDriver=$env:GALLIUM_DRIVER;$oldSoftware=$env:LIBGL_ALWAYS_SOFTWARE
 try{
  if($mesa){$env:GALLIUM_DRIVER='llvmpipe';$env:LIBGL_ALWAYS_SOFTWARE='true'}
  Start-Process -FilePath $exe -ArgumentList $args
 }finally{$env:GALLIUM_DRIVER=$oldDriver;$env:LIBGL_ALWAYS_SOFTWARE=$oldSoftware}
}
function Import-World([string]$src){
 Assert-Closed;$src=(Resolve-Path -LiteralPath $src).Path
 if(-not(Test-Path -LiteralPath (Join-Path $src 'level.dat') -PathType Leaf)){throw 'Selecione a pasta do mundo com level.dat.'}
 $dest=Join-Path (Join-Path $Game 'saves') (Split-Path $src -Leaf)
 Assert-Safe $dest $Instance;Assert-Safe $src $src
 if(Test-Path -LiteralPath $dest){throw 'Ja existe mundo com esse nome.'}
 if($dest.StartsWith($src.TrimEnd('\')+'\',[StringComparison]::OrdinalIgnoreCase)){throw 'Origem contem o destino.'}
 foreach($item in Get-ChildItem -LiteralPath $src -Recurse -Force){Assert-Safe $item.FullName $src}
 New-Item -ItemType Directory -Path (Split-Path $dest -Parent) -Force|Out-Null
 $stage=$dest+'.copy-'+[guid]::NewGuid().ToString('N')
 try{Copy-Item -LiteralPath $src -Destination $stage -Recurse;[IO.Directory]::Move($stage,$dest)}catch{if(Test-Path -LiteralPath $stage){Remove-Item -LiteralPath $stage -Recurse -Force};throw}
}
if($Library){return}
if(-not [Environment]::Is64BitProcess){throw 'Windows PowerShell x64 necessario.'}
Add-Type -AssemblyName System.Windows.Forms,System.Drawing
[Windows.Forms.Application]::EnableVisualStyles()
$form=New-Object Windows.Forms.Form
$form.Text='MineFlux Launcher';$form.Width=820;$form.Height=640;$form.MinimumSize=New-Object Drawing.Size(750,580);$form.StartPosition='CenterScreen';$form.BackColor=[Drawing.Color]::FromArgb(16,24,39);$form.ForeColor=[Drawing.Color]::White
$head=New-Object Windows.Forms.Label;$head.Text='MINEFLUX  /  LAUNCHER';$head.Font=New-Object Drawing.Font('Segoe UI',22,[Drawing.FontStyle]::Bold);$head.ForeColor=[Drawing.Color]::Turquoise;$head.SetBounds(18,15,760,44);$form.Controls.Add($head)
$mode=New-Object Windows.Forms.ComboBox;$mode.DropDownStyle='DropDownList';$mode.Items.AddRange(@('AUTOMATICO','MINIMO','MEDIO','MAXIMO'));$mode.SelectedIndex=0;$mode.SetBounds(20,72,190,30);$form.Controls.Add($mode)
$sodium=New-Object Windows.Forms.CheckBox;$sodium.Text='Confirmo GPU/driver compativeis com Sodium';$sodium.SetBounds(225,72,540,30);$form.Controls.Add($sodium)
$log=New-Object Windows.Forms.TextBox;$log.Multiline=$true;$log.ReadOnly=$true;$log.ScrollBars='Vertical';$log.BackColor=[Drawing.Color]::FromArgb(10,18,32);$log.ForeColor=[Drawing.Color]::White;$log.Font=New-Object Drawing.Font('Consolas',10);$log.SetBounds(20,110,760,305);$log.Anchor='Top,Bottom,Left,Right';$form.Controls.Add($log)
function Log($text){$log.AppendText([string]$text+$NL);$log.Refresh()}
$state=@{mesaJava=$null;busy=$false}
# Reuse the isolated Java selected by the previous successful setup.
$cfgRaw=Read-Text (Join-Path $Instance 'instance.cfg')
if($cfgRaw -match '(?m)^JavaPath=(.+)
$buttons=New-Object System.Collections.ArrayList
function Folder([string]$label){$dialog=New-Object Windows.Forms.FolderBrowserDialog;$dialog.Description=$label;if($dialog.ShowDialog() -eq 'OK'){$dialog.SelectedPath}}
function Button($name,$x,$y,$width,[scriptblock]$action){
 $b=New-Object Windows.Forms.Button;$b.Text=$name;$b.SetBounds($x,$y,$width,38);$b.Anchor='Bottom,Left';$b.ForeColor=[Drawing.Color]::Black;$b.BackColor=[Drawing.Color]::LightGray
 $b.Tag=$action
 $b.Add_Click({param($sender,$e)
  if($state.busy){return};$state.busy=$true
  foreach($item in $buttons){$item.Enabled=$false}
  try{& $sender.Tag}catch{Log ("ERRO: "+$_.Exception.Message);[Windows.Forms.MessageBox]::Show($_.Exception.Message,'MineFlux')|Out-Null}
  finally{$state.busy=$false;foreach($item in $buttons){$item.Enabled=$true}}
 })
 $form.Controls.Add($b);[void]$buttons.Add($b)
}
Button 'JOGAR / REPARAR' 20 430 240 {
 $exe=Get-Prism;if(-not $exe){throw 'Instale o Prism primeiro.'}
 Assert-Closed
 $h=if($state.mesaJava){Get-Hardware (Split-Path $state.mesaJava -Parent)}else{Get-Hardware}
 Log ($h|ConvertTo-Json -Depth 5)
 $p=Select-Profile $h $mode.SelectedItem $sodium.Checked
 Log ("Perfil "+$p.mode+" / "+$p.heap+" MiB / "+($p.mods -join ', '))
 Log 'Compilando e preparando a instancia... acompanhe o console.'
 $backup=Prepare-Instance $p $state.mesaJava
 Log ("Backup: "+$backup);Log 'O Prism gerencia o login Microsoft e o jogo.'
 Open-Prism $exe $true ([bool]$state.mesaJava)
}
Button 'Diagnostico' 270 430 160 {Log ((Get-Hardware)|ConvertTo-Json -Depth 5)}
Button 'Instalar Prism' 440 430 160 {
 if(Get-Prism){Log 'Prism ja instalado.';return}
 if([Windows.Forms.MessageBox]::Show('Instalar Prism oficial via winget?','MineFlux','YesNo') -ne 'Yes'){return}
 & winget.exe install --exact --id PrismLauncher.PrismLauncher
 if($LASTEXITCODE -ne 0){throw 'Instalacao falhou.'}
}
Button 'Conta Microsoft' 610 430 170 {$exe=Get-Prism;if(-not $exe){throw 'Prism ausente.'};Open-Prism $exe $false $false}
Button 'Mesa isolado' 20 480 240 {
 if([Windows.Forms.MessageBox]::Show('Use DLLs x64 confiaveis da release original do Mesa. Sera feita uma copia do JDK, sem alterar Windows. Continuar?','MineFlux','YesNo') -ne 'Yes'){return}
 Assert-Closed
 $mesa=Folder 'Pasta x64 do Mesa3D (DLLs)';if(-not $mesa){return}
 $jdk=Folder 'Raiz do JDK 21 x64';if(-not $jdk){return}
 $m=New-MesaJava $jdk $mesa;$state.mesaJava=$m.java
 Log ($m.hardware|ConvertTo-Json -Depth 5);Log ('Java Mesa para esta sessao: '+$m.java)
}
Button 'Voltar ao nativo' 270 480 160 {$state.mesaJava=$null;Log 'Renderizador nativo selecionado.'}
Button 'Importar mundo' 440 480 160 {$src=Folder 'Mundo antigo (level.dat)';if($src){Import-World $src;Log 'Mundo copiado.'}}
Button 'Restaurar backup' 610 480 170 {
 Assert-Closed
 $b=Folder 'Pasta de backup dentro de .mineflux-backups';if($b){Restore-Backup $b;Log 'Backup restaurado.'}
}
Button 'Pasta MineFlux' 20 530 240 {New-Item -ItemType Directory -Path $Data -Force|Out-Null;Start-Process explorer.exe ('"{0}"' -f $Data)}
Log ('Dados: '+$Data)
Log 'Java 21 x64, conta Microsoft licenciada. Python nao necessario.'
Log 'Use M > Desemp. no jogo para as opcoes do MineFlux.'
Log 'Mesa: selecione somente DLLs confiaveis; carregamento LWJGL precisa ser verificado.'
[void]$form.ShowDialog()
){
 $previous=$Matches[1].Trim().Replace('/','\')
 $mesaRoot=Join-Path $Data 'java-mesa'
 if($previous.StartsWith($mesaRoot+'\',[StringComparison]::OrdinalIgnoreCase) -and (Test-Path -LiteralPath $previous -PathType Leaf)){
  Assert-Safe $previous $mesaRoot
  $state.mesaJava=$previous
 }
}
$buttons=New-Object System.Collections.ArrayList
function Folder([string]$label){$dialog=New-Object Windows.Forms.FolderBrowserDialog;$dialog.Description=$label;if($dialog.ShowDialog() -eq 'OK'){$dialog.SelectedPath}}
function Button($name,$x,$y,$width,[scriptblock]$action){
 $b=New-Object Windows.Forms.Button;$b.Text=$name;$b.SetBounds($x,$y,$width,38);$b.Anchor='Bottom,Left';$b.ForeColor=[Drawing.Color]::Black;$b.BackColor=[Drawing.Color]::LightGray
 $b.Tag=$action
 $b.Add_Click({param($sender,$e)
  if($state.busy){return};$state.busy=$true
  foreach($item in $buttons){$item.Enabled=$false}
  try{& $sender.Tag}catch{Log ("ERRO: "+$_.Exception.Message);[Windows.Forms.MessageBox]::Show($_.Exception.Message,'MineFlux')|Out-Null}
  finally{$state.busy=$false;foreach($item in $buttons){$item.Enabled=$true}}
 })
 $form.Controls.Add($b);[void]$buttons.Add($b)
}
Button 'JOGAR / REPARAR' 20 430 240 {
 $exe=Get-Prism;if(-not $exe){throw 'Instale o Prism primeiro.'}
 Assert-Closed
 $h=if($state.mesaJava){Get-Hardware (Split-Path $state.mesaJava -Parent)}else{Get-Hardware}
 Log ($h|ConvertTo-Json -Depth 5)
 $p=Select-Profile $h $mode.SelectedItem $sodium.Checked
 Log ("Perfil "+$p.mode+" / "+$p.heap+" MiB / "+($p.mods -join ', '))
 Log 'Compilando e preparando a instancia... acompanhe o console.'
 $backup=Prepare-Instance $p $state.mesaJava
 Log ("Backup: "+$backup);Log 'O Prism gerencia o login Microsoft e o jogo.'
 Open-Prism $exe $true ([bool]$state.mesaJava)
}
Button 'Diagnostico' 270 430 160 {Log ((Get-Hardware)|ConvertTo-Json -Depth 5)}
Button 'Instalar Prism' 440 430 160 {
 if(Get-Prism){Log 'Prism ja instalado.';return}
 if([Windows.Forms.MessageBox]::Show('Instalar Prism oficial via winget?','MineFlux','YesNo') -ne 'Yes'){return}
 & winget.exe install --exact --id PrismLauncher.PrismLauncher
 if($LASTEXITCODE -ne 0){throw 'Instalacao falhou.'}
}
Button 'Conta Microsoft' 610 430 170 {$exe=Get-Prism;if(-not $exe){throw 'Prism ausente.'};Open-Prism $exe $false $false}
Button 'Mesa isolado' 20 480 240 {
 if([Windows.Forms.MessageBox]::Show('Use DLLs x64 confiaveis da release original do Mesa. Sera feita uma copia do JDK, sem alterar Windows. Continuar?','MineFlux','YesNo') -ne 'Yes'){return}
 Assert-Closed
 $mesa=Folder 'Pasta x64 do Mesa3D (DLLs)';if(-not $mesa){return}
 $jdk=Folder 'Raiz do JDK 21 x64';if(-not $jdk){return}
 $m=New-MesaJava $jdk $mesa;$state.mesaJava=$m.java
 Log ($m.hardware|ConvertTo-Json -Depth 5);Log ('Java Mesa para esta sessao: '+$m.java)
}
Button 'Voltar ao nativo' 270 480 160 {$state.mesaJava=$null;Log 'Renderizador nativo selecionado.'}
Button 'Importar mundo' 440 480 160 {$src=Folder 'Mundo antigo (level.dat)';if($src){Import-World $src;Log 'Mundo copiado.'}}
Button 'Restaurar backup' 610 480 170 {
 Assert-Closed
 $b=Folder 'Pasta de backup dentro de .mineflux-backups';if($b){Restore-Backup $b;Log 'Backup restaurado.'}
}
Button 'Pasta MineFlux' 20 530 240 {New-Item -ItemType Directory -Path $Data -Force|Out-Null;Start-Process explorer.exe ('"{0}"' -f $Data)}
Log ('Dados: '+$Data)
Log 'Java 21 x64, conta Microsoft licenciada. Python nao necessario.'
Log 'Use M > Desemp. no jogo para as opcoes do MineFlux.'
Log 'Mesa: selecione somente DLLs confiaveis; carregamento LWJGL precisa ser verificado.'
[void]$form.ShowDialog()
)){throw 'Versao do JAR divergente.'}}finally{$z.Dispose()}
 $stage=Join-Path ([IO.Path]::GetTempPath()) ('mineflux-'+[guid]::NewGuid().ToString('N'))
 New-Item -ItemType Directory -Path $stage|Out-Null
 try{
  $cfg=Join-Path $Instance 'instance.cfg';$pack=Join-Path $Instance 'mmc-pack.json'
  if(Test-Path -LiteralPath $pack){
   $old=(Read-Text $pack)|ConvertFrom-Json
   $mc=$old.components|Where-Object {$_.uid -eq 'net.minecraft'};$neo=$old.components|Where-Object {$_.uid -eq 'net.neoforged'}
   if($mc.version -ne '1.21.1' -or $neo.version -ne $info.neo_version){throw 'Loader divergente. Atualize via Prism.'}
  }elseif(Test-Path -LiteralPath $cfg){throw 'Instancia parcial: mmc-pack.json ausente.'}
  $changes=@{}
  if(-not(Test-Path -LiteralPath $pack)){
   $file=Join-Path $stage 'mmc-pack.json'
   Write-Text $file (@{formatVersion=1;components=@(@{uid='net.minecraft';version='1.21.1';important=$true},@{uid='net.neoforged';version=$info.neo_version})}|ConvertTo-Json -Depth 6)
   $changes[$pack]=$file
  }
  $raw=Read-Text $cfg;if(-not $raw){$raw='name=MineFlux'+$NL+'InstanceType=OneSix'+$NL}
  $settings=@{OverrideMemory='true';MinMemAlloc=256;MaxMemAlloc=$profile.heap}
  if($javaPath){$settings.OverrideJavaLocation='true';$settings.AutomaticJava='false';$settings.JavaPath=$javaPath.Replace('\','/')}
  elseif($raw -match '(?m)^JavaPath=.*[/\\]java-mesa[/\\]'){$settings.OverrideJavaLocation='false';$settings.JavaPath=''}
  $file=Join-Path $stage 'instance.cfg';Write-Text $file (Set-Settings $raw $settings);$changes[$cfg]=$file
  $opt=Join-Path $Game 'options.txt';$file=Join-Path $stage 'options.txt';Write-Text $file (Set-Settings (Read-Text $opt) $Modes[$profile.mode] ':');$changes[$opt]=$file
  # MineFlux TOML settings remain controlled by the existing native Java screen.
  $payload=@{mineflux=$jar}
  foreach($id in $profile.mods){$payload[$id]=Get-Download $id $stage}
  $modsDir=Join-Path $Game 'mods'
  foreach($existing in Get-ChildItem -LiteralPath $modsDir -Filter '*.jar' -File -ErrorAction SilentlyContinue){
   Assert-Safe $existing.FullName $Instance
   $ids=@(Get-ModIds $existing.FullName)
   $managed=@($ids|Where-Object {$_ -eq 'mineflux' -or $Projects.ContainsKey($_)})
   if($managed.Count){
    if($ids.Count -ne 1){throw 'JAR combinado nao alterado.'}
    $id=$managed[0]
    if(-not $payload.ContainsKey($id) -or (Split-Path $payload[$id] -Leaf) -ne $existing.Name){$changes[$existing.FullName]=$null}
   }
  }
  foreach($id in $payload.Keys){
   $dest=Join-Path $modsDir (Split-Path $payload[$id] -Leaf)
   if(Test-Path -LiteralPath $dest){$ids=@(Get-ModIds $dest);if($ids.Count -ne 1 -or $ids[0] -ne $id){throw 'Colisao de JAR.'}}
   $changes[$dest]=$payload[$id]
  }
  Assert-Closed
  Invoke-Transaction $changes
 }finally{Remove-Item -LiteralPath $stage -Recurse -Force -ErrorAction SilentlyContinue}
}
function Open-Prism([string]$exe,[bool]$play,[bool]$mesa){
 New-Item -ItemType Directory -Path $Prism -Force|Out-Null
 $args=@('--dir',('"{0}"' -f $Prism));if($play){$args+=@('--launch','MineFlux')}
 $oldDriver=$env:GALLIUM_DRIVER;$oldSoftware=$env:LIBGL_ALWAYS_SOFTWARE
 try{
  if($mesa){$env:GALLIUM_DRIVER='llvmpipe';$env:LIBGL_ALWAYS_SOFTWARE='true'}
  Start-Process -FilePath $exe -ArgumentList $args
 }finally{$env:GALLIUM_DRIVER=$oldDriver;$env:LIBGL_ALWAYS_SOFTWARE=$oldSoftware}
}
function Import-World([string]$src){
 Assert-Closed;$src=(Resolve-Path -LiteralPath $src).Path
 if(-not(Test-Path -LiteralPath (Join-Path $src 'level.dat') -PathType Leaf)){throw 'Selecione a pasta do mundo com level.dat.'}
 $dest=Join-Path (Join-Path $Game 'saves') (Split-Path $src -Leaf)
 Assert-Safe $dest $Instance;Assert-Safe $src $src
 if(Test-Path -LiteralPath $dest){throw 'Ja existe mundo com esse nome.'}
 if($dest.StartsWith($src.TrimEnd('\')+'\',[StringComparison]::OrdinalIgnoreCase)){throw 'Origem contem o destino.'}
 foreach($item in Get-ChildItem -LiteralPath $src -Recurse -Force){Assert-Safe $item.FullName $src}
 New-Item -ItemType Directory -Path (Split-Path $dest -Parent) -Force|Out-Null
 $stage=$dest+'.copy-'+[guid]::NewGuid().ToString('N')
 try{Copy-Item -LiteralPath $src -Destination $stage -Recurse;[IO.Directory]::Move($stage,$dest)}catch{if(Test-Path -LiteralPath $stage){Remove-Item -LiteralPath $stage -Recurse -Force};throw}
}
if($Library){return}
if(-not [Environment]::Is64BitProcess){throw 'Windows PowerShell x64 necessario.'}
Add-Type -AssemblyName System.Windows.Forms,System.Drawing
[Windows.Forms.Application]::EnableVisualStyles()
$form=New-Object Windows.Forms.Form
$form.Text='MineFlux Launcher';$form.Width=820;$form.Height=640;$form.MinimumSize=New-Object Drawing.Size(750,580);$form.StartPosition='CenterScreen';$form.BackColor=[Drawing.Color]::FromArgb(16,24,39);$form.ForeColor=[Drawing.Color]::White
$head=New-Object Windows.Forms.Label;$head.Text='MINEFLUX  /  LAUNCHER';$head.Font=New-Object Drawing.Font('Segoe UI',22,[Drawing.FontStyle]::Bold);$head.ForeColor=[Drawing.Color]::Turquoise;$head.SetBounds(18,15,760,44);$form.Controls.Add($head)
$mode=New-Object Windows.Forms.ComboBox;$mode.DropDownStyle='DropDownList';$mode.Items.AddRange(@('AUTOMATICO','MINIMO','MEDIO','MAXIMO'));$mode.SelectedIndex=0;$mode.SetBounds(20,72,190,30);$form.Controls.Add($mode)
$sodium=New-Object Windows.Forms.CheckBox;$sodium.Text='Confirmo GPU/driver compativeis com Sodium';$sodium.SetBounds(225,72,540,30);$form.Controls.Add($sodium)
$log=New-Object Windows.Forms.TextBox;$log.Multiline=$true;$log.ReadOnly=$true;$log.ScrollBars='Vertical';$log.BackColor=[Drawing.Color]::FromArgb(10,18,32);$log.ForeColor=[Drawing.Color]::White;$log.Font=New-Object Drawing.Font('Consolas',10);$log.SetBounds(20,110,760,305);$log.Anchor='Top,Bottom,Left,Right';$form.Controls.Add($log)
function Log($text){$log.AppendText([string]$text+$NL);$log.Refresh()}
$state=@{mesaJava=$null;busy=$false}
# Reuse the isolated Java selected by the previous successful setup.
$cfgRaw=Read-Text (Join-Path $Instance 'instance.cfg')
if($cfgRaw -match '(?m)^JavaPath=(.+)
$buttons=New-Object System.Collections.ArrayList
function Folder([string]$label){$dialog=New-Object Windows.Forms.FolderBrowserDialog;$dialog.Description=$label;if($dialog.ShowDialog() -eq 'OK'){$dialog.SelectedPath}}
function Button($name,$x,$y,$width,[scriptblock]$action){
 $b=New-Object Windows.Forms.Button;$b.Text=$name;$b.SetBounds($x,$y,$width,38);$b.Anchor='Bottom,Left';$b.ForeColor=[Drawing.Color]::Black;$b.BackColor=[Drawing.Color]::LightGray
 $b.Tag=$action
 $b.Add_Click({param($sender,$e)
  if($state.busy){return};$state.busy=$true
  foreach($item in $buttons){$item.Enabled=$false}
  try{& $sender.Tag}catch{Log ("ERRO: "+$_.Exception.Message);[Windows.Forms.MessageBox]::Show($_.Exception.Message,'MineFlux')|Out-Null}
  finally{$state.busy=$false;foreach($item in $buttons){$item.Enabled=$true}}
 })
 $form.Controls.Add($b);[void]$buttons.Add($b)
}
Button 'JOGAR / REPARAR' 20 430 240 {
 $exe=Get-Prism;if(-not $exe){throw 'Instale o Prism primeiro.'}
 Assert-Closed
 $h=if($state.mesaJava){Get-Hardware (Split-Path $state.mesaJava -Parent)}else{Get-Hardware}
 Log ($h|ConvertTo-Json -Depth 5)
 $p=Select-Profile $h $mode.SelectedItem $sodium.Checked
 Log ("Perfil "+$p.mode+" / "+$p.heap+" MiB / "+($p.mods -join ', '))
 Log 'Compilando e preparando a instancia... acompanhe o console.'
 $backup=Prepare-Instance $p $state.mesaJava
 Log ("Backup: "+$backup);Log 'O Prism gerencia o login Microsoft e o jogo.'
 Open-Prism $exe $true ([bool]$state.mesaJava)
}
Button 'Diagnostico' 270 430 160 {Log ((Get-Hardware)|ConvertTo-Json -Depth 5)}
Button 'Instalar Prism' 440 430 160 {
 if(Get-Prism){Log 'Prism ja instalado.';return}
 if([Windows.Forms.MessageBox]::Show('Instalar Prism oficial via winget?','MineFlux','YesNo') -ne 'Yes'){return}
 & winget.exe install --exact --id PrismLauncher.PrismLauncher
 if($LASTEXITCODE -ne 0){throw 'Instalacao falhou.'}
}
Button 'Conta Microsoft' 610 430 170 {$exe=Get-Prism;if(-not $exe){throw 'Prism ausente.'};Open-Prism $exe $false $false}
Button 'Mesa isolado' 20 480 240 {
 if([Windows.Forms.MessageBox]::Show('Use DLLs x64 confiaveis da release original do Mesa. Sera feita uma copia do JDK, sem alterar Windows. Continuar?','MineFlux','YesNo') -ne 'Yes'){return}
 Assert-Closed
 $mesa=Folder 'Pasta x64 do Mesa3D (DLLs)';if(-not $mesa){return}
 $jdk=Folder 'Raiz do JDK 21 x64';if(-not $jdk){return}
 $m=New-MesaJava $jdk $mesa;$state.mesaJava=$m.java
 Log ($m.hardware|ConvertTo-Json -Depth 5);Log ('Java Mesa para esta sessao: '+$m.java)
}
Button 'Voltar ao nativo' 270 480 160 {$state.mesaJava=$null;Log 'Renderizador nativo selecionado.'}
Button 'Importar mundo' 440 480 160 {$src=Folder 'Mundo antigo (level.dat)';if($src){Import-World $src;Log 'Mundo copiado.'}}
Button 'Restaurar backup' 610 480 170 {
 Assert-Closed
 $b=Folder 'Pasta de backup dentro de .mineflux-backups';if($b){Restore-Backup $b;Log 'Backup restaurado.'}
}
Button 'Pasta MineFlux' 20 530 240 {New-Item -ItemType Directory -Path $Data -Force|Out-Null;Start-Process explorer.exe ('"{0}"' -f $Data)}
Log ('Dados: '+$Data)
Log 'Java 21 x64, conta Microsoft licenciada. Python nao necessario.'
Log 'Use M > Desemp. no jogo para as opcoes do MineFlux.'
Log 'Mesa: selecione somente DLLs confiaveis; carregamento LWJGL precisa ser verificado.'
[void]$form.ShowDialog()
){
 $previous=$Matches[1].Trim().Replace('/','\')
 $mesaRoot=Join-Path $Data 'java-mesa'
 if($previous.StartsWith($mesaRoot+'\',[StringComparison]::OrdinalIgnoreCase) -and (Test-Path -LiteralPath $previous -PathType Leaf)){
  Assert-Safe $previous $mesaRoot
  $state.mesaJava=$previous
 }
}
$buttons=New-Object System.Collections.ArrayList
function Folder([string]$label){$dialog=New-Object Windows.Forms.FolderBrowserDialog;$dialog.Description=$label;if($dialog.ShowDialog() -eq 'OK'){$dialog.SelectedPath}}
function Button($name,$x,$y,$width,[scriptblock]$action){
 $b=New-Object Windows.Forms.Button;$b.Text=$name;$b.SetBounds($x,$y,$width,38);$b.Anchor='Bottom,Left';$b.ForeColor=[Drawing.Color]::Black;$b.BackColor=[Drawing.Color]::LightGray
 $b.Tag=$action
 $b.Add_Click({param($sender,$e)
  if($state.busy){return};$state.busy=$true
  foreach($item in $buttons){$item.Enabled=$false}
  try{& $sender.Tag}catch{Log ("ERRO: "+$_.Exception.Message);[Windows.Forms.MessageBox]::Show($_.Exception.Message,'MineFlux')|Out-Null}
  finally{$state.busy=$false;foreach($item in $buttons){$item.Enabled=$true}}
 })
 $form.Controls.Add($b);[void]$buttons.Add($b)
}
Button 'JOGAR / REPARAR' 20 430 240 {
 $exe=Get-Prism;if(-not $exe){throw 'Instale o Prism primeiro.'}
 Assert-Closed
 $h=if($state.mesaJava){Get-Hardware (Split-Path $state.mesaJava -Parent)}else{Get-Hardware}
 Log ($h|ConvertTo-Json -Depth 5)
 $p=Select-Profile $h $mode.SelectedItem $sodium.Checked
 Log ("Perfil "+$p.mode+" / "+$p.heap+" MiB / "+($p.mods -join ', '))
 Log 'Compilando e preparando a instancia... acompanhe o console.'
 $backup=Prepare-Instance $p $state.mesaJava
 Log ("Backup: "+$backup);Log 'O Prism gerencia o login Microsoft e o jogo.'
 Open-Prism $exe $true ([bool]$state.mesaJava)
}
Button 'Diagnostico' 270 430 160 {Log ((Get-Hardware)|ConvertTo-Json -Depth 5)}
Button 'Instalar Prism' 440 430 160 {
 if(Get-Prism){Log 'Prism ja instalado.';return}
 if([Windows.Forms.MessageBox]::Show('Instalar Prism oficial via winget?','MineFlux','YesNo') -ne 'Yes'){return}
 & winget.exe install --exact --id PrismLauncher.PrismLauncher
 if($LASTEXITCODE -ne 0){throw 'Instalacao falhou.'}
}
Button 'Conta Microsoft' 610 430 170 {$exe=Get-Prism;if(-not $exe){throw 'Prism ausente.'};Open-Prism $exe $false $false}
Button 'Mesa isolado' 20 480 240 {
 if([Windows.Forms.MessageBox]::Show('Use DLLs x64 confiaveis da release original do Mesa. Sera feita uma copia do JDK, sem alterar Windows. Continuar?','MineFlux','YesNo') -ne 'Yes'){return}
 Assert-Closed
 $mesa=Folder 'Pasta x64 do Mesa3D (DLLs)';if(-not $mesa){return}
 $jdk=Folder 'Raiz do JDK 21 x64';if(-not $jdk){return}
 $m=New-MesaJava $jdk $mesa;$state.mesaJava=$m.java
 Log ($m.hardware|ConvertTo-Json -Depth 5);Log ('Java Mesa para esta sessao: '+$m.java)
}
Button 'Voltar ao nativo' 270 480 160 {$state.mesaJava=$null;Log 'Renderizador nativo selecionado.'}
Button 'Importar mundo' 440 480 160 {$src=Folder 'Mundo antigo (level.dat)';if($src){Import-World $src;Log 'Mundo copiado.'}}
Button 'Restaurar backup' 610 480 170 {
 Assert-Closed
 $b=Folder 'Pasta de backup dentro de .mineflux-backups';if($b){Restore-Backup $b;Log 'Backup restaurado.'}
}
Button 'Pasta MineFlux' 20 530 240 {New-Item -ItemType Directory -Path $Data -Force|Out-Null;Start-Process explorer.exe ('"{0}"' -f $Data)}
Log ('Dados: '+$Data)
Log 'Java 21 x64, conta Microsoft licenciada. Python nao necessario.'
Log 'Use M > Desemp. no jogo para as opcoes do MineFlux.'
Log 'Mesa: selecione somente DLLs confiaveis; carregamento LWJGL precisa ser verificado.'
[void]$form.ShowDialog()

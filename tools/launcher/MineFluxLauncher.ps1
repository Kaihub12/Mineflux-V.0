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
function Invoke-WglProbe([string]$MesaDir='',[switch]$CompileOnly){
 $probe=Join-Path $PSScriptRoot 'Test-OpenGL.ps1'
 $psi=New-Object System.Diagnostics.ProcessStartInfo
 $psi.FileName=Join-Path $PSHOME 'powershell.exe'
 $psi.Arguments='-NoProfile -NonInteractive -ExecutionPolicy Bypass -File "'+$probe+'"'
 if($MesaDir){$psi.Arguments+=' -MesaDir "'+$MesaDir.TrimEnd('\')+'"'}
 if($CompileOnly){$psi.Arguments+=' -CompileOnly'}
 $psi.UseShellExecute=$false
 $psi.CreateNoWindow=$true
 $psi.RedirectStandardOutput=$true
 $psi.RedirectStandardError=$true
 $process=New-Object System.Diagnostics.Process
 $process.StartInfo=$psi
 try{
  if(-not $process.Start()){throw 'Nao foi possivel iniciar teste WGL.'}
  $stdout=$process.StandardOutput.ReadToEndAsync()
  $stderr=$process.StandardError.ReadToEndAsync()
  if(-not $process.WaitForExit(60000)){$process.Kill();$process.WaitForExit();throw 'Teste WGL excedeu 60 segundos.'}
  $out=$stdout.GetAwaiter().GetResult()
  $err=$stderr.GetAwaiter().GetResult()
  $code=$process.ExitCode
  if($code -ne 0){throw ('Teste WGL falhou (codigo '+$code+'): '+($err+' '+$out).Trim())}
  if($CompileOnly){return $out.Trim()}
  if(-not $out.Trim()){throw ('Teste WGL sem resultado. stderr: '+$err)}
  $gl=$out|ConvertFrom-Json
  if(-not $gl.version -or -not $gl.renderer){throw ('Resultado WGL incompleto: '+$out)}
  $gl
 }finally{$process.Dispose()}
}
function Get-Hardware([string]$MesaDir=''){
 $cpu=Get-CimInstance Win32_Processor;$pc=Get-CimInstance Win32_ComputerSystem
 $video=Get-CimInstance Win32_VideoController | Select-Object Name,DriverVersion
 $gl=Invoke-WglProbe $MesaDir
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
function Resolve-Java21([string]$candidate){
 if(-not $candidate -or -not(Test-Path -LiteralPath $candidate)){return}
 $root=(Resolve-Path -LiteralPath $candidate).Path
 if(Test-Path -LiteralPath $root -PathType Leaf){$root=Split-Path $root -Parent}
 if((Split-Path $root -Leaf) -eq 'bin'){$root=Split-Path $root -Parent}
 $release=Read-Text (Join-Path $root 'release')
 if($release -match '(?m)^JAVA_VERSION="21(?:[.\-+]|")' -and $release -match '(?m)^OS_ARCH="(?:amd64|x86_64)"' -and (Test-Path -LiteralPath (Join-Path $root 'bin\java.exe') -PathType Leaf) -and (Test-Path -LiteralPath (Join-Path $root 'bin\javaw.exe') -PathType Leaf) -and (Test-Path -LiteralPath (Join-Path $root 'bin\javac.exe') -PathType Leaf)){$root}
}
function Find-Java21{
 $candidates=@($env:JAVA_HOME)
 $cmd=Get-Command java.exe -ErrorAction SilentlyContinue
 if($cmd){$candidates+= $cmd.Source}
 $folders=@("$env:ProgramFiles\Java","$env:ProgramFiles\Eclipse Adoptium","$env:ProgramFiles\Microsoft","$env:ProgramFiles\Amazon Corretto","$env:ProgramFiles\BellSoft","$env:ProgramFiles\Zulu","$env:USERPROFILE\.gradle\jdks","$env:USERPROFILE\.jdks")
 foreach($dir in $folders){if(Test-Path -LiteralPath $dir){$candidates+=@(Get-ChildItem -LiteralPath $dir -Directory -ErrorAction SilentlyContinue|ForEach-Object {$_.FullName})}}
 foreach($candidate in $candidates){$found=Resolve-Java21 $candidate;if($found){return $found}}
}
# Fixed upstream release; reject assets lacking a published SHA-256 digest.
$MesaVersion='25.3.3'
function Get-MesaAsset($release,[string]$version){
 $name='mesa3d-'+$version+'-release-msvc.7z'
 if($release.tag_name -cne $version -or $release.draft -or $release.prerelease){throw 'Release Mesa inesperada.'}
 $assets=@($release.assets|Where-Object {$_.name -ceq $name})
 if($assets.Count -ne 1){throw 'Pacote Mesa MSVC nao encontrado na release oficial.'}
 $a=$assets[0]
 $url='https://github.com/pal1000/mesa-dist-win/releases/download/'+$version+'/'+$name
 if($a.browser_download_url -cne $url -or $a.digest -notmatch '^sha256:[a-fA-F0-9]{64}$' -or $a.size -le 0 -or $a.size -gt 1073741824){throw 'Metadados Mesa invalidos ou SHA256 ausente.'}
 $a
}
function Save-MesaDownload($asset,[string]$destination){
 # Stream directly to disk; do not buffer the entire archive in memory.
 $req=[Net.HttpWebRequest]::Create([uri]$asset.browser_download_url)
 $req.UserAgent='MineFluxLauncher/2.2'
 $req.Timeout=30000;$req.ReadWriteTimeout=30000
 $req.AllowAutoRedirect=$true;$req.MaximumAutomaticRedirections=5
 $response=$null;$stream=$null;$file=$null
 try{
  $response=$req.GetResponse()
  if($response.ResponseUri.Scheme -ne 'https'){throw 'Redirecionamento Mesa inseguro.'}
  if($response.ContentLength -ge 0 -and $response.ContentLength -ne $asset.size){throw 'Tamanho de download divergente.'}
  $stream=$response.GetResponseStream()
  $file=[IO.File]::Open($destination,[IO.FileMode]::CreateNew,[IO.FileAccess]::Write,[IO.FileShare]::None)
  $buffer=New-Object byte[] 262144
  [long]$total=0
  $last=-5
  $clock=[Diagnostics.Stopwatch]::StartNew()
  while(($read=$stream.Read($buffer,0,$buffer.Length)) -gt 0){
   $total+=$read
   if($total -gt $asset.size -or $clock.Elapsed.TotalSeconds -gt 600){throw 'Limite do download Mesa excedido.'}
   $file.Write($buffer,0,$read)
   $pct=[int][math]::Floor(100*$total/$asset.size)
   if($pct -ge ($last+5) -or $pct -eq 100){Log ('Mesa download: '+$pct+'% ('+[math]::Round($total/1MB,1)+' MB)');$last=$pct}
  }
  if($total -ne $asset.size){throw 'Download Mesa incompleto.'}
 }finally{
  if($file){$file.Dispose()}
  if($stream){$stream.Dispose()}
  if($response){$response.Dispose()}
 }
}
function Test-MesaArchive([string]$path,$asset){
 if(-not(Test-Path -LiteralPath $path -PathType Leaf)){return $false}
 return ((Get-Item -LiteralPath $path).Length -eq $asset.size -and (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash -ieq $asset.digest.Substring(7))
}
# Standalone 7zr from the official ip7z release. No installer, admin, PATH or Python.
# Published SHA-256: https://github.com/ip7z/7zip/releases/expanded_assets/26.03
$SevenZipVersion='26.03'
$SevenZipSha256='ad4c82fadcbdf93c03b4fc440f300509c7d60c5c2f4d183e35d9d70d6957037d'
function Test-PortableExtractor([string]$path){
 if(-not(Test-Path -LiteralPath $path -PathType Leaf)){return $false}
 $length=(Get-Item -LiteralPath $path).Length
 if($length -le 0 -or $length -gt 2MB){return $false}
 return ((Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash -ieq $SevenZipSha256)
}
function Get-PortableExtractor{
 $dir=Join-Path $Data ('tools\7zip\'+$SevenZipVersion)
 Assert-Safe $dir $Data
 New-Item -ItemType Directory -Path $dir -Force|Out-Null
 $exe=Join-Path $dir '7zr.exe'
 Assert-Safe $exe $dir
 if(Test-PortableExtractor $exe){Log 'Extrator portatil ja verificado.';return $exe}
 $temp=Join-Path $dir ('7zr-'+[guid]::NewGuid().ToString('N')+'.download')
 Assert-Safe $temp $dir
 try{
  Log 'Baixando extrator portatil 7-Zip oficial (cerca de 589 KB)...'
  $ProgressPreference='SilentlyContinue'
  $uri='https://github.com/ip7z/7zip/releases/download/'+$SevenZipVersion+'/7zr.exe'
  Invoke-WebRequest -Uri $uri -UseBasicParsing -OutFile $temp -TimeoutSec 60
  if(-not(Test-PortableExtractor $temp)){throw 'SHA256 do extrator portatil divergente. Arquivo nao sera executado.'}
  if(Test-Path -LiteralPath $exe){Remove-Item -LiteralPath $exe -Force}
  [IO.File]::Move($temp,$exe)
  Log 'Extrator portatil baixado e verificado.'
  return $exe
 }finally{if(Test-Path -LiteralPath $temp){Remove-Item -LiteralPath $temp -Force}}
}
function Expand-MesaArchive([string]$archive,[string]$extract){
 # Windows 10 tar may lack the LZMA codec; use the portable, verified decoder instead.
 $seven=Get-PortableExtractor
 if(-not(Test-PortableExtractor $seven)){throw 'Extrator portatil invalido.'}
 Log 'Extraindo Mesa com 7-Zip portatil (LZMA/LZMA2)...'
 & $seven x $archive ('-o'+$extract) '-y' '-bsp0' 'x64\opengl32.dll' 'x64\libgallium_wgl.dll' | Out-Host
 if($LASTEXITCODE -ne 0){throw ('Extrator portatil falhou (codigo '+$LASTEXITCODE+'); pacote Mesa preservado.')}
 foreach($n in @('opengl32.dll','libgallium_wgl.dll')){
  $p=Join-Path $extract ('x64\'+$n)
  Assert-Safe $p $extract
  if(-not(Test-Path -LiteralPath $p -PathType Leaf)){throw ('DLL nao extraida: '+$n)}
  if((Get-Item -LiteralPath $p).Length -le 0){throw ('DLL vazia: '+$n)}
 }
 Log 'Extracao automatica concluida.'
}
function Get-MesaPackage{
 $cache=Join-Path $Data ('mesa-cache\'+$MesaVersion)
 Assert-Safe $cache $Data
 $dllNames=@('opengl32.dll','libgallium_wgl.dll')
 $marker=Join-Path $cache 'verified.json'
 if(Test-Path -LiteralPath $marker -PathType Leaf){
  $m=(Read-Text $marker)|ConvertFrom-Json
  $valid=$m.version -ceq $MesaVersion
  foreach($n in $dllNames){
   $file=Join-Path $cache $n
   Assert-Safe $file $cache
   if(-not(Test-Path -LiteralPath $file -PathType Leaf) -or (Get-HashOrNull $file) -ne $m.hashes.$n){$valid=$false}
  }
  if($valid){Log ('Mesa ja extraido em '+$cache);return $cache}
  throw 'Cache Mesa alterado. Renomeie a pasta mesa-cache e tente novamente.'
 }
 if(Test-Path -LiteralPath $cache){throw 'Cache Mesa incompleto. Renomeie a pasta mesa-cache e tente novamente.'}
 $headers=@{'User-Agent'='MineFluxLauncher/2.1';Accept='application/vnd.github+json'}
 $release=Invoke-RestMethod -Uri ('https://api.github.com/repos/pal1000/mesa-dist-win/releases/tags/'+$MesaVersion) -Headers $headers -TimeoutSec 40 -MaximumRedirection 0
 $asset=Get-MesaAsset $release $MesaVersion
 $archiveDir=Join-Path $Data 'mesa-archives'
 Assert-Safe $archiveDir $Data
 New-Item -ItemType Directory -Path $archiveDir -Force|Out-Null
 $archive=Join-Path $archiveDir ($asset.name)
 Assert-Safe $archive $archiveDir
 $stage=Join-Path $Data ('mesa-download-'+[guid]::NewGuid().ToString('N'))
 Assert-Safe $stage $Data
 New-Item -ItemType Directory -Path $stage -Force|Out-Null
 try{
  if(-not(Test-MesaArchive $archive $asset)){
   $partial=Join-Path $stage 'mesa.7z'
   Log ('Baixando Mesa3D '+$MesaVersion+' ('+[math]::Round($asset.size/1MB)+' MB)...')
   # Avoid PowerShell 5.1 progress rendering overhead.
   $ProgressPreference='SilentlyContinue'
   Save-MesaDownload $asset $partial
   if(-not(Test-MesaArchive $partial $asset)){throw 'Integridade do pacote Mesa invalida.'}
   if(Test-Path -LiteralPath $archive){Remove-Item -LiteralPath $archive -Force}
   [IO.File]::Move($partial,$archive)
  }else{Log 'Pacote Mesa ja baixado e verificado.'}
  Log 'Extraindo automaticamente DLLs x64 do Mesa...'
  $extract=Join-Path $stage 'extract'
  New-Item -ItemType Directory -Path $extract|Out-Null
  Expand-MesaArchive $archive $extract
  $ready=Join-Path $stage 'ready'
  New-Item -ItemType Directory -Path $ready|Out-Null
  $hashes=@{}
  foreach($n in $dllNames){
   $source=Join-Path $extract ('x64\'+$n)
   Assert-Safe $source $extract
   if(-not(Test-Path -LiteralPath $source -PathType Leaf)){throw ('DLL nao extraida: '+$n)}
   Copy-Item -LiteralPath $source -Destination (Join-Path $ready $n)
   $hashes[$n]=Get-HashOrNull (Join-Path $ready $n)
  }
  Log 'Extracao concluida. DLLs verificadas e salvas no cache.'
  Write-Text (Join-Path $ready 'verified.json') (@{version=$MesaVersion;archiveDigest=$asset.digest;hashes=$hashes}|ConvertTo-Json -Depth 4)
  New-Item -ItemType Directory -Path (Split-Path $cache -Parent) -Force|Out-Null
  [IO.Directory]::Move($ready,$cache)
  return $cache
 }finally{if(Test-Path -LiteralPath $stage){Remove-Item -LiteralPath $stage -Recurse -Force}}
}
function Test-GlCore($gl){
 if(-not $gl -or -not $gl.core){return $false}
 $m=[regex]::Match([string]$gl.version,'^(\d+)\.(\d+)')
 if(-not $m.Success){return $false}
 return ([version]($m.Groups[1].Value+'.'+$m.Groups[2].Value) -ge [version]'3.2')
}
function Enable-AutoMesa([string]$jdk=''){
 Assert-Closed
 # Download and extract first, even if Java needs to be selected afterwards.
 $mesa=Get-MesaPackage
 if($state.mesaJava){
  try{$existing=Get-Hardware (Split-Path $state.mesaJava -Parent);if((Test-GlCore $existing.gl) -and $existing.gl.renderer -match 'llvmpipe'){return $existing}}catch{Log ('Java Mesa anterior: '+$_.Exception.Message)}
  $state.mesaJava=$null
 }
 if(-not $jdk){$jdk=Find-Java21}
 if(-not (Resolve-Java21 $jdk)){throw ('Mesa ja extraido em '+$mesa+'. JDK 21 x64 nao localizado. Instale o JDK ou selecione-o no launcher e tente novamente.')}
 $m=New-MesaJava $jdk $mesa
 $state.mesaJava=$m.java
 Log ('Mesa isolado selecionado: '+$m.java)
 return $m.hardware
}
function Get-LaunchHardware([bool]$allowMesa,[string]$jdk=''){
 if($state.mesaJava){
  try{
   $existing=Get-Hardware (Split-Path $state.mesaJava -Parent)
   if(Test-GlCore $existing.gl){return $existing}
  }catch{Log ('Java Mesa anterior: '+$_.Exception.Message)}
  $state.mesaJava=$null
 }
 Log 'Testando OpenGL nativo...'
 $native=$null
 try{$native=Get-Hardware}catch{Log ('Diagnostico nativo: '+$_.Exception.Message)}
 if($native -and (Test-GlCore $native.gl)){return $native}
 if(-not $allowMesa){throw 'OpenGL nativo insuficiente. Ative Mesa automatico para tentar o fallback.'}
 Log 'OpenGL nativo insuficiente; preparando Mesa automaticamente.'
 return (Enable-AutoMesa $jdk)
}
# Resolve filesystem aliases by handle. Copy only objects inside the physical JDK root.
function Initialize-JdkPaths{
 if('MineFluxJdkPaths' -as [type]){return}
 Add-Type -TypeDefinition @'
using System;
using System.Text;
using System.ComponentModel;
using System.Runtime.InteropServices;
using Microsoft.Win32.SafeHandles;
public static class MineFluxJdkPaths {
 [DllImport("kernel32.dll", EntryPoint="CreateFileW", ExactSpelling=true, CharSet=CharSet.Unicode, SetLastError=true)]
 static extern SafeFileHandle Open(string path,uint access,uint share,IntPtr security,uint disposition,uint flags,IntPtr template);
 [DllImport("kernel32.dll", EntryPoint="GetFinalPathNameByHandleW", ExactSpelling=true, CharSet=CharSet.Unicode, SetLastError=true)]
 static extern uint Final(SafeFileHandle handle,StringBuilder path,uint size,uint flags);
 public static string Resolve(string path) {
  using(var h=Open(path,0,7,IntPtr.Zero,3,0x02000000,IntPtr.Zero)) {
   if(h.IsInvalid) throw new Win32Exception(Marshal.GetLastWin32Error(),path);
   var b=new StringBuilder(32768);
   uint n=Final(h,b,(uint)b.Capacity,0);
   if(n==0 || n>=b.Capacity) throw new Win32Exception(Marshal.GetLastWin32Error(),path);
   string result=b.ToString();
   if(result.StartsWith(@"\\?\UNC\",StringComparison.OrdinalIgnoreCase)) throw new InvalidOperationException("UNC JDK not supported");
   if(result.StartsWith(@"\\?\",StringComparison.Ordinal)) result=result.Substring(4);
   if(result.Length<3 || result[1]!=':' || result[2]!='\\') throw new InvalidOperationException("Unexpected physical JDK path");
   return result;
  }
 }
}
'@
}
function Resolve-JdkPhysical([string]$path){
 Initialize-JdkPaths
 [MineFluxJdkPaths]::Resolve($path)
}
# Files placed beside java.exe by previous Mesa per-application deployments.
# Never resolve or copy these from the original JDK. Use only the new verified
# Mesa desktop GL bundle; llvmpipe does not require the D3D12 dxil runtime.
function Test-JdkMesaOverlay([string]$root,[string]$path){
 $bin=Join-Path $root 'bin'
 if((Split-Path $path -Parent) -ine $bin){return $false}
 return ((Split-Path $path -Leaf) -in @(
  'opengl32.dll','opengl32sw.dll','libgallium_wgl.dll','libglapi.dll',
  'dxil.dll','openglon12.dll','libEGL.dll','libGLESv1_CM.dll','libGLESv2.dll',
  'java.exe.local','javaw.exe.local'
 ))
}
function Copy-JdkTree([string]$source,[string]$destination){
 $root=(Resolve-JdkPhysical $source).TrimEnd('\')
 Assert-Safe $root $root
 Assert-Safe $destination $Data
 if(Test-Path -LiteralPath $destination){throw 'Destino Java ja existe.'}
 if($destination.StartsWith($root+'\',[StringComparison]::OrdinalIgnoreCase)){throw 'Destino dentro do JDK original.'}
 $ancestry=New-Object 'System.Collections.Generic.HashSet[string]' ([StringComparer]::OrdinalIgnoreCase)
 $limits=@{items=0;bytes=[long]0;links=0;overlays=0}
 function Copy-JdkNode([string]$src,[string]$dst,[int]$depth){
  if($depth -gt 64){throw 'Profundidade excessiva no JDK.'}
  $limits.items++
  if($limits.items -gt 50000){throw 'Quantidade excessiva de arquivos no JDK.'}
  # Check the lexical bin entry before touching it: broken links cannot be resolved.
  if(Test-JdkMesaOverlay $root $src){
   $limits.overlays++
   Log ('Ignorando overlay grafico antigo na copia: '+(Split-Path $src -Leaf))
   return
  }
  $item=Get-Item -LiteralPath $src -Force
  $actual=$item.FullName
  if($item.Attributes -band [IO.FileAttributes]::ReparsePoint){
   try{$actual=Resolve-JdkPhysical $item.FullName}catch{throw ('Nao foi possivel resolver link do JDK: '+$src+'; '+$_.Exception.Message)}
   if($actual -ine $root -and -not $actual.StartsWith($root+'\',[StringComparison]::OrdinalIgnoreCase)){
    throw ('Link externo ao JDK bloqueado: '+$src+' -> '+$actual)
   }
   Assert-Safe $actual $root
   $item=Get-Item -LiteralPath $actual -Force
   $limits.links++
  }
  if($item.PSIsContainer){
   if(-not $ancestry.Add($actual)){throw ('Ciclo de diretorios no JDK: '+$src)}
   try{
    [IO.Directory]::CreateDirectory($dst)|Out-Null
    foreach($child in Get-ChildItem -LiteralPath $actual -Force){
     Copy-JdkNode $child.FullName (Join-Path $dst $child.Name) ($depth+1)
    }
   }finally{[void]$ancestry.Remove($actual)}
  }else{
   $limits.bytes+=[long]$item.Length
   if($limits.bytes -gt 4GB){throw 'Copia do JDK excede limite de 4 GB.'}
   [IO.File]::Copy($actual,$dst,$false)
  }
 }
 try{
  Copy-JdkNode $root $destination 0
  if(-not(Resolve-Java21 $destination)){throw 'Copia nao contem JDK 21 x64 completo.'}
  Log ('Java isolado copiado; '+$limits.links+' links internos materializados, '+$limits.overlays+' overlays antigos ignorados.')
 }catch{
  if(Test-Path -LiteralPath $destination){Remove-Item -LiteralPath $destination -Recurse -Force}
  throw
 }
}
function New-MesaJava([string]$jdk,[string]$mesa){
 $jdk=Resolve-Java21 $jdk;$mesa=(Resolve-Path -LiteralPath $mesa).Path
 if(-not $jdk){throw 'JDK 21 x64 nao localizado. Selecione a pasta que contem bin\javac.exe e o arquivo release; a pasta bin tambem e aceita.'}
 foreach($f in @('opengl32.dll','libgallium_wgl.dll')){if(-not(Test-Path -LiteralPath (Join-Path $mesa $f) -PathType Leaf)){throw "DLL ausente: $f"}}
 Log 'Testando OpenGL do Mesa...'
 $sourceProbe=Get-Hardware $mesa
 if(-not(Test-GlCore $sourceProbe.gl) -or $sourceProbe.gl.renderer -notmatch 'llvmpipe'){throw 'Mesa original nao confirmou contexto Core llvmpipe.'}
 $dest=Join-Path $Data ('java-mesa\'+[guid]::NewGuid().ToString('N'))
 Assert-Safe $dest $Data
 New-Item -ItemType Directory -Path (Split-Path $dest -Parent) -Force|Out-Null
 Log 'Preparando copia isolada do Java 21...'
 Copy-JdkTree $jdk $dest
 $bin=Join-Path $dest 'bin'
 foreach($name in @('opengl32.dll','libgallium_wgl.dll')){Copy-Item -LiteralPath (Join-Path $mesa $name) -Destination (Join-Path $bin $name) -Force}
 foreach($exe in @('java.exe','javaw.exe')){Write-Text (Join-Path $bin ($exe+'.local')) 'MineFlux isolated Mesa'}
 Log 'Validando Java isolado com Mesa...'
 $probe=Get-Hardware $bin
 if(-not(Test-GlCore $probe.gl) -or $probe.gl.renderer -notmatch 'llvmpipe'){throw 'Mesa isolado nao confirmou contexto Core llvmpipe.'}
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
 try {
  $entry=$z.GetEntry('META-INF/MANIFEST.MF')
  if(-not $entry){throw 'Manifesto ausente.'}
  $reader=New-Object IO.StreamReader($entry.Open())
  try{$manifest=$reader.ReadToEnd()}finally{$reader.Dispose()}
  $expectedVersion='Implementation-Version: '+$info.mod_version
  if(($manifest -split '\r?\n') -cnotcontains $expectedVersion){throw 'Versao do JAR divergente.'}
 }finally{$z.Dispose()}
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
  foreach($id in $profile.mods){Log ('Baixando/verificando '+$id+'...');$payload[$id]=Get-Download $id $stage}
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
if($cfgRaw -match '(?m)^JavaPath=(.+)$'){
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
  finally{if(-not $state.job){$state.busy=$false;foreach($item in $buttons){$item.Enabled=$true}}}
 })
 $form.Controls.Add($b);[void]$buttons.Add($b)
}
# Worker jobs run outside the WinForms UI thread. Only the timer touches controls.
$state.job=$null
$state.jdk=''
$state.allowMesa=$true
$auto=New-Object Windows.Forms.CheckBox
$auto.Text='Mesa automatico se necessario'
$auto.Checked=$true
$auto.SetBounds(440,530,340,38)
$auto.Anchor='Bottom,Left'
$form.Controls.Add($auto)
function Start-LauncherWork([string]$task,[hashtable]$options){
 if($state.job){return}
 $options.mesaJava=$state.mesaJava
 $options.jdk=$state.jdk
 $options.allowMesa=$auto.Checked
 $options.mode=[string]$mode.SelectedItem
 $options.sodium=$sodium.Checked
 $state.busy=$true
 foreach($item in $buttons){$item.Enabled=$false}
 $mode.Enabled=$false;$sodium.Enabled=$false;$auto.Enabled=$false
 Log ('Iniciando: '+$task)
 try{
  $state.job=Start-Job -ArgumentList @((Join-Path $PSScriptRoot 'MineFluxLauncher.ps1'),$task,$options) -ScriptBlock {
   param($launcher,$task,$opts)
   $ErrorActionPreference='Stop'
   $ProgressPreference='SilentlyContinue'
   . $launcher -Library
   $state=@{mesaJava=$opts.mesaJava}
   $launchExe=$null
   function Log($message){Write-Information -MessageData ([string]$message) -InformationAction Continue}
   try{
    switch($task){
     'Play' {
      $exe=Get-Prism;if(-not $exe){throw 'Instale o Prism primeiro.'}
      Assert-Closed
      $h=Get-LaunchHardware $opts.allowMesa $opts.jdk
      Log ($h|ConvertTo-Json -Depth 5)
      $p=Select-Profile $h $opts.mode $opts.sodium
      Log ("Perfil "+$p.mode+" / "+$p.heap+" MiB / "+($p.mods -join ', '))
      Log 'Compilando e preparando a instancia...'
      $backup=Prepare-Instance $p $state.mesaJava
      Log ('Backup: '+$backup)
      Log 'Instancia preparada; abrindo Prism para login e jogo.'
      $launchExe=$exe
     }
     'Mesa' {$h=Enable-AutoMesa $opts.jdk;Log ($h|ConvertTo-Json -Depth 5)}
     'MesaManual' {
      $m=New-MesaJava $opts.jdk $opts.mesa
      $state.mesaJava=$m.java
      Log ($m.hardware|ConvertTo-Json -Depth 5)
     }
     'Diagnostic' {
      $h=if($state.mesaJava){Get-Hardware (Split-Path $state.mesaJava -Parent)}else{Get-Hardware}
      Log ($h|ConvertTo-Json -Depth 5)
      $jdk=Find-Java21;if($jdk){Log ('JDK 21: '+$jdk)}else{Log 'JDK 21 nao encontrado automaticamente.'}
     }
     'Import' {Import-World $opts.source;Log 'Mundo copiado.'}
     'Restore' {Assert-Closed;Restore-Backup $opts.source;Log 'Backup restaurado.'}
     'InstallPrism' {
      if(Get-Prism){Log 'Prism ja instalado.'}
      else{& winget.exe install --exact --id PrismLauncher.PrismLauncher --accept-package-agreements --accept-source-agreements | Out-Host;if($LASTEXITCODE -ne 0){throw 'Instalacao do Prism falhou.'}}
     }
     default {throw 'Tarefa desconhecida.'}
    }
    [pscustomobject]@{minefluxResult=$true;ok=$true;mesaJava=$state.mesaJava;launchExe=$launchExe;error=''}
   }catch{
    [pscustomobject]@{minefluxResult=$true;ok=$false;mesaJava=$state.mesaJava;error=$_.Exception.Message}
   }
  }
 }catch{
  $state.busy=$false
  foreach($item in $buttons){$item.Enabled=$true}
  $mode.Enabled=$true;$sodium.Enabled=$true;$auto.Enabled=$true
  throw
 }
}
$timer=New-Object Windows.Forms.Timer
$timer.Interval=300
$timer.Add_Tick({
 if(-not $state.job){return}
 $job=$state.job
 $items=@(Receive-Job -Job $job -ErrorAction Continue 2>&1 6>&1)
 foreach($item in $items){
  if($item.PSObject.Properties['minefluxResult']){
   $state.mesaJava=$item.mesaJava
   if($item.ok){
    Log 'Etapa concluida.'
    if($item.launchExe){try{Open-Prism $item.launchExe $true ([bool]$state.mesaJava)}catch{Log ('ERRO ao abrir Prism: '+$_.Exception.Message)}}
   }else{Log ('ERRO: '+$item.error)}
  }else{Log ([string]$item)}
 }
 if($job.State -in @('Completed','Failed','Stopped')){
  if($job.State -ne 'Completed'){Log ('Worker: '+$job.State)}
  Remove-Job -Job $job -Force
  $state.job=$null;$state.busy=$false
  foreach($item in $buttons){$item.Enabled=$true}
  $mode.Enabled=$true;$sodium.Enabled=$true;$auto.Enabled=$true
 }
})
$timer.Start()
$form.Add_FormClosing({param($sender,$e)
 if($state.job){$e.Cancel=$true;Log 'Operacao em andamento. Aguarde a etapa terminar para fechar com seguranca.'}
 else{$timer.Stop()}
})
Button 'JOGAR / REPARAR' 20 430 240 {Start-LauncherWork 'Play' @{}}
Button 'Diagnostico' 270 430 160 {Start-LauncherWork 'Diagnostic' @{}}
Button 'Instalar Prism' 440 430 160 {
 if(Get-Prism){Log 'Prism ja instalado.';return}
 if([Windows.Forms.MessageBox]::Show('Instalar Prism oficial via winget?','MineFlux','YesNo') -eq 'Yes'){Start-LauncherWork 'InstallPrism' @{}}
}
Button 'Conta Microsoft' 610 430 170 {$exe=Get-Prism;if(-not $exe){throw 'Prism ausente.'};Open-Prism $exe $false $false}
Button 'Mesa automatico' 20 480 240 {Start-LauncherWork 'Mesa' @{}}
Button 'Java 21' 270 480 160 {
 $jdk=Folder 'Selecione JDK 21 x64 (raiz ou bin)'
 if($jdk){$resolved=Resolve-Java21 $jdk;if(-not $resolved){throw 'JDK 21 x64 invalido.'};$state.jdk=$resolved;Log ('JDK selecionado: '+$resolved)}
}
Button 'Importar mundo' 440 480 160 {$src=Folder 'Mundo antigo (level.dat)';if($src){Start-LauncherWork 'Import' @{source=$src}}}
Button 'Restaurar backup' 610 480 170 {$src=Folder 'Pasta de backup dentro de .mineflux-backups';if($src){Start-LauncherWork 'Restore' @{source=$src}}}
Button 'Voltar ao nativo' 20 530 240 {$state.mesaJava=$null;$auto.Checked=$false;Log 'Renderizador nativo selecionado. Mesa automatico desativado.'}
Button 'Mesa manual' 270 530 160 {
 $mesa=Folder 'Pasta x64 do Mesa3D (DLLs)';if(-not $mesa){return}
 if(-not $state.jdk){$state.jdk=Find-Java21}
 if(-not $state.jdk){$state.jdk=Folder 'JDK 21 x64 (raiz ou bin)'}
 if(-not $state.jdk){return}
 Start-LauncherWork 'MesaManual' @{mesa=$mesa}
}
Log ('Dados: '+$Data)
Log 'Java 21 x64, conta Microsoft licenciada. Python nao necessario.'
Log 'Use M > Desemp. no jogo para as opcoes do MineFlux.'
Log 'Mesa automatico ativo: baixar, extrair, preparar Java e testar em sequencia.'
Log 'Use a caixa Mesa automatico para desativar o fallback. Confirme llvmpipe no F3.'
[void]$form.ShowDialog()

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
$compile=Invoke-WglProbe -CompileOnly
if($compile -ne 'WGL C# compiled'){throw ('WGL compile result invalid: '+$compile)}
$tmp=Join-Path ([IO.Path]::GetTempPath()) ('mineflux-jdk-test-'+[guid]::NewGuid().ToString('N'))
try{
 New-Item -ItemType Directory -Path (Join-Path $tmp 'bin') -Force|Out-Null
 [IO.File]::WriteAllLines((Join-Path $tmp 'release'),[string[]]@('JAVA_VERSION="21.0.1"','OS_ARCH="amd64"'))
 foreach($exe in @('java.exe','javaw.exe','javac.exe')){[IO.File]::WriteAllText((Join-Path $tmp ('bin\'+$exe)),'')}
 if((Resolve-Java21 (Join-Path $tmp 'bin')) -ne $tmp){throw 'JDK bin normalization failed'}
 if((Resolve-Java21 (Join-Path $tmp 'bin\java.exe')) -ne $tmp){throw 'JDK executable normalization failed'}
}finally{Remove-Item -LiteralPath $tmp -Recurse -Force}
$asset=[pscustomobject]@{name='mesa3d-25.3.3-release-msvc.7z';browser_download_url='https://github.com/pal1000/mesa-dist-win/releases/download/25.3.3/mesa3d-25.3.3-release-msvc.7z';digest=('sha256:'+('a'*64));size=100}
$release=[pscustomobject]@{tag_name='25.3.3';draft=$false;prerelease=$false;assets=@($asset)}
if((Get-MesaAsset $release '25.3.3').name -ne $asset.name){throw 'Mesa asset selection failed'}
foreach($invalid in @('','sha256:bad')){
 $asset.digest=$invalid;$rejected=$false
 try{Get-MesaAsset $release '25.3.3'|Out-Null}catch{$rejected=$true}
 if(-not $rejected){throw 'Invalid Mesa digest accepted'}
}
if(-not(Test-GlCore ([pscustomobject]@{version='4.5 Mesa';core=$true}))){throw 'Valid GL rejected'}
if(Test-GlCore ([pscustomobject]@{version='1.1';core=$false})){throw 'Invalid GL accepted'}
$tmp=Join-Path ([IO.Path]::GetTempPath()) ('mineflux-archive-test-'+[guid]::NewGuid().ToString('N'))
try{
 New-Item -ItemType Directory -Path $tmp|Out-Null
 $archive=Join-Path $tmp 'test.7z'
 [IO.File]::WriteAllText($archive,'test archive')
 $meta=[pscustomobject]@{size=(Get-Item $archive).Length;digest=('sha256:'+(Get-FileHash $archive -Algorithm SHA256).Hash)}
 if(-not(Test-MesaArchive $archive $meta)){throw 'Valid archive rejected'}
 [IO.File]::WriteAllText($archive,'modified archive')
 if(Test-MesaArchive $archive $meta){throw 'Modified archive accepted'}
}finally{Remove-Item -LiteralPath $tmp -Recurse -Force}
# Verify automatic fallback decisions without invoking graphics hardware or downloads.
$state=@{mesaJava=$null}
$script:fakeGl=[pscustomobject]@{version='4.5';core=$true;renderer='GPU'}
$script:fallbackCalls=0
function Log($message){}
function Get-Hardware([string]$MesaDir=''){[pscustomobject]@{gl=$script:fakeGl}}
function Enable-AutoMesa([string]$jdk=''){$script:fallbackCalls++;[pscustomobject]@{gl=[pscustomobject]@{version='4.5';core=$true;renderer='llvmpipe'}}}
if((Get-LaunchHardware $true).gl.renderer -ne 'GPU' -or $script:fallbackCalls -ne 0){throw 'Native GPU should not download Mesa'}
$script:fakeGl=[pscustomobject]@{version='1.1';core=$false;renderer='GDI Generic'}
if((Get-LaunchHardware $true).gl.renderer -ne 'llvmpipe' -or $script:fallbackCalls -ne 1){throw 'Automatic fallback failed'}
$rejected=$false
try{Get-LaunchHardware $false|Out-Null}catch{$rejected=$true}
if(-not $rejected -or $script:fallbackCalls -ne 1){throw 'Disabled fallback was ignored'}
# Exercise the actual pinned portable 7z decoder, using only harmless test fixtures.
$oldData=$Data
$tmp=Join-Path ([IO.Path]::GetTempPath()) ('mineflux-portable-test-'+[guid]::NewGuid().ToString('N'))
try{
 $Data=$tmp
 New-Item -ItemType Directory -Path $tmp|Out-Null
 $fake=Join-Path $tmp 'fake.exe'
 [IO.File]::WriteAllText($fake,'untrusted')
 if(Test-PortableExtractor $fake){throw 'Untrusted portable executable accepted'}
 $seven=Get-PortableExtractor
 if(-not(Test-PortableExtractor $seven)){throw 'Portable extractor integrity failed'}
 if((Get-PortableExtractor) -ne $seven){throw 'Portable extractor cache reuse failed'}
 $fixture=Join-Path $tmp 'fixture'
 New-Item -ItemType Directory -Path (Join-Path $fixture 'x64') -Force|Out-Null
 [IO.File]::WriteAllText((Join-Path $fixture 'x64\opengl32.dll'),'test fixture one')
 [IO.File]::WriteAllText((Join-Path $fixture 'x64\libgallium_wgl.dll'),'test fixture two')
 [IO.File]::WriteAllText((Join-Path $fixture 'ignore.txt'),'not selected')
 $archive=Join-Path $tmp 'test.7z'
 Push-Location $fixture
 try{& $seven a -t7z -m0=LZMA $archive 'x64' 'ignore.txt' | Out-Host;if($LASTEXITCODE -ne 0){throw 'Fixture archive creation failed'}}finally{Pop-Location}
 $extract=Join-Path $tmp 'extract'
 New-Item -ItemType Directory -Path $extract|Out-Null
 Expand-MesaArchive $archive $extract
 if((Read-Text (Join-Path $extract 'x64\opengl32.dll')) -ne 'test fixture one'){throw 'Extracted file differs'}
 if((Read-Text (Join-Path $extract 'x64\libgallium_wgl.dll')) -ne 'test fixture two'){throw 'Extracted file differs'}
 if(Test-Path (Join-Path $extract 'ignore.txt')){throw 'Unselected archive entry extracted'}
}finally{$Data=$oldData;if(Test-Path -LiteralPath $tmp){Remove-Item -LiteralPath $tmp -Recurse -Force}}
# Real Windows junctions, without admin or developer mode.
$oldData=$Data
$tmp=Join-Path ([IO.Path]::GetTempPath()) ('mineflux-jdk-links-'+[guid]::NewGuid().ToString('N'))
try{
 $Data=$tmp
 $jdk=Join-Path $tmp 'jdk'
 $real=Join-Path $jdk 'legal\real'
 New-Item -ItemType Directory -Path $real -Force|Out-Null
 New-Item -ItemType Directory -Path (Join-Path $jdk 'bin') -Force|Out-Null
 [IO.File]::WriteAllLines((Join-Path $jdk 'release'),[string[]]@('JAVA_VERSION="21.0.1"','OS_ARCH="amd64"'))
 foreach($exe in @('java.exe','javaw.exe','javac.exe')){[IO.File]::WriteAllText((Join-Path $jdk ('bin\'+$exe)),'test')}
 [IO.File]::WriteAllText((Join-Path $real 'notice.txt'),'license fixture')
 $link=Join-Path $jdk 'legal\alias'
 New-Item -ItemType Junction -Path $link -Target $real|Out-Null
 $alias=Join-Path $tmp 'jdk-alias'
 New-Item -ItemType Junction -Path $alias -Target $jdk|Out-Null
 # Simulate old Mesa deployment, including an unresolved link in bin.
 $oldGraphics=Join-Path $tmp 'old-mesa'
 New-Item -ItemType Directory -Path $oldGraphics|Out-Null
 $dxil=Join-Path $jdk 'bin\dxil.dll'
 New-Item -ItemType Junction -Path $dxil -Target $oldGraphics|Out-Null
 [IO.Directory]::Delete($oldGraphics)
 [IO.File]::WriteAllText((Join-Path $jdk 'bin\opengl32.dll'),'stale graphics file')
 [IO.File]::WriteAllText((Join-Path $jdk 'bin\javaw.exe.local'),'stale marker')
 if(-not(Test-JdkMesaOverlay $jdk $dxil)){throw 'Mesa overlay not recognized'}
 if(Test-JdkMesaOverlay $jdk (Join-Path $jdk 'legal\dxil.dll')){throw 'Overlay exclusion must be limited to bin'}
 $copy=Join-Path $tmp 'copy'
 Copy-JdkTree $alias $copy
 if((Read-Text (Join-Path $copy 'legal\alias\notice.txt')) -ne 'license fixture'){throw 'Internal JDK junction not copied'}
 foreach($n in @('dxil.dll','opengl32.dll','javaw.exe.local')){
  if(Test-Path -LiteralPath (Join-Path $copy ('bin\'+$n))){throw ('Old Mesa overlay copied: '+$n)}
 }
 if((Read-Text (Join-Path $jdk 'bin\opengl32.dll')) -ne 'stale graphics file'){throw 'Original JDK modified'}
 [IO.Directory]::Delete($dxil)
 $dxil=$null
 if((Get-Item (Join-Path $copy 'legal\alias')).Attributes -band [IO.FileAttributes]::ReparsePoint){throw 'Junction retained in copy'}
 $outside=Join-Path $tmp 'outside'
 New-Item -ItemType Directory -Path $outside|Out-Null
 $external=Join-Path $jdk 'external'
 New-Item -ItemType Junction -Path $external -Target $outside|Out-Null
 $rejected=$false
 try{Copy-JdkTree $jdk (Join-Path $tmp 'bad-copy')}catch{$rejected=$_.Exception.Message -match 'Link externo'}
 if(-not $rejected -or (Test-Path (Join-Path $tmp 'bad-copy'))){throw 'External JDK junction not rejected safely'}
 [IO.Directory]::Delete($external)
 $cycle=Join-Path $jdk 'cycle'
 New-Item -ItemType Junction -Path $cycle -Target $jdk|Out-Null
 $rejected=$false
 try{Copy-JdkTree $jdk (Join-Path $tmp 'cycle-copy')}catch{$rejected=$_.Exception.Message -match 'Ciclo'}
 if(-not $rejected -or (Test-Path (Join-Path $tmp 'cycle-copy'))){throw 'JDK junction cycle not rejected safely'}
}finally{
 $Data=$oldData
 foreach($j in @($dxil,$cycle,$external,$alias,$link)){
  if($j -and (Test-Path -LiteralPath $j)){[IO.Directory]::Delete($j)}
 }
 if(Test-Path -LiteralPath $tmp){Remove-Item -LiteralPath $tmp -Recurse -Force}
}
Write-Host 'Launcher parser, WGL compilation, Mesa extraction, fallback and JDK junction tests passed.'

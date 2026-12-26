"""Overlay official pinned source archive into a NEW disposable test directory, no save input.
CI-only conventional NeoForge dedicated harness; never copy the JAR or world to a player.
"""
import pathlib,zipfile,sys,shutil,hashlib
src,overlay,dest=map(pathlib.Path,sys.argv[1:])
assert not dest.exists() and not dest.is_symlink() and dest.name.startswith("fresh42-runtime")
with zipfile.ZipFile(src) as z:
 names=z.namelist(); roots={s.split('/')[0] for s in names if '/' in s};assert roots=={"Mineflux-V.0-3f246fdcb1a96fd4e6018e81dc4eee595d1faf28"}
 assert all(not pathlib.PurePosixPath(s).is_absolute() and ".." not in pathlib.PurePosixPath(s).parts for s in names)
 dest.mkdir();z.extractall(dest)
p=dest/next(iter(roots))
shutil.copytree(overlay/"src",p/"src",dirs_exist_ok=True)
shutil.copy2(overlay/"tools/Mine42RuntimeSmoke.java",p/"src/main/java/br/com/mineflux/mine/fresh42/")
m=p/"src/main/java/br/com/mineflux/MineFlux.java";s=m.read_text()
needle='br.com.mineflux.guardian.GuardianService.register(NeoForge.EVENT_BUS);';assert s.count(needle)==1 and 'mineflux.visita' not in s
m.write_text(s.replace(needle,needle+'\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.mine.fresh42.Mine42RuntimeSmoke::run);\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.mine.fresh42.Mine42RuntimeSmoke::tick);\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.mine.fresh42.Mine42RuntimeSmoke::stop);'))
with (p/"build.gradle").open('a') as f:f.write('''
neoForge.runs.create("fresh42RuntimeSmoke") {
    server()
    gameDirectory = project.file("fresh42-ci-only")
    programArgument "--nogui"
    jvmArgument "-Xmx1800m"
    jvmArgument "-Dmineflux.fresh42.fixture=true"
}
''')
w=p/"fresh42-ci-only";w.mkdir()
(w/"disposable.guard").write_text("MINEFLUX_FRESH42_CI_ONLY")
# Same ephemeral EULA test-file convention as the upstream authorized scripts.
(w/"eula.txt").write_text("eula=true\n")
(w/"server.properties").write_text("server-ip=127.0.0.1\nserver-port=0\nonline-mode=false\nlevel-name=MineFlux | Mines fresh42 QA\nlevel-type=minecraft:flat\ngenerator-settings={\"layers\":[{\"block\":\"minecraft:bedrock\",\"height\":1},{\"block\":\"minecraft:dirt\",\"height\":2},{\"block\":\"minecraft:grass_block\",\"height\":1}],\"biome\":\"minecraft:plains\"}\ngenerate-structures=false\nview-distance=2\nsimulation-distance=2\nmax-tick-time=-1\n")
print(p)

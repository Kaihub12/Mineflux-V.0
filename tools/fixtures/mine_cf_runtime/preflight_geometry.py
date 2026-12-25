"""Run the actual candidate's deck/half/sweep/route Java helpers against review geometry.
The substitute here is only a conservative voxel collision test; not Minecraft/NeoForge.
JAVA21_CLASSES from the unchanged six-file parent pure proof are required.
"""
import pathlib,sys,subprocess,shutil,tempfile
from pathlib import Path
here=Path(__file__).resolve().parent
src=Path(sys.argv[1]).read_text()
classes=Path(sys.argv[2]).resolve(strict=True)
def cut(start,end):
 assert src.count(start)==1 and src.count(end)==1,(start,end)
 return src[src.index(start):src.index(end)]
part=cut('    private static AABB body(','    // Direct native-state shapes,')+cut('    // Pure guard controls:','    private static List<MinePilotLayout.Foot> usefulFeet(')+cut('    private static Set<BlockPos> halfMask(','    private static void verifyHistoricPitProbe(')+cut('    private static void verifyPassingBays(','    /** Compare every declared static cell')+cut('    private static void verifyRoutes(','    private static void fail(')
stub=(here/'VoxelHarness.template').read_text()
assert stub.count('/* EXTRACTED */')==1
with tempfile.TemporaryDirectory(prefix='cf-voxel-proof-') as t:
 f=Path(t)/'VoxelHarness.java';f.write_text(stub.replace('/* EXTRACTED */',part))
 javac=[shutil.which('javac')] if shutil.which('javac') else ['java','-m','jdk.compiler/com.sun.tools.javac.Main']
 subprocess.run([*javac,'-cp',str(classes),'-d',t,str(f)],check=True)
 subprocess.run(['java','-Xmx640m','-cp',t+':'+str(classes),'VoxelHarness'],check=True)

#!/usr/bin/env python3
"""Install QA hooks into a NEW disposable server copy only. Never the production checkout."""
from pathlib import Path
import sys
p=Path(sys.argv[1]).resolve()
world=p/'snap-wave-world'
if p.name!='project' or not p.parent.name.startswith('snap-wave-') or not world.is_dir() or (world/'PASSED').exists():
    raise SystemExit('refuse non-disposable test copy')
package=p/'src/main/java/br/com/mineflux'
def once(file,old,new):
    text=file.read_text()
    if text.count(old)!=1:raise SystemExit(f'QA hook mismatch: {file.name}')
    file.write_text(text.replace(old,new))
old='        MineEvents.register(NeoForge.EVENT_BUS);'
once(package/'MineFlux.java',old,old+'''
        NeoForge.EVENT_BUS.addListener(br.com.mineflux.mine.SnapWaveSmoke::observeCollection);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,br.com.mineflux.mine.SnapWaveSmoke::veto);
        NeoForge.EVENT_BUS.addListener(br.com.mineflux.mine.SnapWaveSmoke::run);''')
old='''        if(m!=null&&owner!=null&&owner.getUUID().equals(m.key().owner()))
            PacketDistributor.sendToPlayer(owner,new Packet(m));'''
new='''        if(m!=null&&owner!=null&&owner.getUUID().equals(m.key().owner())){
            PacketDistributor.sendToPlayer(owner,new Packet(m));
            br.com.mineflux.mine.SnapWaveSmoke.observePacket(owner,m);
        }'''
once(package/'net/SnapNet.java',old,new)
old='    public record Trace(String round, BlockPos pos, net.minecraft.core.Direction face, int gem, int delay) implements CustomPacketPayload {'
once(package/'net/InfinityNet.java',old,old+'\n        public Trace { br.com.mineflux.mine.SnapWaveSmoke.observeTrace(gem); }')
with (p/'build.gradle').open('a') as f:
    f.write('''\nneoForge.runs.create("snapWaveSmoke") {
        server()
        gameDirectory = project.file("snap-wave-world")
        programArgument "--nogui"
        jvmArgument "-Xmx2G"
    }
''')
print('Prepared THREE disposable QA hook copies; production untouched.')

#!/usr/bin/env python3
"""Apply exact byte substitutions to a disposable QA-only clone, never the checkout."""
from pathlib import Path
if not __debug__: raise RuntimeError("QA refuses Python optimized assertions")
import hashlib,json,sys,shutil
F=Path(__file__).resolve().parent
pins=json.loads((F/'pins.json').read_text())
Q='br.com.mineflux.hub.MaintenanceFence'
JAVA='src/main/java/br/com/mineflux/'
def blob(b):return hashlib.sha1(b'blob '+str(len(b)).encode()+b'\0'+b).hexdigest()
def verify(root):
    for p,h in pins['gitBlobs'].items():
        f=root/p
        assert f.is_file() and not f.is_symlink() and blob(f.read_bytes())==h,'pin mismatch: '+p
def edits(root,dryrun=False):
    verify(root)
    mods={}
    def edit(p, pairs):
        f=root/(JAVA+p); b=f.read_bytes()
        # Source files (notably HubNpc/HubData) intentionally contain mixed LF/CRLF.
        for a,c in pairs:
            a=a.encode();c=c.encode()
            assert b.count(a)==1, 'overlay hook drift '+p+': '+str(a)
            b=b.replace(a,c)
        mods[f]=b
    def insert(sig,line):return (sig,sig+'\n        '+line)
    def fence(sig,scope,hook,ret='return;'):
        return insert(sig,f'if(!{Q}.allow({scope},"{hook}")){ret}')
    edit('MineFlux.java',[insert('br.com.mineflux.trial.TrialService.register(NeoForge.EVENT_BUS);',
        'NeoForge.EVENT_BUS.addListener(br.com.mineflux.hub.MaintenanceSmoke::start);\n        NeoForge.EVENT_BUS.addListener(br.com.mineflux.hub.MaintenanceSmoke::tick);')])
    edit('registry/ServiceBlock.java',[
        ('level.setBlock(pos,state.setValue(ACTIVE,true),Block.UPDATE_CLIENTS);',
        f'if(!{Q}.allow(level,"service.engage"))return;\n        level.setBlock(pos,state.setValue(ACTIVE,true),Block.UPDATE_CLIENTS);'),
        ('if(state.getValue(ACTIVE)) level.setBlock(pos,state.setValue(ACTIVE,false),Block.UPDATE_CLIENTS);',
        f'if(state.getValue(ACTIVE) && {Q}.serviceTick(level,pos)) level.setBlock(pos,state.setValue(ACTIVE,false),Block.UPDATE_CLIENTS);')])
    edit('entity/HubNpc.java',[
        ('super.tick();',f'if(level() instanceof ServerLevel scope && !{Q}.npc(scope,this,"npc.tick"))return;\n        super.tick();'),
        ('discard();',f'if(!{Q}.npc(server,this,"npc.discard"))return;\n                discard();')])
    edit('hub/HiddenNexusData.java',[
        ('private final CompoundTag claims=new CompoundTag();','private final CompoundTag claims=new CompoundTag();\n    private ServerLevel fixtureOwner;'),
        ('return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(HiddenNexusData::new,HiddenNexusData::load),"mineflux_hidden_nexus");',
        'var found=level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(HiddenNexusData::new,HiddenNexusData::load),"mineflux_hidden_nexus");\n        if(found.fixtureOwner!=null&&found.fixtureOwner!=level)throw new IllegalStateException("fixture wrong claim scope");\n        found.fixtureOwner=level; return found;'),
        ('claims.putInt(key,mask|bit);setDirty();return true;',
        f'if(!{Q}.allow(fixtureOwner,"claim.commit"))return false;\n        claims.putInt(key,mask|bit);setDirty();return true;')])
    edit('hub/HubEvents.java',[
        ('if(e.getLevel() instanceof ServerLevel level&&level.dimension()==HubManager.HUB&&HubManager.managed(e.getEntity())&&HubManager.isCurrentHub(level)&&!HubManager.validManaged(level,e.getEntity()))e.setCanceled(true);',
        f'if(e.getLevel() instanceof ServerLevel level&&level.dimension()==HubManager.HUB&&{Q}.allow(level,"entity.join.cleanup")&&HubManager.managed(e.getEntity())&&HubManager.isCurrentHub(level)&&!HubManager.validManaged(level,e.getEntity()))e.setCanceled(true);'),
        ('private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {\n        if (!(event.getEntity() instanceof ServerPlayer player)) return;',
        f'private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {{\n        if (!(event.getEntity() instanceof ServerPlayer player)) return;\n        if(!{Q}.allow(player.serverLevel(),"hub.login"))return;'),
        ('if (event.getLevel().dimension() != HubManager.HUB) return;',
        f'if (event.getLevel().dimension() != HubManager.HUB) return;\n        if(event.getLevel() instanceof ServerLevel scope && !{Q}.allow(scope,"hub.blockUse")){{event.setCanceled(true);return;}}'),
        ('if (e.getTarget() instanceof net.minecraft.world.entity.decoration.ItemFrame frame',
        f'if(e.getLevel() instanceof ServerLevel scope && scope.dimension()==HubManager.HUB && !{Q}.allow(scope,"hub.frameUse")){{e.setCanceled(true);return;}}\n            if (e.getTarget() instanceof net.minecraft.world.entity.decoration.ItemFrame frame'),
        ('private static void onTick(PlayerTickEvent.Post event) {\n        if (!(event.getEntity() instanceof ServerPlayer player)) return;',
        f'private static void onTick(PlayerTickEvent.Post event) {{\n        if (!(event.getEntity() instanceof ServerPlayer player)) return;\n        if(!{Q}.allow(player.serverLevel(),"hub.playerTick"))return;')])
    edit('hub/HubManager.java',[
        fence('public static ServerLevel ensureBuilt(MinecraftServer server) {','server.getLevel(HUB)','hub.build','return null;'),
        fence('static void reconcile(ServerPlayer player){','player.serverLevel()','hub.reconcile'),
        fence('public static void place(ServerLevel level, Consumer<HubLayout.Sink> layout) {','level','hub.place','throw new IllegalStateException("maintenance gate");'),
        ('level.setBlock(pos,state,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);writes++;',
        f'if(!{Q}.allow(level,"hub.place.write"))throw new IllegalStateException("maintenance final block write");\n            level.setBlock(pos,state,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);writes++;'),
        ('level.setBlock(pos,shaped,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);writes++;',
        f'if(!{Q}.allow(level,"hub.place.shape"))throw new IllegalStateException("maintenance final shape write");\n                level.setBlock(pos,shaped,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);writes++;'),
        ('return isCurrentHub(player.serverLevel());',
        f'return {Q}.allow(player.serverLevel(),"hub.inHub")&&isCurrentHub(player.serverLevel());'),
        fence('private static void travelTo(ServerPlayer player,HubLayout.Point p) {','player.serverLevel()','hub.travel')])
    if dryrun:
        print('PASS '+str(len(mods))+' exact source transformations in memory; no runtime claim')
        return
    for f in mods:
        assert not f.is_symlink() and f.resolve().is_relative_to(root), 'unsafe overlay target'
    for n in ('MaintenanceFence.java','MaintenanceSmoke.java'):
        assert not (root/JAVA/'hub'/n).exists()
    for f,b in mods.items():f.write_bytes(b)
    for n in ('MaintenanceFence.java','MaintenanceSmoke.java'):
        shutil.copyfile(F/n,root/JAVA/'hub'/n)
    with (root/'build.gradle').open('a') as f:
        f.write('''\nneoForge.runs.create("nexus42MaintenanceSmoke") {
    server()
    gameDirectory = project.file(System.getenv("MINEFLUX_NEXUS42_MAINT_WORLD"))
    programArgument "--nogui"
    jvmArgument "-Xmx3G"
}\n''')
    print('NEXUS42_MAINT_OVERLAY_PREPARED')
if __name__=='__main__':
    root=Path(sys.argv[1]).resolve(strict=True)
    if sys.argv[2:]==['--verify-only']:
        edits(root,True)
    else:
        assert len(sys.argv)==2 and root.name=='candidate' and root.parent.name.startswith('nexus42-maint-')
        g=root/'maint-overlay.guard'
        assert g.is_file() and not g.is_symlink() and g.read_bytes()==b'NEXUS42-MAINT-QA\n'
        w=root.parent/'nexus42-maint-world'
        assert w.is_dir() and not w.is_symlink() and (w/'maint.guard').is_file()
        edits(root)

package br.com.mineflux.hub;

import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.NexusMaintenance;
import br.com.mineflux.core.ProgressionNpcRepair;
import br.com.mineflux.entity.HubNpc;
import br.com.mineflux.registry.ModContent;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Dedicated three-process fixture for persistence of the progression NPC; launch only with the disposable guard. */
final class ProgressionNpcRepairSmoke {
    private static final String PHASE=System.getenv("MINEFLUX_NPC_REPAIR_PHASE");
    private static final Path GUARD=Path.of("mineflux-npc-repair-test.guard");
    private static final BlockPos OLD=new BlockPos(61,65,-63), TARGET=new BlockPos(65,65,-61);
    private static final BlockPos MARKER=new BlockPos(64,64,-61);
    private static final NexusMaintenance.Anchor ANCHOR=NexusMaintenance.ANCHORS.stream()
            .filter(a->a.kind()==NexusMaintenance.Kind.NPC && a.index()==HubLayout.Role.PROGRESSION.ordinal()).findFirst().orElseThrow();
    private static boolean started;
    private static int waitTicks;
    static void register(IEventBus bus){
        bus.addListener(ProgressionNpcRepairSmoke::started);
        bus.addListener(ProgressionNpcRepairSmoke::tick);
    }
    private static void check(boolean condition,String msg){
        if(!condition)throw new IllegalStateException("NPC fixture: "+msg);
    }
    private static void started(ServerStartedEvent event){
        try {
            check(event.getServer().isDedicatedServer() && Path.of(".").toRealPath().getFileName().toString().equals("npc-repair-smoke")
                    && Files.isRegularFile(GUARD,LinkOption.NOFOLLOW_LINKS)
                    && Files.readString(GUARD).equals("MINEFLUX_NPC_REPAIR_DISPOSABLE"),"disposable guard");
            check("seed".equals(PHASE)||"verify".equals(PHASE)||"reopen".equals(PHASE),"invalid phase");
            check(!Files.exists(Path.of("npc-"+PHASE+".ok")),"phase already complete");
            if(!"seed".equals(PHASE))check(Files.exists(Path.of("npc-seed.ok")),"seed missing");
            if("reopen".equals(PHASE))check(Files.exists(Path.of("npc-verify.ok")),"verify missing");
            var level=event.getServer().getLevel(HubManager.HUB);
            check(level!=null,"HUB missing");
            // Only fixture chunks. Real reconciliation must not force chunks itself.
            level.setChunkForced(OLD.getX()>>4,OLD.getZ()>>4,true);
            level.setChunkForced(TARGET.getX()>>4,TARGET.getZ()>>4,true);
            started=true;
        }catch(Exception e){throw new IllegalStateException("NPC fixture initialization",e);}
    }
    private static boolean ready(ServerLevel l,BlockPos p){
        return l.hasChunkAt(p) && l.isPositionEntityTicking(p)
                && l.areEntitiesLoaded(ChunkPos.asLong(p.getX()>>4,p.getZ()>>4));
    }
    private static void repair(ServerLevel l,int generation) throws ReflectiveOperationException{
        // Invoke the integrated implementation, not the portable decision model. Avoid other fixture services.
        var method=HubManager.class.getDeclaredMethod("reconcileProgressionNpc",ServerLevel.class,NexusMaintenance.Anchor.class,int.class);
        method.setAccessible(true);
        method.invoke(null,l,ANCHOR,generation);
    }
    private static void onlyNpc(ServerLevel l,HubNpc expected,UUID uuid,BlockPos at){
        int n=0;
        for(var e:l.getAllEntities())if(e instanceof HubNpc npc && npc.role()==HubLayout.Role.PROGRESSION){
            n++;
            check(e==expected && e.getUUID().equals(uuid),"unexpected second NPC");
        }
        check(n==1 && l.getEntity(uuid)==expected && !expected.isRemoved(),"exactly one NPC with stable UUID");
        check(ProgressionNpcRepair.atAnchor(new HubLayout.Point(at.getX(),at.getY(),at.getZ(),0),
                expected.getX(),expected.getY(),expected.getZ()),"NPC at wrong position: "+expected.position());
    }
    private static void tick(ServerTickEvent.Post event){
        if(!started)return;
        var server=event.getServer();var l=server.getLevel(HubManager.HUB);
        check(l!=null,"HUB vanished");
        if(!ready(l,OLD)||!ready(l,TARGET)){
            check(++waitTicks<1200,"fixture chunks/entities did not finish loading");return;
        }
        started=false;
        try {
            var data=HubData.get(l);
            if("seed".equals(PHASE)){
                check(data.generation()==0 && data.version()==0,"seed is not a blank world");
                l.setBlock(OLD.below(),Blocks.STONE.defaultBlockState(),3);
                l.setBlock(TARGET.below(),Blocks.STONE.defaultBlockState(),3);
                l.setBlock(MARKER,Blocks.DIAMOND_BLOCK.defaultBlockState(),3);
                l.setBlock(TARGET,Blocks.EMERALD_BLOCK.defaultBlockState(),3);
                data.markBuilt(HubLayout.VERSION);
                var npc=ModContent.HUB_NPC.get().create(l);check(npc!=null,"create fixture NPC");
                npc.configure(HubLayout.Role.PROGRESSION,data.generation());
                npc.addTag(ANCHOR.tag());npc.setUUID(ANCHOR.uuid(data.generation()));
                npc.moveTo(OLD.getX()+.5,OLD.getY(),OLD.getZ()+.5,0,0);
                check(l.addFreshEntity(npc),"add fixture NPC");
                onlyNpc(l,npc,npc.getUUID(),OLD);
            }else{
                check(data.version()==HubLayout.VERSION && data.generation()==1,"fixture metadata changed");
                UUID uuid=ANCHOR.uuid(data.generation());
                var found=l.getEntity(uuid);
                check(found instanceof HubNpc,"persisted NPC missing");
                var npc=(HubNpc)found;
                check(npc.belongsToGeneration(data.generation()),"NPC generation mismatch");
                if("verify".equals(PHASE)){
                    onlyNpc(l,npc,uuid,OLD);
                    check(l.getBlockState(TARGET).is(Blocks.EMERALD_BLOCK),"fixture block missing");
                    repair(l,data.generation());
                    onlyNpc(l,npc,uuid,OLD);
                    check(l.getBlockState(TARGET).is(Blocks.EMERALD_BLOCK),"repair erased obstruction");
                    // Simulate an administrator clearing the fixture obstacle and another entity occupying it.
                    l.setBlock(TARGET,Blocks.AIR.defaultBlockState(),3);
                    var occupant=new ArmorStand(l,TARGET.getX()+.5,TARGET.getY(),TARGET.getZ()+.5);
                    check(l.addFreshEntity(occupant),"fixture occupant not added");
                    repair(l,data.generation());
                    onlyNpc(l,npc,uuid,OLD);
                    check(!occupant.isRemoved(),"repair removed an unmanaged occupant");
                    occupant.discard(); // fixture teardown only
                    repair(l,data.generation());
                    onlyNpc(l,npc,uuid,TARGET);
                    repair(l,data.generation());
                    onlyNpc(l,npc,uuid,TARGET);
                }else{
                    onlyNpc(l,npc,uuid,TARGET);
                    repair(l,data.generation());
                    onlyNpc(l,npc,uuid,TARGET);
                }
                check(l.getBlockState(MARKER).is(Blocks.DIAMOND_BLOCK),"unrelated block modified");
                check(data.version()==HubLayout.VERSION && data.generation()==1,"reconciliation changed metadata");
            }
            check(server.saveEverything(false,true,true),"save failed");
            Files.writeString(Path.of("npc-"+PHASE+".ok"),"NPC_REPAIR_OK "+PHASE+"\n");
            System.getLogger("MineFlux").log(System.Logger.Level.INFO,"NPC_REPAIR_OK "+PHASE);
            server.halt(false);
        }catch(Exception e){throw new IllegalStateException("NPC fixture "+PHASE,e);}
    }
    private ProgressionNpcRepairSmoke(){}
}

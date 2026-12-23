package br.com.mineflux.hub;

import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.NexusSnapshots;
import br.com.mineflux.entity.HubNpc;
import br.com.mineflux.registry.ModContent;
import java.nio.file.*;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/** Opt-in server fixture only: use tools/test_hub_recovery.sh. No normal call path. */
final class HubRecoverySmoke {
    private static final BlockPos BLOCK=new BlockPos(0,64,0), CHEST=BLOCK.east();
    private static final UUID DISPLAY=UUID.fromString("a0400712-c9f2-45a7-a1ba-bb135dd21b07");
    private static final UUID NPC=UUID.fromString("0bd0b637-814d-4284-b849-340009e5c1ef");
    private static void check(boolean b,String msg){if(!b)throw new IllegalStateException("MineFlux recovery fixture: "+msg);}
    static void run(ServerStartedEvent event) {
        var s=event.getServer();
        try {
            String c=System.getenv("MINEFLUX_HUB_RECOVERY_CASE"),ph=System.getenv("MINEFLUX_HUB_RECOVERY_PHASE");
            check(s.isDedicatedServer() && Files.readString(Path.of("mineflux-recovery-test.guard")).equals("MINEFLUX_DISPOSABLE_"+c),"guard");
            var l=s.getLevel(HubManager.HUB);var data=HubData.get(l);int version=switch(c){case "fresh","unknown"->0;case "legacy"->28;case "malformed"->HubLayout.VERSION;case "known"->29;default->throw new IllegalStateException("case");};
            boolean held=c.equals("legacy")||c.equals("unknown")||c.equals("malformed");
            if("seed".equals(ph)){
                check(data.version()==0&&data.generation()==0,"not blank");
                if("known".equals(c))HubManager.place(l,sink->NexusSnapshots.baseline(29,sink));
                if(!"fresh".equals(c)){
                    l.setBlock(BLOCK,Blocks.EMERALD_BLOCK.defaultBlockState(),3);
                    l.setBlock(CHEST,Blocks.CHEST.defaultBlockState(),3);
                    ((net.minecraft.world.Container)l.getBlockEntity(CHEST)).setItem(0,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND,7));
                    if(c.equals("legacy")||c.equals("known"))data.markBuilt(version);
                    if(held){
                        var d=new Display.ItemDisplay(EntityType.ITEM_DISPLAY,l);
                        d.setPos(.5,66,.5);d.setUUID(DISPLAY);d.addTag("mineflux_nexus_arcana_display");
                        check(l.addFreshEntity(d),"must not discard old projection while seeding");
                        HubNpc npc=ModContent.HUB_NPC.get().create(l);
                        check(npc!=null,"npc");
                        npc.configure(HubLayout.Role.CURATOR,987);npc.setNoGravity(true);npc.moveTo(2.5,65,.5,0,0);npc.setUUID(NPC);
                        check(l.addFreshEntity(npc),"must not discard old NPC");
                        for(int i=0;i<81;i++){npc.tickCount=i;npc.tick();}
                        check(!npc.isRemoved(),"legacy NPC self-discarded");
                    }
                }
            } else if("verify".equals(ph)||"reopen".equals(ph)){
                if(!"fresh".equals(c)){
                    check(l.getBlockState(BLOCK).is(Blocks.EMERALD_BLOCK),"marker before");
                    check(l.getBlockEntity(CHEST) instanceof net.minecraft.world.Container container && container.getItem(0).getCount()==7,"chest before");
                }
                if(held){
                    check(data.version()==version,"original version");
                    int gen=data.generation();check(HubManager.ensureBuilt(s)==null && HubManager.ensureBuilt(s)==null,"must refuse, repeatably");
                    check(data.version()==version&&data.generation()==gen,"no change to metadata");
                    check(l.getBlockState(BLOCK).is(Blocks.EMERALD_BLOCK),"marker overwritten");
                    check(l.getBlockEntity(CHEST) instanceof net.minecraft.world.Container container && container.getItem(0).getCount()==7,"chest after");
                    // Disk reload of entity UUIDs is verified independently by the shell after server shutdown.
                } else {
                    check(HubManager.ensureBuilt(s)==l && HubRecovery.current(l),"expected existing/new layout to open");
                    int gen=data.generation();check(HubManager.ensureBuilt(s)==l && data.generation()==gen,"built twice");
                    if("fresh".equals(c))check(!l.getBlockState(BLOCK).isAir(),"new layout empty");
                    else check(l.getBlockState(BLOCK).is(Blocks.EMERALD_BLOCK),"known snapshot destroyed player marker");
                }
            } else throw new IllegalStateException("phase");
            check(s.saveEverything(false,true,true),"save");
            // This case models a valid data-file container that lost its generation. Use Minecraft's own NBT write only on this fixture.
            if("malformed".equals(c)&&"seed".equals(ph)){
                var root = new CompoundTag();var body=new CompoundTag();body.putInt("version",HubLayout.VERSION);root.put("data",body);
                var dir=net.minecraft.world.level.dimension.DimensionType.getStorageFolder(HubManager.HUB,s.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)).resolve("data");
                Files.createDirectories(dir);net.minecraft.nbt.NbtIo.writeCompressed(root,dir.resolve("mineflux_hub.dat"));
            }
            String msg="HUB_RECOVERY_OK case="+c+" phase="+ph+" held="+held+" version="+data.version()+" generation="+data.generation();
            Files.writeString(Path.of("recovery-"+ph+".ok"),msg);System.out.println(msg);s.halt(false);
        } catch(Exception e){throw new IllegalStateException("Recovery smoke failed",e);}
    }
    private HubRecoverySmoke(){}
}

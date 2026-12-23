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
    // One position differs unambiguously between both acceptable layouts: gallery deck vs historic open air.
    private static final BlockPos GALLERY = new BlockPos(35,64,-8);
    private static final BlockPos OPENING = new BlockPos(29,65,-9);
    private static final BlockPos CUSTOM = new BlockPos(36,63,-9); // v40 air; v41 normally prescribes a beam here
    private static final UUID DISPLAY=UUID.fromString("a0400712-c9f2-45a7-a1ba-bb135dd21b07");
    private static final UUID NPC=UUID.fromString("0bd0b637-814d-4284-b849-340009e5c1ef");
    private static void check(boolean b,String msg){if(!b)throw new IllegalStateException("MineFlux recovery fixture: "+msg);}
    private static void checkMarkers(net.minecraft.server.level.ServerLevel level,String phase){
        check(level.getBlockState(BLOCK).is(Blocks.EMERALD_BLOCK),"marker "+phase);
        check(level.getBlockState(CHEST).is(Blocks.CHEST),"chest block "+phase);
        check(level.getBlockEntity(CHEST) instanceof net.minecraft.world.Container container
                && container.getItem(0).is(net.minecraft.world.item.Items.DIAMOND)
                && container.getItem(0).getCount()==7,"chest contents "+phase);
    }
    static void run(ServerStartedEvent event) {
        var s=event.getServer();
        try {
            String c=System.getenv("MINEFLUX_HUB_RECOVERY_CASE"),ph=System.getenv("MINEFLUX_HUB_RECOVERY_PHASE");
            check(s.isDedicatedServer() && Files.readString(Path.of("mineflux-recovery-test.guard")).equals("MINEFLUX_DISPOSABLE_"+c),"guard");
            var l=s.getLevel(HubManager.HUB);check(l!=null,"HUB dimension unavailable");
            var data=HubData.get(l);int version=switch(c){case "fresh","unknown","zero"->0;case "legacy"->28;case "malformed"->HubLayout.VERSION;case "known"->29; case "current40"->40;default->throw new IllegalStateException("case");};
            boolean held=c.equals("legacy")||c.equals("unknown")||c.equals("malformed")||c.equals("zero");
            if("seed".equals(ph)){
                check(data.version()==0&&data.generation()==0,"not blank");
                if("known".equals(c))HubManager.place(l,sink->NexusSnapshots.baseline(29,sink));
                if("current40".equals(c)){
                    HubManager.place(l,HubLayout::build);
                    check(l.getBlockState(GALLERY).isAir(),"v40 unexpectedly contains the optional gallery");
                    check(!l.getBlockState(OPENING).isAir(),"v40 missing historic rail");
                    l.setBlock(CUSTOM,Blocks.LAPIS_BLOCK.defaultBlockState(),3);
                }
                if(!"fresh".equals(c)){
                    l.setBlock(BLOCK,Blocks.EMERALD_BLOCK.defaultBlockState(),3);
                    l.setBlock(CHEST,Blocks.CHEST.defaultBlockState(),3);
                    var chest=(net.minecraft.world.Container)l.getBlockEntity(CHEST);
                    chest.setItem(0,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND,7));
                    chest.setChanged();
                    checkMarkers(l,"after seeding");
                    if(c.equals("legacy")||c.equals("known")||c.equals("current40"))data.markBuilt(version);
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
                        // A missing-metadata HUB must also be held while its contents are still live,
                        // before this explicit save. Chunk storage may already have been opened.
                        if("unknown".equals(c)){
                            check(HubManager.ensureBuilt(s)==null,"live populated HUB was treated as virgin");
                            checkMarkers(l,"after live hold");
                            check(!npc.isRemoved()&&!d.isRemoved(),"live hold removed managed entities");
                        }
                    }
                }
            } else if("verify".equals(ph)||"reopen".equals(ph)){
                if(!"fresh".equals(c))checkMarkers(l,"before "+ph);
                if(held){
                    int gen=c.equals("legacy")?1:0;
                    check(data.version()==version&&data.generation()==gen,"original metadata "+ph);
                    check(!HubRecovery.current(l),"held world must not be in current state");
                    check(HubManager.ensureBuilt(s)==null && HubManager.ensureBuilt(s)==null,"must refuse, repeatably");
                    check(data.version()==version&&data.generation()==gen,"no change to metadata");
                    check(!HubRecovery.current(l),"held world became current");
                    checkMarkers(l,"after "+ph);
                    // Disk reload of entity UUIDs is verified independently by the shell after server shutdown.
                } else {
                    boolean fresh=c.equals("fresh");
                    boolean current40="current40".equals(c);
                    final int target=fresh?41:40;
                    int expectedGen=(fresh||current40)?1:2;
                    check(data.version()==("verify".equals(ph)?version:target)
                            &&data.generation()==("verify".equals(ph)?(fresh?0:1):expectedGen),"preexisting metadata "+ph);
                    check(HubManager.ensureBuilt(s)==l && HubRecovery.current(l),"expected existing/new layout to open");
                    check(data.version()==target&&data.generation()==expectedGen,"wrong generation "+ph);
                    check(HubManager.ensureBuilt(s)==l && data.generation()==expectedGen,"built twice");
                    if(fresh){
                        check(l.getBlockState(GALLERY).is(Blocks.STRIPPED_DARK_OAK_WOOD),"fresh v41 must have an actual gallery deck");
                        check(l.getBlockState(OPENING).isAir(),"fresh v41 must have the gallery opening");
                        var mineNames=java.util.List.of("iron","crystal","magma","glacial","radioactive","abyssal","cosmic","flux");
                        for(int idx=0;idx<mineNames.size();idx++){
                            var plaque=new BlockPos(33+2*idx,66,(idx>=4&&idx<=6)?-15:-10);
                            check(l.getBlockEntity(plaque) instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign
                                    && sign.isWaxed()
                                    && sign.getFrontText().getMessage(1,false).getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents ctn
                                    && ctn.getKey().equals("mine.mineflux."+mineNames.get(idx)),"wrong/missing gallery plaque "+idx+"/"+ph);
                        }
                        if("verify".equals(ph))l.setBlock(CUSTOM,Blocks.LAPIS_BLOCK.defaultBlockState(),3);
                        else check(l.getBlockState(CUSTOM).is(Blocks.LAPIS_BLOCK),"v41 re-open disturbed player customization");
                    }
                    else{
                        checkMarkers(l,"after "+ph);
                        check(l.getBlockState(GALLERY).isAir()&&!l.getBlockState(OPENING).isAir(),"existing v40 got fresh-world overlay");
                        if(current40)check(l.getBlockState(CUSTOM).is(Blocks.LAPIS_BLOCK),"v40 player marker at new beam was replaced");
                    }
                }
            } else throw new IllegalStateException("phase");
            check(s.saveEverything(false,true,true),"save");
            // Both cases model readable data files whose metadata is not evidence of a new world.
            // Only this dedicated-world fixture writes these files, never a player's real save.
            if(("malformed".equals(c)||"zero".equals(c))&&"seed".equals(ph)){
                var root = new CompoundTag();var body=new CompoundTag();body.putInt("version",version);
                if("zero".equals(c))body.putInt("generation",0);
                root.put("data",body);
                var dir=net.minecraft.world.level.dimension.DimensionType.getStorageFolder(HubManager.HUB,s.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)).resolve("data");
                Files.createDirectories(dir);net.minecraft.nbt.NbtIo.writeCompressed(root,dir.resolve("mineflux_hub.dat"));
            }
            String msg="HUB_RECOVERY_OK case="+c+" phase="+ph+" held="+held+" version="+data.version()+" generation="+data.generation();
            Files.writeString(Path.of("recovery-"+ph+".ok"),msg);System.out.println(msg);s.halt(false);
        } catch(Exception e){throw new IllegalStateException("Recovery smoke failed",e);}
    }
    private HubRecoverySmoke(){}
}

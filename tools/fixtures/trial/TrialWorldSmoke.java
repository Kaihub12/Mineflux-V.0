package br.com.mineflux.trial.world;

import java.nio.file.*;
import java.util.UUID;
import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Test-only scratch-world restart/reservation checks. Never packaged in the public JAR. */
public final class TrialWorldSmoke {
    private static final BlockPos SENTINEL=new BlockPos(0,100,0), CONFLICT=new BlockPos(15,64,60), CHEST=new BlockPos(15,65,59);
    // Hold the exact witness chunk at entity-ticking strength in this disposable fixture.
    // Block audit synchronously loads chunks, but entity storage is asynchronous.
    private static final ChunkPos DROP_CHUNK=new ChunkPos(30>>4,60>>4);
    private static final TicketType<ChunkPos> DROP_TICKET=TicketType.create("mineflux_trial_drop_fixture",Comparator.comparingLong(ChunkPos::toLong),200);
    private static Run active;
    private static void check(boolean b,String m){if(!b)throw new IllegalStateException("trial fixture "+m);}
    private static String block(ServerLevel l,BlockPos p){return BuiltInRegistries.BLOCK.getKey(l.getBlockState(p).getBlock()).toString();}
    private static void conflict(ServerLevel l){
        l.setBlock(CONFLICT,Blocks.EMERALD_BLOCK.defaultBlockState(),3);
        l.setBlock(CHEST,Blocks.CHEST.defaultBlockState(),3);
        check(l.getBlockEntity(CHEST) instanceof Container,"chest missing");
        var c=(Container)l.getBlockEntity(CHEST); c.setItem(0,new ItemStack(Items.DIAMOND,7)); c.setChanged();
    }
    private static void verifyConflict(ServerLevel l){
        check(l.getBlockState(CONFLICT).is(Blocks.EMERALD_BLOCK),"foreign block overwritten");
        check(l.getBlockState(CHEST).is(Blocks.CHEST)&&l.getBlockEntity(CHEST) instanceof Container c&&
                c.getItem(0).is(Items.DIAMOND)&&c.getItem(0).getCount()==7,"foreign inventory overwritten");
    }
    private static void seedDrop(ServerLevel l)throws Exception{
        // A vanilla item after a voluntary toss, not a trial reward. Do not alter its normal lifetime/pickup.
        // This fixture injects an actual persisted ItemEntity in a disposable world (not a client Q input).
        var drop=new ItemEntity(l,30.5,65.2,60.5,new ItemStack(Items.DIAMOND,3));
        drop.setDeltaMovement(0,0,0);
        check(l.addFreshEntity(drop),"item entity not spawned");
        Files.writeString(Path.of("item-witness"),drop.getUUID().toString());
    }
    private static boolean dropPresent(ServerLevel l)throws Exception{
        UUID id=UUID.fromString(Files.readString(Path.of("item-witness")));
        long matching=0;
        for(var entity:l.getAllEntities()) if(entity.getUUID().equals(id)){
            check(entity instanceof ItemEntity drop&&drop.getItem().is(Items.DIAMOND)&&drop.getItem().getCount()==3,
                    "dropped stack changed");matching++;
        }
        check(matching<=1,"persisted dropped item duplicated");return matching==1;
    }
    private static void writeWitness(ServerLevel l)throws Exception{
        var c=TrialPlan.get().blocks().values().stream().filter(cell->
                l.hasChunkAt(cell.pos())&&l.getBlockState(cell.pos()).equals(cell.state())).findFirst().orElseThrow();
        var p=c.pos();
        Files.writeString(Path.of("partial-witness"),p.getX()+","+p.getY()+","+p.getZ()+","+block(l,p));
    }
    private static void verifyWitness(ServerLevel l)throws Exception{
        var f=Files.readString(Path.of("partial-witness")).split(",",4);
        check(block(l,new BlockPos(Integer.parseInt(f[0]),Integer.parseInt(f[1]),Integer.parseInt(f[2]))).equals(f[3]),"partial witness lost");
    }
    private static final class Run {
        final MinecraftServer server;final ServerLevel level;final String c,phase,wanted;
        int ticks,heldTicks,heldCursor,operations,writes,dropTicks;
        boolean audited,dropSeeded;
        Run(MinecraftServer server,ServerLevel level,String c,String phase,String wanted){
            this.server=server;this.level=level;this.c=c;this.phase=phase;this.wanted=wanted;
        }
        void finish()throws Exception{
            check(server.overworld().getBlockState(SENTINEL).is(Blocks.LAPIS_BLOCK),"overworld touched");
            check(server.saveEverything(false,true,true),"save");
            Files.writeString(Path.of("PASSED-"+phase),"TRIAL_WORLD_QA_OK case="+c+" phase="+phase+" state="+TrialWorld.status(level)+"\n");
            System.out.println("TRIAL_WORLD_QA_OK case="+c+" phase="+phase+" ticks="+ticks+" operations="+operations+" writes="+writes);
            active=null;server.halt(false);
        }
        void tick()throws Exception{
            check(++ticks<=6000,"required "+wanted+" never arrived, "+TrialWorld.status(level));
            int ops=TrialWorld.lastOperations(level),n=TrialWorld.lastWrites(level);
            check(ops>=0&&ops<=128&&n>=0&&n<=32&&n*4<=ops,"construction budget");
            operations+=ops;writes+=n;String state=TrialWorld.status(level);
            if(state.startsWith("WAITING_"))check(ops==0&&n==0&&!TrialWorld.isReady(level),"wrote/exposed before durable marker");
            if(wanted.equals("PARTIAL")){
                check(!TrialWorld.isReady(level)&&!state.equals("HELD"),"premature ready/held");
                if(state.equals("BUILDING")&&TrialWorld.cursor(level)>0){
                    writeWitness(level);
                    if(c.equals("partialconflict")){conflict(level);verifyConflict(level);}
                    finish();
                }
            }else if(wanted.equals("READY")){
                check(!state.equals("HELD"),"valid reservation held");
                if(TrialWorld.isReady(level)){
                    check(state.equals("READY"),"ready/status mismatch");
                    var dir=DimensionType.getStorageFolder(TrialWorld.DIMENSION,server.getWorldPath(LevelResource.ROOT));
                    var t=NbtIo.readCompressed(dir.resolve("data/mineflux_trial.dat"),NbtAccounter.create(65536)).getCompound("data");
                    check(t.getString("state").equals("COMPLETE")&&t.getInt("cursor")==6856&&
                        t.getString("digest").equals(TrialWorldAudit.DIGEST),"READY before durable COMPLETE");
                    check(Files.readString(dir.resolve("data/mineflux_trial.owner")).equals("mineflux-trial-reservation-1\n"+TrialWorldAudit.DIGEST+"\n"),"owner marker");
                    if(!audited){TrialWorldAudit.verify(level);verifyWitness(level);audited=true;}
                    if(phase.equals("verify")&&c.equals("resume")||phase.equals("reopen")){
                        // Keep this ticket until save/halt. Do not create a replacement witness after reopen.
                        level.getChunkSource().addRegionTicket(DROP_TICKET,DROP_CHUNK,2,DROP_CHUNK);
                        ++dropTicks;
                        if(phase.equals("verify")&&!dropSeeded){
                            // Allow the chunk and its entity section to become ticking before injecting a real item.
                            if(dropTicks<40)return;
                            seedDrop(level);dropSeeded=true;dropTicks=0;return;
                        }
                        if(dropTicks<20)return;
                        if(!dropPresent(level)){
                            check(dropTicks<160,"persisted dropped item missing after bounded entity-load wait");
                            return;
                        }
                        if(phase.equals("reopen")){
                            check(writes==0,"COMPLETE reopening modified geometry");
                            conflict(level);verifyConflict(level);
                        }
                    }
                    finish();
                }
            }else if(state.equals("HELD")){
                if(heldTicks++==0)heldCursor=TrialWorld.cursor(level);
                else check(n==0&&ops==0&&TrialWorld.cursor(level)==heldCursor&&!TrialWorld.isReady(level),"HELD wrote/entered");
                if(heldTicks>=11){
                    check(writes==0,"foreign/changed world received block writes");
                    if(c.equals("orphan"))verifyWitness(level);else verifyConflict(level);
                    finish();
                }
            }else check(!TrialWorld.isReady(level),"foreign map exposed");
        }
    }
    public static void run(ServerStartedEvent e){
        try{
            var server=e.getServer();String c=System.getenv("MINEFLUX_TRIAL_WORLD_CASE"),ph=System.getenv("MINEFLUX_TRIAL_WORLD_PHASE");
            check(server.isDedicatedServer()&&Path.of(".").toRealPath().getFileName().toString().equals("trial-world")&&
                    Files.readString(Path.of("disposable.guard")).equals("MINEFLUX_TRIAL_DISPOSABLE_"+c)&&
                    !Files.exists(Path.of("PASSED-"+ph)),"disposable dedicated world guard");
            var l=server.getLevel(TrialWorld.DIMENSION);check(l!=null,"dimension missing");
            if(ph.equals("seed")){
                server.overworld().setBlock(SENTINEL,Blocks.LAPIS_BLOCK.defaultBlockState(),3);
                if(c.equals("conflict")){
                    conflict(l);verifyConflict(l);new Run(server,l,c,ph,"NONE").finish();return;
                }
                check(TrialWorld.ensureScheduled(server),"fresh scheduling");
                active=new Run(server,l,c,ph,"PARTIAL");
            }else {
                check(server.overworld().getBlockState(SENTINEL).is(Blocks.LAPIS_BLOCK),"earlier overworld changed");
                TrialWorld.ensureScheduled(server);check(!TrialWorld.isReady(l),"ready without revalidating");
                active=new Run(server,l,c,ph,c.equals("resume")&&!ph.equals("changed")?"READY":"HELD");
            }
        }catch(Exception|AssertionError x){throw new IllegalStateException("trial smoke initialization",x);}
    }
    public static void tick(ServerTickEvent.Post e){
        if(active!=null&&active.server==e.getServer()){
            try{active.tick();}
            catch(Exception|AssertionError x){throw new IllegalStateException("trial smoke validation",x);}
        }
    }
    private TrialWorldSmoke(){}
}

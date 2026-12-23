package br.com.mineflux.sanctuary;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import br.com.mineflux.hub.HubManager;

/** Independent dedicated-world gate. Temporary copy only, not compiled in the real JAR.
 * Exercises the actual server level, SavedData, world placement and restart.
 * Observe real Post ticks; the production listener advances chunk loads. No TPS claim.
 */
public final class SanctuaryRuntimeSmoke {
    static final BlockPos ALTAR=new BlockPos(0,67,0);
    static final BlockPos CHEST=new BlockPos(0,65,48);
    static final BlockPos LEGACY=new BlockPos(190,100,190);
    static final String RESOURCE="/data/mineflux/sanctuary/voxels.tsv";
    record Expected(BlockPos pos,String name,Map<String,String> properties) {}
    static void check(boolean yes,String msg){if(!yes)throw new IllegalStateException("Sanctuary fixture: "+msg);}
    static List<Expected> loadPlan()throws Exception{
        var stream=SanctuaryRuntimeSmoke.class.getResourceAsStream(RESOURCE);
        check(stream!=null,"embedded voxel plan");
        var raw=new ArrayList<String[]>();
        try(var in=new BufferedReader(new InputStreamReader(stream,StandardCharsets.UTF_8))){
            for(String line;(line=in.readLine())!=null;){
                if(line.isBlank()||line.startsWith("#"))continue;
                String[] p=line.split("\\t",4);if(p.length!=4)continue;
                try{Integer.parseInt(p[0]);Integer.parseInt(p[1]);Integer.parseInt(p[2]);raw.add(p);}
                catch(NumberFormatException ignored){}
            }
        }
        check(raw.size()==21218,"approved R2 position count "+raw.size());
        int minY=raw.stream().mapToInt(p->Integer.parseInt(p[1])).min().orElseThrow();
        int dy=minY<10?64:0;
        var out=new ArrayList<Expected>();var seen=new HashSet<BlockPos>();
        for(String[] p:raw){
            var position=new BlockPos(Integer.parseInt(p[0]),Integer.parseInt(p[1])+dy,Integer.parseInt(p[2]));
            String state=p[3],name=state.split("\\[",2)[0];if(!name.contains(":"))name="minecraft:"+name;
            var properties=new HashMap<String,String>();
            if(state.contains("[")){
                String body=state.substring(state.indexOf('[')+1,state.lastIndexOf(']'));
                for(String s:body.split(",")){String[] pair=s.split("=",2);properties.put(pair[0],pair[1]);}
            }
            if(name.endsWith("_slab")){properties.putIfAbsent("type","bottom");properties.putIfAbsent("waterlogged","false");}
            if(name.endsWith("_leaves")){properties.putIfAbsent("persistent","true");properties.putIfAbsent("waterlogged","false");}
            check(seen.add(position),"duplicate plan voxel "+position);
            out.add(new Expected(position,name,Map.copyOf(properties)));
        }
        check(out.stream().anyMatch(x->x.pos().equals(ALTAR)&&x.name().equals("minecraft:ochre_froglight")),"known altar at map's intended Y offset");
        var arenaPedestal=new BlockPos(9,65,-53);
        check(seen.add(arenaPedestal),"runtime pedestal must be sole additive overlay");
        out.add(new Expected(arenaPedestal,"minecraft:polished_deepslate",Map.of()));
        check(out.size()==21219,"approved geometry plus one explicit lowered arena pedestal");
        return List.copyOf(out);
    }
    static String kind(ServerLevel l,BlockPos p){return BuiltInRegistries.BLOCK.getKey(l.getBlockState(p).getBlock()).toString();}
    static void verifyActual(ServerLevel l,List<Expected> plan)throws Exception{
        int ok=0;
        for(var e:plan){
            var st=l.getBlockState(e.pos());
            // Check actual registry name and only the explicit state properties encoded by the original plan.
            check(kind(l,e.pos()).equals(e.name()),"physical world mismatch "+e.pos()+" expected="+e.name()+" got="+st);
            String s=st.toString();Map<String,String> properties=new HashMap<>();
            int at=s.indexOf('[');if(at>=0){
                for(var x:s.substring(at+1,s.lastIndexOf(']')).split(",")){
                    var pair=x.split("=",2);if(pair.length==2)properties.put(pair[0],pair[1]);
                }
            }
            for(var x:e.properties().entrySet())check(Objects.equals(properties.get(x.getKey()),x.getValue()),
                "block property mismatch "+e.pos()+" "+x+" got="+st);
            if(e.name().contains("wall_sign"))check(l.getBlockEntity(e.pos()) instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign&&sign.isWaxed(),"real sign data "+e.pos());
            ok++;
        }
        // Independently verify the exact six signs from the original approved metadata.
        var js=SanctuaryRuntimeSmoke.class.getResourceAsStream("/data/mineflux/sanctuary/layout.json");
        check(js!=null,"layout metadata");
        com.google.gson.JsonObject doc;
        try(var in=new InputStreamReader(js,StandardCharsets.UTF_8)){doc=com.google.gson.JsonParser.parseReader(in).getAsJsonObject();}
        int signs=0;
        for(var entry:doc.getAsJsonArray("waysigns")){
            var d=entry.getAsJsonObject();var coord=d.getAsJsonArray("xyz");
            var b=new BlockPos(coord.get(0).getAsInt(),coord.get(1).getAsInt()+64,coord.get(2).getAsInt());
            check(l.getBlockEntity(b) instanceof net.minecraft.world.level.block.entity.SignBlockEntity,"missing actual sign "+b);
            var sign=(net.minecraft.world.level.block.entity.SignBlockEntity)l.getBlockEntity(b);
            var lines=d.getAsJsonArray("lines");var text=sign.getFrontText();
            for(int i=0;i<4;i++){
                String exp=lines.get(i).getAsString();
                if(i==3)exp=d.get("arrow").getAsString()+" "+exp;
                check(text.getMessage(i,false).getString().equals(exp),"actual sign text "+b+"/"+i);
            }
            check(sign.isWaxed()&&text.hasGlowingText()&&text.getColor()==net.minecraft.world.item.DyeColor.WHITE,"actual sign locking/glow "+b);
            signs++;
        }
        check(signs==6,"six actual bilingual signs");
        var expected=new HashSet<BlockPos>();for(var item:plan)expected.add(item.pos());
        // Full floor graph at world Y65; body has two unoccupied blocks. Only actual verified world states feed this graph.
        var walk=new HashSet<BlockPos>();
        for(var p:expected)if(p.getY()==64&&!expected.contains(p.above())&&!expected.contains(p.above(2))){
            check(l.isEmptyBlock(p.above())&&l.isEmptyBlock(p.above(2)),"new obstruction on previously clear floor "+p);
            walk.add(p.above());
        }
        var reached=new HashSet<BlockPos>();var q=new ArrayDeque<BlockPos>();
        var arrival=new BlockPos(0,65,49);check(walk.contains(arrival),"actual entry footing");q.add(arrival);reached.add(arrival);
        for(;!q.isEmpty();){
            var b=q.removeFirst();
            for(var direction:List.of(net.minecraft.core.Direction.NORTH,net.minecraft.core.Direction.SOUTH,net.minecraft.core.Direction.EAST,net.minecraft.core.Direction.WEST)){
                var n=b.relative(direction);if(walk.contains(n)&&reached.add(n))q.add(n);
            }
        }
        check(reached.size()==4897,"runtime reachable floor count "+reached.size());
        check(reached.contains(new BlockPos(8,65,-53))&&reached.contains(new BlockPos(0,65,-52)),"actual arena and bench approachable");
        // Use the server's real block shape raycaster (outline as in player.pick), not the
        // previous conservative cuboid simulation. Independent source of coordinates: approved JSON.
        var rayProbe=new Probe(l);
        int aimed=0;
        for(var group:doc.getAsJsonObject("sockets").entrySet())for(var entry:group.getValue().getAsJsonObject().entrySet()){
            var d=entry.getValue().getAsJsonObject();var block=coord(d.getAsJsonArray("block"));var stand=coord(d.getAsJsonArray("stand"));
            var face=net.minecraft.core.Direction.byName(d.get("face").getAsString());
            check(reached.contains(stand),"station disconnected from actual floor "+group.getKey()+"/"+entry.getKey());
            assertRay(l,rayProbe,block,stand,face,group.getKey()+"/"+entry.getKey());aimed++;
        }
        assertRay(l,rayProbe,new BlockPos(9,65,-53),new BlockPos(8,65,-53),net.minecraft.core.Direction.WEST,"bench");aimed++;
        assertRay(l,rayProbe,new BlockPos(0,64,53),new BlockPos(0,65,52),net.minecraft.core.Direction.UP,"return");aimed++;
        check(aimed==26,"24 original faces plus bench + return");
        System.out.println("SANCTUARY_QA_PHYSICAL "+ok+" exact blocks, "+signs+" bilingual signs, "+reached.size()+" actual flat floor cells, "+aimed+" server outline raycasts");
    }
    static BlockPos coord(com.google.gson.JsonArray a){return new BlockPos(a.get(0).getAsInt(),a.get(1).getAsInt()+64,a.get(2).getAsInt());}
    static void assertRay(ServerLevel l,Probe p,BlockPos target,BlockPos stand,net.minecraft.core.Direction face,String label){
        check(face!=null,"face "+label);
        p.moveTo(stand.getX()+.5,stand.getY(),stand.getZ()+.5,0,0);
        var eye=p.getEyePosition();
        var hitAt=target.getCenter().add(face.getStepX()*.49,face.getStepY()*.49,face.getStepZ()*.49);
        check(eye.distanceToSqr(hitAt)<=20.25,"station beyond interaction range "+label);
        var hit=l.clip(new net.minecraft.world.level.ClipContext(eye,hitAt,
            net.minecraft.world.level.ClipContext.Block.OUTLINE,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
        check(hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK&&hit.getBlockPos().equals(target)&&hit.getDirection()==face,
            "station blocked or inaccessible actual outline "+label+" expected "+target+" "+face+" got "+hit.getBlockPos()+" "+hit.getDirection()+" "+hit.getType());
    }
    private static final class Probe extends net.neoforged.neoforge.common.util.FakePlayer {
        ServerLevel destination;BlockPos feet;
        Probe(ServerLevel level){super(level,new com.mojang.authlib.GameProfile(
                UUID.fromString("a3115a11-51c0-49db-8f00-000000000051"),"SanctuaryEntryQA"));}
        @Override public void teleportTo(ServerLevel level,double x,double y,double z,float yaw,float pitch){
            // Record *only* the actual world/coordinates selected by production. FakePlayer isn't a connected client.
            destination=level;feet=BlockPos.containing(x,y,z);
        }
    }
    static void verifyEntry(ServerLevel l,ServerLevel hub,boolean allowed){
        var p=new Probe(hub);p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        p.moveTo(0.5,65,34.5,0,0);
        boolean entered=SanctuaryWorld.enter(p);
        check(entered==allowed,"synthetic entrance authorization "+allowed);
        if(allowed){
            check(p.destination==l&&p.feet!=null,"actual selected destination");
            check(l.isEmptyBlock(p.feet)&&l.isEmptyBlock(p.feet.above())&&!l.getBlockState(p.feet.below()).isAir(),"actual safe landing selected");
        }else check(p.destination==null,"denied gate still requested a teleport");
        System.out.println("SANCTUARY_QA_ENTRY "+allowed+" destination="+p.feet+" no synthetic client movement claim");
    }
    static void seedMarker(ServerLevel l){
        l.setBlock(ALTAR,Blocks.EMERALD_BLOCK.defaultBlockState(),3);
        l.setBlock(CHEST,Blocks.CHEST.defaultBlockState(),3);
        check(l.getBlockEntity(CHEST) instanceof Container,"chest entity");
        var container=(Container)l.getBlockEntity(CHEST);
        container.setItem(0,new ItemStack(Items.DIAMOND,7));container.setChanged();
    }
    static void verifyMarker(ServerLevel l){
        check(l.getBlockState(ALTAR).is(Blocks.EMERALD_BLOCK),"conflicting/player block overwritten");
        check(l.getBlockState(CHEST).is(Blocks.CHEST)&&l.getBlockEntity(CHEST) instanceof Container c
            &&c.getItem(0).is(Items.DIAMOND)&&c.getItem(0).getCount()==7,"chest or inventory overwritten");
    }
    static void capturePartial(ServerLevel l,List<Expected> plan)throws Exception{
        Expected e=plan.stream().filter(x->l.hasChunkAt(x.pos())&&kind(l,x.pos()).equals(x.name())).findFirst().orElseThrow();
        Files.writeString(Path.of("partial-witness"),e.pos().getX()+","+e.pos().getY()+","+e.pos().getZ()+","+e.name());
        System.out.println("SANCTUARY_QA_PARTIAL cursor="+SanctuaryWorld.cursor(l)+" observed="+e.pos());
    }
    static void verifyPartialExists(ServerLevel l)throws Exception{
        String[] s=Files.readString(Path.of("partial-witness")).split(",",4);
        check(kind(l,new BlockPos(Integer.parseInt(s[0]),Integer.parseInt(s[1]),Integer.parseInt(s[2]))).equals(s[3]),"earlier partial write lost or overwritten");
    }
    private static final class Run {
        final net.minecraft.server.MinecraftServer server;
        final ServerLevel l,hub;
        final String c,ph,wanted;
        final List<Expected> plan;
        int cycles,ops,heldChecks,heldCursor;
        Run(net.minecraft.server.MinecraftServer server,ServerLevel l,ServerLevel hub,
            String c,String ph,String wanted,List<Expected> plan){
            this.server=server;this.l=l;this.hub=hub;this.c=c;this.ph=ph;this.wanted=wanted;this.plan=plan;
        }
        void finish()throws Exception{
            check(hub.getBlockState(LEGACY).is(Blocks.LAPIS_BLOCK),"prior dimension touched");
            check(server.saveEverything(false,true,true),"save");
            Files.writeString(Path.of("PASSED-"+ph),"SANCTUARY_QA_OK case="+c+" phase="+ph+" status="+SanctuaryWorld.status(l)+"\n");
            System.out.println("SANCTUARY_QA_OK case="+c+" phase="+ph+" cycles="+cycles+" operations="+ops);
            active=null;server.halt(false);
        }
        void step()throws Exception{
            cycles++;
            check(cycles<=6000,"required state "+wanted+" never arrived: "+SanctuaryWorld.status(l));
            int n=SanctuaryWorld.lastOperations(l);
            check(n>=0&&n<=128,"budget in actual server tick "+n);
            ops+=n;
            String state=SanctuaryWorld.status(l);
            if(state.startsWith("WAITING_"))check(n==0&&!SanctuaryWorld.isReady(l),"metadata wait exposed/wrote terrain");
            if(wanted.equals("PARTIAL")){
                check(!SanctuaryWorld.isReady(l)&&!state.equals("HELD"),"fresh world exposed or held");
                if(state.equals("BUILDING")&&SanctuaryWorld.cursor(l)>0){
                    capturePartial(l,plan);verifyEntry(l,hub,false);
                    if(c.equals("partialconflict")){seedMarker(l);verifyMarker(l);}
                    finish();
                }
            }else if(wanted.equals("READY")){
                check(!state.equals("HELD"),"legitimate reservation held");
                if(SanctuaryWorld.isReady(l)){
                    check(state.equals("READY"),"READY API mismatch");
                    var disk=net.minecraft.world.level.dimension.DimensionType.getStorageFolder(SanctuaryWorld.LEVEL,server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)).resolve("data/"+SanctuaryJournal.NAME+".dat");
                    var tag=net.minecraft.nbt.NbtIo.readCompressed(disk,net.minecraft.nbt.NbtAccounter.create(65536)).getCompound("data");
                    check(tag.getString("state").equals("COMPLETE")&&tag.getInt("cursor")==plan.size(),"READY requires persisted complete journal");
                    verifyActual(l,plan);verifyEntry(l,hub,true);
                    if(ph.equals("reopen")){seedMarker(l);verifyMarker(l);}
                    finish();
                }
            }else if(state.equals("HELD")){
                if(heldChecks++==0)heldCursor=SanctuaryWorld.cursor(l);
                else check(n==0&&SanctuaryWorld.cursor(l)==heldCursor&&!SanctuaryWorld.isReady(l),"held world wrote/resumed/opened");
                if(heldChecks>=11){
                    verifyEntry(l,hub,false);if(c.equals("orphan"))verifyPartialExists(l);
                    else verifyMarker(l);
                    finish();
                }
            }else check(!SanctuaryWorld.isReady(l),"unsafe world exposed as READY");
        }
    }
    private static Run active;
    public static void run(ServerStartedEvent e){
        try{
            var server=e.getServer();
            String c=System.getenv("MINEFLUX_SANCTUARY_QA_CASE"),ph=System.getenv("MINEFLUX_SANCTUARY_QA_PHASE");
            check(server.isDedicatedServer()&&Path.of(".").toRealPath().getFileName().toString().equals("sanctuary-world")
                &&Files.readString(Path.of("disposable.guard")).equals("MINEFLUX_SANCTUARY_DISPOSABLE_"+c)
                &&!Files.exists(Path.of("PASSED-"+ph)),"dedicated fixture guard");
            var l=server.getLevel(SanctuaryWorld.LEVEL);check(l!=null,"sanctuary dimension");
            var hub=HubManager.ensureBuilt(server);check(hub!=null&&HubManager.isCurrentHub(hub),"prior HUB initialized/current");
            var plan=loadPlan();
            if(ph.equals("seed")){
                hub.setBlock(LEGACY,Blocks.LAPIS_BLOCK.defaultBlockState(),3);
                if(c.equals("conflict")){
                    seedMarker(l);verifyMarker(l);
                    new Run(server,l,hub,c,ph,"NONE",plan).finish();
                    return;
                }
                SanctuaryWorld.ensureScheduled(server);
                active=new Run(server,l,hub,c,ph,"PARTIAL",plan);
            }else{
                check(hub.getBlockState(LEGACY).is(Blocks.LAPIS_BLOCK),"previous dimension changed");
                SanctuaryWorld.ensureScheduled(server);
                check(!SanctuaryWorld.isReady(l),"restart exposed READY before validation");
                active=new Run(server,l,hub,c,ph,c.equals("resume")&&!ph.equals("changed")?"READY":"HELD",plan);
            }
        }catch(Exception|AssertionError x){fail(x);}
    }
    public static void tick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post e){
        // Production's registered world listener drives asynchronous chunk loading & the real tick budget.
        // This listener observes the post-iteration state only, never calls tick() a second time.
        if(active!=null&&active.server==e.getServer()){
            try{active.step();}catch(Exception|AssertionError x){fail(x);}
        }
    }
    private static void fail(Throwable x){
        x.printStackTrace(System.err);
        throw new IllegalStateException("Sanctuary dedicated verification",x);
    }
    private SanctuaryRuntimeSmoke(){}
}

package br.com.mineflux.mine;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.sanctuary.*;
import br.com.mineflux.trial.world.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;

/** Disposable migration witness. Journal/sentinel technique from DirectTrialUpgradeWitness;
 * the physical map is not built by this fixture. It exercises the production generators. */
final class SnapUpgradeWorlds {
    static MinecraftServer server;
    static ServerLevel sanctuary,trial,hub;
    static String phase,old,nonceText;
    static UUID nonce;
    private static boolean scheduled;
    private static int ticks;
    private static final String KEY="qa_snap_direct_054_055";
    static void check(boolean b,String msg){
        if(!b)throw new IllegalStateException("Snap direct migration: "+msg);
        System.out.println("SNAP_DIRECT_CHECK_OK "+phase+" "+msg);
    }
    static boolean seed(){return "1".equals(phase);}
    static String marker(int p){return "SNAP_DIRECT_054_055_OK phase="+p+" old="+old+" nonce="+nonceText;}
    static Path markerPath(int p){return Path.of("DIRECT-PASSED-"+p);}
    static CompoundTag read(Path p,long budget)throws Exception{
        check(Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)&&Files.size(p)>0&&Files.size(p)<=budget,"valid QA NBT "+p);
        return NbtIo.readCompressed(p,NbtAccounter.create(budget));
    }
    static void save(Path p,CompoundTag data)throws Exception{
        check(!Files.exists(p,LinkOption.NOFOLLOW_LINKS),"fresh witness "+p);NbtIo.writeCompressed(data,p);
    }
    static void start(MinecraftServer s)throws Exception{
        server=s;phase=System.getenv("MINEFLUX_SNAP_DIRECT_PHASE");old=System.getenv("MINEFLUX_SNAP_DIRECT_OLD");
        nonceText=System.getenv("MINEFLUX_SNAP_DIRECT_NONCE");nonce=UUID.fromString(nonceText);
        var cwd=Path.of(".").toRealPath();
        String world=System.getenv("MINEFLUX_SNAP_DIRECT_WORLD");
        check(s.isDedicatedServer()&&world!=null&&cwd.equals(Path.of(world).toRealPath())&&
              cwd.getFileName().toString().equals("snap-wave-world")&&old!=null&&old.matches("[0-9a-f]{40}")&&
              Set.of("1","2","3").contains(phase)&&Files.readString(Path.of("direct-upgrade.guard")).equals(old+"\n"+nonceText+"\n")&&
              Files.readString(Path.of("disposable.guard")).equals("MINEFLUX_SNAP_QA_ONLY")&&!Files.exists(markerPath(Integer.parseInt(phase))),"isolated world/phase/pin/nonce");
        if(!seed()){
            check(Files.readString(markerPath(1)).equals(marker(1)+"\n"),"historical run verified");
            if("3".equals(phase))check(Files.readString(markerPath(2)).equals(marker(2)+"\n"),"candidate run verified");
            compareJournals();
        }
        hub=HubManager.ensureBuilt(server);sanctuary=s.getLevel(SanctuaryWorld.LEVEL);trial=s.getLevel(TrialWorld.DIMENSION);
        check(hub!=null&&HubManager.isCurrentHub(hub)&&sanctuary!=null&&trial!=null,"actual managed worlds");
        check(SanctuaryWorld.ensureScheduled(s),"schedule Sanctuary");
    }
    private static boolean verifying(String status){return Set.of("VERIFYING","READY").contains(status);}
    static boolean awaitReady()throws Exception{
        if(++ticks>45000)throw new IllegalStateException("managed world preparation timeout");
        String ss=SanctuaryWorld.status(sanctuary),ts=TrialWorld.status(server);
        if(ss.equals("HELD")||ts.equals("HELD")||(!seed()&&!verifying(ss)))
            throw new IllegalStateException("managed world held or rewritten: "+ss+" "+ts);
        if(!SanctuaryWorld.isReady(sanctuary))return false;
        if(!scheduled){check(TrialWorld.ensureScheduled(server),"schedule Trial after Sanctuary READY");scheduled=true;}
        if(!seed()&&(!verifying(TrialWorld.status(server))||TrialWorld.lastWrites(trial)!=0))
            throw new IllegalStateException("historical Trial attempted writes");
        if(!TrialWorld.isReady(server))return false;
        if(seed())save(Path.of("snap-direct-journals.nbt"),journals());else compareJournals();
        sentinels(seed());return true;
    }
    private static CompoundTag journal(boolean isTrial)throws Exception{
        var key=isTrial?TrialWorld.DIMENSION:SanctuaryWorld.LEVEL;
        var dir=DimensionType.getStorageFolder(key,server.getWorldPath(LevelResource.ROOT)).resolve("data");
        String name=isTrial?"mineflux_trial":"mineflux_sanctuary";
        String digest=isTrial?TrialWorld.digest():SanctuaryPlan.get().digest();
        int count=isTrial?TrialPlan.EXPECTED_COUNT:SanctuaryPlan.RUNTIME_BLOCKS;
        var owner=dir.resolve(name+".owner");
        check(Files.isRegularFile(owner,LinkOption.NOFOLLOW_LINKS)&&Files.size(owner)<=128,"owner marker "+name);
        String mark=Files.readString(owner);
        check(mark.equals((isTrial?"mineflux-trial-reservation-1\n":"mineflux-sanctuary-reservation-1\n")+digest+"\n"),"owner and digest "+name);
        var root=read(dir.resolve(name+".dat"),65536);
        check(root.contains("data",Tag.TAG_COMPOUND),"journal root "+name);var data=root.getCompound("data");
        check(data.getInt("format")==1&&data.getString("state").equals("COMPLETE")&&data.getString("digest").equals(digest)&&data.getInt("cursor")==count,"complete journal "+name);
        var result=new CompoundTag();result.put("data",data.copy());result.putString("marker",mark);return result;
    }
    private static CompoundTag journals()throws Exception{
        var out=new CompoundTag();out.put("trial",journal(true));out.put("sanctuary",journal(false));return out;
    }
    private static void compareJournals()throws Exception{
        check(read(Path.of("snap-direct-journals.nbt"),65536).equals(journals()),"historical journals and digests unchanged");
    }
    private static void chest(ServerLevel l,BlockPos p,boolean write){
        l.getChunk(p.getX()>>4,p.getZ()>>4);
        if(write){
            check(l.setBlock(p,Blocks.CHEST.defaultBlockState(),3),"seed disposable chest "+p);
            var c=(ChestBlockEntity)l.getBlockEntity(p);c.getPersistentData().putUUID(KEY,nonce);
            c.setItem(0,new ItemStack(Items.DIAMOND,7));c.setChanged();
        }
        check(l.getBlockEntity(p) instanceof ChestBlockEntity,"historical chest "+p);
        var c=(ChestBlockEntity)l.getBlockEntity(p);
        check(c.getPersistentData().hasUUID(KEY)&&nonce.equals(c.getPersistentData().getUUID(KEY))&&
                c.getItem(0).is(Items.DIAMOND)&&c.getItem(0).getCount()==7,"opaque chest/items "+p);
    }
    private static void sentinels(boolean write){
        chest(server.overworld(),new BlockPos(7,85,7),write);
        chest(hub,new BlockPos(190,100,190),write);
        var at=SanctuaryPlan.get().blocks().values().stream().filter(c->c.sign()!=null)
                .map(SanctuaryPlan.Cell::pos).sorted(Comparator.comparingLong(BlockPos::asLong)).findFirst().orElseThrow();
        sanctuary.getChunk(at.getX()>>4,at.getZ()>>4);
        check(sanctuary.getBlockEntity(at) instanceof SignBlockEntity,"historical sign");
        var sign=(SignBlockEntity)sanctuary.getBlockEntity(at);check(sign.isWaxed(),"waxed sign");
        if(write){sign.getPersistentData().putUUID(KEY,nonce);sign.setChanged();}
        check(sign.getPersistentData().hasUUID(KEY)&&nonce.equals(sign.getPersistentData().getUUID(KEY)),"historical sign opaque NBT");
    }
    static void finish()throws Exception{
        check(server.saveEverything(false,true,true),"save actual world");
        compareJournals();sentinels(false);
        String m=marker(Integer.parseInt(phase));
        Files.writeString(markerPath(Integer.parseInt(phase)),m+"\n",StandardOpenOption.CREATE_NEW);
        System.out.println(m);
    }
}

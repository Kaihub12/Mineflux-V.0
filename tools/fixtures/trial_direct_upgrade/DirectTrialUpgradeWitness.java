package br.com.mineflux.trial;
import br.com.mineflux.trial.world.TrialWorld;
import br.com.mineflux.trial.world.TrialPlan;
import br.com.mineflux.sanctuary.SanctuaryWorld;
import br.com.mineflux.sanctuary.SanctuaryPlan;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.player.Profile;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;

/** QA overlay only for disposable dedicated cross-version worlds. No production use. */
public final class DirectTrialUpgradeWitness {
    private static String phase,old,nonceText;
    private static UUID nonce;
    private static Path cwd;
    private static boolean ready;
    private static final BlockPos OVER_CHEST=new BlockPos(7,85,7), HUB_CHEST=new BlockPos(190,100,190);
    private static final String NONCE="qa_direct_053_054";
    private static final long PLAYER_BUDGET=1024L*1024;
    private static final Path SNAP_JOURNAL=Path.of("direct-old-journals.nbt");
    private static void check(boolean b,String msg){
        if(!b)throw new IllegalStateException("Trial direct migration: "+msg);
    }
    private static void log(String message){System.out.println("TRIAL_DIRECT_CHECK_OK "+phase+" "+message);}
    private static String marker(int p){return "TRIAL_DIRECT_053_054_OK phase="+p+" old="+old+" nonce="+nonceText;}
    private static boolean seed(){return "1".equals(phase);}
    private static Path markerPath(int p){return cwd.resolve("DIRECT-PASSED-"+p);}
    private static CompoundTag read(Path file,long budget)throws Exception{
        check(Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)&&Files.size(file)>0&&Files.size(file)<=budget,"missing/unsafe/oversized fixture file "+file);
        return NbtIo.readCompressed(file,NbtAccounter.create(budget));
    }
    private static void save(Path file,CompoundTag data)throws Exception{
        check(!Files.exists(file,LinkOption.NOFOLLOW_LINKS),"fixture file already exists "+file);
        NbtIo.writeCompressed(data,file);
    }
    public static void start(MinecraftServer server,String which)throws Exception {
        phase=which;old=System.getenv("MINEFLUX_TRIAL_DIRECT_OLD");
        nonceText=System.getenv("MINEFLUX_TRIAL_DIRECT_NONCE");nonce=UUID.fromString(nonceText);
        cwd=Path.of(".").toRealPath();
        String world=System.getenv("MINEFLUX_TRIAL_DIRECT_WORLD");
        check(server.isDedicatedServer()&&world!=null&&cwd.equals(Path.of(world).toRealPath())&&
              cwd.getFileName().toString().equals("infinity-trial-world")&&old!=null&&old.matches("[0-9a-f]{40}")&&
              Set.of("1","2","3").contains(phase)&&Files.readString(cwd.resolve("direct-upgrade.guard")).equals(old+"\n"+nonceText+"\n")&&
              !Files.exists(markerPath(Integer.parseInt(phase))),"disposable world/phase/version nonce");
        if(!seed()){
            check(Files.readString(markerPath(1)).equals(marker(1)+"\n"),"historical runtime not verified");
            if("3".equals(phase))check(Files.readString(markerPath(2)).equals(marker(2)+"\n"),"candidate runtime not verified");
            compareJournal(server);
        }
        log("identity and historical checkpoint");
    }
    static void sanctuaryScheduled(ServerLevel level){
        if(!seed())check(Set.of("VERIFYING","READY").contains(SanctuaryWorld.status(level)),"historical Sanctuary must reverify, not rebuild");
    }
    static void monitorSanctuary(ServerLevel level){sanctuaryScheduled(level);}
    static void trialScheduled(MinecraftServer server){
        if(!seed())check(Set.of("VERIFYING","READY").contains(TrialWorld.status(server)),"historical Trial must reverify, not rebuild");
    }
    static void tick(ServerLevel sanctuary,ServerLevel trial){
        if(!seed()){
            check(Set.of("VERIFYING","READY").contains(SanctuaryWorld.status(sanctuary)),"historical Sanctuary rebuild/hold detected");
            check(Set.of("VERIFYING","READY").contains(TrialWorld.status(trial)),"historical Trial rebuild/hold detected");
            check(TrialWorld.lastWrites(trial)==0,"historical Trial attempted writes");
        }
    }
    private static CompoundTag journal(MinecraftServer server,boolean trial)throws Exception{
        var key=trial?TrialWorld.DIMENSION:SanctuaryWorld.LEVEL;
        Path dir=DimensionType.getStorageFolder(key,server.getWorldPath(LevelResource.ROOT)).resolve("data");
        String name=trial?"mineflux_trial":"mineflux_sanctuary";
        String digest=trial?TrialWorld.digest():SanctuaryPlan.get().digest();
        int count=trial?TrialPlan.EXPECTED_COUNT:SanctuaryPlan.RUNTIME_BLOCKS;
        Path owner=dir.resolve(name+".owner");
        check(Files.isRegularFile(owner,LinkOption.NOFOLLOW_LINKS)&&Files.size(owner)<=128,"owner marker missing");
        String marker=Files.readString(owner);
        check(marker.equals((trial?"mineflux-trial-reservation-1\n":"mineflux-sanctuary-reservation-1\n")+digest+"\n"),"owner marker/digest changed");
        CompoundTag root=read(dir.resolve(name+".dat"),65536);
        check(root.contains("data",Tag.TAG_COMPOUND),"journal root invalid");
        var data=root.getCompound("data");
        check(data.getInt("format")==1&&data.getString("state").equals("COMPLETE")&&data.getString("digest").equals(digest)&&data.getInt("cursor")==count,
                "journal state/cursor/digest changed: "+name);
        var out=new CompoundTag();out.put("journal",data.copy());out.putString("marker",marker);
        out.putString("planDigest",digest);return out;
    }
    private static CompoundTag snapshotJournals(MinecraftServer server)throws Exception{
        CompoundTag data=new CompoundTag();data.put("sanctuary",journal(server,false));data.put("trial",journal(server,true));return data;
    }
    private static void compareJournal(MinecraftServer server)throws Exception{
        check(read(SNAP_JOURNAL,65536).equals(snapshotJournals(server)),"persisted old journal/owner/digest differs");
    }
    private static void chest(ServerLevel level,BlockPos pos,boolean write){
        check(level!=null,"missing historical world");level.getChunk(pos.getX()>>4,pos.getZ()>>4);
        if(write){
            check(level.setBlock(pos,Blocks.CHEST.defaultBlockState(),3),"seed isolated chest "+pos);
            var chest=(ChestBlockEntity)level.getBlockEntity(pos);
            chest.getPersistentData().putUUID(NONCE,nonce);
            chest.setItem(0,new ItemStack(Items.DIAMOND,7));chest.setChanged();
        }
        check(level.getBlockEntity(pos) instanceof ChestBlockEntity,"lost world chest "+pos);
        var chest=(ChestBlockEntity)level.getBlockEntity(pos);
        check(chest.getPersistentData().hasUUID(NONCE)&&nonce.equals(chest.getPersistentData().getUUID(NONCE))&&
                chest.getItem(0).is(Items.DIAMOND)&&chest.getItem(0).getCount()==7,"lost nonce/items "+pos);
    }
    private static SignBlockEntity sign(ServerLevel level){
        var at=SanctuaryPlan.get().blocks().values().stream().filter(c->c.sign()!=null)
            .map(SanctuaryPlan.Cell::pos).sorted(Comparator.comparingLong(BlockPos::asLong)).findFirst().orElseThrow();
        level.getChunk(at.getX()>>4,at.getZ()>>4);
        check(level.getBlockEntity(at) instanceof SignBlockEntity,"historic Sanctuary sign missing");
        return (SignBlockEntity)level.getBlockEntity(at);
    }
    private static void worldSentinels(MinecraftServer server,ServerLevel sanctuary,boolean write){
        chest(server.overworld(),OVER_CHEST,write);chest(server.getLevel(HubManager.HUB),HUB_CHEST,write);
        var sign=sign(sanctuary);check(sign.isWaxed(),"old waxed sign altered");
        if(write){sign.getPersistentData().putUUID(NONCE,nonce);sign.setChanged();}
        check(sign.getPersistentData().hasUUID(NONCE)&&nonce.equals(sign.getPersistentData().getUUID(NONCE)),"historical sign opaque NBT lost");
    }
    static void ready(MinecraftServer server,ServerLevel sanctuary,ServerLevel trial)throws Exception{
        if(ready)return;ready=true;
        check(SanctuaryWorld.isReady(sanctuary)&&TrialWorld.isReady(server),"both worlds not ready");
        if(seed())save(SNAP_JOURNAL,snapshotJournals(server));else compareJournal(server);
        worldSentinels(server,sanctuary,seed());
        log("world journals/digests and actual opaque sign/chest witnesses");
    }
    private static CompoundTag playerSnapshot(ServerPlayer p,int medals){
        check(InfinityTrialSave.routes(p.getPersistentData())==medals,"actual medals changed");
        check(p.getInventory().getItem(7).is(Items.DIAMOND)&&p.getInventory().getItem(7).getCount()==7,"inventory changed");
        check(p.totalExperience== (medals==3?92:93)&&Profile.of(p).coins()==(medals==3?37216:37217),"XP/coins changed");
        var out=new CompoundTag();out.putUUID("uuid",p.getUUID());out.put("persistent",p.getPersistentData().copy());
        out.put("inventory",p.getInventory().save(new ListTag()));out.putInt("xp",p.totalExperience);
        out.putLong("coins",Profile.of(p).coins());out.putInt("medals",medals);return out;
    }
    private static Path playerPath(String who,boolean candidate){
        check(Set.of("owner","peer").contains(who),"unknown actor label");
        return Path.of("direct-"+who+(candidate?"-054":"-053")+".nbt");
    }
    // Independent live coordinates. The actor may legitimately change dimension during recovery;
    // these witnesses are phase-specific, separate from the invariant medals/inventory snapshot.
    private static CompoundTag location(ServerPlayer p){
        var out=new CompoundTag();
        out.putString("Dimension",p.serverLevel().dimension().location().toString());
        var xyz=new ListTag();
        for(double v:new double[]{p.getX(),p.getY(),p.getZ()}){
            check(Double.isFinite(v),"non-finite live coordinate");xyz.add(DoubleTag.valueOf(v));
        }
        out.put("Pos",xyz);return out;
    }
    private static Path locationPath(String who,boolean candidate){
        check(Set.of("owner","peer").contains(who),"invalid location actor");
        return Path.of("direct-location-"+who+(candidate?"-054":"-053")+".nbt");
    }
    static void captureLocation(String who,ServerPlayer p)throws Exception{
        check(!"3".equals(phase),"third phase cannot create a location witness");
        var expect=seed()&&"owner".equals(who)?TrialWorld.DIMENSION:SanctuaryWorld.LEVEL;
        check(p.serverLevel().dimension().equals(expect),"unexpected live dimension before save "+who);
        save(locationPath(who,!seed()),location(p));
    }
    static CompoundTag readActor(String who)throws Exception{
        boolean candidate="3".equals(phase);
        check(!seed()&&Set.of("owner","peer").contains(who),"invalid actor load");
        var raw=read(Path.of("fixture-"+who+(candidate?"-054":"")+".nbt"),PLAYER_BUDGET);
        var witness=read(locationPath(who,candidate),PLAYER_BUDGET);
        // Compare actual complete NBT, not auxiliary data reconstructed on load.
        check(raw.contains("Dimension",Tag.TAG_STRING)&&raw.contains("Pos",Tag.TAG_LIST)&&
                witness.getString("Dimension").equals(raw.getString("Dimension"))&&
                witness.get("Pos").equals(raw.get("Pos")),"saved Dimension/Pos differ from live checkpoint "+who);
        return raw;
    }
    static ServerLevel savedLevel(MinecraftServer server,CompoundTag raw){
        var id=net.minecraft.resources.ResourceLocation.tryParse(raw.getString("Dimension"));
        check(id!=null,"invalid saved dimension");
        var l=server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,id));
        check(l!=null,"saved dimension not present");return l;
    }
    static void restoredLocation(String who,ServerPlayer p)throws Exception{
        check(location(p).equals(read(locationPath(who,"3".equals(phase)),PLAYER_BUDGET)),
                "actor restored to different dimension/position "+who);
    }
    static void capturePlayer(String who,ServerPlayer p,int medals)throws Exception{
        check(seed(),"old proof cannot be seeded by candidate");
        save(playerPath(who,false),playerSnapshot(p,medals));
        log(who+" old runtime NBT, medals="+medals);
    }
    static void captureCandidatePlayer(String who,ServerPlayer p,int medals)throws Exception{
        check("2".equals(phase),"only first candidate run saves witness");
        playerMatches(who,p,medals);
        save(playerPath(who,true),playerSnapshot(p,medals));
    }
    static void playerMatches(String who,ServerPlayer p,int medals)throws Exception{
        var snapshot=playerSnapshot(p,medals);
        check(snapshot.equals(read(playerPath(who,false),PLAYER_BUDGET)),"old player data/opaque keys/guardian/style/coins/XP/inventory/medals changed "+who);
        if("3".equals(phase))check(snapshot.equals(read(playerPath(who,true),PLAYER_BUDGET)),"candidate persisted player changed "+who);
        log(who+" persisted player snapshot exact");
    }
    static void finish(MinecraftServer server,ServerLevel sanctuary,ServerLevel trial)throws Exception{
        check(ready,"not READY");
        check(TrialWorld.lastWrites(trial)==0&&TrialWorld.lastOperations(trial)==0&&SanctuaryWorld.lastOperations(sanctuary)==0,
                "unexpected work after READY");
        compareJournal(server);worldSentinels(server,sanctuary,false);
        for(String who:List.of("owner","peer")) read(playerPath(who,false),PLAYER_BUDGET);
        if(!seed())for(String who:List.of("owner","peer"))read(playerPath(who,true),PLAYER_BUDGET);
        String line=marker(Integer.parseInt(phase));
        Files.writeString(markerPath(Integer.parseInt(phase)),line+"\n",StandardOpenOption.CREATE_NEW);
        System.out.println(line);
    }
}

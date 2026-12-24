package br.com.mineflux.mine;
import br.com.mineflux.core.*;
import br.com.mineflux.hub.HubData;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.player.Profile;
import com.mojang.authlib.GameProfile;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/** Same fixture compiles in exact old 0.48.1 and merged 0.55. Real old generator,
 * actual collector/receipt/ProfileStore. Synthetic actors, no GUI/client claim. */
public final class StableUpgradeSmoke {
    static final String OLD="4ab26068fe6efcd722e144c211ce0fc35ba908d1";
    private static final UUID OWNER=UUID.fromString("80481000-4f8a-41da-9fc2-000000000001"),PEER=UUID.fromString("80481000-4f8a-41da-9fc2-000000000002");
    private static final long BUDGET=1024L*1024;
    // Fingerprinted v39 -> v40 map delta: actual old floor must be present before editing.
    private static final BlockPos CHEST=new BlockPos(25,64,-7), AXIS=new BlockPos(27,64,-3), WALK=new BlockPos(26,64,0);
    private static final BlockPos OUTSIDE=new BlockPos(124,120,124);
    private static final String NONCE="qa_stable_direct_0481_055";
    private static MinecraftServer server;
    private static String phase,nonceText;
    private static UUID nonce;
    private static void check(boolean b,String m){
        if(!b)throw new IllegalStateException("stable direct migration: "+m);
        System.out.println("STABLE_UPGRADE_CHECK_OK "+phase+" "+m);
    }
    private static String marker(String p){return "STABLE_UPGRADE_0481_055_OK phase="+p+" old="+OLD+" nonce="+nonceText;}
    private static Path markerFile(String p){return Path.of("PASSED-"+p);}
    private static boolean seed(){return "seed".equals(phase);}
    private static boolean reopen(){return "reopen".equals(phase);}
    private static CompoundTag read(Path p)throws Exception{
        check(Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)&&Files.size(p)>0&&Files.size(p)<=BUDGET,"bounded historic NBT "+p);
        return NbtIo.readCompressed(p,NbtAccounter.create(BUDGET));
    }
    private static void save(Path p,CompoundTag n)throws Exception{
        check(!Files.exists(p,LinkOption.NOFOLLOW_LINKS),"fresh fixture snapshot "+p);NbtIo.writeCompressed(n,p);
    }
    private static final class Probe extends FakePlayer {
        Probe(ServerLevel l,UUID id,String name){super(l,new GameProfile(id,name));}
        @Override public void displayClientMessage(Component text,boolean actionBar){}
        @Override public void teleportTo(ServerLevel level,double x,double y,double z,float yaw,float pitch){
            if(level!=serverLevel())throw new IllegalStateException("unexpected cross-dimension fixture teleport");
            super.teleportTo(level,x,y,z,yaw,pitch);moveTo(x,y,z,yaw,pitch);
        }
    }
    private static void mapCheck(ServerLevel level,boolean upgraded,boolean edit){
        for(var p:List.of(CHEST,AXIS,WALK,OUTSIDE))level.getChunk(p.getX()>>4,p.getZ()>>4);
        if(edit){
            check(level.getBlockState(CHEST).is(Blocks.DEEPSLATE_TILES)&&level.getBlockState(AXIS).equals(Blocks.OCHRE_FROGLIGHT.defaultBlockState())
                    &&level.getBlockState(WALK).is(Blocks.DEEPSLATE_TILES)&&level.isEmptyBlock(OUTSIDE),"genuine old 39 floor and air cells");
            check(level.setBlock(CHEST,Blocks.CHEST.defaultBlockState(),3),"replace old floor with player chest");
            var c=(ChestBlockEntity)level.getBlockEntity(CHEST);
            c.getPersistentData().putUUID(NONCE,nonce);c.setItem(0,new ItemStack(Items.DIAMOND,7));c.setChanged();
            check(level.setBlock(AXIS,Blocks.OCHRE_FROGLIGHT.defaultBlockState().setValue(RotatedPillarBlock.AXIS,Direction.Axis.X),3),"player changed only axis");
            check(level.setBlock(OUTSIDE,Blocks.EMERALD_BLOCK.defaultBlockState(),3),"player addition outside changed floor");
        }
        check(level.getBlockEntity(CHEST) instanceof ChestBlockEntity,"player chest survives delta");
        var c=(ChestBlockEntity)level.getBlockEntity(CHEST);
        check(c.getPersistentData().hasUUID(NONCE)&&nonce.equals(c.getPersistentData().getUUID(NONCE))
                &&c.getItem(0).is(Items.DIAMOND)&&c.getItem(0).getCount()==7,"opaque NBT/items not overwritten");
        check(level.getBlockState(AXIS).equals(Blocks.OCHRE_FROGLIGHT.defaultBlockState().setValue(RotatedPillarBlock.AXIS,Direction.Axis.X))
                &&level.getBlockState(OUTSIDE).is(Blocks.EMERALD_BLOCK),"axis-only edit and outside addition intact");
        var expected=upgraded?Blocks.STRIPPED_DARK_OAK_WOOD.defaultBlockState().setValue(RotatedPillarBlock.AXIS,Direction.Axis.Z):Blocks.DEEPSLATE_TILES.defaultBlockState();
        check(level.getBlockState(WALK).equals(expected),"untouched old floor receives approved 39→40 transition only");
    }
    private static void hub() {
        var level=server.getLevel(HubManager.HUB);
        check(level!=null,"actual Nexus dimension");var data=HubData.get(level);
        if(seed()){
            check(data.version()==0&&data.generation()==0&&HubLayout.VERSION==39,"blank old world at source 39");
            check(HubManager.ensureBuilt(server)==level&&data.version()==39&&data.generation()==1,"genuine old server builds layout 39");
            mapCheck(level,false,true);
        }else{
            check(data.version()==(reopen()?40:39)&&data.generation()==(reopen()?2:1),"actual prior persisted layout and generation");
            mapCheck(level,reopen(),false);
            check(HubManager.ensureBuilt(server)==level&&HubManager.isCurrentHub(level),"candidate opens prior Nexus");
            check(data.version()==40&&data.generation()==2,"old world migrates conservatively exactly once; not gallery 41");
            mapCheck(level,true,false);
        }
    }
    private static Path profile(UUID id){return server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve("mineflux").resolve(id+".dat");}
    private static Path file(String kind,boolean sold){return Path.of("stable-owner-"+kind+(sold?"-055":"-0481")+".nbt");}
    private static final Path HISTORIC_PENDING=Path.of("stable-receipt-pending-0481-semantics.nbt");
    private static final Path HISTORIC_SOLD=Path.of("stable-receipt-sold-0481-expected.nbt");
    private static final Path HISTORIC_PEER=Path.of("stable-peer-profile-0481-semantics.nbt");
    /** Freeze explicit historic runtime meaning in addition to full old canonical codec.
     * Bytes alone cannot detect a candidate decoder silently changing values. */
    private static CompoundTag semantics(Profile p){
        var r=p.round();var t=new CompoundTag();
        t.put("canonical",Profile.CODEC.encodeStart(NbtOps.INSTANCE,p).getOrThrow().copy());
        t.putString("roundId",r.id());t.putLong("coins",p.coins());t.putLong("payout",r.payout());
        t.putInt("used",r.used());t.putInt("capacity",r.capacity());t.putInt("mine",r.mine());
        t.putLong("startedAt",r.startedAt());t.putLong("endsAt",r.endsAt());
        t.putInt("duration",r.duration());t.putLong("exitBonus",r.exitBonus());
        t.putBoolean("pending",r.pending());t.putBoolean("active",r.active());t.putBoolean("sold",r.sold());
        t.putDouble("mineMultiplier",r.mineMultiplier());t.putDouble("equipmentMultiplier",r.equipmentMultiplier());
        t.putDouble("cardMultiplier",r.cardMultiplier());t.putDouble("progressionMultiplier",r.progressionMultiplier());
        t.putDouble("synergyMultiplier",r.synergyMultiplier());t.putString("activeSynergy",r.activeSynergy());
        t.putString("toolId",r.toolId());t.putInt("toolLevel",r.toolLevel());
        var resources=new CompoundTag();r.resources().forEach(resources::putInt);t.put("resources",resources);
        t.putInt("tier",p.tier());t.putInt("unlocked",p.unlocked());t.putBoolean("visited",p.visited());
        var progression=p.progression();t.putInt("level",progression.level());
        t.putLong("experience",progression.experience());t.putInt("skillPoints",progression.skillPoints());
        var gear=p.gear().active();t.putString("activeGear",gear==null?"":gear.name());
        t.putInt("activeGearLevel",gear==null?0:p.gear().level(gear));
        return t;
    }
    private static void semanticMatch(Profile actual,CompoundTag frozen,String label){
        var now=semantics(actual);
        if(!now.equals(frozen)){
            var fields=new ArrayList<String>();
            for(var key:frozen.getAllKeys())if(!Objects.equals(frozen.get(key),now.get(key)))fields.add(key);
            throw new IllegalStateException("historical decoded semantics changed: "+label+", fields="+fields);
        }
        check(true,"historical decoded semantics "+label);
    }
    private static void freezeHistoricSemantics(Profile old,Profile peer)throws Exception{
        check(seed()&&old.round().pending()&&old.round().payout()>0&&!old.round().id().isEmpty(),"independent old receipt oracle");
        long soldCoins=Math.addExact(old.coins(),old.round().payout());
        // Compute the expected sold profile entirely inside the old JVM through
        // its pure immutable round transition; leave the actual old receipt pending.
        var sold=old.withRound(old.round().sell(old.round().id())).withCoins(soldCoins);
        check(sold.round().sold()&&!sold.round().pending()&&sold.coins()==soldCoins,"old sale projection without paying it");
        save(HISTORIC_PENDING,semantics(old));save(HISTORIC_SOLD,semantics(sold));
        save(HISTORIC_PEER,semantics(peer));
    }
    private static CompoundTag actor(ServerPlayer p){
        var t=new CompoundTag();t.putUUID("uuid",p.getUUID());t.put("persistent",p.getPersistentData().copy());
        t.put("inventory",p.getInventory().save(new ListTag()));t.putInt("xp",p.totalExperience);
        t.putString("Dimension",p.serverLevel().dimension().location().toString());
        var pos=new ListTag();
        for(double n:new double[]{p.getX(),p.getY(),p.getZ()}){check(Double.isFinite(n),"finite coordinates");pos.add(DoubleTag.valueOf(n));}
        t.put("Pos",pos);return t;
    }
    private static void copyProfile(UUID id,Path to)throws Exception{
        var path=profile(id);read(path);check(!Files.exists(to),"new profile snapshot");Files.copy(path,to);
    }
    private static void match(ServerPlayer p,boolean sold)throws Exception{
        check(actor(p).equals(read(file("snapshot",sold))),"opaque player NBT, items, XP, location intact");
        check(Files.mismatch(profile(OWNER),file("profile",sold))==-1,"actual ProfileStore bytes match");
        check(Files.mismatch(profile(PEER),Path.of("stable-peer-profile-0481.nbt"))==-1,"peer profile untouched");
    }
    private static void capture(ServerPlayer p,boolean sold)throws Exception{
        save(file("actor",sold),p.saveWithoutId(new CompoundTag()));save(file("snapshot",sold),actor(p));copyProfile(OWNER,file("profile",sold));
    }
    private static ServerPlayer restore(boolean sold)throws Exception{
        var raw=read(file("actor",sold));var prior=read(file("snapshot",sold));
        check(raw.contains("Dimension",Tag.TAG_STRING)&&raw.contains("Pos",Tag.TAG_LIST)&&raw.getString("Dimension").equals(prior.getString("Dimension"))&&raw.get("Pos").equals(prior.get("Pos")),"saved actual player dimension and coordinates");
        var id=ResourceLocation.tryParse(raw.getString("Dimension"));check(id!=null,"valid saved dimension");
        var l=server.getLevel(ResourceKey.create(Registries.DIMENSION,id));check(l!=null&&l.dimension().equals(MineManager.MINES),"historical mine dimension present");
        var p=new Probe(l,OWNER,"StableQA");p.load(raw.copy());match(p,sold);return p;
    }
    private static void seedReceipt()throws Exception{
        var l=server.getLevel(MineManager.MINES);check(l!=null,"historic mine level");
        var p=new Probe(l,OWNER,"StableQA");var peer=new Probe(l,PEER,"StablePeerQA");
        var gear=GearLoadout.EMPTY.withLevel(Gear.INDUSTRIAL,1).select(Gear.INDUSTRIAL);
        for(var x:List.of(p,peer)){
            x.setGameMode(GameType.SURVIVAL);Profile.save(x,Profile.EMPTY.withCoins(37123).withVisited().withGear(gear,0));
        }
        MineManager.startPair(p,peer,MineLayout.Mine.IRON);
        check(Profile.of(p).round().active()&&MineManager.chamber(p)!=null&&MineManager.validLoan(p,p.getMainHandItem()),"real old pair entry + loan");
        var before=Profile.of(p);var peerBefore=Profile.of(peer);
        // Known synthetic drop quantity enters the actual old collector, not a manufactured receipt.
        int accepted=MineManager.collect(p,new LinkedHashMap<>(Map.of("minecraft:coal",7)));
        var collected=Profile.of(p);
        check(accepted==7&&collected.round().used()==before.round().used()+7&&collected.coins()==before.coins()
                &&Profile.of(peer).equals(peerBefore),"actual accepted old resource quantity; no direct/shared payout");
        MineManager.finish(p,false);MineManager.finish(peer,false);
        var post=Profile.of(p);
        check(post.round().pending()&&post.round().resources().equals(collected.round().resources())&&post.round().exitBonus()==0&&post.coins()==before.coins()
                &&post.round().payout()==Economy.payout(collected.round().baseValue(MiningConfig.prices()),collected.round().totalMultiplier()),"actual 0.48.1 receipt not yet sold");
        check(Profile.of(peer).coins()==peerBefore.coins()&&Profile.of(peer).round().payout()==0,"peer receipt no value");
        // Old schema compatibility sentinel only: do not claim earned six gems.
        InfinityService.sync(p,false,false);
        var d=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);var old=d.getCompound("mineflux_infinity_v1");
        old.putIntArray("manual",new int[]{40,0,0,0,0,0});old.putInt("mask",Infinity.POWER);
        old.putLong("until",System.currentTimeMillis()+180000);old.putUUID(NONCE,nonce);
        d.putUUID(NONCE,nonce);p.getInventory().setItem(7,new ItemStack(Items.DIAMOND,7));p.totalExperience=73;
        freezeHistoricSemantics(post,Profile.of(peer));
        capture(p,false);copyProfile(PEER,Path.of("stable-peer-profile-0481.nbt"));
    }
    private static void upgradeReceipt()throws Exception{
        var p=restore(reopen());var profile=Profile.of(p);
        var oldPending=read(HISTORIC_PENDING);var oldSold=read(HISTORIC_SOLD);var oldPeer=read(HISTORIC_PEER);
        String historicId=oldPending.getString("roundId");
        long historicPay=oldPending.getLong("payout");
        long historicBalance=Math.addExact(oldPending.getLong("coins"),historicPay);
        check(!historicId.isEmpty()&&historicPay>0&&oldPending.getInt("used")==7&&oldPending.getBoolean("pending")
                &&oldSold.getLong("coins")==historicBalance&&oldSold.getBoolean("sold")
                &&oldSold.getString("roundId").equals(historicId)&&oldSold.getLong("payout")==historicPay,
                "coherent independently frozen historic pending/sold oracle");
        // Critical: compare decoded semantics BEFORE any candidate sale, not
        // derive acceptance solely from potentially misdecoded candidate fields.
        semanticMatch(profile,reopen()?oldSold:oldPending,"owner before sale");
        var peer=new Probe(p.serverLevel(),PEER,"StablePeerQA");
        semanticMatch(Profile.of(peer),oldPeer,"historical peer");
        check(profile.round().payout()>0&&profile.round().used()==7&&(reopen()?profile.round().sold():profile.round().pending()),"historical receipt decoded by latest code");
        match(p,reopen()); // reading did not write old disk data
        // Keep normal candidate transition assertion, in addition to old oracle.
        var expected=reopen()?profile:profile.withRound(profile.round().sell(historicId)).withCoins(historicBalance);
        MineManager.sell(p,historicId);
        check(Profile.of(p).equals(expected)&&Profile.of(p).coins()==historicBalance,"sell old receipt exactly once at historical value");
        semanticMatch(Profile.of(p),oldSold,"owner after sale");
        var bytes=Files.readAllBytes(profile(OWNER));
        MineManager.sell(p,historicId);
        check(Profile.of(p).equals(expected)&&Arrays.equals(bytes,Files.readAllBytes(profile(OWNER))),"replay refuses additional money and file writes");
        semanticMatch(Profile.of(p),oldSold,"owner after replay");
        semanticMatch(Profile.of(peer),oldPeer,"peer after replay");
        check(actor(p).equals(read(file("snapshot",reopen())))&&Files.mismatch(profile(PEER),Path.of("stable-peer-profile-0481.nbt"))==-1,"old player NBT and peer intact");
        if(reopen())match(p,true);else capture(p,true);
    }
    public static void run(ServerStartedEvent e){
        try{
            server=e.getServer();phase=System.getenv("MINEFLUX_STABLE_UPGRADE_PHASE");
            nonceText=System.getenv("MINEFLUX_STABLE_UPGRADE_NONCE");nonce=UUID.fromString(nonceText);
            var cwd=Path.of(".").toRealPath();var world=System.getenv("MINEFLUX_STABLE_UPGRADE_WORLD");
            check(server.isDedicatedServer()&&world!=null&&cwd.equals(Path.of(world).toRealPath())&&cwd.getFileName().toString().equals("stable-upgrade-world")
                    &&Set.of("seed","upgrade","reopen").contains(phase)&&Files.readString(Path.of("disposable.guard")).equals(OLD+"\n"+nonceText+"\n")&&!Files.exists(markerFile(phase)),"dedicated isolated pin/nonce");
            if(!seed())check(Files.readString(markerFile("seed")).equals(marker("seed")+"\n"),"actual old run confirmed");
            if(reopen())check(Files.readString(markerFile("upgrade")).equals(marker("upgrade")+"\n"),"actual first upgrade confirmed");
            hub();if(seed())seedReceipt();else upgradeReceipt();
            check(server.saveEverything(false,true,true),"save actual world");
            String line=marker(phase);Files.writeString(markerFile(phase),line+"\n",StandardOpenOption.CREATE_NEW);
            System.out.println(line);server.halt(false);
        }catch(Exception|AssertionError ex){throw new IllegalStateException("Stable 0.48.1 direct upgrade",ex);}
    }
    private StableUpgradeSmoke(){}
}

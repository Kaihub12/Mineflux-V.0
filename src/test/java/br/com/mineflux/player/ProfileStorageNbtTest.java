package br.com.mineflux.player;

import br.com.mineflux.core.ProgressionData;
import br.com.mineflux.core.world.DiscoveryMigrationLedger;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.nbt.*;

/** Real Minecraft NBT + DFU; synthetic files and a real discovery grant, restart and duplicate. */
public final class ProfileStorageNbtTest {
    static int n;
    static void ck(boolean ok,String why){n++;if(!ok)throw new AssertionError(why);}
    interface Run{void go() throws Exception;}
    static void hold(Run run,String why)throws Exception{try{run.go();}catch(IOException|RuntimeException expected){n++;return;}throw new AssertionError(why);}
    static byte[] compressed(CompoundTag tag)throws IOException{var out=new ByteArrayOutputStream();NbtIo.writeCompressed(tag,out);return out.toByteArray();}
    static final UUID ID=UUID.fromString("08134772-9af5-47ec-95d9-1900620edd84");
    private static void benchmark(Path dir,ProfileStore.Entry first,String label)throws Exception {
        // Same small real NBT wallet and local volume; no player/tick/frame-time claim.
        var p=dir.resolve("bench-"+label+".dat");
        var f=new VerifiedProfileFile<>(p,ProfileStore.DISK_CODEC);
        var entry=f.read(()->first);long[] guarded=new long[100],prior=new long[100];
        var baseline=dir.resolve("baseline.dat");
        for(int i=0;i<120;i++){
            var n=first.with(first.profile().withCoins(1000+i));
            long t=System.nanoTime();entry=f.write(entry,n);long a=System.nanoTime()-t;
            t=System.nanoTime();var tmp=Files.createTempFile(dir,"old",".tmp");
            Files.write(tmp,ProfileStore.DISK_CODEC.encode(n));try(var c=java.nio.channels.FileChannel.open(tmp,StandardOpenOption.WRITE)){c.force(true);}
            Files.move(tmp,baseline,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);long b=System.nanoTime()-t;
            if(i>=20){guarded[i-20]=a;prior[i-20]=b;}
        }
        Arrays.sort(guarded);Arrays.sort(prior);
        System.out.printf(Locale.ROOT,"PROFILE_BENCH %s n=100 bytes=%d guarded_p50_ms=%.3f guarded_p95_ms=%.3f previous_writer_approx_p50_ms=%.3f previous_writer_approx_p95_ms=%.3f%n",
            label,Files.size(p),guarded[49]/1e6,guarded[94]/1e6,prior[49]/1e6,prior[94]/1e6);
    }
    static final class Slot{
        final VerifiedProfileFile<ProfileStore.Entry> f;VerifiedProfileFile.View<ProfileStore.Entry> v;
        Slot(Path p,ProfileStore.Entry rich)throws IOException{f=new VerifiedProfileFile<>(p,ProfileStore.DISK_CODEC);v=f.read(()->rich,t->true);}
        void next()throws IOException{v=f.write(v,v.value().with(v.value().profile().withCoins(v.value().profile().coins()+1)));}
    }
    private static void batch(Path dir, ProfileStore.Entry rich)throws Exception{
        var slots=new ArrayList<Slot>();for(int i=0;i<20;i++) slots.add(new Slot(dir.resolve("actor-"+i+".dat"),rich));
        for(int workers:List.of(1,10,20)){
            long[] times=new long[50];for(int i=0;i<60;i++){
                long t=System.nanoTime();for(int j=0;j<workers;j++)slots.get(j).next();if(i>=10)times[i-10]=System.nanoTime()-t;
            }
            Arrays.sort(times);System.out.printf(Locale.ROOT,"GUARD_BATCH writes=%d sequential shared-server-thread n=50 p50_ms=%.3f p95_ms=%.3f max_ms=%.3f%n",workers,times[24]/1e6,times[47]/1e6,times[49]/1e6);
        }
        long t=System.nanoTime();try(var pool=java.util.concurrent.Executors.newFixedThreadPool(4)){
            var jobs=new ArrayList<java.util.concurrent.Future<?>>();for(var slot:slots)jobs.add(pool.submit(()->{for(int i=0;i<10;i++)slot.next();return null;}));
            for(var x:jobs)x.get();
        }
        System.out.printf(Locale.ROOT,"GUARD_CONCURRENT n=20 synthetic-distinct-players writes=200 threads=4 total_ms=%.3f; not in-game concurrency%n",(System.nanoTime()-t)/1e6);
    }
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("mf-real-profile-codec-");
        try{
            var codec=ProfileStore.DISK_CODEC;
            var opaque=new CompoundTag();var raw=new CompoundTag();raw.putString("addon","keep exactly");raw.putLongArray("values",new long[]{8,17,21});opaque.put("other_mod",raw);
            var first=new ProfileStore.Entry(Profile.EMPTY.withCoins(11),opaque);
            Path p=dir.resolve("player.dat");
            Files.write(p,codec.encode(first));
            var store=new VerifiedProfileFile<>(p,codec);
            var original=store.read(()->{throw new AssertionError("no fallback");});
            var source=DiscoveryMigrationLedger.fresh();
            var plan=ProfileStore.preview(ID,original.value(),source,0);
            ck(plan.result().granted()==2500,"real claim reward");
            var claimed=store.write(original,plan.next());
            ck(claimed.value().extras().getCompound("other_mod").equals(raw),"opaque top field survived discovery");
            ck(claimed.value().profile().coins()==2511,"balance/claim jointly committed");
            ck(ProfileStore.account(ID,claimed.value()).claimedMask()==1,"persisted bit");
            var reopened=new VerifiedProfileFile<>(p,codec);var c=reopened.read(()->{throw new AssertionError();});
            var replay=ProfileStore.preview(ID,c.value(),source,0);ck(!replay.result().writes() && replay.result().granted()==0,"no duplicate after restart");
            var upgraded=reopened.write(c,c.value().with(c.value().profile().withVisited()));
            ck(upgraded.value().extras().equals(c.value().extras()),"ordinary write preserves stamp + unknown metadata");
            var archiveBytes=Files.readAllBytes(p.resolveSibling("player.dat.previous"));
            var archive=codec.decode(archiveBytes);
            ck(archive.equals(c.value()),"backup equal to prior stamp and progress");
            var future=c.value().extras();future.getCompound(ProfileStore.STAMP).putString("futureExtra","keep");
            var extraClaim=ProfileStore.preview(ID,new ProfileStore.Entry(c.value().profile(),future),source,1);
            ck(extraClaim.next().extras().getCompound(ProfileStore.STAMP).getString("futureExtra").equals("keep"),"nested unknown in stamp preserved");
            var damaged=Arrays.copyOf(codec.encode(first),codec.encode(first).length-3);hold(()->codec.decode(damaged),"truncated trailer");
            var bad=new CompoundTag();bad.putString("coins","invalid"); final var wrongScalar=bad; hold(()->codec.decode(compressed(wrongScalar)),"wrong NBT scalar");
            bad=new CompoundTag();bad.putString(ProfileStore.STAMP,"future");final var badStamp=bad;
            hold(()->codec.decode(compressed(badStamp)),"invalid stamp");
            var parsed=NbtIo.readCompressed(new ByteArrayInputStream(codec.encode(first)),NbtAccounter.create(1_048_576));
            parsed.put("round",new CompoundTag());hold(()->codec.decode(compressed(parsed)),"incomplete round refused");
            var defaults=new CompoundTag();defaults.putLong("coins",0);defaults.putBoolean("visited",false);defaults.putInt("tier",0);
            ck(codec.decode(compressed(defaults)).profile().equals(Profile.EMPTY),"exactly typed explicit historical defaults");
            defaults.putString("tier","0");hold(()->codec.decode(compressed(defaults)),"invalid explicit default not accepted");
            var progress=Profile.EMPTY.withProgression(new ProgressionData(5,71,2,Map.of("speed_1",1,"future_zero",0),Map.of()));
            var legacy=(CompoundTag)Profile.CODEC.encodeStart(NbtOps.INSTANCE,progress).getOrThrow();
            legacy.getCompound("progression").getCompound("skills").putInt("fortune_1",0);
            ck(codec.decode(compressed(legacy)).profile().equals(progress),"legal historical rank zero");
            var imported=new VerifiedProfileFile<>(dir.resolve("legacyattachment.dat"),codec);
            var adopted=imported.read(()->first,x->!x.profile().equals(Profile.EMPTY));
            ck(!adopted.identity().equals("-")&&Files.exists(dir.resolve("legacyattachment.dat.previous")),"nonempty historical attachment adopted before gameplay");
            Files.write(p,damaged);hold(()->reopened.write(upgraded,upgraded.value().with(Profile.EMPTY)),"cached writer refused");
            ck(Arrays.equals(Files.readAllBytes(p),damaged),"corrupt primary preserved");
            ck(Arrays.equals(archiveBytes,Files.readAllBytes(p.resolveSibling("player.dat.previous"))),"earlier backup preserved");
            var endgame=new ProfileStore.Entry(ProfileEndgameFixture.sample(),new CompoundTag());
            ck(codec.decode(codec.encode(endgame)).equals(endgame),"endgame roundtrip every field, XP, receipts, deck, presets and mastery");
            if(Boolean.getBoolean("mineflux.profileBench")){benchmark(dir,first,"small");benchmark(dir,endgame,"endgame");batch(dir,endgame);}
            System.out.println("PROFILE NBT: "+n+" real NeoForge/DFU checks passed; no client/world opened.");
        }finally{try(var walk=Files.walk(dir)){for(var f:walk.sorted(Comparator.reverseOrder()).toList())Files.delete(f);}}
    }
}

package br.com.mineflux.player;

import br.com.mineflux.core.*;
import br.com.mineflux.net.*;
import java.util.*;

/** Non-spatial parity: independent old two-stage oracle over actual runtime types. */
public final class ProfileLotContract {
    static void ck(boolean yes,String why){if(!yes)throw new AssertionError(why);}
    static Map<String,Long> oldIncrement(Map<String,Long> m,String id,long amount){
        var copy=new HashMap<>(m);copy.put(id,Economy.saturatedAdd(copy.getOrDefault(id,0L),amount));return Map.copyOf(copy);
    }
    static Profile oldMastery(Profile before,Profile after,int accepted,boolean manual){
        Gear g=Gear.byId(after.round().toolId());
        if(!manual||g==null||after.round().toolLevel()<1||accepted<=0)return after;
        long value=0;
        for(var e:after.round().resources().entrySet()){
            int gain=Math.max(0,e.getValue()-before.round().resources().getOrDefault(e.getKey(),0));
            value=Economy.saturatedAdd(value,Economy.saturatedMultiply(Economy.PRICES.getOrDefault(e.getKey(),0L),gain));
        }
        return after.withMastery(after.gear(),oldIncrement(after.masteryBlocks(),g.id,1),oldIncrement(after.masteryOres(),g.id,accepted),
                oldIncrement(after.masteryFlux(),g.id,Math.max(0,value)));
    }
    static final class FileSlot{
        final VerifiedProfileFile<ProfileStore.Entry> file;VerifiedProfileFile.View<ProfileStore.Entry> view;
        FileSlot(java.nio.file.Path dir,String name,Profile profile)throws Exception{
            file=new VerifiedProfileFile<>(dir.resolve(name+".dat"),ProfileStore.DISK_CODEC);
            view=file.read(()->new ProfileStore.Entry(profile,new net.minecraft.nbt.CompoundTag()),entry->true);
        }
        void save(Profile p)throws Exception{view=file.write(view,view.value().with(p));}
    }
    // Actual forced journal I/O with the SAME progression, receipt and final mastery in both paths.
    static void benchmark()throws Exception{
        var dir=java.nio.file.Files.createTempDirectory("mineflux-lot-bench-");
        try{
            var profile=ProfileEndgameFixture.sample();
            var initial=profile.withRound(new MiningRound("long-qa-lot",0,1,Long.MAX_VALUE,100000,1.2,1.1,Map.of(),-1,0,false,Gear.QUANTUM.id,5));
            for(int players:new int[]{1,10,20}){
                var old=new ArrayList<FileSlot>();var merged=new ArrayList<FileSlot>();
                for(int i=0;i<players;i++){
                    old.add(new FileSlot(dir,"old-"+players+"-"+i,initial));merged.add(new FileSlot(dir,"new-"+players+"-"+i,initial));
                }
                long[][] data=new long[2][70];
                for(int n=0;n<90;n++){
                    long[] times={0,0};
                    for(int step=0;step<2;step++){
                        int variant=(n+step)%2;var slots=variant==0?old:merged;long started=System.nanoTime();
                        for(var slot:slots){
                            var before=slot.view.value().profile();
                            var round=before.round().collect(Map.of("minecraft:coal",3,"minecraft:iron_ore",2),10);
                            int accepted=round.used()-before.round().used();
                            var grant=ProgressionService.planMining(before,accepted,round.mine(),CardAlbum.EMPTY,1);
                            var receipt=grant.profile().withRound(round);
                            if(variant==0){slot.save(receipt);slot.save(oldMastery(before,receipt,accepted,true));}
                            else slot.save(GearMasteryService.creditLot(before,receipt,accepted,true));
                        }
                        times[variant]=System.nanoTime()-started;
                    }
                    for(int i=0;i<players;i++)ck(old.get(i).view.value().equals(merged.get(i).view.value()),"benchmark states equal");
                    if(n>=20)for(int v=0;v<2;v++)data[v][n-20]=times[v];
                }
                Arrays.sort(data[0]);Arrays.sort(data[1]);
                System.out.printf(Locale.ROOT,"LOT I/O actors=%d old_commits=%d new_commits=%d n=70 old_p50=%.3f old_p95=%.3f old_max=%.3f new_p50=%.3f new_p95=%.3f new_max=%.3f (ms; synthetic same-thread, real forced files)%n",
                    players,players*2,players,data[0][34]/1e6,data[0][66]/1e6,data[0][69]/1e6,data[1][34]/1e6,data[1][66]/1e6,data[1][69]/1e6);
            }
        }finally{try(var walk=java.nio.file.Files.walk(dir)){for(var p:walk.sorted(Comparator.reverseOrder()).toList())java.nio.file.Files.delete(p);}}
    }
    public static void main(String[] args)throws Exception{
        int checked=0;var random=new Random(0xff421100);
        for(int i=0;i<2048;i++){
            var g=Gear.values()[i%Gear.values().length];var active=i%11!=0;int lvl=i%7==0?0:1+i%5;
            var r=new MiningRound("fixture",i%8,1,5000,3+i%40,1,1,Map.of("minecraft:coal",2),active?-1:1,0,false,
                i%13==0?"":g.id,lvl);
            int level=1+i%61;long exp=ProgressionCatalog.experienceForNextLevel(level)-1;
            var p=Profile.EMPTY.withProgression(new ProgressionData(level,Math.max(0,exp),0,Map.of(),Map.of())).withCoins(i%19==0?Long.MAX_VALUE-5:997+i)
                    .withMastery(GearLoadout.EMPTY.withLevel(g,1).select(g),Map.of(g.id, i%17==0?Long.MAX_VALUE:3L),
                            Map.of(g.id,i%23==0?Long.MAX_VALUE:7L),Map.of(g.id,i%29==0?Long.MAX_VALUE:1000L)).withRound(r);
            var lot=new HashMap<String,Integer>();lot.put("minecraft:coal",random.nextInt(8));lot.put("minecraft:iron_ore",random.nextInt(12));
            lot.put("unknown:addon",99);var result=r.collect(lot,i%31==0?5000:10);
            int accepted=result.used()-r.used();boolean manual=i%3!=0;
            double multiplier=.25+(i%12)*.25;
            long xp=accepted<=0?0:Balance.miningExperience(accepted,result.mine(),multiplier);
            var gain=p.progression().gainExperience(xp);
            var oldAfter=p.withCoins(Economy.saturatedAdd(p.coins(),gain.rewardCoins())).withProgression(gain.state()).withRound(result);
            var old=oldMastery(p,oldAfter,accepted,manual);
            var grant=ProgressionService.planMining(p,accepted,result.mine(),CardAlbum.EMPTY,multiplier);
            var merged=GearMasteryService.creditLot(p,grant.profile().withRound(result),accepted,manual);
            ck(old.equals(merged),"field mismatch "+i);ck(grant.rewardCoins()==gain.rewardCoins()&&grant.levels()==gain.levels(),"feedback mismatch "+i);
            ck(ProfileStore.DISK_CODEC.decode(ProfileStore.DISK_CODEC.encode(new ProfileStore.Entry(merged,new net.minecraft.nbt.CompoundTag()))).profile().equals(old),"real codec "+i);checked+=3;
        }
        if(Boolean.getBoolean("mineflux.lotBench"))benchmark();
        System.out.println("LOT CONTRACT: "+checked+" exact comparisons (old two-commit semantics, caps, XP, mastery, real NBT).");
    }
}

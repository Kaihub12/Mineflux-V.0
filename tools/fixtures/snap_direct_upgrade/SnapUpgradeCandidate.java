package br.com.mineflux.mine;
import br.com.mineflux.ascension.AscensionSave;
import br.com.mineflux.ascension.AscensionService;
import br.com.mineflux.core.Economy;
import br.com.mineflux.guardian.GuardianSave;
import br.com.mineflux.trial.InfinityTrialSave;
import br.com.mineflux.player.Profile;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class SnapUpgradeCandidate {
    private static boolean active;
    private static void check(boolean b,String m){SnapUpgradeWorlds.check(b,m);}
    public static void start(ServerStartedEvent e){
        try{SnapUpgradeWorlds.start(e.getServer());
            check(!SnapUpgradeWorlds.seed(),"candidate phase");active=true;
        }catch(Exception x){throw new IllegalStateException(x);}
    }
    private static void readOnly(ServerPlayer p){
        var before=p.getPersistentData().copy();
        check(!SnapUpgradeWitness.persisted(p).contains(AscensionSave.KEY)
            &&AscensionSave.supported(p.getPersistentData())&&AscensionSave.proofs(p.getPersistentData())==0
            &&!AscensionService.engaged(p)&&!AscensionService.busy(SnapUpgradeWorlds.sanctuary)
            &&before.equals(p.getPersistentData()),"Ascension absent in old save, reading does not write/arm");
    }
    public static void tick(ServerTickEvent.Post e){
        if(!active||e.getServer()!=SnapUpgradeWorlds.server)return;
        try{
            if(!SnapUpgradeWorlds.awaitReady())return;active=false;
            boolean reopened="3".equals(SnapUpgradeWorlds.phase);
            var owner=SnapUpgradeWitness.restore("owner",reopened);var peer=SnapUpgradeWitness.restore("peer",reopened);
            var prior=Profile.of(owner);var peerPrior=Profile.of(peer);
            var oldPending=SnapUpgradeWorlds.read(SnapUpgradeWitness.HISTORIC_PENDING,1024L*1024);
            var oldSold=SnapUpgradeWorlds.read(SnapUpgradeWitness.HISTORIC_SOLD,1024L*1024);
            var oldPeer=SnapUpgradeWorlds.read(SnapUpgradeWitness.HISTORIC_PEER,1024L*1024);
            String historicId=oldPending.getString("roundId");
            long historicPay=oldPending.getLong("payout"),historicBalance=Math.addExact(oldPending.getLong("coins"),historicPay);
            check(!historicId.isEmpty()&&historicPay>0&&oldPending.getInt("used")==oldPending.getInt("capacity")
                    &&oldPending.getInt("used")>0&&oldPending.getBoolean("pending")&&oldSold.getLong("coins")==historicBalance
                    &&oldSold.getBoolean("sold")&&oldSold.getString("roundId").equals(historicId)
                    &&oldSold.getLong("payout")==historicPay,"coherent independently frozen historic pending/sold oracle");
            SnapUpgradeWitness.semanticMatch(prior,reopened?oldSold:oldPending,"owner before sale");
            SnapUpgradeWitness.semanticMatch(peerPrior,oldPeer,"historical peer");
            for(var p:java.util.List.of(owner,peer))readOnly(p);
            SnapUpgradeWitness.profileMatches("owner",owner,reopened);SnapUpgradeWitness.profileMatches("peer",peer,reopened);
            check(GuardianSave.seals(owner.getPersistentData())==1&&InfinityTrialSave.routes(owner.getPersistentData())==1
                    &&SnapUpgradeWitness.infinity(owner).getLong("until")>0,"old seals, medals and actual cooldown preserved");
            check(prior.round().used()==prior.round().capacity()&&prior.round().payout()>0&&!prior.round().active(),"historical receipt kept");
            check(!peerPrior.round().active()&&peerPrior.round().payout()==0,"peer receipt kept");
            SnapUpgradeWitness.checkMinedWorld(owner.serverLevel());
            // No live chamber or prior WAVES after restart; run actual production
            // advance (not mocked) and show no replay/resource/coin/NBT change.
            check(MineManager.chamber(owner)==null&&MineManager.chamber(peer)==null,"no old runtime chamber after restart");
            InfinityService.advance(owner);InfinityService.advance(peer);
            check(Profile.of(owner).equals(prior)&&Profile.of(peer).equals(peerPrior),"no old cast reward after restart");
            SnapUpgradeWitness.sameActor("owner",owner,reopened);SnapUpgradeWitness.sameActor("peer",peer,reopened);
            check(reopened?prior.round().sold():prior.round().pending(),"receipt state before replay");
            var expected=reopened?prior:prior.withRound(prior.round().sell(historicId)).withCoins(historicBalance);
            MineManager.sell(owner,historicId);
            check(Profile.of(owner).equals(expected)&&Profile.of(owner).coins()==historicBalance&&Profile.of(peer).equals(peerPrior),"legitimate sale exactly once at historical value");
            SnapUpgradeWitness.semanticMatch(Profile.of(owner),oldSold,"owner after sale");
            var once=java.nio.file.Files.readAllBytes(SnapUpgradeWitness.profile(owner));
            MineManager.sell(owner,historicId);
            check(Profile.of(owner).equals(expected)&&Profile.of(peer).equals(peerPrior)
                    &&java.util.Arrays.equals(once,java.nio.file.Files.readAllBytes(SnapUpgradeWitness.profile(owner))),"duplicate sale refused without another profile write");
            SnapUpgradeWitness.semanticMatch(Profile.of(owner),oldSold,"owner after replay");
            SnapUpgradeWitness.semanticMatch(Profile.of(peer),oldPeer,"peer after replay");
            for(var p:java.util.List.of(owner,peer))readOnly(p);
            SnapUpgradeWitness.sameActor("owner",owner,reopened);SnapUpgradeWitness.sameActor("peer",peer,reopened);
            SnapUpgradeWitness.checkMinedWorld(owner.serverLevel());
            SnapUpgradeWitness.profileMatches("peer",peer,reopened);
            if(reopened)SnapUpgradeWitness.profileMatches("owner",owner,true);
            else {SnapUpgradeWitness.snapshot("owner",owner,true);SnapUpgradeWitness.snapshot("peer",peer,true);}
            SnapUpgradeWorlds.finish();e.getServer().halt(false);
        }catch(Exception|AssertionError x){throw new IllegalStateException("Snap direct migration",x);}
    }
}

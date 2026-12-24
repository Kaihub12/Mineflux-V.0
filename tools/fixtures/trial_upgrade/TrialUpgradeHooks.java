package br.com.mineflux.sanctuary;

import br.com.mineflux.trial.world.TrialWorld;
import br.com.mineflux.trial.TrialService;
import br.com.mineflux.hub.HubManager;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Candidate-only adapter for the historical oracle. No bypass to session admission or result. */
public final class TrialUpgradeHooks {
    private static ServerLevel level;
    private static TrialUpgradeSmoke.Probe actor;
    private static int readyChecks,returnTicks;
    private static boolean scheduled,reopenedOutsideReady;
    private static void check(boolean c,String m){TrialUpgradeSmoke.check(c,m);}
    private static void stranded()throws Exception{
        actor=TrialUpgradeSmoke.oldPlayer(level);
        actor.moveTo(15.5,65,4.5,0,0);actor.setOnGround(true);actor.tickCount=100;
        level.addNewPlayer(actor);
        check(TrialService.inTrial(actor)&&!TrialService.engaged(actor),"reopened actor unexpectedly has live session");
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(actor));
        returnTicks=0;
    }
    private static boolean returned()throws Exception{
        if(TrialService.inTrial(actor)){check(++returnTicks<=300,"stranded synthetic actor did not return within 300 server ticks");return false;}
        check(actor.attempts==1&&actor.destination!=null&&actor.feet!=null&&actor.serverLevel()==actor.destination,
                "stranded synthetic actor did not receive a unique physical return");
        check(actor.destination.dimension().equals(SanctuaryWorld.LEVEL)||actor.destination.dimension().equals(HubManager.HUB)
                ||actor.destination==TrialUpgradeSmoke.server.overworld(),"return into protected mine, foreign world or trial");
        var dest=actor.destination;var pos=actor.feet;
        check(dest.getBlockState(pos.below()).isFaceSturdy(dest,pos.below(),Direction.UP)
                &&dest.isEmptyBlock(pos)&&dest.isEmptyBlock(pos.above())
                &&dest.getBlockState(pos.below()).getFluidState().isEmpty(),"actual return coordinates unsafe");
        check(!TrialService.engaged(actor),"recovery allocated a lease");
        TrialUpgradeSmoke.checkHistory(actor);
        System.out.println("TRIAL_UPGRADE_RETURN_OK "+TrialUpgradeSmoke.phase+" "+dest.dimension()+" "+pos+" server-side synthetic transfer, no human client");
        actor.serverLevel().removePlayerImmediately(actor,Entity.RemovalReason.DISCARDED);actor=null;return true;
    }
    private static void schedule(){
        var srv=TrialUpgradeSmoke.server;check(TrialWorld.ensureScheduled(srv),"new world could not be scheduled");scheduled=true;
        if(TrialUpgradeSmoke.phase.equals("reopen"))check(TrialWorld.status(srv).equals("VERIFYING"),"completed new arena rebuilt instead of reverified");
    }
    public static void begin()throws Exception{
        var srv=TrialUpgradeSmoke.server;level=srv.getLevel(TrialWorld.DIMENSION);check(level!=null,"new dimension missing from registry");
        if(TrialUpgradeSmoke.phase.equals("reopen")){reopenedOutsideReady=true;stranded();}
        else schedule();
    }
    public static boolean step()throws Exception{
        var srv=TrialUpgradeSmoke.server;
        if(actor!=null){if(!returned())return false;if(reopenedOutsideReady){reopenedOutsideReady=false;schedule();}}
        check(scheduled,"new arena never scheduled");var state=TrialWorld.status(srv);
        check(!state.equals("HELD"),"legitimate new dimension held");
        if(TrialUpgradeSmoke.phase.equals("reopen"))check(state.equals("VERIFYING")||state.equals("READY"),"new arena silently rebuilt: "+state);
        if(!TrialWorld.isReady(srv))return false;
        if(++readyChecks==1){
            check(TrialWorld.digest()!=null&&!TrialWorld.digest().isEmpty(),"runtime geometry has no digest");
            var path=java.nio.file.Path.of("trial-world-digest");
            if(TrialUpgradeSmoke.phase.equals("upgrade"))java.nio.file.Files.writeString(path,TrialWorld.digest(),java.nio.file.StandardOpenOption.CREATE_NEW);
            else check(java.nio.file.Files.readString(path).equals(TrialWorld.digest()),"new arena digest changed on reopen");
            stranded();return false;
        }
        check(TrialWorld.lastOperations(level)==0,"arena is rewriting when READY");
        return readyChecks>=20;
    }
}

package br.com.mineflux.client;

import br.com.mineflux.core.PowerField;
import br.com.mineflux.core.SnapClientLedger;
import br.com.mineflux.core.SnapField;
import br.com.mineflux.core.SnapMotion;
import br.com.mineflux.core.SnapWire;
import br.com.mineflux.mine.MineManager;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Client-only renderer of the S2C Estalo session. No target selection, world mutation,
 * camera/postprocessing, sound creation or private data on observers. */
public final class SnapCastView {
    private static final SnapClientLedger ledger=new SnapClientLedger();
    private static final SnapClientLedger.DispatchGate gate=new SnapClientLedger.DispatchGate();
    private static Object connection,level,playerIdentity;
    private static UUID boundRound,boundPlayer;
    private static String roundToken;
    private static UUID parsedRound;
    private static long serial,suppressedCeremony;
    private static SnapField.V releaseWrist;
    private static boolean moving;

    private static UUID currentRound(){
        var state=ClientHandlers.mining;
        String id=state==null || !state.round().active()?null:state.round().id();
        if(!Objects.equals(id,roundToken)){
            roundToken=id;parsedRound=null;
            if(id!=null){try{parsedRound=SnapWire.roundUuid(id);}catch(IllegalArgumentException ignored){}}
        }
        return parsedRound;
    }
    private static boolean bind(Minecraft mc){
        var p=mc.player;var w=mc.level;var c=mc.getConnection();
        UUID actor=p==null?null:p.getUUID(), round=currentRound();
        boolean eligible=w!=null && p!=null && c!=null && w.dimension().equals(MineManager.MINES)
                && p.isAlive() && !p.isSpectator() && !p.isCreative() && round!=null;
        gate.publish(c,w,p,round,eligible);
        boolean show=eligible && GemTrace.limit(mc)>0 && mc.getCameraEntity()==p && !p.isInvisible();
        if(connection!=c || level!=w || playerIdentity!=p || !Objects.equals(boundRound,round)||!Objects.equals(boundPlayer,actor)){
            // The same UUID in a cloned player is a new life. Clear session state while
            // preserving this connection's highest serial and rejecting its old queued callbacks.
            ledger.bind(c,w,actor,round,false,false,w==null?0:w.getGameTime());
            resetPose();suppressedCeremony=0;
        }
        connection=c;level=w;playerIdentity=p;boundRound=round;boundPlayer=actor;moving=show;
        ledger.bind(c,w,actor,round,eligible,show,w==null?0:w.getGameTime());
        if(serial!=ledger.serial()){resetPose();serial=ledger.serial();}
        if(!show && serial!=0)suppressedCeremony=serial;
        return eligible;
    }
    private static void resetPose(){releaseWrist=null;serial=0;}
    static void tick(Minecraft mc){bind(mc);}
    static void reset(){
        gate.clear();
        ledger.bind(null,null,null,null,false,false,0);
        connection=level=playerIdentity=null;boundRound=boundPlayer=null;roundToken=null;parsedRound=null;
        resetPose();suppressedCeremony=0;moving=false;
    }
    /** Runs on the network thread. Never call IPayloadContext.player() here: NeoForge
     * throws if the client player is already gone. Only read the volatile game-thread ticket. */
    public static void enqueue(SnapWire.Message packet,Object listener,java.util.function.Consumer<Runnable> gameQueue){
        var ticket=gate.capture(listener);
        if(ticket!=null)gameQueue.accept(()->receive(packet,ticket));
    }
    private static void receive(SnapWire.Message packet,SnapClientLedger.DispatchGate.Ticket ticket){
        var mc=Minecraft.getInstance();
        // Reconcile lifecycle first in case a change happened before the ordinary post-tick.
        if(!bind(mc) || mc.level==null || !gate.isCurrent(ticket))return;
        if(ledger.receiveFrom(packet,ticket.connection(),ticket.level(),mc.level.getGameTime())){
            if(serial!=ledger.serial()){resetPose();serial=ledger.serial();}
            if(!moving && serial!=0)suppressedCeremony=serial;
        }
    }
    static int confirmedEffects(Minecraft mc){
        if(mc.level==null || mc.player==null || connection!=mc.getConnection() || level!=mc.level
                || playerIdentity!=mc.player || !moving || serial==suppressedCeremony)return 0;
        var start=ledger.ceremony(mc.level.getGameTime());
        return start==null?0:start.effects();
    }
    static boolean visible(Minecraft mc){
        return moving && mc.level!=null && level==mc.level && (
                ledger.liveCount()>0 || (serial!=suppressedCeremony && ledger.ceremony(mc.level.getGameTime())!=null));
    }
    static int render(RenderLevelStageEvent event,int residual){
        var mc=Minecraft.getInstance();
        if(residual<=0 || !bind(mc) || !visible(mc))return 0;
        long now=mc.level.getGameTime();
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var start=ledger.ceremony(now);
        double age=ledger.ceremonyAge(now,partial);
        final int available=Math.min(PowerField.MAX,Math.max(0,residual));
        final int[] spent={0};
        var camera=event.getCamera();
        var eye=camera.getPosition();
        boolean low=CastFieldView.frameLimit(mc)<PowerField.MAX;
        PowerFieldRenderer.receipts(event,out->{
            // The ceremonial energy cannot yield even one ash sprite. All dust is delegated
            // to ledger.draw below, with the remainder of this single shared geometry quota.
            if(start!=null && serial!=suppressedCeremony && !mc.player.isUsingItem() && mc.player.getOffhandItem().isEmpty()
                    && mc.level.hasChunkAt(new BlockPos(start.origin().x(),start.origin().y(),start.origin().z()))){
                var source=GemTrace.wrist(camera);
                var face=atFace(start);
                var hand=new SnapField.V(source.x,source.y,source.z);
                if(age>=SnapMotion.CONTACT && releaseWrist==null)releaseWrist=hand;
                // When confirmed cells are alive, reserve >= half for them, even on low detail.
                int give=ledger.liveCount()>0?available/2:available;
                if(give>0)
                    spent[0]+=SnapField.draw(releaseWrist==null?hand:releaseWrist,face,age,start.effects(),give,false,low,out);
            }
            spent[0]+=ledger.draw(now,partial,available-spent[0],(x,y,z,t,quota)->{
                // Reject distant/unloaded positions without asking the chunk source to create chunks.
                var cell=new BlockPos(x,y,z);
                if(eye.distanceToSqr(x+.5,y+.5,z+.5)>18*18 || !mc.level.hasChunkAt(cell))return 0;
                return SnapMotion.acceptedAsh(x,y,z,t,quota,true,false,
                    (dx,dy,dz,rgbRadius,color,alpha,kind,angle)->
                        out.sprite(x+.5+dx,y+.5+dy,z+.5+dz,rgbRadius,color,alpha,kind,angle));
            });
        });
        return spent[0];
    }
    private static SnapField.V atFace(SnapWire.Start start){
        var p=start.origin();double x=p.x()+.5,y=p.y()+.5,z=p.z()+.5;
        switch(start.face()){
            case 0 -> y-=.54; case 1 -> y+=.54;
            case 2 -> z-=.54; case 3 -> z+=.54;
            case 4 -> x-=.54; case 5 -> x+=.54;
            default -> throw new IllegalArgumentException("face");
        }
        return new SnapField.V(x,y,z);
    }
    private SnapCastView(){}
}


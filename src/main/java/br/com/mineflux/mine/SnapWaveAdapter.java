package br.com.mineflux.mine;

import br.com.mineflux.core.SnapAcceptedBatch;
import br.com.mineflux.core.SnapServerEnvelope;
import br.com.mineflux.core.SnapWire;
import br.com.mineflux.net.SnapNet;
import br.com.mineflux.player.Profile;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;

/** Server-only cosmetic observer of the existing action-8 wave.
 * No world writes, rewards, authorization, resource changes, extra destroys,
 * player persistence, or request authority. Positive DERIVED collection and
 * successful vanilla GameMode.destroyBlock in one synchronous call must intersect.
 */
final class SnapWaveAdapter {
    private static final AtomicLong SERIAL=new AtomicLong();
    // Context exists only while GearMining.breakActive is executing on this thread.
    // Restore a previous context on return to avoid contaminating nested events.
    private static final ThreadLocal<Attempt> ACTIVE=new ThreadLocal<>();
    private static long nextSerial(){
        while(true){long last=SERIAL.get();if(last==Long.MAX_VALUE)return 0;
            if(SERIAL.compareAndSet(last,last+1))return last+1;}
    }
    private record Attempt(ServerPlayer actor,Session session,SnapAcceptedBatch ledger,
                           MineManager.Chamber chamber){}
    static final class Session {
        final SnapAcceptedBatch.Scope scope;
        final SnapServerEnvelope envelope;
        final int started;
        final Object mine, powers;
        final int x;
        boolean closed;
        Session(SnapAcceptedBatch.Scope scope,SnapServerEnvelope envelope,int started,MineManager.Chamber chamber){
            this.scope=scope;this.envelope=envelope;this.started=started;
            mine=chamber.mine();powers=chamber.powers();x=chamber.x();
        }
        int age(ServerPlayer player){return (int)Math.clamp((long)player.tickCount-started,0,Integer.MAX_VALUE);}
        boolean sameRoom(MineManager.Chamber chamber){
            // Chamber is a record that can be replaced by updateDynamics/regeneration;
            // match stable room identity and the actor's existing per-round powers.
            return chamber!=null&&chamber.mine()==mine&&chamber.x()==x&&chamber.powers()==powers;
        }
        SnapAcceptedBatch.Scope receiptScope(ServerPlayer p,String round){
            return new SnapAcceptedBatch.Scope(p.getUUID(),round,p.serverLevel(),scope.castSerial());
        }
        boolean valid(ServerPlayer p,MineManager.Chamber chamber,String round){
            if(closed||!sameRoom(chamber))return false;
            try{
                var current=Profile.of(p).round();
                // Do NOT reject a proven final collection merely because it filled the
                // bag. Capacity/time/loan/etc remain the existing next-wave gates.
                return p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&MineManager.inMines(p)
                        &&chamber.contains(p)&&current.active()&&round.equals(current.id())
                        &&scope.matches(receiptScope(p,round));
            }catch(RuntimeException malformed){return false;}
        }
        void end(ServerPlayer p,boolean cancelled){
            if(closed)return;
            closed=true;
            try{
                if(!scope.actor().equals(p.getUUID()))return;
                int age=age(p);
                // Network window is presentation-only. Do not change wave timing.
                send(p,envelope.finish(Math.min(SnapWire.END_AGE,age),cancelled||age<SnapWire.CONTACT||age>SnapWire.END_AGE));
            }catch(RuntimeException ignored){/* a cosmetic failure cannot affect mining */}
        }
    }
    /** Called only AFTER the server has accepted action 8, effects, target and cooldown. */
    static Session begin(ServerPlayer p,MineManager.Chamber chamber,String round,BlockPos center,Direction face,int effects,int started){
        try{
            long cast=nextSerial();if(cast==0)return null;
            var scope=new SnapAcceptedBatch.Scope(p.getUUID(),round,p.serverLevel(),cast);
            var key=new SnapWire.Key(cast,p.getUUID(),SnapWire.roundUuid(round));
            var start=new SnapWire.Start(key,point(center),wireFace(face),effects);
            var session=new Session(scope,new SnapServerEnvelope(start),started,chamber);
            if(!session.valid(p,chamber,round))return null;
            return send(p,session.envelope.begin())?session:null;
        }catch(RuntimeException invalid){return null;}
    }
    private static int wireFace(Direction f){return switch(f){
        case DOWN->0; case UP->1; case NORTH->2; case SOUTH->3; case WEST->4; case EAST->5;
    };}
    private static SnapWire.Point point(BlockPos p){return new SnapWire.Point(p.getX(),p.getY(),p.getZ());}
    private static boolean send(ServerPlayer p,SnapWire.Message message){
        if(message==null)return false;
        try{SnapNet.send(p,message);return true;}
        catch(RuntimeException ignored){return false;}
    }
    /** Listener for the EXACT event MineEvents emits after a positive accepted collection. */
    static void collection(MiningResultEvent event){
        var attempt=ACTIVE.get();
        if(attempt==null||attempt.session.closed||attempt.actor!=event.miner
                ||!attempt.session.scope.actor().equals(event.player)
                ||event.origin!=MiningResultEvent.Origin.DERIVED||event.accepted<=0
                ||!GearMining.derived(event.miner))return;
        try {
            var live=MineManager.chamber(event.miner);
            if(!attempt.session.valid(event.miner,live,event.roundId)
                    ||live.cycle()!=attempt.chamber.cycle())return;
            attempt.ledger.collection(attempt.session.receiptScope(event.miner,event.roundId),
                    event.position.asLong(),true,event.accepted);
        }catch(RuntimeException ignored){/* fail closed; never break the original collection */}
    }
    /** Only the snap wave calls this method; legacy non-snap powers keep their original traces. */
    static void breakBatch(ServerPlayer p,MineManager.Chamber chamber,String round,List<BlockPos> candidates,
                           Session session,boolean last){
        if(session==null||!session.valid(p,chamber,round)){
            if(session!=null)session.end(p,true);
            GearMining.breakActive(p,chamber,candidates,0);
            return;
        }
        SnapAcceptedBatch ledger;
        try{
            ledger=new SnapAcceptedBatch(session.scope,candidates.stream().map(BlockPos::asLong).toList());
        }catch(RuntimeException invalid){
            session.end(p,true);
            GearMining.breakActive(p,chamber,candidates,0);
            return;
        }
        Attempt previous=ACTIVE.get();
        Attempt attempt=new Attempt(p,session,ledger,chamber);
        ACTIVE.set(attempt);
        boolean finished=false;
        try{
            // Keep original eligibility, GameMode, event ordering, cap and breakpoint
            // exactly intact; gem=0 removes ONLY the old ALL Trace for action eight.
            GearMining.breakActive(p,chamber,candidates,0,removed->{
                if(ACTIVE.get()!=attempt||session.closed)return;
                try{
                    var live=MineManager.chamber(p);
                    if(session.valid(p,live,round)&&live.cycle()==chamber.cycle())
                        ledger.removal(session.receiptScope(p,round),removed.asLong());
                }catch(RuntimeException ignored){/* fail closed */}
            });
            finished=true;
        }finally{
            // Close the synchronous observation window even on abnormal return.
            if(previous==null)ACTIVE.remove();else ACTIVE.set(previous);
            if(!finished){ledger.abort();session.end(p,true);}
        }
        try{
            var live=MineManager.chamber(p);
            if(!session.valid(p,live,round)||live.cycle()!=chamber.cycle()){
                ledger.abort();session.end(p,true);return;
            }
            List<Long> proven=ledger.seal(session.receiptScope(p,round));
            if(!proven.isEmpty()){
                var points=new ArrayList<SnapWire.Point>(proven.size());
                for(long pos:proven)points.add(point(BlockPos.of(pos)));
                var packet=session.envelope.accept(session.age(p),points);
                if(packet!=null&&!send(p,packet)){session.end(p,true);return;}
            }
            if(last)session.end(p,false);
        }catch(RuntimeException invalid){ledger.abort();session.end(p,true);}
    }
    /** Covers cancellation reentrant during the last batch, which the original wave
     * removes from WAVES before calling GearMining. Explicitly no compensation. */
    static void cancelCurrent(ServerPlayer p){
        var attempt=ACTIVE.get();
        if(attempt!=null&&attempt.actor==p){attempt.ledger.abort();attempt.session.end(p,true);}
    }
    private SnapWaveAdapter(){}
}

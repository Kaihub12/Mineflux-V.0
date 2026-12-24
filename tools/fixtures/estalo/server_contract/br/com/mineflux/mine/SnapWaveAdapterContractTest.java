package br.com.mineflux.mine;
import br.com.mineflux.core.SnapWire;
import br.com.mineflux.net.SnapNet;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
/** Actual adapter class and actual pure ledger/wire classes against deterministic
 * Minecraft boundary stubs. Does NOT claim live game/NeoForge tests. */
public final class SnapWaveAdapterContractTest {
 static final BlockPos CENTER=new BlockPos(1024,52,-2);
 static final int REQUIRED=1|4|8|32;
 static void need(boolean condition,String label){if(!condition)throw new AssertionError(label);}
 static void clear(){SnapNet.sent.clear();GearMining.calls=0;GearMining.lastGem=-1;GearMining.driver=null;SnapNet.fail=false;}
 static SnapWaveAdapter.Session begin(ServerPlayer p,int effects){return SnapWaveAdapter.begin(p,p.chamber,p.round,CENTER,Direction.NORTH,effects,p.tickCount);}
 static BlockPos offset(int x,int y,int z){return new BlockPos(CENTER.x()+x,CENTER.y()+y,CENTER.z()+z);}
 static void collect(ServerPlayer p,String round,BlockPos pos,int accepted,MiningResultEvent.Origin origin){
  SnapWaveAdapter.collection(new MiningResultEvent(p,round,pos,accepted,origin));
 }
 static void positive(ServerPlayer p,BlockPos pos){collect(p,p.round,pos,1,MiningResultEvent.Origin.DERIVED);}
 static List<SnapWire.Message> messages(){return SnapNet.sent.stream().map(SnapNet.Delivery::message).toList();}
 static SnapWire.Batch batch(){return messages().stream().filter(m->m instanceof SnapWire.Batch).map(m->(SnapWire.Batch)m).findFirst().orElseThrow();}
 static List<SnapWire.Batch> batches(){return messages().stream().filter(m->m instanceof SnapWire.Batch).map(m->(SnapWire.Batch)m).toList();}
 static SnapWire.End end(){return messages().stream().filter(m->m instanceof SnapWire.End).map(m->(SnapWire.End)m).findFirst().orElseThrow();}
 static void run(ServerPlayer p,List<BlockPos> points,SnapWaveAdapter.Session s,boolean last){
  SnapWaveAdapter.breakBatch(p,p.chamber,p.round,points,s,last);
 }
 public static void main(String[] args)throws Exception{
  clear();ServerPlayer p=new ServerPlayer(),foreign=new ServerPlayer();
  var s=begin(p,REQUIRED);need(s!=null,"begin");
  var start=(SnapWire.Start)messages().getFirst();
  need(start.effects()==REQUIRED&&start.face()==2&&start.origin().equals(new SnapWire.Point(CENTER.x(),CENTER.y(),CENTER.z())),"face/actual effect/center");
  need(GearMining.calls==0,"start cannot mine");
  var a=offset(0,0,0);var b=offset(1,0,0);var c=offset(2,0,0);var d=offset(3,0,0);var e=offset(4,0,0);var f=offset(5,0,0);
  p.tickCount=18;String properRound=p.round;
  GearMining.driver=(actor,targets,removed)->{
   positive(actor,a);positive(actor,a);removed.accept(a);removed.accept(a); // duplicate callbacks harmless
   positive(actor,b); // accepted but no destroy success
   removed.accept(c); // success but never accepted
   collect(actor,properRound,d,0,MiningResultEvent.Origin.DERIVED);removed.accept(d);
   collect(actor,properRound,e,1,MiningResultEvent.Origin.MANUAL);removed.accept(e);
   collect(foreign,properRound,f,2,MiningResultEvent.Origin.DERIVED);
   foreign.uuid=actor.uuid;collect(foreign,properRound,f,2,MiningResultEvent.Origin.DERIVED);removed.accept(f);
   collect(actor,"wrong-round",f,2,MiningResultEvent.Origin.DERIVED);
   Object level=actor.level;actor.level=new Object();positive(actor,f);actor.level=level;
   positive(actor,offset(-1,0,0));removed.accept(offset(-1,0,0)); // not in expected batch
  };
  run(p,List.of(a,b,c,d,e,f),s,true);
  need(GearMining.calls==1&&GearMining.lastGem==0,"one original gear invocation, no Trace ALL");
  need(batch().count()==1&&batch().offset(0)==SnapWire.offset(0,0,0),"intersection only");
  need(!end().cancelled()&&end().age()==18,"end after batch");int emitted=messages().size();
  positive(p,b);need(messages().size()==emitted,"late event");
  s.end(p,true);need(messages().size()==emitted,"no duplicated end");
  for(var delivery:SnapNet.sent)need(delivery.recipient()==p,"owner only");
  // Exact original candidate budget: 172, no more than six each tick, 18..46.
  clear();p=new ServerPlayer();s=begin(p,63);List<BlockPos> all=new ArrayList<>();
  outer:for(int x=-5;x<=5;x++)for(int y=-5;y<=5;y++)for(int z=-5;z<=5;z++){
   all.add(offset(x,y,z));if(all.size()==172)break outer;
  }
  GearMining.driver=(actor,targets,removed)->{for(var q:targets){positive(actor,q);removed.accept(q);}};
  for(int j=0,age=18;j<all.size();j+=6,age++){p.tickCount=age;run(p,all.subList(j,Math.min(j+6,all.size())),s,j+6>=all.size());}
  need(batches().size()==29&&batches().stream().mapToInt(SnapWire.Batch::count).sum()==172,"172/29");
  need(GearMining.calls==29&&!end().cancelled()&&end().age()==46,"age cap");
  // Old record replaced by dynamic signal: same stable powers/room must still work.
  clear();p=new ServerPlayer();s=begin(p,63);var old=p.chamber;
  p.chamber=new MineManager.Chamber(old.mine(),old.x(),old.cycle(),old.powers());
  p.tickCount=18;GearMining.driver=(actor,targets,removed)->{positive(actor,a);removed.accept(a);};
  run(p,List.of(a),s,true);need(batch().count()==1,"stable room identity");
  // A different player's powers/room identity invalidates visuals even at identical XYZ.
  clear();p=new ServerPlayer();s=begin(p,63);var prior=p.chamber;
  p.chamber=new MineManager.Chamber(prior.mine(),prior.x(),prior.cycle(),new Object());
  p.tickCount=18;GearMining.driver=(actor,targets,removed)->{positive(actor,a);removed.accept(a);};
  run(p,List.of(a),s,true);need(batches().isEmpty()&&end().cancelled()&&GearMining.calls==1,"different room identity");
  // Crossing a cycle while a single call is executing invalidates receipts, not mining.
  clear();p=new ServerPlayer();s=begin(p,63);p.tickCount=18;
  GearMining.driver=(actor,targets,removed)->{positive(actor,a);var room=actor.chamber;actor.chamber=new MineManager.Chamber(room.mine(),room.x(),room.cycle()+1,room.powers());removed.accept(a);};
  run(p,List.of(a),s,true);need(batches().isEmpty()&&end().cancelled()&&GearMining.calls==1,"changed cycle");
  // Adapter abort on dimension/round change while breaking, no compensation or retry.
  clear();p=new ServerPlayer();s=begin(p,63);p.tickCount=18;
  GearMining.driver=(actor,targets,removed)->{positive(actor,a);actor.level=new Object();removed.accept(a);};
  run(p,List.of(a),s,true);
  need(batches().isEmpty()&&end().cancelled()&&GearMining.calls==1,"changed world");
  clear();p=new ServerPlayer();s=begin(p,63);p.tickCount=18;
  GearMining.driver=(actor,targets,removed)->{positive(actor,a);actor.round=UUID.randomUUID().toString();removed.accept(a);};
  run(p,List.of(a),s,true);
  need(batches().isEmpty()&&end().cancelled()&&GearMining.calls==1,"changed round");
  // Reentrant forget after final wave map already removed: close exact active lease.
  clear();p=new ServerPlayer();s=begin(p,63);p.tickCount=18;
  GearMining.driver=(actor,targets,removed)->{positive(actor,a);SnapWaveAdapter.cancelCurrent(actor);removed.accept(a);};
  run(p,List.of(a),s,true);
  need(batches().isEmpty()&&end().cancelled()&&GearMining.calls==1,"reentrant cleanup");
  // Gameplay exception must propagate and never trigger a second destroy.
  clear();p=new ServerPlayer();s=begin(p,63);p.tickCount=18;
  GearMining.driver=(actor,targets,removed)->{positive(actor,a);removed.accept(a);throw new IllegalStateException("gameplay");};
  try{run(p,List.of(a),s,true);throw new AssertionError("swallowed gameplay error");}
  catch(IllegalStateException wanted){need(wanted.getMessage().equals("gameplay"),"same error");}
  need(batches().isEmpty()&&end().cancelled()&&GearMining.calls==1,"abnormal return");
  // Visual validation/failure cannot remove or duplicate the original mining call.
  clear();p=new ServerPlayer();s=begin(p,63);p.tickCount=18;
  GearMining.driver=(actor,targets,removed)->{positive(actor,a);removed.accept(a);};
  run(p,List.of(a,a),s,true);need(batches().isEmpty()&&end().cancelled()&&GearMining.calls==1,"duplicate target fail-closed");
  clear();p=new ServerPlayer();SnapNet.fail=true;s=begin(p,63);need(s==null,"failed cosmetic channel");
  GearMining.driver=(actor,targets,removed)->{positive(actor,a);removed.accept(a);};run(p,List.of(a),s,true);
  need(GearMining.calls==1&&messages().isEmpty(),"no gameplay change");
  clear();p=new ServerPlayer();s=begin(p,63);p.tickCount=5;s.end(p,true);
  need(end().cancelled()&&end().age()==5,"charge cancellation");
  int n=messages().size();p.tickCount=18;run(p,List.of(a),s,true);need(messages().size()==n&&GearMining.calls==1,"closed scope cannot reappear");
  // A cast serial cannot wrap and become acceptable as a smaller/new key.
  clear();p=new ServerPlayer();var serial=SnapWaveAdapter.class.getDeclaredField("SERIAL");
  serial.setAccessible(true);((java.util.concurrent.atomic.AtomicLong)serial.get(null)).set(Long.MAX_VALUE);
  need(begin(p,63)==null&&begin(p,63)==null&&messages().isEmpty(),"serial saturation");
  System.out.println("PASS real adapter + pure wire/ledger: positive DERIVED ∩ destroy=true, rejected manual/zero/foreign/late/duplicate, 172 receipts across 29 calls, changed room/cycle/level/round, reentrant cancel, original exception, network failure, one owner.");
 }
}
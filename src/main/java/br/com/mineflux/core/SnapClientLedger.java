package br.com.mineflux.core;
import java.util.Arrays;
import java.util.UUID;
import java.util.Objects;
import static br.com.mineflux.core.SnapWire.*;
/** Main-thread, owner-only visual receiver with fixed storage and no mining/game effects.
 * Bind before receive/draw on actual current connection, level and round; receiveFrom rejects
 * stale queued messages from a disconnected connection/unloaded world. */
public final class SnapClientLedger {
 /** Game thread publishes an immutable generation on eligibility/identity changes. The Netty
  * thread only matches the packet listener to this snapshot: no Minecraft/player/level access.
  * Returning to the same objects still creates a fresh generation after an observed reset. */
 public static final class DispatchGate {
  public record Ticket(Object connection,Object level,Object player,UUID round){}
  private volatile Ticket current;
  public void publish(Object c,Object level,Object p,UUID round,boolean eligible){
   if(!eligible||c==null||level==null||p==null||round==null){if(current!=null)current=null;return;}
   Ticket t=current;
   if(t==null||t.connection()!=c||t.level()!=level||t.player()!=p||!round.equals(t.round()))
    current=new Ticket(c,level,p,round);
  }
  public Ticket capture(Object listener){Ticket t=current;return t!=null&&t.connection()==listener?t:null;}
  public boolean isCurrent(Ticket t){return t!=null&&t==current;}
  public void clear(){current=null;}
 }
 public static final int MAX_LIVE=6*ASH_TICKS, MAX_LIFETIME=LAST_AGE+ASH_TICKS;
 private Object connection,level;
 private UUID player,round;
 private boolean eligible,motion;
 private long highWater,startTick,lastTick;
 private Start active;
 private int lastAge=CONTACT-1,confirmed,count;
 private boolean ended;
 private final boolean[] seen=new boolean[11*11*11];
 private final int[] packed=new int[MAX_LIVE]; private final long[] born=new long[MAX_LIVE];
 public void bind(Object connection,Object level,UUID player,UUID round,boolean eligible,boolean motion,long now){
  if(this.connection!=connection){clear();highWater=0;}
  else if(this.level!=level||!Objects.equals(this.player,player)||!Objects.equals(this.round,round)||now<lastTick)clear();
  this.connection=connection;this.level=level;this.player=player;this.round=round;
  this.eligible=eligible&&connection!=null&&level!=null&&player!=null&&round!=null&&now>=0;
  if(!this.eligible)clear();if(!motion||this.motion!=motion)clearAsh();this.motion=motion;lastTick=now;trim(now);
 }
 public boolean receiveFrom(Message packet,Object capturedConnection,Object capturedLevel,long now){
  return capturedConnection==connection&&capturedLevel==level&&receive(packet,now);
 }
 private boolean context(Key k){return eligible&&k.owner().equals(player)&&k.round().equals(round);}
 /** For direct execution on current context only. Use receiveFrom with captured identities in the network adapter. */
 public boolean receive(Message packet,long now){
  if(packet==null||now<lastTick||!context(packet.key()))return false;
  lastTick=now;trim(now);
  if(packet instanceof Start s){
   if(s.key().serial()<=highWater)return false;highWater=s.key().serial();clear();active=s;startTick=now;return true;
  }
  if(active==null||!active.key().equals(packet.key())||now-startTick>MAX_LIFETIME)return false;
  if(packet instanceof End e){
   if(e.cancelled()){clear();return true;}
   if(ended||(lastAge>=CONTACT&&e.age()<lastAge))return false;ended=true;return true;
  }
  var hits=(Batch)packet;
  if(ended||hits.age()<=lastAge||confirmed+hits.count()>MAX_HITS||hits.age()>now-startTick+2)return false;
  for(int i=0;i<hits.count();i++)if(seen[cell(hits.offset(i))])return false;
  lastAge=hits.age();confirmed+=hits.count();for(int i=0;i<hits.count();i++)seen[cell(hits.offset(i))]=true;
  long age=now-startTick-hits.age();
  if(!motion||age>=ASH_TICKS)return true;
  // A real batch may lead the local playhead by the two ticks accepted above.
  // Buffer those proofs until their intended tick; never mint early ash, never replay stale ones.
  for(int i=0;i<hits.count();i++){
   if(count==MAX_LIVE){System.arraycopy(packed,1,packed,0,count-1);System.arraycopy(born,1,born,0,count-1);count--;}
   packed[count]=hits.offset(i);born[count]=now-age;count++;
  }return true;
 }
 private void clear(){active=null;ended=false;lastAge=CONTACT-1;confirmed=0;Arrays.fill(seen,false);clearAsh();}
 private void clearAsh(){count=0;}
 private void trim(long now){
  if(active==null)return;if(now<startTick||now-startTick>=MAX_LIFETIME){clear();return;}
  int w=0;for(int i=0;i<count;i++)if(now-born[i]<ASH_TICKS){packed[w]=packed[i];born[w++]=born[i];}count=w;
 }
 public Start ceremony(long now){return eligible&&active!=null&&now>=startTick&&now-startTick<32?active:null;}
 public double ceremonyAge(long now,double partial){return ceremony(now)!=null&&Double.isFinite(partial)?now-startTick+Math.clamp(partial,0,1):-1;}
 public int liveCount(){return count;}public long serial(){return active!=null?active.key().serial():0;}public int confirmedCount(){return confirmed;}
 @FunctionalInterface public interface Draw{int ash(int x,int y,int z,double age,int quota);}
 /** Residual of existing 96/24 geometry budget, after normal traces/ceremony. No new allowance. */
 public int draw(long now,double partial,int residual,Draw draw){
  if(!motion||!eligible||active==null||count==0||draw==null||!Double.isFinite(partial)||now<startTick)return 0;
  int budget=Math.min(96,Math.max(0,residual)),remaining=budget;if(budget==0)return 0;var origin=active.origin();
  int first=(int)Math.floorMod(now-startTick,count);
  for(int k=0;k<count&&remaining>0;k++){
   int i=(first+k)%count;if(now<born[i])continue;double age=now-born[i]+Math.clamp(partial,0,1);if(age<0||age>=ASH_TICKS)continue;int p=packed[i];
   int cap=Math.min(4,Math.min(remaining,Math.max(1,remaining/(count-k))));int n=draw.ash(origin.x()+dx(p),origin.y()+dy(p),origin.z()+dz(p),age,cap);
   if(n<0||n>cap)throw new IllegalArgumentException("sink exceeded residual quota");remaining-=n;
  }return budget-remaining;
 }
}

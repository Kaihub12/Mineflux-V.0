import br.com.mineflux.core.GuardianEncounter;
import br.com.mineflux.core.SanctuaryTrial.Style;
import java.util.*;

/** Independent bounded-movement QA. Pure Java, not a Minecraft client or FakePlayer.
 * Simulate actual separation from the guardian using a swept player box, visible cue, range
 * to the moving (not scripted destination) guardian, no power-teleports without an ACK.
 * World-level terrain/LOS/lease/restart are separate server tests. */
public final class GuardianCounterexampleTest {
  static final double H=.20, PAD=.3+.45+.001, WALK=.20, LOOK=4.5, CLICK=3.0, STEP=.15;
  static final int X0=-30,X1=30,Z0=-25,Z1=35,W=X1-X0+1;
  record V(double x,double z){
    double dist(V o){return Math.hypot(x-o.x,z-o.z);}
    V towards(V o,double n){double d=dist(o),m=d==0?0:Math.min(1,n/d);return new V(x+(o.x-x)*m,z+(o.z-z)*m);}
  }
  record Result(boolean won,int elapsed,int clicks,int transits,int farClicks,int routeSteps,double maxClick,double maxTransit){}
  static boolean overlap(V a,V b){return Math.abs(a.x-b.x)<PAD&&Math.abs(a.z-b.z)<PAD;}
  static boolean safe(V v){return v.x>=-6.2&&v.x<=6.2&&v.z>=-5.2&&v.z<=7.2;}
  static boolean clear(V a,V b,V actor){return safe(b)&&!overlap(b,actor)&&!overlap(a.towards(b,a.dist(b)/2),actor);}
  static int id(int x,int z){return (z-Z0)*W+x-X0;}
  static V node(int i){return new V((i%W+X0)*H,(i/W+Z0)*H);}
  static final int N=W*(Z1-Z0+1);
  static V walk(V p,V goal,V actor,double speed){
    V next=p.towards(goal,speed);
    if(clear(p,next,actor)&&!overlap(p.towards(goal,Math.min(2,p.dist(goal))),actor)) return next;
    int sx=Math.clamp((int)Math.round(p.x/H),X0,X1),sz=Math.clamp((int)Math.round(p.z/H),Z0,Z1),start=id(sx,sz);
    int[] prev=new int[N],fifo=new int[N];Arrays.fill(prev,-1);prev[start]=start;fifo[0]=start;int seen=1,best=start;double bestDist=p.dist(goal);
    for(int read=0;read<seen;read++){int at=fifo[read];V a=node(at);if(a.dist(goal)<bestDist){best=at;bestDist=a.dist(goal);if(bestDist<=.12)break;}
      int ix=at%W+X0,iz=at/W+Z0;
      for(int d=0;d<4;d++){int x=ix+(d==0?1:d==1?-1:0),z=iz+(d==2?1:d==3?-1:0);
        if(x<X0||x>X1||z<Z0||z>Z1)continue;int k=id(x,z);if(prev[k]>=0||!clear(at==start?p:a,node(k),actor))continue;
        prev[k]=at;fifo[seen++]=k;}
    }
    if(best==start)return p;while(prev[best]!=start)best=prev[best];V v=p.towards(node(best),speed);return clear(p,v,actor)?v:p;
  }
  enum Boundary {PLAY,STAY_AT_ENTRY,NO_AIM,NO_TOUCH}
  static Result run(Style style,boolean assisted,Boundary boundary,double speed){
    var e=GuardianEncounter.begin(style,0,assisted);V p=new V(0,7),actor=new V(0,0);
    int clicks=0,transits=0,farClicks=0,routeSteps=0,t=0;double maxClick=0,maxTransit=0;
    for(;t<11000&&!e.finished();t++){
      V src=p,bodyGoal=new V(e.targetX(),e.targetZ()),npc=actor.towards(bodyGoal,STEP);
      if(clear(actor,npc,p))actor=npc;
      V cue=new V(e.cueX(),e.cueZ());
      if(!safe(cue)||!safe(bodyGoal))throw new AssertionError("off stage "+style+" "+cue+" "+bodyGoal);
      if(e.phase()==GuardianEncounter.RESPONSE&&boundary!=Boundary.STAY_AT_ENTRY){p=walk(p,cue,actor,speed);if(p.dist(src)>1e-8)routeSteps++;}
      // Surface-vs-eye visibility is approximated only in this test. The real adapter performs
      // target raycast/game reach. Conservative center distances deliberately shrink reach here.
      double dist=Math.hypot(p.dist(actor),.32);
      boolean aim=boundary!=Boundary.NO_AIM&&dist<=LOOK&&actor.dist(bodyGoal)<=.25;
      boolean hit=boundary!=Boundary.NO_TOUCH&&aim&&dist<=CLICK&&t%5==0&&p.dist(cue)<.80;
      if(hit){clicks++;maxClick=Math.max(maxClick,dist);}else if(aim&&dist>CLICK&&p.dist(cue)<.80)farClicks++;
      boolean crouch=p.dist(cue)<.8;float yaw=(float)Math.toDegrees(Math.atan2(actor.z-p.z,actor.x-p.x))-90;
      e.tick(t,new GuardianEncounter.Frame(p.x,p.z,yaw,aim,crouch,hit));
      var req=e.takeTransitRequest();
      if(req.isPresent()){V dest=new V(req.get().x(),req.get().z());double range=p.dist(dest);maxTransit=Math.max(maxTransit,range);
        boolean ok=safe(dest)&&!overlap(dest,actor)&&range<=(style==Style.LEAP?8:style==Style.ROUTE?4:12);if(ok){p=dest;transits++;}e.ackTransit(ok);}
      if(!safe(p)||!safe(actor)||overlap(p,actor))throw new AssertionError("unreachable movement/overlap: "+style+" "+p+" "+actor);
    }
    return new Result(e.won(),t,clicks,transits,farClicks,routeSteps,maxClick,maxTransit);
  }
  static void check(boolean a,String s){if(!a)throw new AssertionError(s);}
  public static void main(String[] args){
    int passes=0,rejects=0;
    for(var s:Style.values()){
      var r=run(s,false,Boundary.PLAY,WALK);System.out.printf(Locale.ROOT,"%s normal=%s ticks=%d walkTicks=%d clicks=%d maxClick=%.2f transits=%d maxTransit=%.2f%n",s,r.won,r.elapsed,r.routeSteps,r.clicks,r.maxClick,r.transits,r.maxTransit);
      check(r.won,"normal "+s+" "+r);check(r.routeSteps>0,"not a walk "+s);passes++;
      var easy=run(s,true,Boundary.PLAY,.12);check(easy.won,"assisted slow "+s+" "+easy);passes++;
      boolean transit=s.name().equals("LEAP")||s.name().equals("ROUTE")||s.name().equals("REWIND");
      check(r.transits==(transit?2:0)&&easy.transits==(transit?2:0),"wrong displacement count "+s);
      for(var b:new Boundary[]{Boundary.STAY_AT_ENTRY,Boundary.NO_AIM,Boundary.NO_TOUCH}){
        check(!run(s,false,b,WALK).won,"invalid test drive rewarded "+s+" "+b);rejects++;}
    }
    System.out.println("PASS "+passes+" complete 2-stage bounded runs, "+rejects+" rejected controls; no client or dedicated session claimed");
  }
}

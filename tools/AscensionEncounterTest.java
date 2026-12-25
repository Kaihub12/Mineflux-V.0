import br.com.mineflux.core.ascension.AscensionEncounter;
import static br.com.mineflux.core.ascension.AscensionEncounter.*;
import java.util.*;
public final class AscensionEncounterTest {
 static int checks, runs;
 static void require(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static final class Run {
  AscensionEncounter g;
  long now=220000;
  double x=0,z=6;
  int walked=0; boolean looking=true; double speed=.20;
  Run(int mask,int mastery){
    this(mask,mastery,false);}
  Run(int mask,int mastery,boolean assisted){
    g=begin(new Loadout(ALL,mastery,mask),now,assisted);if(assisted)speed=.125;tick(true);
  }
  void tick(boolean grounded){Result r=g.tick(now++,new Frame(x,z,grounded,looking));
    require(r!=Result.FAILED,"unexpected fail "+g.view());}
  void wait(int n){for(int i=0;i<n;i++)tick(true);}
  void segment(double X,double Z) {
    double dx=X-x,dz=Z-z,dist=Math.hypot(dx,dz);
    int n=(int)Math.ceil(dist/speed);
    for(int i=0;i<n;i++){x+=dx/n;z+=dz/n;tick(true);walked++;}
  }
  void go(Mark p){
    // Route around center body (not a teleport, not testing real voxel collision).
    double dx=p.x-x,dz=p.z-z,den=dx*dx+dz*dz;
    double t=den==0?0:Math.clamp((-x*dx-z*dz)/den,0,1);
    if(Math.hypot(x+t*dx,z+t*dz)<1.10){
      double X=x>=0?4:-4; segment(X,z);
      segment(X,p.z);
    }
    segment(p.x,p.z);
  }
  void choose(Route route) {
    Mark p=switch(route){case ANCHOR->Mark.SW;case BREACH->Mark.SE;case RELAY->Mark.N;};
    go(p);wait(25);
    require(g.choose(route)==Result.ACCEPTED,"route choice");
    require(g.choose(route)==Result.REJECTED,"replayed pledge");
  }
  void open() {
    go(g.view().dodge());int n=0;
    while(g.view().phase()==Phase.TELEGRAPH&&n++<200)tick(true);
    require(g.view().phase()==Phase.OPEN,"open from dodge");
    require(g.view().misses()==0,"no missed telegraph");
  }
  void read() {
    if(!g.view().reading()){
      go(g.view().decoy());wait(7);
      require(g.view().reading(),"ordinary decoy examined");
    }
  }
  void prepare(Technique t) {
    switch(t){
      case POWER_CUT,SOUL_ECHO,TIME_SUSTAIN,PARADOX -> go(g.view().dodge());
      case SPACE_FOLD -> go(g.view().opening());
      case REALITY_MIRROR -> go(g.view().decoy());
      case MIND_FOCUS -> {looking=false;go(g.view().decoy());looking=true;wait(3);}
      case COLLAPSE,LEGION -> {read();go(g.view().decoy());}
      case RUPTURE -> {read();go(g.view().opening());}
    }
    require(g.cast(t)==Result.ACCEPTED,"cast "+t+" refused "+g.view());
    require(g.cast(t)==Result.REJECTED,"same-tick cast replay");
    require(g.view().focus()==FOCUS_BUDGET-t.cost(),"budget");
    if(t==Technique.PARADOX){go(g.view().opening());go(g.view().dodge());}
  }
  void seal(){
     if(!g.view().reading())read();
     if(g.view().paradoxReturn()){go(g.view().opening());go(g.view().dodge());}
     else go(g.view().opening());
     tick(true);
     require(Math.hypot(g.guardianTargetX()-x,g.guardianTargetZ()-z)<2.25,"reachable guardian target");
     require(g.seal()==Result.ACCEPTED,"real attack not accepted "+g.view());
     require(g.seal()==Result.REJECTED,"same-tick attack replay");
  }
  int finish() {
    require(g.view().phase()==Phase.ESCAPE,"escape begins");
    int n=0;
    while(g.view().phase()==Phase.ESCAPE&&n++<8){
      Mark dest=g.view().objective();go(dest);waitUntilMove(dest);
    }
    require(g.view().phase()==Phase.COMPLETE,"escape ended");
    require(g.view().recoveryCount()<=1,"at most one recoverable pressure miss at normal pacing: "+g.view());
    Route r=g.view().activeExit();
    require(g.takeProof().orElse(null)==r,"recognition route");
    require(g.takeProof().isEmpty(),"no second proof");
    require(g.seal()==Result.REJECTED && g.cast(Technique.POWER_CUT)==Result.REJECTED,"terminal action");
    return g.view().exitIndex();
  }
  void waitUntilMove(Mark old) {
    for(int k=0;k<24&&g.view().phase()==Phase.ESCAPE&&g.view().objective()==old;k++)tick(true);
  }
 }
 static void always(Route route,Technique t){
  Run r=new Run(t==null?0:t.mask,ALL);r.choose(route);
  boolean used=false;
  for(int i=0;i<3;i++){
    r.open();
    if(!used&&t!=null&&r.g.view().guard()!=t.response){
      r.prepare(t);used=true;
      if(t==Technique.TIME_SUSTAIN)require(r.g.view().phaseRemaining()>WINDOW_TICKS,"time changes response not hard clock");
      if(t==Technique.LEGION)require(!r.g.view().echoLinked(),"no unsealed trail credit");
      if(t==Technique.MIND_FOCUS)require(!r.g.view().insightBank(),"no unsealed mind prediction");
    }
    r.seal();
    if(used&&t==Technique.LEGION)require(r.g.view().echoLinked(),"verified relay link");
    if(r.g.view().phase()==Phase.TELEGRAPH&&used&&r.g.view().seals()==1)
      require(r.g.view().guard()==t.response,"genuine adaptive counter");
  }
  require(t==null||used,"technique exercised");
  int n=r.finish();boolean rupture=t==Technique.RUPTURE,collapse=t==Technique.COLLAPSE;
  Route expected=rupture?Route.BREACH:route;
  require(r.g.view().activeExit()==expected && r.g.view().pledge()==route,"consequence and original pledge retained");
  require(n==(expected==Route.BREACH?3:4)-(collapse?1:0),"route length affected by choice/collapse");
  if(t==Technique.PARADOX)require(r.g.view().anchorBank(),"verified return changes pressure");
  System.out.printf("%s %-14s final=%s seals=%d exit=%d ticks=%d walked=%d guards adapt; proof once%n",
          route,t==null?"NEUTRAL":t.name(),expected,r.g.view().seals(),n,r.now-220000,r.walked);
  runs++;
 }
 static void negatives(){
  Run n=new Run(0,0);n.choose(Route.BREACH);n.open();
  require(n.g.cast(Technique.POWER_CUT)==Result.REJECTED,"unowned power");
  require(n.g.seal()==Result.REJECTED,"attack without read");
  Snapshot s=n.g.view();require(n.g.tick(n.now-1,new Frame(0,0,true,true))==Result.REJECTED,"replayed clock");
  require(s.equals(n.g.view()),"duplicate tick mutation");
  n.g.cancel();require(n.g.takeProof().isEmpty(),"cancel no proof");
  Run a=new Run(POWER,ALL);a.choose(Route.BREACH);a.open();require(a.g.cast(Technique.POWER_CUT)==Result.REJECTED,"guard rejects blocked channel");
  Run forged=new Run(ALL&7,0);forged.choose(Route.RELAY);forged.open();
  require(forged.g.cast(Technique.RUPTURE)==Result.REJECTED,"no mastery no cast");
  Run jump=new Run(0,0);require(jump.g.tick(jump.now,new Frame(0,-4,true,true))==Result.FAILED,"unvalidated motion");
  require(jump.g.takeProof().isEmpty(),"invalid motion no award");
  Run gap=new Run(0,0);require(gap.g.tick(gap.now+1,new Frame(0,6,true,true))==Result.FAILED,"no skipped tick scoring");
  Run idle=new Run(0,0);
  for(int i=0;i<899;i++)idle.tick(true);
  require(idle.g.tick(idle.now,new Frame(0,6,true,true))==Result.FAILED,"idle pact deadline");
  Run spam=new Run(POWER,ALL);spam.choose(Route.ANCHOR);spam.open();
  spam.go(spam.g.view().dodge());require(spam.g.cast(Technique.POWER_CUT)==Result.ACCEPTED,"cast initiates");
  spam.tick(false);
  require(spam.g.seal()==Result.REJECTED,"airborne interaction");
  spam.tick(true);spam.seal();spam.open();
  require(spam.g.view().guard()==Guard.BULWARK,"power causes plated guardian");
  // New active guard counters the last successful technique. Test independent of cooldown.
  require(spam.g.cast(Technique.POWER_CUT)==Result.REJECTED,"repetition won't bypass adaptation");
  spam.g.cancel();require(spam.g.takeProof().isEmpty(),"no partial awards");
  
  // Attack timed out after a committed cast: focus is spent, no shortcut/reward.
  Run late=new Run(POWER|SPACE,ALL);late.choose(Route.ANCHOR);late.open();late.read();
  late.go(late.g.view().decoy());require(late.g.cast(Technique.COLLAPSE)==Result.ACCEPTED,"collapse prepared");
  require(!late.g.view().collapseBank(),"no pending shortcut credit");
  for(int i=0;i<WINDOW_TICKS+1&&late.g.view().phase()==Phase.OPEN;i++)late.tick(true);
  require(late.g.view().phase()==Phase.TELEGRAPH&&!late.g.view().collapseBank()&&late.g.view().focus()==1,
      "timeout discards pending consequence but cannot refund local focus");
  require(late.g.takeProof().isEmpty(),"failed window no proof");
  
  Run recover=new Run(0,0);recover.choose(Route.BREACH);
  for(int i=0;i<3;i++){recover.open();recover.seal();}
  Snapshot exit=recover.g.view();recover.go(Mark.S);
  for(int i=0;i<90&&recover.g.view().recoveryCount()==0;i++)recover.tick(true);
  require(recover.g.view().recoveryCount()==1&&recover.g.view().objective()==exit.checkpoint(),"pressure miss requires actual checkpoint");
  recover.go(exit.checkpoint());recover.waitUntilMove(exit.checkpoint());
  require(recover.g.view().exitIndex()==0,"checkpoint recovery gives no progress");
  recover.finish();
  Run wrong=new Run(0,0);try{new Loadout(ALL,ALL,ALL);throw new AssertionError();}catch(IllegalArgumentException expected){checks++;}
  try{new Loadout(31,ALL,0);throw new AssertionError();}catch(IllegalArgumentException expected){checks++;}
 }
 public static void main(String[] args){
  negatives();
  for(Route r:Route.values()){
   always(r,null);
   for(Technique t:Technique.values()){
    if(t==Technique.RUPTURE&&r==Route.BREACH||t==Technique.LEGION&&r!=Route.RELAY)continue;
    always(r,t);
   }
  }
  for(Route r:Route.values()){
   Run accessible=new Run(0,0,true);accessible.choose(r);
   for(int i=0;i<3;i++){accessible.open();accessible.seal();}
   accessible.finish();runs++;
   System.out.printf("%s ACCESSIBLE_NEUTRAL ticks=%d walked=%d%n",r,accessible.now-220000,accessible.walked);
  }
  System.out.println("PASS "+checks+" checks; "+runs+" complete synthetic strategies");
 }
}

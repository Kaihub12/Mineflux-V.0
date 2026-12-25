package br.com.mineflux.core;
import static br.com.mineflux.core.SnapWire.*;
import java.util.*;
public class SnapProtocolTest {
 static int assertions;
 static void check(boolean b){assertions++;if(!b)throw new AssertionError("assertion "+assertions);}
 static void rejects(Runnable f){try{f.run();throw new AssertionError("accepted invalid");}catch(IllegalArgumentException e){assertions++;}}
 static final UUID A=UUID.fromString("00000001-0002-0003-abcd-ff1122334455"),B=UUID.fromString("00000001-0002-0003-abcd-ff1122334466"),R=UUID.fromString("aa000001-0002-0003-abcd-ff1122334477"),S=UUID.fromString("aa000001-0002-0003-abcd-ff1122334488");
 static final Object CONN=new Object(),WORLD=new Object(),OTHER=new Object();
 static final Point CENTER=new Point(123,65,-234);
 static Key key(long serial){return new Key(serial,A,R);}
 static Start start(long serial){return new Start(key(serial),CENTER,2,63);}
 static byte[] bytes(Message m){return encode(m);}
 static void exact(Message m){check(Arrays.equals(bytes(m),bytes(decode(bytes(m)))));check(bytes(m).length<=MAX_BYTES);}
 static SnapClientLedger tracker(long t){var c=new SnapClientLedger();c.bind(CONN,WORLD,A,R,true,true,t);return c;}
 static void bind(SnapClientLedger c,long t,boolean motion){c.bind(CONN,WORLD,A,R,true,motion,t);}
 static void wire(){
  Set<Integer> cell=new HashSet<>();Set<Integer> p=new HashSet<>();
  for(int x=-5;x<=5;x++)for(int y=-5;y<=5;y++)for(int z=-5;z<=5;z++){
   int i=offset(x,y,z);check(dx(i)==x&&dy(i)==y&&dz(i)==z);
   check(p.add(i)&&cell.add(cell(i)));
   check(CENTER.offset(i).equals(new Point(CENTER.x()+x,CENTER.y()+y,CENTER.z()+z)));
  }
  check(cell.size()==1331);check(roundUuid(R.toString()).equals(R));rejects(()->roundUuid("a-b-c-d-e"));
  check(nextSerial(0)==1&&nextSerial(9)==10&&nextSerial(Long.MAX_VALUE)==0&&nextSerial(-1)==0);
  check(bytes(start(1)).length==56);
  for(int mask:new int[]{45,47,61,63})exact(new Start(key(2),CENTER,5,mask));
  for(int age=CONTACT;age<=LAST_AGE;age++)for(int n=1;n<=6;n++){int[] v=new int[n];for(int k=0;k<n;k++)v[k]=offset(k-3,1,-1);exact(new Batch(key(1),age,v));}
  for(int i=0;i<=END_AGE;i++)exact(new End(key(1),i,true));
  for(int i=CONTACT;i<=END_AGE;i++)exact(new End(key(1),i,false));
  rejects(()->new Key(0,A,R));rejects(()->new Key(-1,A,R));
  rejects(()->new Key(1,A,new UUID(0,0)));
  rejects(()->new Start(key(1),CENTER,6,63));
  rejects(()->new Start(key(1),CENTER,0,1));
  rejects(()->new Start(key(1),CENTER,0,127));
  rejects(()->new Start(key(1),new Point(29_999_999,0,0),0,63));
  rejects(()->offset(6,0,0));rejects(()->offset(-6,0,0));rejects(()->cell(0xaab));rejects(()->cell(0x1000));
  rejects(()->new Batch(key(1),17,new int[]{0}));rejects(()->new Batch(key(1),47,new int[]{0}));
  rejects(()->new Batch(key(1),18,new int[]{}));rejects(()->new Batch(key(1),18,new int[7]));
  rejects(()->new Batch(key(1),18,new int[]{0,0}));rejects(()->new Batch(key(1),18,new int[]{0xfff}));
  rejects(()->new End(key(1),17,false));rejects(()->new End(key(1),48,true));
  var array=new int[]{1};var immutable=new Batch(key(1),18,array);array[0]=2;immutable.offsets()[0]=3;check(immutable.offset(0)==1);
  var st=bytes(start(1));for(int i=0;i<st.length;i++){final int n=i;rejects(()->decode(Arrays.copyOf(st,n)));}
  rejects(()->decode(Arrays.copyOf(st,57)));
  var wrong=st.clone();wrong[0]=2;rejects(()->decode(wrong));wrong[0]=1;wrong[1]=9;rejects(()->decode(wrong));
  byte[] b=bytes(new Batch(key(1),18,new int[]{1}));b[43]=(byte)255;rejects(()->decode(b));
  byte[] end=bytes(new End(key(1),18,false));end[43]=2;rejects(()->decode(end));
  var rnd=new Random(0x54);
  // All random bytes either fail validation or roundtrip as the single bounded schema; never unchecked underflow.
  for(int i=0;i<10000;i++){
   byte[] r=new byte[rnd.nextInt(120)];rnd.nextBytes(r);
   try{check(Arrays.equals(r,bytes(decode(r))));}catch(IllegalArgumentException expected){assertions++;}
  }
 }
 static void dispatchGate(){
  var gate=new SnapClientLedger.DispatchGate();Object player=new Object(),clone=new Object();
  check(gate.capture(CONN)==null&&!gate.isCurrent(null));
  gate.publish(CONN,WORLD,player,R,true);
  var first=gate.capture(CONN);check(first!=null&&first.player()==player&&first.level()==WORLD&&first.round().equals(R));
  gate.publish(CONN,WORLD,player,UUID.fromString(R.toString()),true);check(gate.capture(CONN)==first);
  check(gate.capture(OTHER)==null);gate.publish(CONN,WORLD,clone,R,true);check(!gate.isCurrent(first));
  var second=gate.capture(CONN);gate.publish(CONN,WORLD,clone,R,false);
  check(gate.capture(CONN)==null&&!gate.isCurrent(second));
  gate.publish(CONN,WORLD,clone,R,true);check(!gate.isCurrent(second));
  var third=gate.capture(CONN);gate.publish(CONN,OTHER,clone,R,true);check(!gate.isCurrent(third));
  var fourth=gate.capture(CONN);gate.publish(CONN,OTHER,clone,S,true);check(!gate.isCurrent(fourth));
  var fifth=gate.capture(CONN);gate.clear();gate.publish(CONN,OTHER,clone,S,true);check(!gate.isCurrent(fifth));
  var sixth=gate.capture(CONN);gate.publish(OTHER,OTHER,clone,S,true);check(!gate.isCurrent(sixth)&&gate.capture(CONN)==null);
  gate.publish(OTHER,OTHER,null,S,true);check(gate.capture(OTHER)==null);
 }
 static void arrivalJitter(){
  for(int lead=1;lead<=2;lead++){
   var c=tracker(100);check(c.receive(start(50),100));var k=key(50);
   bind(c,118-lead,true);check(c.receive(new Batch(k,18,new int[]{offset(1,0,0)}),118-lead));
   check(c.receive(new End(k,18,false),118-lead));
   for(int now=118-lead;now<118;now++){bind(c,now,true);check(c.draw(now,1,24,(x,y,z,t,q)->1)==0);}
   bind(c,118,true);check(c.draw(118,0,24,(x,y,z,t,q)->{check(t==0&&x==124);return 1;})==1);
   bind(c,118+ASH_TICKS,true);check(c.liveCount()==0);
  }
  var c=tracker(100);check(c.receive(start(51),100));check(c.receive(new Batch(key(51),18,new int[]{0}),116));
  check(c.receive(new End(key(51),17,true),117));bind(c,118,true);check(c.draw(118,0,24,(x,y,z,t,q)->1)==0);
 }
 static void ledger(){
  dispatchGate();arrivalJitter();
  var c=tracker(100);check(!c.receiveFrom(start(1),OTHER,WORLD,100));check(!c.receiveFrom(start(1),CONN,OTHER,100));
  check(!c.receive(new Start(new Key(1,B,R),CENTER,2,63),100));check(!c.receive(new Start(new Key(1,A,S),CENTER,2,63),100));
  check(c.receiveFrom(start(1),CONN,WORLD,100));check(!c.receive(start(1),100));
  check(c.ceremony(100)!=null&&c.ceremonyAge(100,.5)==.5);
  var one=new Batch(key(1),18,new int[]{offset(1,2,-3)});
  check(!c.receive(one,110));check(c.liveCount()==0&&c.confirmedCount()==0);
  bind(c,118,true);check(c.receive(one,118));check(!c.receive(one,118));check(c.liveCount()==1);
  int cost=c.draw(118,.5,24,(x,y,z,t,q)->{check(x==124&&y==67&&z==-237&&t==.5&&q<=4);return q;});
  check(cost==4);check(c.draw(118,.5,0,(x,y,z,t,q)->99)==0);
  check(!c.receive(new Batch(key(1),19,new int[]{offset(1,2,-3)}),119));
  check(c.receive(new Batch(key(1),19,new int[]{offset(2,2,-3)}),119));
  bind(c,128,true);check(c.liveCount()==0);
  check(c.receive(new End(key(1),29,true),129));check(c.serial()==0&&!c.receive(start(1),129));
  check(c.receive(start(2),130));bind(c,148,false);check(c.receive(new Batch(key(2),18,new int[]{0}),148));check(c.liveCount()==0);
  bind(c,149,true);check(c.liveCount()==0);
  check(c.receive(new Batch(key(2),19,new int[]{1}),149));check(c.liveCount()==1);
  c.bind(CONN,OTHER,A,R,true,true,150);check(c.liveCount()==0&&!c.receive(start(2),150));
  check(!c.receiveFrom(start(3),CONN,WORLD,150));check(c.receiveFrom(start(3),CONN,OTHER,150));
  c.bind(CONN,OTHER,A,S,true,true,151);check(c.serial()==0&&!c.receive(start(4),151));
  c.bind(OTHER,WORLD,A,R,true,true,3);check(c.serial()==0&&!c.receiveFrom(start(5),CONN,WORLD,3));
  check(c.receiveFrom(start(1),OTHER,WORLD,3)); // new connection reset highWater without admitting stale queued old conn
  c.bind(OTHER,WORLD,A,R,true,true,1);check(c.serial()==0&&!c.receive(start(1),1)); // backward tick
 }
 static void envelope(){
  var c=tracker(0);var s=new SnapServerEnvelope(start(15));
  check(s.accept(18,List.of(CENTER))==null);check(c.receive(s.begin(),0));check(s.begin()==null);
  int packets=1,byteCount=56,hitCount=0,maxLive=0;
  ArrayList<Point> all=new ArrayList<>();
  for(int x=-5;x<=5;x++)for(int y=-5;y<=5;y++)for(int z=-5;z<=5;z++)
    all.add(CENTER.offset(offset(x,y,z)));
  for(int age=CONTACT;age<=LAST_AGE;age++){
   bind(c,age,true);int n=Math.min(6,MAX_HITS-hitCount);
   check(s.accept(age,List.of(new Point(999,65,999)))==null);
   var b=s.accept(age,all.subList(hitCount,hitCount+n));check(b!=null&&b.count()==n);
   check(s.accept(age,all.subList(hitCount,hitCount+n))==null);
   exact(b);packets++;byteCount+=bytes(b).length;hitCount+=n;
   check(c.receive(decode(bytes(b)),age));check(c.confirmedCount()==hitCount);
   maxLive=Math.max(maxLive,c.liveCount());check(c.liveCount()<=54);
   for(int cap:new int[]{0,1,7,24,96,900}){
    int k=c.draw(age,.3,cap,(x,y,z,t,q)->{check(t>=0&&t<9&&q>0&&q<=4);return q;});
    check(k<=Math.min(96,cap));
   }
  }
  check(maxLive==54&&hitCount==172&&s.count()==172);
  End end=s.finish(46,false);check(end!=null&&c.receive(end,46));check(s.finish(47,true)==null);
  packets++;byteCount+=bytes(end).length;check(packets==31&&byteCount==1720);
  check(s.accept(46,List.of(CENTER))==null);
  bind(c,55,true);check(c.liveCount()==0&&c.serial()==0);
  System.out.printf("Max packet run: %d payloads, %d bytes, %d confirmed blocks, %d live cells%n",packets,byteCount,hitCount,maxLive);
 }
 public static void main(String[]args){wire();ledger();envelope();System.out.println("PASS "+assertions+" assertions on pure Java codec/client/server envelope (not NeoForge)");}
}

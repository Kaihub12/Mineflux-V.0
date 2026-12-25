import br.com.mineflux.ascension.AscensionGate;
import static br.com.mineflux.ascension.AscensionGate.*;
import static br.com.mineflux.core.ascension.AscensionEncounter.*;
import java.util.*;
public final class AscensionGateTest {
 static int n;
 static void ok(boolean b){n++;if(!b)throw new AssertionError("assert "+n);}
 public static void main(String[] args){
  Set<String> positions=new HashSet<>();
  for(Mark m:Mark.values()){
   double x=CX+m.x,z=CZ+m.z;int bx=(int)Math.floor(x),bz=(int)Math.floor(z);
   ok(inArena(x,CY,z));ok(floorMark(bx,64,bz)==m);ok(floorMark(bx,65,bz)==null);
   ok(positions.add(bx+":"+bz));ok(standing(m,x,z));ok(!standing(m,x+.79,z));
   ok(stableSample(100,99,x,CY,z,x+.19,CY,z));
   ok(!stableSample(100,98,x,CY,z,x,CY,z));ok(!stableSample(100,101,x,CY,z,x,CY,z));
   ok(!stableSample(100,99,x,CY+.4,z,x,CY,z));ok(!stableSample(100,99,x,CY,z,x+.21,CY,z));
  }
  ok(pact(Mark.SE)==Route.BREACH);ok(pact(Mark.SW)==Route.ANCHOR);ok(pact(Mark.N)==Route.RELAY);ok(pact(Mark.W)==null);
  UUID a=UUID.randomUUID(),b=UUID.randomUUID();String token=UUID.randomUUID().toString();
  ok(owns(a,a,token,token));ok(!owns(a,b,token,token));ok(!owns(a,a,token,UUID.randomUUID().toString()));
  ok(!owns(a,a,"bad","bad"));
  ok(!stableSample(100,99,Double.NaN,65,3,3,65,3));
  for(long rev=0;rev<128;rev++)for(long seen=-2;seen<=rev+2;seen++)
   for(long seq=0;seq<=3;seq++)ok(requestFresh(rev,seen,1,seq)==(seen>=0&&seen<=rev&&rev-seen<=20&&seq>1));
  for(int mask=0;mask<64;mask++)if(Integer.bitCount(mask)<=3)for(int mastery=0;mastery<64;mastery++){
   var l=new Loadout(63,mastery,mask);int allow=allowed(l);
   for(Technique t:Technique.values())ok(validTechnique(t.ordinal(),allow)==(l.allows(t)));
   ok(validTechnique(-1,allow));ok(!validTechnique(-2,allow));ok(!validTechnique(10,allow));
  }
  ok(!requestFresh(Long.MAX_VALUE,Long.MIN_VALUE,0,1));ok(!requestFresh(40,40,1,1));
  ok(!requestFresh(40,40,1,1000001));ok(!inArena(0,65,0));
  System.out.println("PASS "+n+" boundary/ownership/selection/stale/geometry-rule checks");
 }
}

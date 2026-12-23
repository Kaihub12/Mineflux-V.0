import br.com.mineflux.core.*;
import br.com.mineflux.core.SanctuaryTrial.Style;
import java.util.*;
public final class SanctuaryVariantsTest {
 static int checks;
 static void c(boolean v,String reason){checks++;if(!v)throw new AssertionError(reason);}
 static int sum(Map<String,Integer> m){return m.values().stream().mapToInt(Integer::intValue).sum();}
 public static void main(String[] args){
  for(int r=2;r<=5;r++){
   c(SanctuaryVariants.surveyRank(r)==r-1,"survey fewer echoes");
   var impact=SanctuaryVariants.fault(Style.IMPACT,r,(x,y)->true);
   var wide=SanctuaryVariants.fault(Style.FRACTURE,r,(x,y)->true);
   var standard=GemMastery.fault(r,(x,y)->true);
   c(impact.size()<=standard.size()&&wide.size()<=standard.size(),"budget");
   c(impact.stream().allMatch(a->a.lane()==0)&&impact.getLast().depth()>standard.getLast().depth(),"deeper single lane");
   c(wide.stream().anyMatch(a->a.lane()>=5)&&wide.stream().allMatch(a->a.depth()<2),"wider shallow");
   for(var mode:List.of(Style.IMPACT,Style.FRACTURE)){
     var blocked=SanctuaryVariants.fault(mode,r,(x,y)->x!=0||y<1);
     c(blocked.stream().noneMatch(a->a.lane()==0&&a.depth()>0),"no drilling past collision");
   }
   c(SanctuaryVariants.stepRange(Style.LEAP,r)>GemMastery.stepRange(r)
      &&SanctuaryVariants.stepRange(Style.ROUTE,r)<GemMastery.stepRange(r),"range vs clearance mode");
   for(int delay:new int[]{0,1,20,21,50,100,200,5000}){
       long old=100+delay,newReady=SanctuaryVariants.sustainedReady(100,old,r);
       c(newReady<=old,"no extending cooldown");c(delay<=20?newReady==old:newReady>=120,"not immediate");
   }
   c(SanctuaryVariants.sustainedReady(100,Long.MAX_VALUE/2,r)==Long.MAX_VALUE/2,"never unlock terminal power");
  }
  long worldTick=91_000,playerTick=200;
  c(SanctuaryVariants.sustainedReady(worldTick,worldTick,5)==worldTick,"already ready in level clock");
  c(SanctuaryVariants.sustainedReady(playerTick,worldTick,5)<worldTick,"wrong clock would falsely accept an already ready ability");
  c(SanctuaryVariants.sustainedReady(worldTick,worldTick+160,5)==worldTick+100,"same world clock, capped reduction");
  String from="minecraft:raw_iron",target="minecraft:raw_gold";
  var original=Map.of(from,5);
  var prices=Map.of(from,2L,target,5L);
  for(int cap=0;cap<7;cap++){
    var d=SanctuaryVariants.condense(original,cap,target,prices);
    if(cap<2)c(d==null,"do not borrow from backpack or exceed");
    else {c(sum(d)==Math.min(cap,5)-1&&d.get(target)==1,"2 to 1");c(d.getOrDefault(from,0)==Math.min(cap,5)-2,"deduct accepted only");}
  }
  c(original.get(from)==5,"input immutable");
  c(SanctuaryVariants.condense(original,5,target,Map.of(from,0L,target,5L))==null,"no unpriced conversion");
  System.out.println("SanctuaryVariants: "+checks+" checks, shape, reach, 2:1 accepted lot, cooldown cap");
 }
}

import br.com.mineflux.core.*;
import java.util.Map;
public final class InfinityTest {
    private static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        int[] n=new int[6];
        check(Infinity.travelTicks(1)==12 && Infinity.travelTicks(3)==6 && Infinity.travelTicks(7)==4 && Infinity.travelTicks(63)==18);
        var kit=GearLoadout.EMPTY.withLevel(Gear.CRYSTAL,1).withLevel(Gear.PLASMA,1).select(Gear.PLASMA);
        for(int r=1;r<=5;r++){
            var tools=MindFlight.roster(kit,r);
            check(tools.size()==r);
            for(int j=0;j<r;j++)check(tools.get(j).equals(j%2==0?Gear.PLASMA.id:Gear.CRYSTAL.id));
        }
        check(MindFlight.roster(GearLoadout.EMPTY,1).equals(java.util.List.of("service_pickaxe")));
        check(MindFlight.roster(kit,0).isEmpty() && MindFlight.roster(kit,6).isEmpty());
        check(MindFlight.inReach(3,-4,0) && !MindFlight.inReach(3,-4,1) && !MindFlight.inReach(0,-1,0));
        check(MindFlight.dive(0)==0 && MindFlight.dive(12)==1 && MindFlight.dive(20)==0);
        for(int i=0;i<6;i++){
            check(Infinity.stage(n)==i && Infinity.next(n,i+2)==i && Infinity.next(n,i+3)==-1);
            check(!Infinity.valid(1<<i,n));
            check(!Infinity.accepts(i,39,"minecraft:dirt"));
            String block="minecraft:"+Infinity.seal(i);
            check(MineLayout.Mine.values()[i+2].generates(block) && Infinity.accepts(i,39,block));
            check(Infinity.accepts(i,40,"minecraft:stone"));
            for(int rank=1;rank<=5;rank++){
                n[i]=Infinity.goal(rank-1);
                check(Infinity.rank(n[i])==rank && Infinity.rank(n[i]-1)==rank-1);
            }
            check(Infinity.next(n,i+2)==-1);
        }
        int[] builds=new int[4];
        for(int mask=0;mask<128;mask++)if(Infinity.valid(mask,n))builds[Integer.bitCount(mask)]++;
        check(builds[1]==6&&builds[2]==15&&builds[3]==20);
        check(!Infinity.valid(-1,n)&&!Infinity.valid(63,n));
        MiningRound r=new MiningRound("test",7,1000,9000,10,1,1,Map.of(),-1,0,false,"",0);
        var next=r.dimensionalStorage(Infinity.storage(5)).extend(Infinity.seconds(5)*1000);
        check(next.endsAt()==24000 && next.capacity()==45 && r.capacity()==10 && Infinity.radius(5)==3);
        check(MiningRound.EMPTY.dimensionalStorage(5)==MiningRound.EMPTY);
        System.out.println("Ascensão: seis joias, 30 níveis e 41 seleções válidas.");
    }
}

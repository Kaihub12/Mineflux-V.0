import br.com.mineflux.core.Gear;
import br.com.mineflux.core.qa.AdminPolicy;
import static br.com.mineflux.core.qa.AdminPolicy.*;
import java.util.UUID;
public final class AdminPolicyTest {
    static int n;
    static void check(boolean b){if(!b)throw new AssertionError("assert "+n);n++;}
    public static void main(String[] args){
        int[] maximum={0,100,1000000,100000000,10,5,0,6};
        String[] names={"status","nivel","xp","moedas","mochila","ferramenta","minas","gemas"};
        check(Op.values().length==8&&Gear.values().length==6);
        var target=UUID.randomUUID();var stranger=UUID.randomUUID();
        for(Op op:Op.values()){
            int max=maximum[op.ordinal()];check(op.maximum(10)==max);
            check(op.id.equals(names[op.ordinal()])&&Op.find(op.id)==op);
            for(int gear=-2;gear<=7;gear++)for(int v:new int[]{-1,0,1,max-1,max,max+1,Integer.MAX_VALUE,Integer.MIN_VALUE}){
                boolean yes=(max==0?v==0:v>=1&&v<=max)&&(op==Op.GEAR?gear>=0&&gear<6:gear==-1);
                check(op.valid(v,gear,10)==yes);
            }
            if(op==Op.STATUS)continue;
            int g=op==Op.GEAR?0:-1,v=max==0?0:1;
            var intent=new Intent(op,target,v,g);String t=UUID.randomUUID().toString();
            for(int i=-1;i<=201;i++)
                check(tokenMatches(t,t,intent,intent,1000,1000+i)==(i>=0&&i<200));
            check(!tokenMatches(t,"bad",intent,intent,1000,1001));
            check(!tokenMatches(t,t,intent,new Intent(op,stranger,v,g),1000,1001));
            check(!tokenMatches(t,t,intent,new Intent(op,target,v+1,g),1000,1001));
            check(!tokenMatches(t,t,intent,new Intent(op,target,v,g+1),1000,1001));
            check(!tokenMatches(t,t,intent,new Intent(Op.STATUS,target,v,g),1000,1001));
        }
        for(String good:new String[]{"","Lucca","Player_10","a".repeat(16)})check(validName(good));
        for(String bad:new String[]{null,"a".repeat(17),"@a","@s","x y","../a","a:ef","a\u0000"})check(!validName(bad));
        for(String bad:new String[]{null,"","/mf","status ","@a","reset","STATUS"})check(Op.find(bad)==null);
        System.out.println("ADMIN_POLICY_PASS "+n+" matrix/intent/expiry tests");
    }
}

import br.com.mineflux.core.qa.AdminPolicy;
import br.com.mineflux.core.qa.AdminPolicy.Op;
import br.com.mineflux.core.qa.AdminPolicy.Intent;
import br.com.mineflux.core.qa.QaViews;
import br.com.mineflux.core.qa.TestPolicy;
import java.util.*;

/** Independent boundary table frozen from the explicit dispatcher of 57c114,
 * checking the cross-team new allowlist/policies, not a substitute for real NeoForge. */
public final class MfAdminContractTest {
    static int checks;
    static void check(boolean v,String m){if(!v)throw new AssertionError(m);checks++;}
    public static void main(String[] args){
        var old=Map.of("status",0,"minas",0,"nivel",100,"xp",1_000_000,"moedas",100_000_000,"mochila",10,"gemas",6,"ferramenta",5);
        check(Op.values().length==old.size(),"same eight typed commands as written");
        for(var row:old.entrySet()){
            Op op=Op.find(row.getKey());int max=row.getValue();
            check(op!=null&&op.maximum(10)==max,"exact original max: "+row.getKey());
            for(int n:new int[]{Integer.MIN_VALUE,-1,0,1,Math.max(2,max/2),max,max+1,Integer.MAX_VALUE})
                for(int g=-3;g<=7;g++){
                    boolean expected=(max==0?n==0:n>=1&&n<=max)&&(row.getKey().equals("ferramenta")?g>=0&&g<6:g==-1);
                    check(op.valid(n,g,10)==expected,"bound "+row.getKey()+"/"+n+"/"+g);
                }
        }
        for(String bad:Arrays.asList(null,"","/mf","status @a","XP","moedas 1","minas\n/op"))check(Op.find(bad)==null,"unknown operation");
        for(String name:List.of("","User1","ABCDEFGHIJKLMNOP","Nome_123"))check(AdminPolicy.validName(name),"exact name shaped");
        for(String name:Arrays.asList(null," ","@a","/op","a:b","é","ABCDEFGHIJKLMNOPQ","A\nB"))check(!AdminPolicy.validName(name),"unsafe target syntax");
        var a=UUID.fromString("00000000-0000-0000-0000-000000000001");
        var b=UUID.fromString("00000000-0000-0000-0000-000000000002");
        String token="7fb8cd12-bd9e-45e3-b2c3-94865853ad24";
        var ref=new Intent(Op.GEAR,a,3,2);
        check(AdminPolicy.tokenMatches(token,token,ref,ref,20,20),"first tick exact intent");
        check(AdminPolicy.tokenMatches(token,token,ref,ref,20,219),"last tick exact intent");
        for(var wrong:List.of(new Intent(Op.GEAR,b,3,2),new Intent(Op.GEAR,a,4,2),new Intent(Op.GEAR,a,3,1),new Intent(Op.GEMS,a,3,2)))
            check(!AdminPolicy.tokenMatches(token,token,ref,wrong,20,21),"token bound to operation/target/value/gear");
        check(!AdminPolicy.tokenMatches(token,token,ref,ref,20,220),"expiry exclusive");
        check(!AdminPolicy.tokenMatches(token,token,ref,ref,20,19),"time rollback");
        check(!AdminPolicy.tokenMatches("", "",ref,ref,20,21)&&!AdminPolicy.tokenMatches(token,"forged",ref,ref,20,21)
                &&!AdminPolicy.tokenMatches(null,token,ref,ref,20,21),"token required");
        for(boolean op:new boolean[]{false,true})for(boolean dedicated:new boolean[]{false,true})for(boolean lan:new boolean[]{false,true})
            for(boolean owner:new boolean[]{false,true})for(int players=0;players<=3;players++)
                check(TestPolicy.permitted(op,dedicated,lan,owner,players)==(op||!dedicated&&!lan&&owner&&players<=1),
                        "solo owner vs OP/dedicated/public");
        for(var v:QaViews.all()){
            check(TestPolicy.validId(v.id()),"catalog wire ID "+v.id());
            if(!v.manual()){
                check(TestPolicy.validPose(v.x(),v.y(),v.z(),v.yaw(),v.pitch()),"finite server frame "+v.id());
                if(v.zone()==QaViews.Zone.HUB)check(TestPolicy.safeHubCell((int)Math.floor(v.x()),(int)Math.floor(v.y()),(int)Math.floor(v.z())),
                        "1-block margin of auto-trigger "+v.id());
            }
        }
        System.out.println("MF_ADMIN_CROSS_CONTRACT_OK "+checks+" assertions (pure Java, not Minecraft)");
    }
}

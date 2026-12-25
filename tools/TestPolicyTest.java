import br.com.mineflux.core.qa.TestPolicy;
public final class TestPolicyTest {
    private static int n;
    private static void expect(boolean b){if(!b)throw new AssertionError("TestPolicy assertion "+n);n++;}
    public static void main(String[]args){
        for(boolean op:new boolean[]{false,true})
        for(boolean dedicated:new boolean[]{false,true})
        for(boolean lan:new boolean[]{false,true})
        for(boolean owner:new boolean[]{false,true})
        for(int players=0;players<=20;players++)
            expect(TestPolicy.permitted(op,dedicated,lan,owner,players)==(op||!dedicated&&!lan&&owner&&players<=1));
        expect(TestPolicy.validId(""));
        expect(TestPolicy.validId("portal_ferro"));
        expect(TestPolicy.validId("__cancel"));
        expect(TestPolicy.validId("a".repeat(40)));
        for(String bad:new String[]{null,"a".repeat(41),"../../xyz","/tp","1 2 3","-1","a:B","ã","\u0000"})
            expect(!TestPolicy.validId(bad));
        expect(TestPolicy.validPose(.5,65,-47.5,-180,90));
        for(double bad:new double[]{Double.NaN,Double.NEGATIVE_INFINITY,Double.POSITIVE_INFINITY,30000000,-30000000}){
            expect(!TestPolicy.validPose(bad,65,0,0,0));
            expect(!TestPolicy.validPose(0,65,bad,0,0));
        }
        for(double bad:new double[]{64.5,4096,-4096,Double.NaN,Double.POSITIVE_INFINITY})expect(!TestPolicy.validPose(0,bad,0,0,0));
        for(float bad:new float[]{181,-181,Float.NaN,Float.POSITIVE_INFINITY})expect(!TestPolicy.validPose(0,65,0,bad,0));
        for(float bad:new float[]{91,-91,Float.NaN,Float.POSITIVE_INFINITY})expect(!TestPolicy.validPose(0,65,0,0,bad));
        for(int dt=-1;dt<=100;dt++){
            expect(TestPolicy.due(100+dt,100)==(dt<0||dt>=80));
            expect(TestPolicy.retry(100+dt,100)==(dt>=10));
        }
        System.out.println("TEST_POLICY_PASS "+n+" rules");
    }
}

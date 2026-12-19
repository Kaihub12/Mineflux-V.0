import br.com.mineflux.core.ProgressStrip;

public final class ProgressStripTest {
    private static int checked=0;
    private static void check(boolean v){checked++;if(!v)throw new AssertionError("checagem "+checked);}
    public static void main(String[] args){
        check(ProgressStrip.percent(25,100)==25);
        check(ProgressStrip.percent(0,0)==0);
        check(ProgressStrip.fill(-1,100,70)==0);
        check(ProgressStrip.fill(0,100,70)==0);
        check(ProgressStrip.fill(30,100,70)==21);
        check(ProgressStrip.fill(101,100,70)==70);
        check(ProgressStrip.percent(Long.MAX_VALUE-1,Long.MAX_VALUE)==99);
        check(ProgressStrip.percent(Long.MAX_VALUE,Long.MAX_VALUE)==100);
        for(int w=0;w<=350;w++)for(int points:new int[]{0,16,70}){
            int level=51,xp=37;
            var l=ProgressStrip.labels(w,level,points,xp);
            int limit=Math.max(0,w-2*ProgressStrip.PAD);
            check(l.levelLimit()>=0&&l.levelLimit()<=limit);
            int ink=Math.min(l.levelLimit(),level)+(l.showPoints()?ProgressStrip.GAP+points:0)
                    +(l.showXp()?ProgressStrip.GAP+xp:0);
            check(ink<=limit);
            check(!l.showPoints()||points>0);
            if(w>=ProgressStrip.desired(level,points,xp))check(l.showXp()&&l.showPoints()==(points>0));
        }
        System.out.println("ProgressStrip: "+checked+" checagens da régua de XP passaram.");
    }
}

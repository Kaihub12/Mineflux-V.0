package br.com.mineflux.core.qa;

import br.com.mineflux.core.Gear;
import java.util.UUID;

/** The command dispatcher and the panel share the same closed list of typed actions. */
public final class AdminPolicy {
    public enum Op {
        STATUS("status",0), LEVEL("nivel",100), XP("xp",1000000), COINS("moedas",100000000),
        BAG("mochila",-1), GEAR("ferramenta",-1), MINES("minas",0), GEMS("gemas",6);
        public final String id;
        private final int bound;
        Op(String id,int bound){this.id=id;this.bound=bound;}
        public int maximum(int maxTier){return this==BAG?maxTier:this==GEAR?Gear.MAX_LEVEL:bound;}
        public boolean valid(int value,int gear,int maxTier){
            int max=maximum(maxTier);
            return (max==0?value==0:value>=1&&value<=max)
                    &&(this==GEAR?gear>=0&&gear<Gear.values().length:gear==-1);
        }
        public static Op find(String id){for(Op op:values())if(op.id.equals(id))return op;return null;}
    }
    public record Intent(Op op,UUID target,int value,int gear){}
    public static final int CONFIRM_TICKS=200;
    public static boolean validName(String name){
        if(name==null||name.length()>16)return false;
        for(int i=0;i<name.length();i++){
            char c=name.charAt(i);
            if(!(c>='a'&&c<='z'||c>='A'&&c<='Z'||c>='0'&&c<='9'||c=='_'))return false;
        }
        return true;
    }
    public static boolean tokenMatches(String expected,String actual,Intent a,Intent b,long at,long now){
        return expected!=null&&!expected.isEmpty()&&expected.equals(actual)&&a!=null&&a.equals(b)
                &&now>=at&&now-at<CONFIRM_TICKS;
    }
    private AdminPolicy(){}
}

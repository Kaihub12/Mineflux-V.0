package br.com.mineflux.core.qa;
import br.com.mineflux.core.HiddenNexusDiscovery;
import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.MineLayout;

/** Small pure contract. The service also authenticates the real player and world. */
public final class TestPolicy {
    public static final int MAX_PENDING=8, WAIT_TICKS=80, RETRY_TICKS=10;
    /** A published integrated/LAN server is not a solo world. */
    public static boolean permitted(boolean op,boolean dedicated,boolean published,boolean owner,int players){
        return op||!dedicated&&!published&&owner&&players<=1;
    }
    public static boolean validId(String id){
        if(id==null||id.length()>40)return false;
        for(int i=0;i<id.length();i++){
            char c=id.charAt(i);
            if(!(c>='a'&&c<='z'||c>='0'&&c<='9'||c=='_'))return false;
        }
        return true;
    }
    public static boolean validPose(double x,double y,double z,float yaw,float pitch){
        return Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z)&&Math.abs(x)<30000000&&Math.abs(z)<30000000
                &&Math.abs(y)<4096&&y==Math.floor(y)&&Float.isFinite(yaw)&&yaw>=-180&&yaw<=180
                &&Float.isFinite(pitch)&&pitch>=-90&&pitch<=90;
    }
    /** Do not land on, or immediately beside, an auto-admission or secret reward trigger. */
    public static boolean safeHubCell(int x,int y,int z){
        if(y<HubLayout.FLOOR-7)return false;
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
            if(MineLayout.hubPortal(x+dx,y,z+dz)!=null||
               HiddenNexusDiscovery.find(x+dx,y,z+dz,true,HubLayout.secretSites())>=0)return false;
        }
        return true;
    }
    public static boolean due(long now,long requested){return now<requested||now-requested>=WAIT_TICKS;}
    public static boolean retry(long now,long previous){return now>=previous&&now-previous>=RETRY_TICKS;}
    private TestPolicy(){}
}

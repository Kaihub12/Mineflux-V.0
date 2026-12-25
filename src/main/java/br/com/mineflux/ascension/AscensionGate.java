package br.com.mineflux.ascension;

import br.com.mineflux.core.ascension.AscensionEncounter.*;
import java.util.UUID;

/** Pure boundary rules; runtime extracts observations and controls physical raycasts separately. */
public final class AscensionGate {
  public static final long ARM_TICKS=600, OUTRO_TICKS=40;
  public static final double CX=.5,CY=65,CZ=-53.5,SEAL_RANGE=4.5;
  public static boolean owns(UUID leaseOwner,UUID actor,String leaseToken,String supplied){
    return leaseOwner!=null&&leaseOwner.equals(actor)&&leaseToken!=null&&leaseToken.length()==36
      &&leaseToken.equals(supplied);
  }
  public static boolean requestFresh(long revision,long seen,long lastSequence,long sequence){
    return revision>=0&&seen>=0&&seen<=revision&&revision-seen<=20
      &&sequence>lastSequence&&sequence>0&&sequence<=1_000_000;
  }
  public static boolean stableSample(long now,long sampled,double x,double y,double z,double sx,double sy,double sz){
    return sampled>=0&&now>=sampled&&now-sampled<=1
      &&Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z)
      &&Double.isFinite(sx)&&Double.isFinite(sy)&&Double.isFinite(sz)
      &&Math.abs(y-CY)<=.05&&Math.abs(sy-CY)<=.05
      &&Math.hypot(x-sx,z-sz)<=.20;
  }
  public static Mark floorMark(int x,int y,int z){
    if(y!=64)return null;
    for(Mark m:Mark.values())
      if(x==Math.floor(CX+m.x)&&z==Math.floor(CZ+m.z))return m;
    return null;
  }
  public static boolean standing(Mark m,double x,double z){
    return m!=null&&Double.isFinite(x)&&Double.isFinite(z)
      &&Math.hypot(x-CX-m.x,z-CZ-m.z)<=.78;
  }
  public static Route pact(Mark m){
    return m==Mark.SW?Route.ANCHOR:m==Mark.SE?Route.BREACH:m==Mark.N?Route.RELAY:null;
  }
  public static int allowed(Loadout l){
    int bits=0;for(Technique t:Technique.values())if(l.allows(t))bits|=1<<t.ordinal();return bits;
  }
  public static boolean validTechnique(int ordinal,int allowed){
    return ordinal==-1||ordinal>=0&&ordinal<Technique.values().length&&(allowed&(1<<ordinal))!=0;
  }
  public static boolean inArena(double x,double y,double z){
    return Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z)&&x>=-6&&x<7&&z>=-59&&z<-46&&y>=65&&y<67;
  }
  private AscensionGate(){}
}

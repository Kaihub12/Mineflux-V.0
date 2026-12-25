import br.com.mineflux.client.guardian.*;
import java.util.*;
/** Exports posed cuboid corner coordinates to the private QA renderer; not game footage. */
public class GuardianPoseCard{
 public static void main(String[] ignored){
  for(int rig:new int[]{0,1,2,3,5})for(var state:new AscensionSilhouette.State[]{AscensionSilhouette.State.BRACED,AscensionSilhouette.State.READ}){
   for(var p:GuardianGeometry.parts(rig)){
    var a=AscensionSilhouette.angles(state,rig,p.name(),1f);
    for(var b:p.boxes()){
     System.out.printf("%d %s %s %d %d %d %d %d",rig,state,p.name(),b.u(),b.v(),b.w(),b.h(),b.d());
     for(int i=0;i<8;i++){
      double x=b.x()+((i&1)!=0?b.w():0),y=b.y()+((i&2)!=0?b.h():0),z=b.z()+((i&4)!=0?b.d():0);
      double Y=y*Math.cos(a.x())-z*Math.sin(a.x()),Z=y*Math.sin(a.x())+z*Math.cos(a.x()),X=x*Math.cos(a.y())+Z*Math.sin(a.y());
      System.out.printf(Locale.ROOT," %.5f %.5f %.5f",p.x()+X*Math.cos(a.z())-Y*Math.sin(a.z()),p.y()+X*Math.sin(a.z())+Y*Math.cos(a.z()),p.z()-x*Math.sin(a.y())+Z*Math.cos(a.y()));
     }
     System.out.println();
    }
   }
  }
 }
}

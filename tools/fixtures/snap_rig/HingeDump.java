import br.com.mineflux.core.*;
import java.io.*;
/** Targeted finer Java sweep of the native seam. No runtime asset/fixture change. */
public final class HingeDump {
 public static void main(String[] args)throws Exception{
  boolean idle=args[0].equals("idle");
  try{RigDump.confirmed=ArsenalMotion.class.getMethod("glove",ArsenalMotion.Draw.class,int.class,int.class,int.class,double.class,double.class,boolean.class,boolean.class,int.class);}
  catch(NoSuchMethodException old){RigDump.confirmed=null;}
  try(PrintWriter out=new PrintWriter(new BufferedWriter(new FileWriter(args[1])))){
   out.println("tick,time,id,m00,m01,m02,m03,m10,m11,m12,m13,m20,m21,m22,m23");
   for(int k=0;k<51;k++){double clock=k*2*Math.PI/.095/51;
     for(int i=0;i<=200;i++){write(out,i*.01,clock,idle);write(out,30+i*.01,clock,idle);}
   }
  }
 }
 static void write(PrintWriter out,double t,double clock,boolean idle)throws Exception{
  RigDump.Draw d=new RigDump.Draw(-1,true,null);
  RigDump.run(d,6,0,idle?0:Infinity.ALL,t,clock,false,true,idle?0:63);
  for(int id:new int[]{14,27}){
   out.print(t+","+clock+","+id);for(double v:d.parts.get(id))out.print(","+Double.toString(v));out.println();
  }
 }
}

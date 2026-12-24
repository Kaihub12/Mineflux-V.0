import br.com.mineflux.core.*;
import java.util.*;
import java.lang.reflect.*;
import java.security.*;
import java.nio.*;
import java.io.*;
/** Captures actual ArsenalMotion.Draw transform sequence, in model pixels. Mimics the client's float angle conversion. */
public final class RigDump {
 static final int ALL=Infinity.ALL;
 static final class Draw implements ArsenalMotion.Draw {
   ArrayDeque<double[]> stack=new ArrayDeque<>();
   double[] m={1,0,0,0,0,1,0,0,0,0,1,0};
   ArrayList<Integer> facets=new ArrayList<>();
   TreeMap<Integer,double[]> parts=new TreeMap<>();
   final int socket; final boolean mats; int energy; MessageDigest md;
   Draw(int s,boolean mats,MessageDigest digest){socket=s;this.mats=mats;md=digest;}
   void event(int type,long...x){if(md!=null){md.update((byte)type); for(long v:x){for(int i=0;i<8;i++)md.update((byte)(v>>>(i*8)));}}}
   public void push(){event(0);stack.push(m.clone());}
   public void pop(){event(1);m=stack.pop();}
   public void move(double x,double y,double z){event(2,Double.doubleToLongBits(x),Double.doubleToLongBits(y),Double.doubleToLongBits(z));
     if(mats){m[3]+=m[0]*x+m[1]*y+m[2]*z;m[7]+=m[4]*x+m[5]*y+m[6]*z;m[11]+=m[8]*x+m[9]*y+m[10]*z;}}
   public void turn(int axis,double theta){event(3,axis,Double.doubleToLongBits(theta));if(!mats)return;
     // Articulated casts angle to float before Axis.rotationDegrees.
     double a=Math.toRadians((float)theta),c=Math.cos(a),s=Math.sin(a);int x=(axis+1)%3,y=(axis+2)%3;
     for(int i=0;i<12;i+=4){double u=m[i+x],v=m[i+y];m[i+x]=u*c+v*s;m[i+y]=v*c-u*s;}}
   public void part(int id){event(4,id); if(id>=34&&id<=39)facets.add(id-34);if(mats&&id>=8&&id<=27){
        if(parts.put(id,m.clone())!=null)throw new AssertionError("duplicate physical part "+id);}}
   public int energySocket(){return socket;}
   public void energyAtSocket(){event(5);energy++;}
   void check(){if(!stack.isEmpty())throw new AssertionError("stack");}
 }
 static java.lang.reflect.Method confirmed;
 static void run(Draw d,int stage,int prep,int mask,double age,double tick,boolean command,boolean motion,int effects)throws Exception {
    if(confirmed!=null)confirmed.invoke(null,d,stage,prep,mask,age,tick,command,motion,effects);
    else ArsenalMotion.glove(d,stage,prep,mask,age,tick,command,motion);
    d.check();
 }
 static Draw pose(double t,double clock,boolean move,int stage,int prep,int effects,int socket)throws Exception {
    Draw d=new Draw(socket,true,null);run(d,stage,prep,ALL,t,clock,false,move,effects);return d;
 }
 static void need(boolean ok,String s){if(!ok)throw new AssertionError(s);}
 static void digest()throws Exception {
    MessageDigest d=MessageDigest.getInstance("SHA-256");int frames=0;int legal=0;
    int[] counts={800,800,800,800,800,800};
    for(int mask=0;mask<63;mask++){if(mask!=0&&!Infinity.valid(mask,counts))continue;if(mask!=0)legal++;
      for(int stage=0;stage<=6;stage++)for(int clock=0;clock<3;clock++)for(boolean motion:new boolean[]{false,true})
      for(int age=0;age<=128;age++)for(int prep:new int[]{0,mask})for(boolean command:new boolean[]{false,true}){
        Draw f=new Draw((age+clock)%7-1,false,d);
        run(f,stage,prep,mask,age*.25,clock*37.37,command,motion,0);frames++;
      }
    }System.out.println("frames="+frames+" valid combinations="+legal+" SHA256="+HexFormat.of().formatHex(d.digest()));
 }
 static void controls()throws Exception {
   if(confirmed==null)return;
   int count=0;for(int clock=0;clock<4;clock++)for(double age=0;age<32;age+=.125){
      for(int effects:new int[]{0,45,47,61,63})for(boolean motion:new boolean[]{false,true}){
        Draw d=pose(age,clock*11.7,motion,6,7,effects,3);
        need(d.parts.size()==14&&d.parts.containsKey(14),"all original rigid parts, "+age);
        need(d.energy==0,"legacy socket light during ALL");
        need(d.facets.size()<=6,"facet cap "+d.facets);
        if(effects==0||!motion)need(d.facets.isEmpty(),"unconfirmed or reduced has facets");
        for(int bit:d.facets)need((effects&(1<<bit))!=0,"spent/unknown channel highlighted");
        count++;
      }
      Draw reduced=pose(age,clock*11.7,false,6,7,63,-1),r=pose(0,0,false,6,7,63,-1);
      if(age<32)for(int id:r.parts.keySet())need(Arrays.equals(r.parts.get(id),reduced.parts.get(id)),"reduced moving");
   }
   for(int stage=0;stage<6;stage++){
      for(double age:new double[]{0,4,11,18,20,31.9}){
         Draw actual=pose(age,0,true,stage,0,63,5),expected=new Draw(5,true,null);
         run(expected,stage,0,0,age,0,false,true,0);
         need(actual.parts.keySet().equals(expected.parts.keySet()),"partial stage part set");
         for(int id:actual.parts.keySet())need(Arrays.equals(actual.parts.get(id),expected.parts.get(id)),"ALL below stage6");
         need(actual.facets.equals(expected.facets)&&actual.energy==expected.energy,"no locked snap charge");
      }
   }
   System.out.println("controls: "+count+" ALL combinations, finite parts, reduced, stage gating, effective channel facets");
 }
 static void geometry(String path,boolean nativeIdle)throws Exception {
    // 0.04 tick grid plus exact contact/release and endpoint boundaries. Sweep ambient idle clock across entry & exit.
    TreeSet<Double> times=new TreeSet<>();for(int i=0;i<=800;i++)times.add(i*.04);for(double t:new double[]{17.95,18,18.05,18.25,19.5,21,31.99,32})times.add(t);
    try(PrintWriter out=new PrintWriter(new BufferedWriter(new FileWriter(path)))){
      out.println("tick,time,id,m00,m01,m02,m03,m10,m11,m12,m13,m20,m21,m22,m23");
      for(double t:times)write(out,t,100,nativeIdle);
      for(int k=0;k<31;k++){double clock=k*2*Math.PI/.095/31;
        for(int i=0;i<=40;i++){write(out,i*.05,clock,nativeIdle);write(out,30+i*.05,clock,nativeIdle);}
      }
    }
 }
 static void write(PrintWriter out,double t,double clock,boolean nativeIdle)throws Exception {
    Draw d=new Draw(-1,true,null);
    if(nativeIdle)run(d,6,0,0,t,clock,false,true,0);else run(d,6,0,ALL,t,clock,false,true,63);
    for(var e:d.parts.entrySet()){
       out.print(t+","+clock+","+e.getKey());for(double v:e.getValue())out.print(","+Double.toString(v));out.println();
    }
 }
 public static void main(String[] a)throws Exception {
    try{confirmed=ArsenalMotion.class.getMethod("glove",ArsenalMotion.Draw.class,int.class,int.class,int.class,double.class,double.class,boolean.class,boolean.class,int.class);}
    catch(NoSuchMethodException old){confirmed=null;}
    switch(a[0]){case "digest"->digest();case "controls"->controls();case "geometry"->geometry(a[1],false);case "idle"->geometry(a[1],true);default->throw new IllegalArgumentException();}
 }
}

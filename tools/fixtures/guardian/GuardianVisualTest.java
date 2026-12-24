import br.com.mineflux.client.guardian.GuardianGeometry;
import br.com.mineflux.client.guardian.GuardianPose;
import java.util.Arrays;
import java.util.HashSet;

public final class GuardianVisualTest {
    static long checks=0;
    static void check(boolean v,String msg){checks++;if(!v)throw new AssertionError(msg);}
    static double[] world(GuardianGeometry.Part p,GuardianPose.Angles a,double x,double y,double z){
        // ModelPart translates to pivot then multiplies a ZYX rotation, applied to vertices X then Y then Z.
        double c=Math.cos(a.x()),s=Math.sin(a.x()),u=y*c-z*s,v=y*s+z*c;
        y=u;z=v;c=Math.cos(a.y());s=Math.sin(a.y());u=x*c+z*s;v=z*c-x*s;x=u;z=v;
        c=Math.cos(a.z());s=Math.sin(a.z());u=x*c-y*s;v=x*s+y*c;x=u;y=v;
        return new double[]{x+p.x(),y+p.y(),z+p.z()};
    }
    public static void main(String[] args){
        var shapes=new HashSet<String>();
        for(int g=0;g<6;g++){
            var parts=GuardianGeometry.parts(g);
            int cubes=0;double[] min={99,99,99},max={-99,-99,-99};
            var names=new HashSet<String>();var shape=new StringBuilder();boolean animated=false;
            for(var part:parts){
                check(names.add(part.name()),"duplicate part");
                shape.append(part.name()).append(':').append(part.x()).append(part.y()).append(part.z());
                for(var b:part.boxes()){
                    cubes++;
                    check(b.w()>0&&b.h()>0&&b.d()>0,"degenerate cuboid");
                    check(b.u()>=0&&b.v()>=0&&b.u()+2*(b.w()+b.d())<=128&&b.v()+b.d()+b.h()<=128,"UV bounds");
                    shape.append(b.x()).append(',').append(b.y()).append(',').append(b.z()).append(';');
                    for(int phase=0;phase<=5;phase++)for(int tell=0;tell<8;tell++)for(int stage=0;stage<3;stage++)
                    for(boolean motion:new boolean[]{false,true}) for(int tick=0;tick<=20;tick+=5){
                        var a=GuardianPose.angles(g,part.name(),phase,tell,stage,tick,20,motion);
                        animated|=a.x()!=0||a.y()!=0||a.z()!=0;
                        if(!motion&&tick>0)check(a.equals(GuardianPose.angles(g,part.name(),phase,tell,stage,0,20,false)),"motion reduced not still");
                        for(int k=0;k<8;k++){
                            var pos=world(part,a,b.x()+((k&1)==0?0:b.w()),b.y()+((k&2)==0?0:b.h()),b.z()+((k&4)==0?0:b.d()));
                            for(int i=0;i<3;i++){
                                check(Double.isFinite(pos[i]),"nonfinite");
                                min[i]=Math.min(min[i],pos[i]);max[i]=Math.max(max[i],pos[i]);
                            }
                        }
                    }
                }
            }
            check(shapes.add(shape.toString()),"duplicate shape");
            check(animated&&cubes>12&&cubes<=48&&parts.length<=12,"geometry/rig budget");
            System.out.printf("%s: %d cuboids, %d joints, envelope %s .. %s%n",GuardianGeometry.NAMES[g],cubes,parts.length,Arrays.toString(min),Arrays.toString(max));
            // Compare all sampled extrema against the actual .9 x 2.6 collision envelope.
            check(min[0]>=-7.201&&max[0]<=7.201&&min[2]>=-7.201&&max[2]<=7.201&&min[1]>=-17.601&&max[1]<=24.001,"hitbox: "+GuardianGeometry.NAMES[g]);
        }
        check(GuardianPose.validCue(2,-3.7,0),"Tempo actual return marker invisible");
        check(GuardianPose.validCue(1,-5,5)&&GuardianPose.validCue(2,5,-5),"valid edge cue");
        check(!GuardianPose.validCue(3,-3.7,0)&&!GuardianPose.validCue(2,-5.001,0)
                &&!GuardianPose.validCue(2,Double.NaN,0)&&!GuardianPose.validCue(1,0,Double.POSITIVE_INFINITY),"invalid cue");
        for(int stage=0;stage<3;stage++)for(int tell=0;tell<8;tell++)for(int t=0;t<=20;t++){
            var out=GuardianPose.angles(4,"pendulum",1,tell,stage,t,20,true);
            var back=GuardianPose.angles(4,"pendulum",3,tell,stage,20-t,20,true);
            check(Math.abs(out.z()-back.z())<.00001f,"Tempo trajectory mismatch");
            var hold=GuardianPose.angles(4,"pendulum",2,tell,stage,t,20,true);
            check(Math.abs(hold.z()-GuardianPose.angles(4,"pendulum",1,tell,stage,20,20,true).z())<.00001f,"Tempo pause mismatch");
        }
        System.out.printf("GUARDIAN_GEOMETRY_OK %d sampled assertions; all six physical envelopes, distinct assets, motion-reduced poses, pendulum return%n",checks);
    }
}

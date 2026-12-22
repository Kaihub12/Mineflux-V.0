import br.com.mineflux.core.ArsenalMotion;
import br.com.mineflux.core.Infinity;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Sparse kinematic snapshots of the real rig; no screen, audio, human visual or FPS claims. */
public final class GauntletChoreographyTest {
    // Dorsal plate, centres near four distal phalanges and the thumb. Coordinates in model pixels.
    private static final double[][] MARKS = {{0,0,3}, {-4.065,9.4,0}, {-1.355,10.6,0},
            {1.355,10.2,0}, {4.065,9.1,0}, {8.0,3.6,0}};
    private static final int[] DISTAL = {17,20,23,26,27};
    private static final int ALL = Infinity.ALL;
    private static void need(boolean ok,String label) { if(!ok)throw new AssertionError(label); }

    private static final class Frame implements ArsenalMotion.Draw {
        private final ArrayDeque<double[]> stack=new ArrayDeque<>();
        private double[] m={1,0,0,0, 0,1,0,0, 0,0,1,0};
        private final double[][] sample=new double[MARKS.length][];
        private final List<double[]> energy=new ArrayList<>();
        private double[] middlePad,thumbPad,socket;
        private final int lit;
        Frame(){this(-1);}
        Frame(int lit){this.lit=lit;}
        public int energySocket(){return lit;}
        public void energyAtSocket(){need(socket==null,"socket callback duplicado");socket=point(0,0,0);}

        public void push(){stack.push(m.clone());}
        public void pop(){m=stack.pop();}
        private double[] point(double x,double y,double z){
            return new double[]{m[0]*x+m[1]*y+m[2]*z+m[3],m[4]*x+m[5]*y+m[6]*z+m[7],
                    m[8]*x+m[9]*y+m[10]*z+m[11]};
        }
        public void move(double x,double y,double z){
            double[] q=point(x,y,z); m[3]=q[0];m[7]=q[1];m[11]=q[2];
        }
        public void turn(int axis,double degrees){
            int a=(axis+1)%3,b=(axis+2)%3;
            double angle=Math.toRadians(degrees),c=Math.cos(angle),s=Math.sin(angle);
            for(int i=0;i<12;i+=4){
                double u=m[i+a],v=m[i+b]; m[i+a]=u*c+v*s;m[i+b]=v*c-u*s;
            }
        }
        public void part(int id){
            if(id>=34 && id<=39)energy.add(point(0,0,0));
            // Pixel coordinates on the ORIGINAL middle finger and thumb, not on a redesign.
            if(id==23)middlePad=point(1.355,10.86,-.55);
            if(id==27)thumbPad=point(7.45,4,-.88);
            int i=-1;
            if(id>=8&&id<=14)i=0;
            else for(int j=0;j<DISTAL.length;j++)if(DISTAL[j]==id)i=j+1;
            if(i<0)return; // Distinct particle effects alone cannot satisfy this test.
            need(sample[i]==null,"peça estrutural duplicada "+id);
            double[] p=MARKS[i];
            sample[i]=point(p[0],p[1],p[2]);
        }
        private static double dist(double[] a,double[] b){
            return Math.sqrt(Math.pow(a[0]-b[0],2)+Math.pow(a[1]-b[1],2)+Math.pow(a[2]-b[2],2));
        }
        private double rms(Frame f){
            double sum=0;
            for(int i=0;i<sample.length;i++)sum+=Math.pow(dist(sample[i],f.sample[i]),2);
            return Math.sqrt(sum/sample.length);
        }
        private double fingerShape(Frame f){
            // All 15 internal distances are invariant under a rigid translation/turn of the whole glove.
            double max=0;
            for(int i=0;i<sample.length;i++)for(int j=0;j<i;j++)
                max=Math.max(max,Math.abs(dist(sample[i],sample[j])-dist(f.sample[i],f.sample[j])));
            return max;
        }
    }
    private static Frame frame(int stage,int prep,int cast,double age,boolean motion){
        Frame f=new Frame();
        // Fix absolute clock so ambient idle motion alone cannot pass the choreography comparison.
        ArsenalMotion.glove(f,stage,prep,cast,age,100,false,motion);
        need(f.stack.isEmpty()&&Arrays.stream(f.sample).noneMatch(p->p==null),"mão física incompleta");
        return f;
    }
    public static void main(String[] args){
        List<Frame> readable=new ArrayList<>();
        for(int i=0;i<7;i++){
            int gem=i<6?1<<i:ALL;
            Frame idle=frame(6,0,0,0,true);
            double peakTime=gem==ALL?18:gem==Infinity.POWER?12:16;
            Frame pre=frame(6,0,gem,5,true),peak=frame(6,0,gem,peakTime,true),out=frame(6,0,gem,29,true);
            need(pre.rms(idle)>.12,"antecipação invisível "+gem);
            need(pre.rms(peak)>.35 && peak.rms(out)>.35,"antecipação/impacto/recuperação iguais "+gem);
            need(peak.fingerShape(idle)>.40,"somente o punho roda, sem articulação perceptível "+gem);
            need(frame(6,0,gem,31.99,true).rms(idle)<.35,"mão salta ao terminar "+gem);
            Frame calm=frame(6,0,gem,peakTime,false);
            need(calm.energy.isEmpty(),"joia dispara efeito local em movimento reduzido "+gem);
            for(int t=0;t<ArsenalMotion.LENGTH;t++){
                need(frame(6,0,gem,t+.25,true).energy.size()<=6,"mais de seis peças de energia locais no tick "+t+", gesto "+gem);
            }
            for(Frame other:readable)need(calm.rms(other)>.30,
                    "gestos cosméticos confundíveis mesmo antes de cor e partículas: "+gem);
            double release=gem==ALL?18:12;
            var charge=frame(6,0,gem,release-.001,true).energy;
            var discharge=frame(6,0,gem,release+.001,true).energy;
            need(!charge.isEmpty()&&charge.size()==discharge.size(),"ruptura súbita do sinal da Joia "+gem);
            for(var before:charge){
                double nearest=Double.POSITIVE_INFINITY;
                for(var after:discharge)nearest=Math.min(nearest,Frame.dist(before,after));
                need(nearest<.2,"energia salta para fora do encaixe na liberação da Joia "+gem);
            }
            for(var after:discharge){
                double nearest=Double.POSITIVE_INFINITY;
                for(var before:charge)nearest=Math.min(nearest,Frame.dist(before,after));
                need(nearest<.2,"nova peça de energia surge longe da própria Joia "+gem);
            }
            readable.add(calm);
        }
        // Verify lip-to-lip geometry and the physical release, not a colour change or
        // two poses sampled at arbitrary times. The wrist is allowed to move rigidly.
        Frame latch=frame(6,0,ALL,11,true),hold=frame(6,0,ALL,17,true),slip=frame(6,0,ALL,19.5,true);
        double near=Frame.dist(latch.middlePad,latch.thumbPad);
        need(near>.6 && near<1.9,"pontas da mão original não encostam antes do Estalo: "+near);
        need(latch.rms(hold)<.01,"pose de contato escorrega antes da hora");
        need(Frame.dist(slip.middlePad,slip.thumbPad)>near+2.5,"Estalo troca o pulso, mas não solta os dedos");
        Frame wind=frame(6,0,Infinity.TIME,9,true),rewind=frame(6,0,Infinity.TIME,20,true);
        need(Frame.dist(wind.sample[0],rewind.sample[0])<.02,"Tempo não rebobina a trajetória");
        need(Frame.dist(frame(6,0,Infinity.TIME,12,true).sample[0],frame(6,0,Infinity.TIME,16,true).sample[0])<.001,
                "ponteiro mexe durante pausa temporal");
        // In the static rest rig at tick 0, the callback lies just beyond the highest original
        // facet and not under the stone; it must not survive the locked stage or reduced motion.
        double[][] sockets={{-1.355,3.86,3.48},{4.065,3.86,3.48},{1.355,3.86,3.48},
                {-4.065,3.86,3.48},{5.96,-.55,2.96},{0,-.14,3.94}};
        for(int i=0;i<6;i++){
            Frame normal=new Frame(i),locked=new Frame(i),minimal=new Frame(i);
            ArsenalMotion.glove(normal,i+1,0,0,0,0,false,true);
            ArsenalMotion.glove(locked,i,0,0,0,0,false,true);
            ArsenalMotion.glove(minimal,i+1,0,0,0,0,false,false);
            double[] socket=normal.socket,reference=sockets[i];
            need(socket!=null && Math.abs(socket[0]-reference[0])<1e-6 && Math.abs(socket[1]-reference[1])<1e-6
                    && socket[2]>=reference[2]+.99 && socket[2]<=reference[2]+1.15,"VFX dentro ou fora do cristal "+i);
            need(locked.socket==null && minimal.socket==null,"VFX visível em encaixe bloqueado ou modo mínimo");
        }
        int[] counts={800,800,800,800,800,800};
        int n=0;
        for(int mask=1;mask<=ALL;mask++){
            if(!Infinity.valid(mask,counts))continue;
            n++;
            int bits=Integer.bitCount(mask);
            for(int k=1;k<bits;k++){
                double boundary=(double)ArsenalMotion.LENGTH*k/bits;
                Frame a=frame(6,mask,mask,boundary-.01,true),b=frame(6,mask,mask,boundary+.01,true);
                need(a.rms(b)<.45,"corte mecânico na troca de Joia "+mask+"/"+k);
            }
            Frame first=frame(6,mask,mask,0,false),last=frame(6,mask,mask,31.99,false);
            need(first.rms(last)<1e-6,"jitter no modo reduzido "+mask);
            need(frame(6,mask,mask,32,true).rms(frame(6,mask,0,32,true))<1e-6,"recuperação incompleta "+mask);
        }
        need(n==41,"contagem de combinações preservadas");
        System.out.println("Coreografia: seis gestos, contato e soltura físicos no Estalo, reversão de Tempo, seis VFX na superfície e 41 seleções contínuas.");
    }
}

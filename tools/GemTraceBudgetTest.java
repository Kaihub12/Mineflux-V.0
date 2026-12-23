import br.com.mineflux.core.GemTraceBudget;
import br.com.mineflux.core.GauntletWrist;
import br.com.mineflux.core.GemSignature;
import br.com.mineflux.core.Infinity;
import br.com.mineflux.core.ArsenalMotion;
import java.util.HashSet;
import java.util.Arrays;
import java.util.Random;

public final class GemTraceBudgetTest {
    private static void require(boolean ok) { if (!ok) throw new AssertionError(); }

    private static final class Strokes implements GemSignature.Stroke {
        int count;
        long geometry;
        double zMax,firstZ,firstX,firstY,widthMax,maxLength,sumLength;
        double xMin=Double.POSITIVE_INFINITY,xMax=Double.NEGATIVE_INFINITY,zMin=Double.POSITIVE_INFINITY;
        int degenerate;boolean anchored;
        public void line(double ax,double ay,double az,double bx,double by,double bz,double half,int rgb){
            if(count++==0){firstZ=az;firstX=ax;firstY=ay;}
            if((ax==0&&ay==0&&az==0)||(bx==0&&by==0&&bz==0))anchored=true;
            require(half>0 && half<=.02 && rgb>=0 && rgb<=0xffffff);
            require(Double.isFinite(ax+ay+az+bx+by+bz+half));
            for(double coord:new double[]{ax,ay,az,bx,by,bz}){
                require(Math.abs(coord)<.60);
                geometry=geometry*31+Math.round(coord*100_000);
            }
            double len=Math.sqrt((bx-ax)*(bx-ax)+(by-ay)*(by-ay)+(bz-az)*(bz-az));
            if(len<1.0e-7)degenerate++;
            sumLength+=len;maxLength=Math.max(maxLength,len);
            xMin=Math.min(xMin,Math.min(ax,bx));xMax=Math.max(xMax,Math.max(ax,bx));
            zMin=Math.min(zMin,Math.min(az,bz));zMax=Math.max(zMax,Math.max(az,bz));
            widthMax=Math.max(widthMax,half);
        }
    }
    private static Strokes sample(int mask,double t,boolean unlock,int detail){
        Strokes s=new Strokes();
        require(GemSignature.draw(mask,t,unlock,detail,s)==s.count);
        require(s.count<=Math.clamp(detail,0,GemSignature.MAX_STROKES));
        return s;
    }
    private static final class SocketProbe implements ArsenalMotion.Draw{
        final int socket;
        int hits,depth; double x,y,z;
        SocketProbe(int socket){this.socket=socket;}
        public void push(){depth++;} public void pop(){require(--depth>=0);}
        public void move(double x,double y,double z){this.x=x;this.y=y;this.z=z;}
        public void turn(int axis,double degrees){} public void part(int id){}
        public int energySocket(){return socket;}
        public void energyAtSocket(){require(depth>=2);hits++;}
    }
    private static void sockets(){
        var centres=new HashSet<String>();
        for(int stage=0;stage<=6;stage++)for(int i=0;i<6;i++)for(boolean moving:new boolean[]{false,true}){
            var d=new SocketProbe(i);
            ArsenalMotion.glove(d,stage,(1<<stage)-1,1<<i,12,270,false,moving);
            require(d.depth==0 && d.hits==(moving&&i<stage?1:0));
            if(stage==6 && moving)require(centres.add(d.x+":"+d.y+":"+d.z));
        }
    }
    // Motion is shape and direction, not a color swap. Validate the actual stroke sink at all
    // integer detail budgets, including visual fallbacks on modest PCs. No claim on in-game FPS.
    private static void choreography(){
        for(int detail=4;detail<=24;detail++){
            for(int mask:new int[]{Infinity.POWER,Infinity.SPACE,Infinity.REALITY,Infinity.SOUL,Infinity.TIME,Infinity.MIND,Infinity.ALL}){
                var prep=sample(mask,6,false,detail);
                var hit=sample(mask,mask==Infinity.ALL?21:15,false,detail);
                var trail=sample(mask,23,false,detail);
                var end=sample(mask,31,false,detail);
                require(prep.count>0 && hit.count>0 && trail.count>0 && end.count>0);
                require(prep.degenerate==0 && hit.degenerate==0 && end.degenerate==0);
                require(prep.anchored && hit.anchored && trail.anchored);
                require(end.widthMax<hit.widthMax*.03);
                require(prep.geometry!=hit.geometry && hit.geometry!=trail.geometry);
                require(sample(mask,.03,false,detail).widthMax<prep.widthMax*.03);
            }
            // Both PS1-style 4-stroke feedback and full detail must show the snap wave leaving the hand.
            require(sample(Infinity.ALL,25,false,detail).zMax>sample(Infinity.ALL,17,false,detail).zMax+.16);
        }
        // In charge, the POWER petals contract, then the surface leaves the hand when the fist hits.
        var p2=sample(Infinity.POWER,2,false,24);var p10=sample(Infinity.POWER,10,false,24);
        require(p2.xMax-p2.xMin>1.5*(p10.xMax-p10.xMin));
        // SPACE traverses an actual depth gap; REALITY opens the *depth* of its sheared pane.
        var space=sample(Infinity.SPACE,18,false,24);require(space.zMax-space.zMin>.26);
        var f4=sample(Infinity.REALITY,4,false,24);var f18=sample(Infinity.REALITY,18,false,24);
        require(f18.zMax-f18.zMin>f4.zMax-f4.zMin+.12);
        // SOUL intake must already have visible lengths at charge onset (R2 clamped both endpoints to 1).
        var soul=sample(Infinity.SOUL,3,false,16);require(soul.sumLength>.08 && soul.degenerate==0);
        // Distinct neural terminals light when signal arrives; aggregate branch length grows in sequence.
        require(sample(Infinity.MIND,18,false,24).sumLength>1.75*sample(Infinity.MIND,3,false,24).sumLength);
        // Verify that the time sweep's tip changes direction; geometry sampled on the inclined dial
        // (phase shift and tilt do not affect the sign of these two large signed angular differences).
        double[] angle=new double[4];double[] ages={5,12,16,21};
        for(int k=0;k<ages.length;k++){
            int[] i={0};final int n=k;
            // Two hands start at the center; the first is the long sweep hand.
            GemSignature.draw(Infinity.TIME,ages[k],false,20,(ax,ay,az,bx,by,bz,hw,c)->{
                if(Math.abs(ax)<1e-10 && Math.abs(ay)<1e-10 && az>0 && i[0]++==0)angle[n]=Math.atan2(by-ay,bx-ax);
            });
            require(i[0]==2);
        }
        require(angle[1]>angle[0]+.6 && angle[1]>angle[3]+.6 && angle[1]==angle[2]);
    }
    private static void signatures(){
        sockets();
        choreography();
        require(GemSignature.LENGTH==ArsenalMotion.LENGTH);
        for(int stage=0;stage<=6;stage++)for(int old=0;old<=6;old++){
            int expected=stage>old?-(1<<(stage-1)):0;
            require(GemSignature.confirmed(true,old,stage,true,0)==expected);
            require(GemSignature.confirmed(false,old,stage,true,0)==0); // reconnect
            require(GemSignature.confirmed(true,old,stage,false,0)==0); // abrir a oficina não anuncia desbloqueio
            for(int m=1;m<65;m++){
                boolean valid=(m&~((1<<stage)-1))==0 && (m==63 || Integer.bitCount(m)<=3);
                require(GemSignature.confirmed(true,old,stage,true,m)==(valid?m:0));
                require(GemSignature.confirmed(false,old,stage,true,m)==0);
                require(GemSignature.confirmed(true,old,stage,false,m)==0);
            }
        }
        require(GemSignature.confirmed(true,-1,6,true,63)==0);
        require(GemSignature.confirmed(true,0,7,true,13)==0);
        var distinct=new HashSet<Long>();
        for(int i=0;i<6;i++)require(distinct.add(sample(1<<i,13,false,24).geometry));
        // Direction is visible without colour: Power advances from the wrist; Soul and a newly acquired stone return to it.
        require(sample(Infinity.POWER,18,false,24).zMax>sample(Infinity.POWER,8,false,24).zMax+.25);
        require(sample(Infinity.SOUL,8,false,24).firstZ>sample(Infinity.SOUL,23,false,24).firstZ+.26);
        require(sample(Infinity.REALITY,3,true,24).firstZ>sample(Infinity.REALITY,23,true,24).firstZ+.16);
        require(sample(Infinity.ALL,23,false,24).zMax>sample(Infinity.ALL,17,false,24).zMax+.08);
        require(sample(1,Double.NaN,false,24).count==0 && sample(2,Double.POSITIVE_INFINITY,false,24).count==0);
        require(sample(63,6,true,24).count==0);
        for(int mask=1;mask<=64;mask++){
            boolean legal=mask<64 && (Integer.bitCount(mask)<=3 || mask==63);
            for(int j=0;j<=65;j++){
                double age=j*.5;
                for(int detail:new int[]{0,1,4,6,8,12,16,24,28}){
                    Strokes s=sample(mask,age,false,detail);
                    if(!legal || detail<4 || age>=32)require(s.count==0);
                    else if(mask!=63 && Integer.bitCount(mask)>1){
                        int gem=ArsenalMotion.gesture(mask,age);
                        Strokes single=sample(gem,(age*Integer.bitCount(mask))%32,false,detail);
                        require(single.geometry==s.geometry && single.count==s.count);
                    }
                    if(Integer.bitCount(mask)==1)sample(mask,age,true,detail);
                }
            }
        }
        System.out.println("Assinaturas 3D: seis geometrias distintas, pulso de retorno, encaixe, combos e limites OK.");
    }

    public static void main(String[] args) {
        signatures();
        // Yaw Minecraft: 0 sul, 90 oeste, 180 norte, 270 leste. O observador não muda o lado.
        double[][] left={{1,0},{0,1},{-1,0},{0,-1}};
        for(int i=0;i<4;i++)for(boolean right:new boolean[]{false,true}){
            double yaw=Math.toRadians(GauntletWrist.offhandYaw(i*90f,right));
            int sign=right?1:-1;
            require(Math.abs(-Math.sin(yaw)-sign*left[i][0])<1e-7);
            require(Math.abs(Math.cos(yaw)-sign*left[i][1])<1e-7);
        }
        var b = new GemTraceBudget();
        for (int intensity = -1; intensity <= 5; intensity++) {
            require(GemTraceBudget.limit(intensity, false, false, true) == 0);
            require(GemTraceBudget.limit(intensity, true, true, false) == 0);
            require(GemTraceBudget.limit(intensity, true, false, false) == 8 * Math.clamp(intensity, 0, 3));
            require(GemTraceBudget.limit(intensity, true, false, true) == 4 * Math.clamp(intensity, 0, 3));
        }
        int n = GemTraceBudget.MAX_PULSES;
        int[] needs = new int[n], actual = new int[n], total = new int[n];
        Arrays.fill(needs, 24);
        // Um relógio travado pode renderizar muitas vezes; não pode pagar a cota duas vezes.
        for (int t=0; t<10; t++) {
            require(b.begin(t));
            require(b.distribute(needs, actual, n, 8) == 8);
            for (int i=0;i<n;i++) total[i] += actual[i];
            for (int frame=0;frame<36;frame++) require(!b.begin(t));
        }
        for (int v: total) require(v == 1);
        require(b.begin(0)); // recuo do relógio: seleção reinicia
        require(b.distribute(needs,actual,n,1)==1 && actual[0]==1);
        b.reset();
        require(b.begin(0));
        require(b.distribute(needs,actual,n,1)==1 && actual[0]==1);
        require(b.distribute(needs,actual,n,0)==0 && Arrays.stream(actual).sum()==0);
        require(b.distribute(needs,actual,0,16)==0);
        var r = new Random(480);
        for (int t=0;t<4096;t++) {
            int count=1+r.nextInt(n), budget=r.nextInt(35);
            for (int i=0;i<count;i++) needs[i] = r.nextInt(16);
            int served=b.distribute(needs,actual,count,budget);
            int demand=0,observed=0;
            for(int i=0;i<count;i++) {
                require(actual[i]>=0 && actual[i]<=needs[i]); demand+=needs[i]; observed+=actual[i];
            }
            require(served==Math.min(demand, Math.min(24,budget)) && observed==served);
        }
        System.out.println("Traços da Manopla: limites globais, justiça, quadros repetidos e reset OK.");
    }
}

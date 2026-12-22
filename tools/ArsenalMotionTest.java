import br.com.mineflux.core.ArsenalMotion;
public class ArsenalMotionTest implements ArsenalMotion.Draw {
    int depth,parts;
    boolean dump;
    public void push(){depth++;if(dump)System.out.println("[");}
    public void pop(){if(--depth<0)throw new AssertionError();if(dump)System.out.println("]");}
    public void move(double x,double y,double z){
        if(!Double.isFinite(x+y+z))throw new AssertionError();
        if(dump)System.out.println("m "+x+" "+y+" "+z);
    }
    public void turn(int axis,double angle){
        if(!Double.isFinite(angle))throw new AssertionError();
        if(dump)System.out.println("r "+axis+" "+angle);
    }
    public void part(int id){
        if(id<8||id>39)throw new AssertionError(id);
        parts++;
        if(dump)System.out.println("p "+id);
    }
    public static void main(String[] args){
        var d=new ArsenalMotionTest();
        d.dump=args.length>0;
        for(int mask=0;mask<=63;mask++){
            if(Integer.bitCount(mask)>3 && mask!=63)continue;
            int seen=0;
            for(int tick=0;tick<32;tick++)seen|=ArsenalMotion.gesture(mask,tick);
            if(seen!=mask||ArsenalMotion.gesture(mask,32)!=0)throw new AssertionError();
        }
        for(int i=0;i<9;i++)for(int frame=0;frame<90;frame++){
            d.parts=0;
            if(d.dump)System.out.println("f "+i+" "+frame);
            double t=frame*2.0/3;
            if(i<7)ArsenalMotion.glove(d,i,i==0?0:1<<(i-1),t,t,false);
            else ArsenalMotion.machine(d,i==7,t,1);
            if(d.depth!=0||d.parts<(i<7?14:2))throw new AssertionError();
        }
        if(!d.dump)System.out.println("Gestos e máquinas: 810 quadros, pilha equilibrada e combinações válidas.");
    }
}

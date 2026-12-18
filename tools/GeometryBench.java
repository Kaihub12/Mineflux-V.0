import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.MineLayout;
import java.util.Arrays;

public final class GeometryBench {
    private static final int N=257, H=128;
    private static final byte[] occupied=new byte[N*N*H];
    private static long writes,checksum,nonAir;
    private static void reset(){Arrays.fill(occupied,(byte)0);writes=checksum=nonAir=0;}
    static void accept(int x,int y,int z,String b){
        int i=(y*N+z+128)*N+x+128;
        if(x<-128||x>128||z<-128||z>128||y<0||y>=H)throw new AssertionError("out of map");
        byte cur=(byte)(b.equals("minecraft:air")?0:1);
        nonAir+=cur-occupied[i];occupied[i]=cur;
        writes++;checksum=31*checksum+17L*i+b.hashCode();
    }
    static long hub(){reset();long start=System.nanoTime();HubLayout.build(GeometryBench::accept);return System.nanoTime()-start;}
    static long mines(){
        long total=0, n=0,w=0,sum=0;
        for(var m:MineLayout.Mine.values()){
            reset();
            int ox=m.originX();HubLayout.Sink local=(x,y,z,b)->accept(x-ox,y,z,b);
            long start=System.nanoTime();MineLayout.buildRoom(m,local);MineLayout.fillPit(m,42,local);total+=System.nanoTime()-start;
            n+=nonAir;w+=writes;sum+=checksum;
        }
        nonAir=n;writes=w;checksum=sum;return total;
    }
    static void run(String name,java.util.function.LongSupplier operation){
        for(int i=0;i<4;i++)operation.getAsLong();
        long[] range=new long[9];
        for(int i=0;i<range.length;i++)range[i]=operation.getAsLong();
        Arrays.sort(range);
        System.out.printf(java.util.Locale.ROOT,"%s: median %.2f ms | min %.2f max %.2f | calls=%d | nonAir=%d | sum=%d%n",
            name,range[4]/1e6,range[0]/1e6,range[8]/1e6,writes,nonAir,checksum);
    }
    public static void main(String[] args){
        run("HUB",GeometryBench::hub);run("8 MINAS",GeometryBench::mines);
    }
}

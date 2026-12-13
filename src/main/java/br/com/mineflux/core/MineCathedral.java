package br.com.mineflux.core;

/** Larger vaulted chambers, shaped by mine theme; never changes ore generation. */
public final class MineCathedral {
    public static void build(MineLayout.Mine mine,HubLayout.Sink s){
        var t=MineTheme.of(mine);int ox=mine.originX(),f=MineLayout.FLOOR;
        // Upper ribs along four walls, monumental recessed colored windows.
        for(int side:new int[]{-1,1})for(int a=-12;a<=12;a++)for(int h=11;h<=22;h++){
            boolean rib=a%6==0||h==11||h==21;
            String block=rib?t.column:h==12||h==20?t.trim:
                Math.abs(a%6)<=1?t.light:Math.abs(a%6)==3?t.glass:t.wall;
            s.set(ox+side*14,f+h,a,block);s.set(ox+a,f+h,side*14,block);
        }
        for(int k:new int[]{-8,0,8})for(int a=-12;a<=12;a++){
            int h=16+(12-Math.abs(a))/2;
            String b=a%4==0?t.light:t.column;
            s.set(ox+a,f+h,k,b);s.set(ox+a,f+h+1,k,t.trim);
            s.set(ox+k,f+h,a,b);s.set(ox+k,f+h+1,a,t.trim);
        }
        // Multi-layer luminous rings suspended in the central vault.
        for(int x=-10;x<=10;x++)for(int z=-10;z<=10;z++){
            double d=Math.hypot(x,z);
            if(Math.abs(d-9)<.6||Math.abs(d-6)<.6){
                s.set(ox+x,f+15,z,(x+z)%3==0?t.light:t.trim);
                if((x-z)%4==0)s.set(ox+x,f+14,z,t.glass);
            }
        }
        for(int h=12;h<=21;h++){
            int r=Math.max(0,3-Math.abs(h-17)/2);
            for(int dx=-r;dx<=r;dx++)for(int dz=-r;dz<=r;dz++)
                if(Math.abs(dx)+Math.abs(dz)<=r)s.set(ox+dx,f+h,dz,dx==0&&dz==0?t.light:t.glass);
        }
    }
    private MineCathedral(){}
}

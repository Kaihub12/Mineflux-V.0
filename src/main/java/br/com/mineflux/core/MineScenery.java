package br.com.mineflux.core;
public final class MineScenery {
    private static void put(MineLayout.Mine m,HubLayout.Sink s,int x,int h,int z,String b){
        if(Math.abs(x)>12||Math.abs(z)>12||h<7||h>10)throw new IllegalArgumentException("cenografia fora da faixa");
        s.set(m.originX()+x,MineLayout.FLOOR+h,z,b);
    }
    public static void build(MineLayout.Mine m,HubLayout.Sink s){
        MineTheme t=MineTheme.of(m);
        for(int x=-8;x<=8;x++)for(int z=-8;z<=8;z++){
            int d=x*x+z*z,a=Math.abs(x),b=Math.abs(z);
            boolean frame=switch(m){
                case IRON -> (a==7&&b<=7)||(b==7&&a<=7)||a==4&&b<=5;
                case CRYSTAL -> a+b==8||a+b==4;
                case MAGMA -> b==6||b==2&&a<=6;
                case GLACIAL -> (a==b||a==0||b==0)&&a+b>3&&a+b<14;
                case RADIOACTIVE -> (d>=29&&d<=40)||(a==b&&a>=5);
                case ABYSSAL -> d>=45&&d<=58||d>=13&&d<=20;
                case COSMIC -> d>=55&&d<=72||d>=19&&d<=29;
                case FLUX -> (a==6||b==6)&&a<=6&&b<=6||(a==2||b==2)&&a<=7&&b<=7;
            };
            if(frame){
                put(m,s,x,10,z,t.column);
                put(m,s,x,9,z,Math.floorMod(x+z,4)==0?t.light:t.trim);
                if(Math.floorMod(x-z,5)==0)put(m,s,x,8,z,t.glass);
            }
        }
        for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1}){
            int x=sx*6,z=sz*6;
            for(int h=7;h<=10;h++){
                int radius=switch(m){
                    case CRYSTAL,GLACIAL -> h-7;
                    case MAGMA,IRON -> h==7?0:1;
                    case ABYSSAL,COSMIC -> h==8||h==9?2:0;
                    case RADIOACTIVE,FLUX -> h==9?2:1;
                };
                for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){
                    if(Math.abs(dx)+Math.abs(dz)>radius)continue;
                    String block=dx==0&&dz==0?t.light:h==10?t.column:(dx+dz)%2==0?t.glass:t.trim;
                    put(m,s,x+dx,h,z+dz,block);
                }
            }
        }
        put(m,s,0,10,0,t.column);put(m,s,0,9,0,t.light);put(m,s,0,8,0,t.glass);
    }
    private MineScenery(){}
}

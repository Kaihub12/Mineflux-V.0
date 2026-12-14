package br.com.mineflux.core;

import static br.com.mineflux.core.NexusCandidate.*;

/** Relevo externo e estruturas acima das rotas existentes. */
final class ArcaneCitadel {
    private static final String BEAM="polished_blackstone_bricks", PIPE="waxed_cut_copper";
    private static final int VOID=-36;

    private static int height(int x,int z) {
        double edge=200;
        for(var a:NexusConnections.ISLANDS)
            edge=Math.min(edge,Math.hypot(x-a.x(),z-a.z())-a.r());
        double fold=3*Math.sin(.21*x+.13*z)+2*Math.cos(.37*z-.12*x)+Math.sin(.62*x+.44*z);
        double apron=-4-.85*edge+fold;
        // Crista norte quebrada em cumes, com dois contrafortes laterais.
        double north=29+8*Math.cos(.17*x)+fold*1.6-1.95*Math.abs(z+108+6*Math.cos(.095*x))
                -Math.max(0,Math.abs(x)-82);
        double flank=22+8*Math.sin(.18*z)+fold-2*Math.abs(Math.abs(x)-112-5*Math.sin(.14*z))
                -Math.max(0,Math.abs(z+24)-52);
        double top=Math.max(apron,Math.max(north,flank));
        if(edge < -2 || (edge>13+fold && top< -11))return VOID;
        double rim=127-Math.max(Math.abs(x),Math.abs(z));
        top=Math.min(top,Math.min(40,Math.min(edge*2-2,3*rim-12+fold)));
        if(NexusConnections.deck(x,z))top=Math.min(-5,top);
        return (int)Math.floor(top);
    }

    static void terrain(Sink s) {
        int[][] h=new int[257][257];
        for(int i=0;i<=256;i++)for(int j=0;j<=256;j++)
            h[i][j]=i==0||j==0||i==256||j==256?VOID:height(i-128,j-128);
        for(int i=1;i<256;i++)for(int j=1;j<256;j++){
            int x=i-128,z=j-128,top=h[i][j];
            if(top==VOID)continue;
            int low=Math.min(Math.min(h[i-1][j],h[i+1][j]),Math.min(h[i][j-1],h[i][j+1]));
            // Casca contínua nas escarpas, com pontas irregulares sob as bordas.
            int taper=(int)(6+3*Math.sin(x*.23)+3*Math.cos(z*.31));
            int bottom=low==VOID?top-2-taper:Math.min(top-2,low-1);
            for(int y=bottom;y<=top;y++){
                double band=y+3*Math.sin(.14*x+.09*z)+hash(x,y,z)*.012;
                String rock=band< -9?"cobbled_deepslate":band< -3?"deepslate":
                        Math.floorMod((int)Math.floor(band),9)<3?"tuff":"andesite";
                if(y==top && top>=-5 && low>=top-2 && (x>10||z< -44))
                    rock=top>27?"calcite":"moss_block";
                s.set(x,F+y,z,rock);
            }
        }
    }

    static void build(Sink s) {
        for(var span:NexusConnections.SEGMENTS){
            int start=span.a().r()+2,end=(int)span.length()-span.b().r()-2;
            for(int side:new int[]{-1,1})for(int t=start;t<=end;t++){
                int x=(int)Math.round(span.a().x()+span.ux()*t-side*4.1*span.uz());
                int z=(int)Math.round(span.a().z()+span.uz()*t+side*4.1*span.ux());
                double u=2.0*(t-start)/(end-start)-1;
                int y=F+5+(int)Math.round(9*u*u);
                if(t>start){
                    double prev=u-2.0/(end-start);
                    int last=F+5+(int)Math.round(9*prev*prev);
                    box(s,x,last,z,x,y,z,STONE);
                }
                boolean tower=t==start||t==end;
                if(tower || (t-start)%6==0)
                    box(s,x,F+1,z,x,y,z,tower?BEAM:"chain");
                s.set(x,y,z,tower?PIPE:STONE);
                if(tower)s.set(x,y+1,z,"shroomlight");
            }
        }
        // Coletor de vapor e passarela de inspeção da face sul da fundição.
        box(s,-105,F+12,13,-71,F+12,16,BEAM);
        box(s,-105,F+13,16,-71,F+13,16,"iron_bars");
        for(int x=-104;x<=-72;x+=8){
            box(s,x,F+7,12,x,F+11,13,STONE);
            line(s,x,F+9,13,x,F+11,15,BEAM,0);
            box(s,x,F+14,14,x,F+21,14,PIPE);
            box(s,x-1,F+19,13,x+1,F+21,15,BEAM);
            s.set(x,F+20,16,"ochre_froglight");
        }
        for(int x=-104;x<=-72;x++){
            box(s,x,F+16,14,x,F+17,15,x%4==0?STONE:PIPE);
            s.set(x,F+20,14,PIPE);
        }
        // Coberturas dentadas com lanternins sobre as duas alas de carga.
        for(int side:new int[]{-1,1})for(int z=78;z<=108;z++){
            int pitch=(z-78)%10;
            int y=F+10+pitch/2;
            for(int a=9;a<=19;a++){
                int x=side*a;
                if(pitch==0){
                    box(s,x,y,z,x,y+4,z,a%5==0?BEAM:"light_blue_stained_glass");
                    if(a==19)box(s,x,F+1,z,x,y,z,BEAM);
                }
                s.set(x,y,z,a==9||a==19?PIPE:pitch==9?BEAM:TILE);
                if(pitch==0 && a==14)s.set(x,y-1,z,"ochre_froglight");
            }
        }
    }
}

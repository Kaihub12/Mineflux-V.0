package br.com.mineflux.core;

import static br.com.mineflux.core.NexusCandidate.*;

/** Relevo externo e estruturas acima das rotas existentes. */
final class ArcaneCitadel {
    private static final String BEAM="polished_blackstone_bricks", PIPE="waxed_cut_copper";
    private static final int VOID=-36;

    // Os afloramentos saem da mesma escarpa, não são torres isoladas no meio das pontes.
    private static final int[][] SPURS={{-52,-110,30},{47,-109,28},{-113,-26,25},{111,14,21}};

    private static double islandEdge(int x,int z){
        double edge=200;
        for(var island:NexusConnections.ISLANDS)
            edge=Math.min(edge,Math.hypot(x-island.x(),z-island.z())-island.r());
        return edge;
    }

    private static boolean nearBridge(int x,int z){
        for(var span:NexusConnections.SEGMENTS){
            double t=span.t(x,z);
            if(t>=span.start()-2&&t<=span.end()+2&&Math.abs(span.w(x,z))<=7.5)return true;
        }
        return false;
    }

    private static int height(int x,int z){
        double edge=islandEdge(x,z);
        if(edge< -2)return VOID;
        double grain=2.1*Math.sin(x*.21+z*.13)+1.7*Math.cos(z*.29-x*.15)+Math.sin(x*.62+z*.44);
        double centre=-108+5*Math.cos(x*.10)+3*Math.sin(x*.26);
        double north=32+7*Math.sin(x*.12)+grain-1.87*Math.abs(z-centre)
                -Math.max(0,Math.abs(x)-79);
        double flank=23+7*Math.sin(z*.14)+grain-1.98*Math.abs(Math.abs(x)-111-6*Math.sin(z*.13))
                -Math.max(0,Math.abs(z+23)-51);
        double apron=-6-edge*.74+grain;
        double relief=Math.max(north,flank);
        // Patamares deslocados e passos de pedra por cima da camada de talude.
        double shift=2*Math.sin((x+2*z)*.13);
        double shoulder=(Math.floor((relief+shift)/5.0)*5-shift)*.82+relief*.18;
        double top=Math.max(apron,shoulder);
        if(edge>14+grain&&top< -10)return VOID;
        for(var spur:SPURS){
            double d=Math.hypot((x-spur[0])*1.14,(z-spur[1])*.83);
            if(d<5.6)top=Math.max(top,spur[2]-d*4.3+grain*.65);
        }
        double seam=NexusStrata.fault(x,z);
        double pinch=1.25+1.15*Math.sin(x*.18);
        if(edge>5&&Math.abs(seam)<3.6+pinch&&top> -10){
            // Dois níveis de corte alternam com ombreiras; o núcleo permanece vazio.
            boolean cut=Math.abs(seam)<pinch;
            if(cut&&edge>12&&Math.sin(x*.11-z*.08)>.43)return VOID;
            top-=cut?12+3*Math.cos(x*.15):5;
        }
        double rim=127-Math.max(Math.abs(x),Math.abs(z));
        top=Math.min(top,Math.min(41,Math.min(edge*1.70-3,3*rim-12+grain)));
        if(edge<=4.5||nearBridge(x,z))top=Math.min(-5,top);
        return (int)Math.floor(top);
    }

    static void terrain(Sink s){
        // Uma casca por escarpa, não a coluna inteira até o fundo da dimensão.
        int radius=HubLayout.HALF;
        int[][] h=new int[2*radius+1][2*radius+1];
        for(int i=0;i<h.length;i++)for(int j=0;j<h.length;j++)
            h[i][j]=i==0||j==0||i==2*radius||j==2*radius?VOID:height(i-radius,j-radius);
        for(int i=1;i<h.length-1;i++)for(int j=1;j<h.length-1;j++){
            int x=i-radius,z=j-radius,top=h[i][j];
            if(top==VOID)continue;
            int low=Integer.MAX_VALUE; boolean cliff=false;
            for(int adj:new int[]{h[i-1][j],h[i+1][j],h[i][j-1],h[i][j+1]}){
                if(adj==VOID)cliff=true;
                else low=Math.min(low,adj);
            }
            int taper=4+(int)(2*Math.sin(x*.23)+2*Math.cos(z*.31));
            int bottom=cliff?top-3-taper:Math.max(top-10,Math.min(top-2,low-1));
            double fault=NexusStrata.fault(x,z);
            for(int y=bottom;y<=top;y++){
                double seam=NexusStrata.layer(x,y,z);
                String rock;
                if(Math.abs(fault+y*.20)<2.1&&Math.abs(seam-1.0)<1.25&&y> -20){
                    rock=Math.abs(fault+y*.20)<1.2&&NexusStrata.speckle(x,y,z)%5==1?
                            "crying_obsidian":"calcite";
                } else if(seam< -16)rock="cobbled_deepslate";
                else if(seam< -3)rock=Math.floorMod((int)Math.floor(seam),10)<2?"tuff":"deepslate";
                else rock=Math.floorMod((int)Math.floor(seam),12)<4?"tuff":"andesite";
                if(y==top && !cliff && top>=-4 && low>=top-1 && Math.abs(fault)>7
                        && Math.sin(x*.092-z*.14)+Math.cos(z*.18)>.94)rock="moss_block";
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

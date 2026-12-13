package br.com.mineflux.core;

import java.util.*;
/** Nexus v25: a grounded four-pylon containment machine with a single horizontal ring. */
public final class FluxReactor {
    static final int F=NexusCandidate.F;
    static final String STEEL="polished_deepslate", PANEL="deepslate_tiles", DARK="deepslate_bricks",
        SHELL="polished_blackstone_bricks", LIGHT="sea_lantern", ENERGY="cyan_concrete",
        GLASS="cyan_stained_glass", AMETHYST="amethyst_block", PURPLE="purple_stained_glass";
    static void put(NexusCandidate.Sink s,int x,int y,int z,String m){s.set(x,F+y,z,m);}
    static void disc(NexusCandidate.Sink s,int y,int r,String m){NexusCandidate.disc(s,0,F+y,0,r,m);}
    static void box(NexusCandidate.Sink s,int x,int y,int z,int X,int Y,int Z,String m){NexusCandidate.box(s,x,F+y,z,X,F+Y,Z,m);}
    private static void band(NexusCandidate.Sink s,int y,int inner,int outer,String m){
        for(int x=-outer;x<=outer;x++)for(int z=-outer;z<=outer;z++){
            double d=Math.hypot(x,z);if(d>=inner-.45&&d<=outer+.2)put(s,x,y,z,m);
        }
    }
    static void plaza(NexusCandidate.Sink s){
        // Broad graphite apron, one subtle perimeter line, no luminous checkerboard.
        for(int x=-23;x<=23;x++)for(int z=-23;z<=23;z++){
            double r=Math.hypot(x,z);if(r>23)continue;
            String b=r>=21.8?SHELL:r>=20.9?STEEL:PANEL;
            if(Math.abs(x)<=2||Math.abs(z)<=2)b=STEEL;
            if((Math.abs(x)==21&&z==0)||(Math.abs(z)==21&&x==0))b=LIGHT;
            put(s,x,0,z,b);
        }
        // Five recessed approach guides; no obstruction above floor.
        for(var a:NexusConnections.ISLANDS){
            if(a.x()==0&&a.z()==0)continue;
            double len=Math.hypot(a.x(),a.z()),ux=a.x()/len,uz=a.z()/len;
            for(int t=10;t<=23;t++){
                int x=(int)Math.round(ux*t),z=(int)Math.round(uz*t);
                put(s,x,0,z,t==12||t==20?LIGHT:STEEL);
            }
        }
        // Small grounded warm-white lantern plinths away from the axial paths and the guide.
        for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1}){
            int x=sx*16,z=sz*8;
            box(s,x-1,1,z-1,x+1,1,z+1,SHELL);
            put(s,x,2,z,"lantern");
        }
        disc(s,1,10,SHELL);disc(s,2,8,DARK);disc(s,3,7,PANEL);disc(s,4,8,SHELL);
        band(s,1,9,10,STEEL);band(s,3,6,7,STEEL);
        band(s,5,7,8,STEEL);disc(s,5,3,DARK);put(s,0,5,0,LIGHT);
        // Four flush electrical contacts, integrated into the pedestal.
        for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
            put(s,d[0]*5,4,d[1]*5,ENERGY);put(s,d[0]*7,2,d[1]*7,LIGHT);
        }
    }
    static void chamber(NexusCandidate.Sink s){
        // Four glazed sides in an octagonal cross-section. Bottom/top frames, no extra rings outside.
        for(int x=-7;x<=7;x++)for(int z=-7;z<=7;z++){
            int d=Math.max(Math.abs(x),Math.abs(z)),sum=Math.abs(x)+Math.abs(z);
            if(d>7||sum>10||!(d==7||sum==10))continue;
            for(int y=5;y<=30;y++){
                boolean corner=(Math.abs(x)==7&&Math.abs(z)==3)||(Math.abs(z)==7&&Math.abs(x)==3);
                put(s,x,y,z,y==5||y==30||corner?STEEL:GLASS);
            }
        }
        // The upper cap connects via four struts to the main containment ring.
        disc(s,31,7,SHELL);disc(s,32,5,PANEL);disc(s,33,3,DARK);
        for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
            for(int t=7;t<=16;t++)for(int w=-1;w<=1;w++){
                int x=d[0]*t-d[1]*w,z=d[1]*t+d[0]*w;
                put(s,x,31,z,SHELL);put(s,x,32,z,STEEL);
            }
        }
        put(s,0,30,0,LIGHT);
    }
    static void crystal(NexusCandidate.Sink s){
        // One connected faceted gem, 15 blocks high and at most 9 wide.
        for(int y=12;y<=26;y++){
            double radius=.6+4.4*(1-Math.abs(y-19)/7.0);
            for(int x=-5;x<=5;x++)for(int z=-5;z<=5;z++){
                double d=Math.max(Math.abs(x),Math.abs(z))+.5*Math.min(Math.abs(x),Math.abs(z));
                if(d>radius)continue;
                put(s,x,y,z,d>radius-1&&!(x==0&&z==0)?PURPLE:AMETHYST);
            }
        }
    }
    static void pylons(NexusCandidate.Sink s){
        for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1}){
            int x=sx*13,z=sz*13;
            box(s,x-3,1,z-3,x+3,2,z+3,SHELL);
            box(s,x-2,3,z-2,x+2,38,z+2,DARK);
            // Corner posts, recessed panel, restrained light near the base and cap.
            for(int dx:new int[]{-2,2})for(int dz:new int[]{-2,2})box(s,x+dx,3,z+dz,x+dx,38,z+dz,STEEL);
            for(int y=6;y<=34;y++){
                put(s,x+sx*2,y,z,PANEL);put(s,x,y,z+sz*2,PANEL);
                if(y>=14&&y<=21){put(s,x-sx*2,y,z,ENERGY);put(s,x,y,z-sz*2,ENERGY);}
            }
            for(int y:new int[]{4,10,29,38})box(s,x-3,y,z-3,x+3,y,z+3,SHELL);
            put(s,x+sx*3,10,z,LIGHT);put(s,x,10,z+sz*3,LIGHT);
            put(s,x+sx*3,38,z,LIGHT);put(s,x,38,z+sz*3,LIGHT);
            box(s,x-2,39,z-2,x+2,41,z+2,PANEL);box(s,x-1,42,z-1,x+1,42,z+1,SHELL);
            // Short buttresses on the inner shoulder, joined to the single ring.
            NexusCandidate.line(s,x,F+30,z,sx*10,F+34,sz*10,SHELL,1);
        }
    }
    static void containmentRing(NexusCandidate.Sink s){
        band(s,33,15,18,SHELL);
        // The inner luminous lip is visible from ground level, not hidden on the upper face.
        band(s,33,15,15,ENERGY);
        band(s,34,14,19,DARK);
        band(s,35,14,14,ENERGY);band(s,35,15,19,PANEL);
        band(s,36,14,19,SHELL);band(s,37,16,18,STEEL);
    }
    static void build(NexusCandidate.Sink s){plaza(s);pylons(s);containmentRing(s);chamber(s);crystal(s);}
    static void clearOldRotors(NexusCandidate.Sink s){LegacyReactorV24.clearOldRotors(s);}
    /** Exact old reactor footprint, plus v24 reinforcement, above the floor only. */
    static void clearV24(NexusCandidate.Sink s){
        NexusCandidate.Sink erase=(x,y,z,b)->{if(y>F)s.set(x,y,z,"air");};
        LegacyReactorV24.build(erase);LegacyReactorV24.architecture(erase);
    }
    static void validate(Map<NexusCandidate.P,String> world){
        if(world.containsKey(new NexusCandidate.P(0,F+6,0))||world.containsKey(new NexusCandidate.P(0,F+7,0)))throw new IllegalStateException("Cristal sem suspensão");
        if(!AMETHYST.equals(world.get(new NexusCandidate.P(0,F+21,0))))throw new IllegalStateException("Núcleo ausente");
        for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1}){
            for(int y=1;y<=42;y++)if(!world.containsKey(new NexusCandidate.P(sx*13,F+y,sz*13)))throw new IllegalStateException("Pilar desconectado");
        }
        for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
            if(!GLASS.equals(world.get(new NexusCandidate.P(d[0]*7,F+18,d[1]*7))))throw new IllegalStateException("Vidro da câmara ausente");
            if(!ENERGY.equals(world.get(new NexusCandidate.P(d[0]*14,F+35,d[1]*14))))throw new IllegalStateException("Anel de energia ausente");
            if(world.containsKey(new NexusCandidate.P(d[0]*19,F+21,d[1]*19)))throw new IllegalStateException("Anel vertical residual");
        }
        int max=world.keySet().stream().filter(p->Math.hypot(p.x(),p.z())<=23).mapToInt(NexusCandidate.P::y).max().orElseThrow();
        if(max!=F+42)throw new IllegalStateException("Altura do reator: "+max);
        for(var a:NexusConnections.ISLANDS){if(a.x()==0&&a.z()==0)continue;double len=Math.hypot(a.x(),a.z());int x=(int)Math.round(a.x()/len*25),z=(int)Math.round(a.z()/len*25);if(!NexusConnections.stand(world,new NexusCandidate.P(x,F+1,z)))throw new IllegalStateException("Acesso radial bloqueado");}
        // Every solid block of the new machine must belong to the grounded
        // structure or the single intentional suspended crystal. No stray shards.
        var reactor=new HashMap<NexusCandidate.P,String>();
        build((x,y,z,b)->{if(y>F)reactor.put(new NexusCandidate.P(x,y,z),b);});
        var grounded=new HashSet<NexusCandidate.P>();
        var queue=new ArrayDeque<NexusCandidate.P>();
        for(var pos:reactor.keySet())if(pos.y()==F+1){grounded.add(pos);queue.add(pos);}
        flood(reactor,grounded,queue);
        var floating=new HashSet<>(reactor.keySet());floating.removeAll(grounded);
        var core=new NexusCandidate.P(0,F+21,0);
        if(!floating.contains(core))throw new IllegalStateException("Cristal ligado à estrutura");
        var gem=new HashSet<NexusCandidate.P>();gem.add(core);queue.add(core);
        flood(reactor,gem,queue);
        if(!gem.equals(floating)||gem.stream().anyMatch(p->Math.abs(p.x())>5||Math.abs(p.z())>5||p.y()<F+12||p.y()>F+26))
            throw new IllegalStateException("Peças suspensas fora do cristal: "+(floating.size()-gem.size()));
        System.out.println("Reator v25: quatro pilares contínuos, câmara, um anel horizontal, cristal suspenso e cinco acessos livres.");
    }
    private static void flood(Map<NexusCandidate.P,String> blocks,Set<NexusCandidate.P> visited,ArrayDeque<NexusCandidate.P> queue){
        int[][] dirs={{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
        while(!queue.isEmpty()){
            var p=queue.remove();
            for(var d:dirs){
                var n=new NexusCandidate.P(p.x()+d[0],p.y()+d[1],p.z()+d[2]);
                if(blocks.containsKey(n)&&visited.add(n))queue.add(n);
            }
        }
    }
}

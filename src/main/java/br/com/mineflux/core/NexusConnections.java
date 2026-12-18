package br.com.mineflux.core;

import java.util.*;
/** Modular terrain and circulation for the candidate, independent of Minecraft APIs. */
public final class NexusConnections {
    static final int F=64;
    static final String DARK="deepslate_bricks", TILE="deepslate_tiles", STONE="polished_deepslate", COPPER="cut_copper", LIGHT="sea_lantern";
    record Island(int x,int z,int r) {}
    static final Island[] ISLANDS={new Island(0,0,30),new Island(0,93,26),new Island(-88,0,27),new Island(88,0,29),new Island(-61,-77,28),new Island(61,-77,28)};
    static final int[][] LINKS={{0,1},{0,2},{0,3},{0,4},{0,5},{1,2},{1,3},{2,4},{3,5},{4,5}};
    static final int[][] GOALS={{0,65,23},{0,65,82},{-74,66,0},{88,65,0},{-61,66,-63},{61,65,-63}};
    static boolean inside(Island i,int x,int z,double inset){return Math.hypot(x-i.x,z-i.z)<=i.r-inset;}
    static boolean onIsland(int x,int z,double inset){for(var i:ISLANDS)if(inside(i,x,z,inset))return true;return false;}
    static double hash(int x,int y,int z){return Math.floorMod(x*73428767^y*425623^z*912931,100)/100.;}
    static String districtTrim(Island a){
        if(a.x==0&&a.z==0)return "waxed_oxidized_cut_copper";
        if(a.x==0)return "waxed_cut_copper";
        if(a.x<0&&a.z==0)return "polished_blackstone_bricks";
        if(a.x>0&&a.z==0)return "prismarine_bricks";
        if(a.x<0)return "purpur_block";
        return "dark_prismarine";
    }
    static void island(NexusCandidate.Sink s,Island a){
        for(int x=a.x-a.r;x<=a.x+a.r;x++)for(int z=a.z-a.r;z<=a.z+a.r;z++){
            double dx=x-a.x,dz=z-a.z,r=Math.hypot(dx,dz)/a.r;
            if(r>1)continue;
            double wave=Math.sin(dx*.23)+Math.cos(dz*.29)+Math.sin((dx+dz)*.19);
            int depth=(int)Math.max(3,4+28*Math.pow(1-r,0.85)+wave*1.6+hash(x,0,z)*3);
            for(int y=1;y<=depth;y++){
                String b=y<=2?DARK:y<6?"deepslate_tiles":hash(x,y,z)<.16?"tuff":hash(x,y,z)<.26?"cobbled_deepslate":"stone";
                if(y>=7&&y<depth&&r>.50&&Math.abs(Math.sin(dx*.33+dz*.21+y*.39))<.09)
                    b=y%5==0?"amethyst_block":districtTrim(a);
                s.set(x,F-y,z,b);
            }
            String floor=r>.93?DARK:r>.86?districtTrim(a):hash(x,1,z)<.18?TILE:STONE;
            if(r<.84&&r>.33&&Math.abs(Math.sin(Math.atan2(dz,dx)*6))<.10)floor=districtTrim(a);
            if(r>.72&&r<.77&&Math.floorMod(x+z,4)==0)floor=LIGHT;
            s.set(x,F,z,floor);
            if(r>.96){s.set(x,F+1,z,DARK);if((x+z)%4==0)s.set(x,F+2,z,COPPER);}
            if(r>.90&&r<.94&&(x+z)%7==0)s.set(x,F,z,LIGHT);
        }
    }
    record Segment(Island a,Island b,double ux,double uz,double length){
        Segment(Island a,Island b){this(a,b,(b.x-a.x)/Math.hypot(b.x-a.x,b.z-a.z),(b.z-a.z)/Math.hypot(b.x-a.x,b.z-a.z),Math.hypot(b.x-a.x,b.z-a.z));}
        double t(int x,int z){return (x-a.x)*ux+(z-a.z)*uz;}
        double w(int x,int z){return -(x-a.x)*uz+(z-a.z)*ux;}
        double start(){return a.r-5;}
        double end(){return length-b.r+5;}
        boolean deck(int x,int z){double t=t(x,z);return t>=start()&&t<=end()&&Math.abs(w(x,z))<=4.75;}
        boolean clear(int x,int z){return deck(x,z)&&Math.abs(w(x,z))<=3.65;}
    }
    static final List<Segment> SEGMENTS=Arrays.stream(LINKS).map(e->new Segment(ISLANDS[e[0]],ISLANDS[e[1]])).toList();
    static boolean deck(int x,int z){return SEGMENTS.stream().anyMatch(s->s.deck(x,z));}
    static boolean lane(int x,int z){return SEGMENTS.stream().anyMatch(s->s.clear(x,z));}
    static void bridges(NexusCandidate.Sink s){
        for(var e:SEGMENTS){
            int minX=Math.min(e.a.x,e.b.x)-6,maxX=Math.max(e.a.x,e.b.x)+6;
            int minZ=Math.min(e.a.z,e.b.z)-6,maxZ=Math.max(e.a.z,e.b.z)+6;
            for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++){
                if(!e.deck(x,z))continue;
                double w=Math.abs(e.w(x,z)),t=e.t(x,z);
                s.set(x,F-1,z,DARK);s.set(x,F-2,z,TILE);
                // Nas radiais, as setas discretas convergem para o Nexus; nos ramais de carga, para o mercado.
                boolean inbound=e.a==ISLANDS[0] || e.a==ISLANDS[1];
                int tie=Math.floorMod((int)Math.round(t),16);
                boolean arrow=inbound && w<=2.35 && Math.abs(tie-w)<.58;
                String paving=arrow?(w<.7?"ochre_froglight":STONE):w>3.5?districtTrim(e.b):
                        w>2.4 && tie==8?"ochre_froglight":TILE;
                s.set(x,F,z,paving);
                // Continuous side truss rises to deck at island ends, dips in the center.
                if(w>=3.4){double u=(t-e.start())/(e.end()-e.start());int depth=(int)Math.round(3+10*Math.sin(Math.PI*u));s.set(x,F-depth,z,DARK);s.set(x,F-depth-1,z,((int)t)%5==0?LIGHT:districtTrim(e.b));if(((int)t)%9<=1)for(int y=F-depth;y<F-2;y++)s.set(x,y,z,DARK);}
            }
        }
        // Apply railings after all spans so overlapping approaches never seal a lane.
        for(int x=-128;x<=128;x++)for(int z=-128;z<=128;z++){
            if(!deck(x,z))continue;
            if(lane(x,z)||onIsland(x,z,2.5)){for(int y=F+1;y<=F+3;y++)s.set(x,y,z,"air");continue;}
            boolean exposed=!onIsland(x,z,0)&&(!deck(x+1,z)||!deck(x-1,z)||!deck(x,z+1)||!deck(x,z-1));
            if(exposed){s.set(x,F+1,z,DARK);s.set(x,F+2,z,"polished_blackstone_bricks");if(Math.floorMod(x+z,11)==0){s.set(x,F+3,z,LIGHT);s.set(x,F+4,z,"waxed_oxidized_cut_copper");}}
            else for(int y=F+1;y<=F+2;y++)s.set(x,y,z,"air");
        }
    }
    static void paths(NexusCandidate.Sink s){
        // Juntas retas seguem muros e ligações. O piso circular continua como limite lógico, não como desenho.
        for(int i=0;i<ISLANDS.length;i++){
            var a=ISLANDS[i];
            for(int u=-a.r+3;u<=a.r-3;u++)for(int v=-a.r+3;v<=a.r-3;v++){
                if(Math.hypot(u,v)>a.r-3)continue;
                int k=(i%2==0?u:v),j=(i%2==0?v:u);
                boolean edge=k==-a.r+7 || k==a.r-9 || j==-a.r+8;
                boolean axis=Math.abs(u)<=2 || Math.abs(v)<=2;
                if(!edge&&!axis)continue;
                boolean lamp=axis&&(u==0||v==0)&&Math.floorMod(u+v+i,10)==0;
                s.set(a.x+u,F,a.z+v,lamp?"ochre_froglight":edge?"polished_blackstone_bricks":TILE);
            }
        }
    }

    static void build(NexusCandidate.Sink s){for(var a:ISLANDS)island(s,a);paths(s);bridges(s);}
    static boolean occupied(Map<NexusCandidate.P,String> w,int x,int y,int z){return w.containsKey(new NexusCandidate.P(x,y,z));}
    static boolean stand(Map<NexusCandidate.P,String> w,NexusCandidate.P p){return occupied(w,p.x(),p.y()-1,p.z())&&!occupied(w,p.x(),p.y(),p.z())&&!occupied(w,p.x(),p.y()+1,p.z());}
    static int validate(Map<NexusCandidate.P,String> w){
        var start=new NexusCandidate.P(0,65,23);if(!stand(w,start))throw new IllegalStateException("Spawn bloqueado");
        var seen=new HashSet<NexusCandidate.P>();var queue=new ArrayDeque<NexusCandidate.P>();seen.add(start);queue.add(start);
        int[][] dirs={{1,0},{-1,0},{0,1},{0,-1}};
        while(!queue.isEmpty()){
            var p=queue.remove();for(var d:dirs)for(int dy:new int[]{0,1,-1}){
                var q=new NexusCandidate.P(p.x()+d[0],p.y()+dy,p.z()+d[1]);
                if(q.y()<65||q.y()>70||!stand(w,q)||dy>0&&occupied(w,p.x(),p.y()+2,p.z())||dy<0&&occupied(w,q.x(),q.y()+2,q.z()))continue;
                if(seen.add(q))queue.add(q);
            }
        }
        for(var p:GOALS)if(!seen.contains(new NexusCandidate.P(p[0],p[1],p[2])))throw new IllegalStateException("Distrito inacessível "+Arrays.toString(p));
        for(var mine:MineLayout.Mine.values()){int[] c=MineLayout.portalCenter(mine);for(int dx=-2;dx<=2;dx++)if(!seen.contains(new NexusCandidate.P(c[0]+dx,F+1,c[1])))throw new IllegalStateException("Portal inacessível "+mine+" faixa "+dx);}
        for(var e:SEGMENTS){int x=(int)Math.round(e.a.x+e.ux*e.length*.5),z=(int)Math.round(e.a.z+e.uz*e.length*.5);if(!seen.contains(new NexusCandidate.P(x,65,z)))throw new IllegalStateException("Ponte inacessível "+x+","+z);}
        for(var p:ArcanaSanctuary.goals())if(!seen.contains(p))throw new IllegalStateException("Ponto do santuário inacessível "+p);
        for(var p:EvolutionSanctuary.goals())if(!seen.contains(p))throw new IllegalStateException("Altar inacessível "+p);
        for(var role:HubLayout.Role.values()){var p=role.pos;if(!seen.contains(new NexusCandidate.P(p.x(),p.y(),p.z())))throw new IllegalStateException("NPC inacessível "+role);}
        for(var sector:HubLayout.Sector.values()){var p=sector.pos;if(!seen.contains(new NexusCandidate.P(p.x(),p.y(),p.z())))throw new IllegalStateException("Setor inacessível "+sector);}
        for(int dx=-2;dx<=2;dx++)if(!seen.contains(new NexusCandidate.P(HubLayout.CARD_WALL_X+dx,HubLayout.CARD_WALL_Y,HubLayout.CARD_WALL_Z-1)))throw new IllegalStateException("Parede de cartas inacessível "+dx);
        for(var site:HubLayout.secretSites())if(!seen.contains(new NexusCandidate.P(site[0],site[1],site[2])))throw new IllegalStateException("Segredo inacessível "+Arrays.toString(site));
        NexusStations.validate(w,seen);
        for(var site:NexusLore.SITES)if(!seen.contains(new NexusCandidate.P(site.x(),site.y()+1,site.z())))throw new IllegalStateException("Lore inacessível "+site.id());
        if(w.values().contains("target"))throw new IllegalStateException("Alvo de treino residual");
        System.out.println("25 pontos internos do Santuário, 6 NPCs, 6 atalhos, parede de cartas e 4 descobertas alcançáveis.");
        System.out.println("Circulação validada: "+seen.size()+" posições alcançáveis, 6 distritos, 8 portais e 10 pontes (modelo geométrico).");return seen.size();
    }
}

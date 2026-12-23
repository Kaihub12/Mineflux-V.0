package br.com.mineflux.core;

import java.util.*;
/** Modular terrain and circulation for the candidate, independent of Minecraft APIs. */
public final class NexusConnections {
    static final int F=64;
    static final String DARK="deepslate_bricks", TILE="deepslate_tiles", STONE="polished_deepslate", COPPER="cut_copper", LIGHT="sea_lantern";
    record Island(int x,int z,int r) {}
    static final Island[] ISLANDS={new Island(0,0,30),new Island(NexusPlan.MARKET_X,NexusPlan.MARKET_Z,26),
            new Island(-88,0,27),new Island(88,0,29),new Island(NexusPlan.ARCHIVE_X,NexusPlan.ARCHIVE_Z,28),new Island(61,-77,28)};
    static boolean inside(Island i,int x,int z,double inset){
        for(int idx=0;idx<ISLANDS.length;idx++)if(ISLANDS[idx]==i)return NexusPlan.contains(idx,x,z,inset);
        return false;
    }
    static boolean onIsland(int x,int z,double inset){for(var i:ISLANDS)if(inside(i,x,z,inset))return true;return false;}
    static double hash(int x,int y,int z){return Math.floorMod(x*73428767^y*425623^z*912931,100)/100.;}
    static String districtTrim(Island a){
        if(a==ISLANDS[0])return "waxed_oxidized_cut_copper";
        if(a==ISLANDS[1])return "waxed_cut_copper";
        if(a==ISLANDS[2])return "polished_blackstone_bricks";
        if(a==ISLANDS[3])return "prismarine_bricks";
        if(a==ISLANDS[4])return "purpur_block";
        return "dark_prismarine";
    }
    static void island(NexusCandidate.Sink s,Island a){
        // Plataformas chanfradas seguem as salas e não círculos centrados nos monumentos.
        for(int x=a.x-39;x<=a.x+39;x++)for(int z=a.z-42;z<=a.z+42;z++){
            if(!inside(a,x,z,0))continue;
            int lip=0;
            while(lip<19&&inside(a,x,z,lip+1))lip++;
            int depth=Math.min(29,4+lip+lip/3+(int)(hash(x,0,z)*4));
            for(int y=1;y<=depth;y++){
                String b=y<=2?DARK:y<6?TILE:hash(x,y,z)<.16?"tuff":hash(x,y,z)<.26?"cobbled_deepslate":"stone";
                if(y>=7 && lip<8 && Math.abs(Math.sin(dxPhase(x,z,y)))<.07)b=y%5==0?"amethyst_block":districtTrim(a);
                s.set(x,F-y,z,b);
            }
            String floor=lip==0?DARK:lip<=2?districtTrim(a): Math.floorMod(x,9)==0||Math.floorMod(z,9)==0?TILE:STONE;
            s.set(x,F,z,floor);
            if(lip==0&&!lane(x,z)&&!joinsOtherIsland(a,x,z)){
                s.set(x,F+1,z,DARK);
                if(Math.floorMod(x+z,9)==0)s.set(x,F+2,z,districtTrim(a));
            }
        }
    }
    private static double dxPhase(int x,int z,int y){return x*.33+z*.21+y*.39;}
    private static boolean joinsOtherIsland(Island current,int x,int z){
        for(var other:ISLANDS)if(other!=current&&inside(other,x,z,1))return true;
        return false;
    }
    record Segment(Island a,Island b,double ux,double uz,double length){
        Segment(Island a,Island b){this(a,b,(b.x-a.x)/Math.hypot(b.x-a.x,b.z-a.z),(b.z-a.z)/Math.hypot(b.x-a.x,b.z-a.z),Math.hypot(b.x-a.x,b.z-a.z));}
        double t(int x,int z){return (x-a.x)*ux+(z-a.z)*uz;}
        double w(int x,int z){return -(x-a.x)*uz+(z-a.z)*ux;}
        double start(){return a.r==0?-1:a.r-5;}
        double end(){return b.r==0?length+1:length-b.r+5;}
        boolean deck(int x,int z){double t=t(x,z);return t>=start()&&t<=end()&&Math.abs(w(x,z))<=4.75;}
        boolean clear(int x,int z){return deck(x,z)&&Math.abs(w(x,z))<=3.65;}
    }
    static final List<Segment> SEGMENTS=segments();
    private static List<Segment> segments(){
        var out=new ArrayList<Segment>();
        out.add(new Segment(ISLANDS[0],ISLANDS[3])); // distribuidor leste
        out.add(new Segment(ISLANDS[0],ISLANDS[5])); // acesso ao jardim
        for(var route:NexusPlan.CORRIDORS)for(int i=1;i<route.size();i++){
            var a=route.get(i-1);var b=route.get(i);
            out.add(new Segment(new Island(a.x(),a.z(),0),new Island(b.x(),b.z(),0)));
        }
        return List.copyOf(out);
    }
    static boolean deck(int x,int z){return SEGMENTS.stream().anyMatch(s->s.deck(x,z));}
    static boolean lane(int x,int z){return SEGMENTS.stream().anyMatch(s->s.clear(x,z));}
    private static boolean isCargoSegment(Segment e){
        var route=NexusPlan.CARGO_RETURN;
        for(int i=1;i<route.size();i++){
            var a=route.get(i-1); var b=route.get(i);
            if(e.a.x()==a.x() && e.a.z()==a.z() && e.b.x()==b.x() && e.b.z()==b.z())return true;
        }
        return false;
    }
    static void bridges(NexusCandidate.Sink s){
        for(var e:SEGMENTS){
            boolean cargo=isCargoSegment(e);
            int minX=Math.min(e.a.x,e.b.x)-6,maxX=Math.max(e.a.x,e.b.x)+6;
            int minZ=Math.min(e.a.z,e.b.z)-6,maxZ=Math.max(e.a.z,e.b.z)+6;
            for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++){
                if(!e.deck(x,z))continue;
                double w=Math.abs(e.w(x,z)),t=e.t(x,z);
                s.set(x,F-1,z,DARK);s.set(x,F-2,z,TILE);
                // Nas radiais, as setas discretas convergem para o Nexus; nos ramais de carga, para o mercado.
                boolean inbound=e.a==ISLANDS[0] || e.a.x()>=43&&e.a.z()>=0;
                int tie=Math.floorMod((int)Math.round(t),16);
                // No traçado de carga a ponta fica à frente dos braços, rumo ao vendedor.
                int wing=cargo?Math.floorMod(-tie,16):tie;
                boolean arrow=inbound && w<=2.35 && Math.abs(wing-w)<.58;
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
        // Juntas retas e soleiras, já não uma sequência de anéis em todas as salas.
        for(var a:ISLANDS)for(int x=a.x-35;x<=a.x+35;x++)for(int z=a.z-35;z<=a.z+35;z++){
            if(!inside(a,x,z,3) || lane(x,z))continue;
            if(Math.abs(x-a.x)==3||Math.abs(z-a.z)==3)
                s.set(x,F,z,Math.floorMod(x+z,9)==0?districtTrim(a):TILE);
        }
    }
    static void build(NexusCandidate.Sink s){for(var a:ISLANDS)island(s,a);paths(s);bridges(s);}
    static boolean occupied(Map<NexusCandidate.P,String> w,int x,int y,int z){return w.containsKey(new NexusCandidate.P(x,y,z));}
    static boolean stand(Map<NexusCandidate.P,String> w,NexusCandidate.P p){return occupied(w,p.x(),p.y()-1,p.z())&&!occupied(w,p.x(),p.y(),p.z())&&!occupied(w,p.x(),p.y()+1,p.z());}
    static int validate(Map<NexusCandidate.P,String> w){
        var spawn=HubLayout.SPAWN;
        var start=new NexusCandidate.P(spawn.x(),spawn.y(),spawn.z());if(!stand(w,start))throw new IllegalStateException("Spawn bloqueado");
        var seen=new HashSet<NexusCandidate.P>();var queue=new ArrayDeque<NexusCandidate.P>();seen.add(start);queue.add(start);
        int[][] dirs={{1,0},{-1,0},{0,1},{0,-1}};
        while(!queue.isEmpty()){
            var p=queue.remove();for(var d:dirs)for(int dy:new int[]{0,1,-1}){
                var q=new NexusCandidate.P(p.x()+d[0],p.y()+dy,p.z()+d[1]);
                if(q.y()<65||q.y()>70||!stand(w,q)||dy>0&&occupied(w,p.x(),p.y()+2,p.z())||dy<0&&occupied(w,q.x(),q.y()+2,q.z()))continue;
                if(seen.add(q))queue.add(q);
            }
        }
        for(var mine:MineLayout.Mine.values()){int[] c=MineLayout.portalCenter(mine);for(int dx=-2;dx<=2;dx++)if(!seen.contains(new NexusCandidate.P(c[0]+dx,F+1,c[1])))throw new IllegalStateException("Portal inacessível "+mine+" faixa "+dx);}
        for(var e:SEGMENTS){
            double mid=(e.start()+e.end())/2;
            int x=(int)Math.round(e.a.x+e.ux*mid),z=(int)Math.round(e.a.z+e.uz*mid);
            if(!seen.contains(new NexusCandidate.P(x,F+1,z))&&!seen.contains(new NexusCandidate.P(x,F+2,z)))
                throw new IllegalStateException("Eixo inacessível "+x+","+z);
        }
        for(var p:ArcanaPavilion.goals())if(!seen.contains(p))throw new IllegalStateException("Ponto do pavilhão inacessível "+p);
        for(var p:EvolutionSanctuary.goals())if(!seen.contains(p))throw new IllegalStateException("Altar inacessível "+p);
        for(var role:HubLayout.Role.values()){var p=role.pos;if(!seen.contains(new NexusCandidate.P(p.x(),p.y(),p.z())))throw new IllegalStateException("NPC inacessível "+role);}
        for(var sector:HubLayout.Sector.values()){var p=sector.pos;if(!seen.contains(new NexusCandidate.P(p.x(),p.y(),p.z())))throw new IllegalStateException("Setor inacessível "+sector);}
        for(var site:HubLayout.secretSites())if(!seen.contains(new NexusCandidate.P(site[0],site[1],site[2])))throw new IllegalStateException("Segredo inacessível "+Arrays.toString(site));
        NexusStations.validate(w,seen);
        for(var site:NexusLore.SITES)if(!seen.contains(new NexusCandidate.P(site.x(),site.y()+1,site.z())))throw new IllegalStateException("Lore inacessível "+site.id());
        if(w.values().contains("target"))throw new IllegalStateException("Alvo de treino residual");
        System.out.println("Pavilhão de Cartas, 6 NPCs, 6 atalhos e 4 descobertas alcançáveis.");
        System.out.println("Circulação validada: "+seen.size()+" posições alcançáveis, 6 distritos, 8 portais e "+SEGMENTS.size()+" segmentos pedonais (modelo geométrico).");return seen.size();
    }
}

import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.NexusMaintenance;
import br.com.mineflux.core.NexusStations;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Aceitação independente do gerador de blocos. Não simula texturas, entidades ou VoxelShapes do cliente. */
public final class HubRouteQA {
    private static final int F = HubLayout.FLOOR;
    private static final int[][] DIRECTIONS={{1,0},{-1,0},{0,1},{0,-1}};
    private record P(int x,int y,int z){}
    private record V(double x,double y,double z){}
    private static void require(boolean ok,String error){if(!ok)throw new AssertionError(error);}
    private static P point(HubLayout.Point p){return new P(p.x(),p.y(),p.z());}
    private static V eye(P p){return new V(p.x+.5,p.y+1.62,p.z+.5);}
    private static V center(P p){return new V(p.x+.5,p.y+.5,p.z+.5);}
    private static double squaredDistance(V a,V b){
        double dx=a.x-b.x,dy=a.y-b.y,dz=a.z-b.z;return dx*dx+dy*dy+dz*dz;
    }
    private static double distance(HubLayout.Point a,HubLayout.Point b){
        double dx=a.x()-b.x(),dy=a.y()-b.y(),dz=a.z()-b.z();return Math.sqrt(dx*dx+dy*dy+dz*dz);
    }

    private static void proofProgressionClearance(){
        var progression=HubLayout.Role.PROGRESSION.pos;
        for(var role:HubLayout.Role.values())if(role!=HubLayout.Role.PROGRESSION)
            require(distance(progression,role.pos)>=4,
                    "NPC de progressão muito próximo do NPC "+role);
        for(var sector:HubLayout.Sector.values())
            require(distance(progression,sector.pos)>=4,
                    "NPC de progressão muito próximo do setor "+sector);
        var nearestRole=java.util.Arrays.stream(HubLayout.Role.values()).filter(r->r!=HubLayout.Role.PROGRESSION)
                .min(java.util.Comparator.comparingDouble(r->distance(progression,r.pos))).orElseThrow();
        var nearestSector=java.util.Arrays.stream(HubLayout.Sector.values())
                .min(java.util.Comparator.comparingDouble(s->distance(progression,s.pos))).orElseThrow();
        System.out.printf(java.util.Locale.ROOT,
                "NPC de progressão: chegada mais próxima %s = %.3f blocos; outro NPC mais próximo %s = %.3f blocos (mínimo exigido: 4).%n",
                nearestSector,distance(progression,nearestSector.pos),nearestRole,distance(progression,nearestRole.pos));
    }

    private static Map<P,String> generate(){
        var out=new HashMap<P,String>();
        HubLayout.build((x,y,z,b)->{
            var p=new P(x,y,z);
            require(Math.abs(x)<=HubLayout.HALF&&Math.abs(z)<=HubLayout.HALF&&y>=0&&y<128,
                    "Posição fora da área migrável do Nexus: "+p);
            if(b.equals("minecraft:air"))out.remove(p); else out.put(p,b);
        });
        return out;
    }

    private static boolean solid(Map<P,String> world,int x,int y,int z){return world.containsKey(new P(x,y,z));}
    private static boolean standing(Map<P,String> world,P p){
        return solid(world,p.x,p.y-1,p.z)&&!solid(world,p.x,p.y,p.z)&&!solid(world,p.x,p.y+1,p.z);
    }

    /** Não propõe andar por um portal que teletransportaria o jogador para a mina errada. */
    private static Map<P,Integer> walk(Map<P,String> world,P spawn,MineLayout.Mine allowed){
        require(standing(world,spawn),"Sem apoio ou duas células livres na origem "+spawn);
        var seen=new HashMap<P,Integer>();var queue=new ArrayDeque<P>();
        seen.put(spawn,0);queue.add(spawn);
        while(!queue.isEmpty()){
            var p=queue.remove();
            for(int[] d:DIRECTIONS)for(int dy=-1;dy<=1;dy++){
                var q=new P(p.x+d[0],p.y+dy,p.z+d[1]);
                if(q.y<F+1||q.y>F+6||seen.containsKey(q)||!standing(world,q))continue;
                if(dy!=0){var lower=dy>0?p:q;if(solid(world,lower.x,lower.y+2,lower.z))continue;}
                var portal=MineLayout.hubPortal(q.x,q.y,q.z);
                if(portal!=null&&portal!=allowed)continue;
                seen.put(q,seen.get(p)+1);queue.add(q);
            }
        }
        return seen;
    }

    private static P firstSolid(Map<P,String> world,V from,V to){
        // Oclusão conservadora por cubos cheios; não trate como hitbox real.
        double dx=to.x-from.x,dy=to.y-from.y,dz=to.z-from.z;
        int steps=(int)Math.ceil(Math.sqrt(dx*dx+dy*dy+dz*dz)*16);
        for(int n=1;n<=steps;n++){
            double t=(double)n/steps;
            var p=new P((int)Math.floor(from.x+t*dx),(int)Math.floor(from.y+t*dy),(int)Math.floor(from.z+t*dz));
            if(world.containsKey(p))return p;
        }
        return null;
    }

    private static int distance(Map<P,Integer> routes,P target,String what){
        var n=routes.get(target);require(n!=null,what+" inacessível sem atravessar portais: "+target);return n;
    }

    private static void proofServices(Map<P,String> world,Map<P,Integer> routes){
        var hitboxes=new HashMap<P,NexusStations.Station>();
        int services=0,exhibits=0;
        for(var station:NexusStations.ALL){
            var anchor=new P(station.x(),station.y(),station.z());
            require(world.containsKey(anchor),"Alvo sem bloco: "+station);
            var kind=station.kind();
            int yMin=kind==NexusStations.Kind.PORTAL?F+2:station.y()-(kind==NexusStations.Kind.GEAR?1:0);
            int yMax=kind==NexusStations.Kind.PORTAL?F+7:station.y()
                    +(kind==NexusStations.Kind.ARCANA||kind==NexusStations.Kind.GEAR?1:0);
            for(int y=yMin;y<=yMax;y++){
                var cell=new P(station.x(),y,station.z());
                require(hitboxes.put(cell,station)==null,"Dois alvos disputam o mesmo clique: "+cell);
                require(NexusStations.at(cell.x,cell.y,cell.z)==station,"Interação aponta para estação errada: "+cell);
            }
            if(kind==NexusStations.Kind.ARCANA||switch(kind){
                case SELL,BAG,RECEIPT,BALANCE,ALBUM,TALENTS->true;default->false;
            }){
                var approach=new P(station.approachX(),station.approachY(),station.approachZ());
                distance(routes,approach,"Postura da estação "+station.id()+" #"+station.index());
                require(station.near(approach.x+.5,approach.y,approach.z+.5),"Postura fora da autorização real: "+station);
                require(squaredDistance(eye(approach),center(anchor))<=4.5*4.5,"Alvo fora do alcance visual normal: "+station);
                var hit=firstSolid(world,eye(approach),center(anchor));
                require(hit!=null&&NexusStations.at(hit.x,hit.y,hit.z)==station,
                        "Alvo escondido atrás de outro bloco: "+station+" primeiro="+hit);
                if(kind==NexusStations.Kind.ARCANA)exhibits++;else services++;
            }
        }
        require(exhibits==22&&services==6,"Qtde de serviços ou exibições alterada");
        Set<String> tags=new HashSet<>();
        Set<java.util.UUID> uuids=new HashSet<>();
        for(var anchor:NexusMaintenance.ANCHORS){
            require(tags.add(anchor.tag())&&uuids.add(anchor.uuid(2)),"Âncora gerenciada duplicada "+anchor);
            require(!anchor.uuid(1).equals(anchor.uuid(2)),"Geração não invalida UUID "+anchor);
        }
        require(NexusMaintenance.ANCHORS.stream().filter(a->a.kind()==NexusMaintenance.Kind.NPC
                &&a.index()==HubLayout.Role.CURATOR.ordinal()).count()==1,"Curador duplicado");
        System.out.printf("Interação: %d exibições, %d balcões alcançáveis de frente; %d células de interação exclusivas.%n",
                exhibits,services,hitboxes.size());
    }

    private static void proofDraw(Map<P,String> world,Map<P,Integer> routes){
        int[] hits={0,0,0};
        for(var p:world.keySet()){
            int slot=HubLayout.cardStandSlot(p.x,p.y,p.z);
            if(slot<0)continue;
            require(slot<hits.length,"Ponto de sorteio fora dos três slots");
            hits[slot]++;
        }
        for(int slot=0;slot<3;slot++){
            int z=12-4*slot;
            var pose=new P(-29,66,z);
            var target=new P(-31,67,z);
            distance(routes,pose,"Sorteio "+slot);
            require(hits[slot]==2&&world.containsKey(target),"Dois blocos físicos para cada opção: "+slot);
            var hit=firstSolid(world,eye(pose),center(target));
            require(hit!=null&&HubLayout.cardStandSlot(hit.x,hit.y,hit.z)==slot,"Sorteio obstruído ou trocado: "+slot);
        }
        for(int x=-57;x<=-53;x++)for(int y=66;y<=68;y++)
            require(HubLayout.cardStandSlot(x,y,-79)<0,"Sorteio continua ativável no arquivo antigo");
    }

    private static void proofPortals(Map<P,String> world,P spawn){
        for(var mine:MineLayout.Mine.values()){
            int expectedX=70+12*(mine.ordinal()%4),expectedZ=mine.ordinal()<4?-11:11;
            int[] center=MineLayout.portalCenter(mine);
            require(center[0]==expectedX&&center[1]==expectedZ,"Gatilho mudou: "+mine);
            var routes=walk(world,spawn,mine);
            for(int dx=-2;dx<=2;dx++){
                var p=new P(expectedX+dx,F+1,expectedZ);
                require(MineLayout.hubPortal(p.x,p.y,p.z)==mine,"Portal trocado: "+p);
                distance(routes,p,"Gatilho "+mine);
            }
            require(MineLayout.hubPortal(expectedX,F+1,expectedZ+1)==null
                    &&MineLayout.hubPortal(expectedX+3,F+1,expectedZ)==null,
                    "Faixa de segurança do portal virou gatilho: "+mine);
        }
    }

    /** Cada losango ocupa a mesma face X; o primeiro bloco visto pode ser a sua borda. */
    private static int pavilionSymbols(Map<P,String> world,P cam,boolean spawnCone){
        int visible=0;
        for(int z:new int[]{3,8,13}){
            var target=new P(-21,F+13,z);
            require(world.containsKey(target),"Sinal do pavilhão ausente: "+target);
            if(spawnCone&&Math.abs(target.x-cam.x)>cam.z-target.z)continue;
            var hit=firstSolid(world,eye(cam),center(target));
            if(hit!=null&&hit.x==target.x&&3*Math.abs(hit.z-target.z)+2*Math.abs(hit.y-target.y)<=6)visible++;
        }
        require(visible==3,"A entrada deve mostrar os três losangos de "+cam+"; visíveis="+visible);
        return visible;
    }

    public static void main(String[] args){
        var world=generate();
        var spawn=point(HubLayout.SPAWN);
        var routes=walk(world,spawn,null);
        var archive=point(HubLayout.Sector.ARCHIVE.pos);
        var market=point(HubLayout.Sector.MARKET.pos);
        int toArchive=distance(routes,archive,"Spawn → pavilhão");
        int toMarket=distance(routes,market,"Spawn → mercado");
        int fromMine=distance(walk(world,point(HubLayout.Sector.PORTALS.pos),null),market,"Retorno → mercado");
        require(toArchive<=55,"Pavilhão com desvio excessivo: "+toArchive);
        require(fromMine<=90,"Retorno ao mercado com desvio excessivo: "+fromMine);
        for(var role:HubLayout.Role.values())distance(routes,point(role.pos),"NPC "+role);
        for(var sector:HubLayout.Sector.values())distance(routes,point(sector.pos),"Setor "+sector);
        proofProgressionClearance();
        proofServices(world,routes);
        proofDraw(world,routes);
        proofPortals(world,spawn);
        var archiveRoute=new P(-16,F+1,25);
        distance(routes,archiveRoute,"Bifurcação do Arquivo");
        int visible=pavilionSymbols(world,spawn,true);
        pavilionSymbols(world,archiveRoute,false);
        System.out.printf("HUB: spawn→Arquivo %d; spawn→Mercado %d; retorno→Mercado %d passos; "+
                "%d sinais da entrada do pavilhão visíveis desde spawn e rota; 8 portais com 5 células cada.%n",
                toArchive,toMarket,fromMine,visible);
    }
}

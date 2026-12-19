package br.com.mineflux.core;

import java.util.*;

/** Regressão das instruções visuais: os mesmos destinos que menu, gerador e volta de mina. */
public final class NexusJourneyTest {
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    private static long pos(int x,int y,int z){return ((long)(x+512)<<20)|((long)(z+512)<<10)|y;}
    private static boolean stand(Set<Long> solid,HubLayout.Point p){
        return solid.contains(pos(p.x(),p.y()-1,p.z())) && !solid.contains(pos(p.x(),p.y(),p.z()))
                && !solid.contains(pos(p.x(),p.y()+1,p.z()));
    }
    private static double facing(HubLayout.Point p,double dx,double dz){
        double yaw=Math.toRadians(p.yaw());
        return (-Math.sin(yaw)*dx+Math.cos(yaw)*dz)/Math.hypot(dx,dz);
    }
    private static final int[][] AXES={{1,0},{0,1},{-1,0},{0,-1}};
    private record FlatStep(NexusPlan.Node node,int length){}
    private static NexusPlan.Node node(HubLayout.Point p){return new NexusPlan.Node(p.x(),p.z());}
    private static boolean inGuideLane(NexusPlan.Node at,NexusPlan.Node from,NexusPlan.Node to){
        int vx=to.x()-from.x(),vz=to.z()-from.z();
        double wx=at.x()-from.x(),wz=at.z()-from.z();
        double segment=vx*vx+vz*vz;
        double t=segment==0?0:Math.clamp((wx*vx+wz*vz)/segment,0,1);
        return Math.hypot(wx-t*vx,wz-t*vz)<=3;
    }
    private static int followGuidedSegment(Set<Long> blocks,NexusPlan.Node from,NexusPlan.Node to,NexusPlan.Node iron){
        final int y=HubLayout.FLOOR+1;
        var steps=new ArrayDeque<FlatStep>();
        var seen=new HashSet<NexusPlan.Node>();
        steps.add(new FlatStep(from,0));
        seen.add(from);
        check(stand(blocks,new HubLayout.Point(from.x(),y,from.z(),0)),"origem da indicação sem piso: "+from);
        while(!steps.isEmpty()){
            var step=steps.remove();
            var p=step.node();
            if(p.equals(to))return step.length();
            for(var d:AXES){
                var n=new NexusPlan.Node(p.x()+d[0],p.z()+d[1]);
                if(!inGuideLane(n,from,to)||!seen.add(n))continue;
                if(!stand(blocks,new HubLayout.Point(n.x(),y,n.z(),0)))continue;
                // Em Ferro só aceitamos entrar na faixa final. O retorno jamais pisa em gatilhos.
                var portal=MineLayout.hubPortal(n.x(),y,n.z());
                if(portal!=null && !(portal==MineLayout.Mine.IRON && n.equals(iron) && to.equals(iron)))continue;
                steps.add(new FlatStep(n,step.length()+1));
            }
        }
        throw new AssertionError("indicação sem caminhada plana em 3 blocos de tolerância: "+from+" -> "+to);
    }
    private static void verifyGuidedRoutes(Set<Long> blocks){
        var p=MineLayout.portalCenter(MineLayout.Mine.IRON);
        var iron=new NexusPlan.Node(p[0],p[1]);
        var returnPoint=node(NexusNavigation.MINE_RETURN);
        var spawnPoint=node(HubLayout.SPAWN);
        var merchant=node(HubLayout.Role.MERCHANT.pos);
        int outbound=0,inbound=0;
        for(var target:new NexusNavigation.Target[]{NexusNavigation.Target.FIRST_MINE,NexusNavigation.Target.SELL}){
            boolean mining=target==NexusNavigation.Target.FIRST_MINE;
            var route=NexusNavigation.route(target);
            var start=mining?spawnPoint:returnPoint;
            check(route!=null && route.size()>=3 && route.getFirst().equals(start)
                    && route.getLast().equals(mining?iron:merchant),"origem/destino do guia incorreto: "+target+" "+route);
            int steps=0;
            for(int i=1;i<route.size();i++)
                steps+=followGuidedSegment(blocks,route.get(i-1),route.get(i),mining?iron:null);
            if(mining)outbound=steps;else inbound=steps;
        }
        check(outbound>0 && inbound>0,"idas e voltas devem caminhar em vez de apenas instruir teleporte");
        System.out.printf("Percursos guiados: praça → Ferro %d passos planos sem cruzar outras minas; desembarque → Mercador %d sem passar por nenhum portal.%n",outbound,inbound);
    }
    private static Set<Integer> prepSegment(Set<Long> blocks,NexusPlan.Node from,NexusPlan.Node to,Set<Integer> startY){
        var open=new ArrayDeque<HubLayout.Point>();
        var seen=new HashSet<HubLayout.Point>();
        var endY=new HashSet<Integer>();
        for(int y:startY){var point=new HubLayout.Point(from.x(),y,from.z(),0);open.add(point);seen.add(point);}
        while(!open.isEmpty()){
            var p=open.remove();
            if(node(p).equals(to))endY.add(p.y());
            for(var axis:AXES)for(int up=-1;up<=1;up++){
                var neighbor=new HubLayout.Point(p.x()+axis[0],p.y()+up,p.z()+axis[1],0);
                if(neighbor.y()<HubLayout.FLOOR+1||neighbor.y()>HubLayout.FLOOR+3
                        ||!inGuideLane(node(neighbor),from,to)||!seen.add(neighbor)||!stand(blocks,neighbor)
                        ||MineLayout.hubPortal(neighbor.x(),neighbor.y(),neighbor.z())!=null)continue;
                if(up!=0){var lower=up>0?p:neighbor;if(blocks.contains(pos(lower.x(),lower.y()+2,lower.z())))continue;}
                open.add(neighbor);
            }
        }
        check(!endY.isEmpty(),"Preparação sem caminhada nem piso: "+from+" -> "+to);
        return endY;
    }
    private static void verifyPreparation(Set<Long> blocks){
        var merchant=HubLayout.Role.MERCHANT.pos;
        for(var target:NexusNavigation.Target.values()){
            if(!target.preparation())continue;
            var end=switch(target){
                case WORKSHOP -> HubLayout.Role.ENGINEER.pos;
                case CURATOR -> HubLayout.Role.CURATOR.pos;
                case TERMINAL -> NexusNavigation.MINE_RETURN;
                default -> throw new IllegalArgumentException("Não é preparação: "+target);
            };
            var route=NexusNavigation.route(target);
            check(route.getFirst().equals(node(merchant))&&route.getLast().equals(node(end)),"extremos "+target);
            Set<Integer> y=Set.of(merchant.y());
            for(int i=1;i<route.size();i++)y=prepSegment(blocks,route.get(i-1),route.get(i),y);
            check(y.contains(end.y()),"preparação não alcança altura do serviço: "+target);
        }
        System.out.println("Preparação: Oficina, Curador e Galeria alcançáveis a pé desde o Mercador sem cruzar portais.");
    }

    private static NexusStations.Station visibleStation(Set<Long> blocks,NexusNavigation.GalleryRoute path){
        var station=path.station();
        double x=path.approach().x()+.5,y=station.approachY()+1.62,z=path.approach().z()+.5;
        double dx=station.x()+.5-x,dy=path.consultationY()+.5-y,dz=station.z()+.5-z;
        check(dx*dx+dy*dy+dz*dz<4.5*4.5,"leitura fora do alcance normal do clique");
        for(int i=1;i<=80;i++){
            double t=i/80.0;
            int bx=(int)Math.floor(x+t*dx),by=(int)Math.floor(y+t*dy),bz=(int)Math.floor(z+t*dz);
            if(blocks.contains(pos(bx,by,bz)))return NexusStations.at(bx,by,bz);
        }
        return null;
    }
    private static void verifyPortalApproaches(Set<Long> blocks){
        var merchant=HubLayout.Role.MERCHANT.pos;
        var symbols=new HashSet<List<String>>();
        for(var mine:MineLayout.Mine.values()){
            var path=NexusNavigation.galleryRoute(mine);
            var station=path.station();
            var route=path.points();
            var stop=path.approach();
            check(path.mine()==mine&&station.index()==mine.ordinal()&&route.getFirst().equals(node(merchant)),"portal ou origem incorretos");
            check(stop.x()==station.approachX()+1&&stop.z()==station.approachZ(),"o mapa deve parar na placa do próprio portal");
            check(MineLayout.hubPortal(stop.x(),station.approachY(),stop.z())==null,"a marca não pode ativar uma mina");
            check(station.near(stop.x()+.5,station.approachY(),stop.z()+.5)&&visibleStation(blocks,path)==station,
                    "placa não está acessível de frente: "+mine);
            Set<Integer> y=Set.of(merchant.y());
            for(int i=1;i<route.size();i++)y=prepSegment(blocks,route.get(i-1),route.get(i),y);
            check(y.contains(station.approachY()),"altura da aproximação não pode ser alcançada: "+mine);
            check(path.symbol().size()==5&&path.symbol().stream().allMatch(row->row.length()==7)
                    &&symbols.add(path.symbol()),"a figura deve identificar a própria baia: "+mine);
            for(int size:new int[]{40,56}){
                var chart=NexusNavigation.chart(size,NexusNavigation.Target.TERMINAL,mine);
                int px=NexusNavigation.project(stop.x(),size),pz=NexusNavigation.project(stop.z(),size);
                var center=chart.stream().filter(i->px>=i.x()&&px<i.x()+i.w()&&pz>=i.z()&&pz<i.z()+i.h())
                        .reduce((old,next)->next).orElseThrow();
                check(center.argb()==0xFF111820,"baia tem losango vazado separado dos setores");
            }
        }
        System.out.println("Baías: oito trajetos sem ativação até a placa, com alcance visual ao símbolo e losango no minimapa.");
    }

    private record Block(int x,int y,int z) {
        long key(){return pos(x,y,z);}
    }

    private static Block firstOccupied(Set<Long> blocks,Block viewer,Block target){
        double dx=target.x()-viewer.x(),dy=target.y()-viewer.y()-1.12,dz=target.z()-viewer.z();
        int steps=(int)Math.ceil(Math.sqrt(dx*dx+dy*dy+dz*dz)*24);
        for(int i=1;i<=steps;i++){
            double t=i/(double)steps;
            var probe=new Block((int)Math.floor(viewer.x()+.5+t*dx),
                    (int)Math.floor(viewer.y()+1.62+t*dy),(int)Math.floor(viewer.z()+.5+t*dz));
            if(blocks.contains(probe.key()))return probe;
        }
        return null;
    }

    private static void verifyFreightLandmarks(Map<Long,String> world){
        int f=HubLayout.FLOOR;
        var route=NexusNavigation.route(NexusNavigation.Target.SELL);
        var junction=route.get(1);
        var freightGate=new Block(59,f+9,14);
        var craneCargo=new Block(37,f+11,48);
        var dockEntry=HubLayout.Sector.MARKET.pos;
        var merchant=HubLayout.Role.MERCHANT.pos;
        var fromJunction=new Block(junction.x(),f+1,junction.z());
        var fromDockEntry=new Block(dockEntry.x(),dockEntry.y(),dockEntry.z());
        check(route.get(2).z()>junction.z(),"o ramal deve seguir para o sul após a curva");
        check(freightGate.equals(firstOccupied(world.keySet(),fromJunction,freightGate)),
                "pórtico de carga não é visível ao virar do corredor leste");
        check(craneCargo.equals(firstOccupied(world.keySet(),fromDockEntry,craneCargo)),
                "carga do guindaste não é visível da entrada da Doca");
        check(firstOccupied(world.keySet(),fromDockEntry,new Block(merchant.x(),merchant.y()+1,merchant.z()))==null,
                "bloco separa a recepção do Mercador");
        // Diagnóstico, não uma exigência de preservar o V invertido em um futuro layout.
        if("minecraft:ochre_froglight".equals(world.get(pos(59,f,16)))
                && "mineflux:flux_steel_block".equals(world.get(pos(58,f,17)))
                && "mineflux:flux_steel_block".equals(world.get(pos(60,f,17)))
                && "mineflux:flux_steel_block".equals(world.get(pos(57,f,18)))
                && "mineflux:flux_steel_block".equals(world.get(pos(61,f,18))))
            System.out.println("Doca: V do piso na faixa (59,64,16) aponta para norte, contrário ao retorno. Pórtico e carga vistos pelo traçado.");
    }

    private static void verifyIronExitStrip(){
        var mine=MineLayout.Mine.IRON;
        var blocks=new HashMap<Long,String>();
        MineLayout.buildRoom(mine,(x,y,z,b)->{
            if(b.equals("minecraft:air"))blocks.remove(pos(x,y,z));
            else blocks.put(pos(x,y,z),b);
        });
        int floor=MineLayout.FLOOR,z=MineLayout.ROOM-2,ox=mine.originX();
        for(int dx=-1;dx<=1;dx++){
            var strip=new HubLayout.Point(ox+dx,floor+1,z,0);
            check(stand(blocks.keySet(),strip)&&MineLayout.onExit(mine,strip.x(),strip.y(),strip.z()),
                    "faixa da saída sem piso/célula livre ou sem gatilho: "+strip);
        }
        check("minecraft:light_blue_stained_glass".equals(blocks.get(pos(ox,floor+1,z+1)))
                        && !MineLayout.onExit(mine,ox,floor+1,z+1)
                        && !MineLayout.onExit(mine,ox,floor+2,z),
                "orientação deve levar ao piso diante do vidro, não ao vidro ou a um salto");
    }

    private static void recoverReceipt(){
        var running=new MiningRound("reentrada",MineLayout.Mine.IRON.ordinal(),0,60_000,20,
                1,1,Map.of(),-1,0,false,"",0)
                .collect(Map.of("minecraft:raw_iron",7),6_000);
        // O logout finaliza sem o bônus da saída física; o login pode chamar finish novamente.
        var loggedOut=running.finish(12_000,Economy.PRICES);
        var recovered=loggedOut.finish(40_000,Economy.PRICES);
        check(recovered.equals(loggedOut) && recovered.pending() && recovered.resources().equals(running.resources())
                && recovered.payout()==42 && recovered.exitBonus()==0 && recovered.duration()==12,
                "reentrada recalculou recibo, perdeu lote ou atribuiu bônus de saída física");
        check(recovered.sell("outro").equals(recovered),"recibo recuperado vendeu com ID alheio");
        var sold=recovered.sell(recovered.id());
        check(sold.sold() && sold.sell(sold.id()).equals(sold),"reentrada permitiu venda repetida");
    }
    public static void main(String[] args){
        var spawn=HubLayout.Sector.PLAZA.pos;
        var archive=HubLayout.Sector.ARCHIVE.pos;
        var market=HubLayout.Sector.MARKET.pos;
        var go=HubLayout.Sector.PORTALS.pos;
        var back=NexusNavigation.MINE_RETURN;
        check(spawn.equals(HubLayout.SPAWN),"atalho da praça não aponta para o spawn");
        check(archive.x()<spawn.x() && archive.z()<spawn.z() &&
                facing(spawn,archive.x()-spawn.x(),archive.z()-spawn.z())>Math.cos(Math.toRadians(50)),
                "entrada do pavilhão não está à frente/esquerda na chegada");
        check(market.x()>spawn.x() && market.z()>archive.z(),"doca deveria ficar do outro lado da chegada");
        check(go.x()==back.x() && go.y()==back.y() && go.z()==back.z(),"volta de mina trocou a plataforma");
        check(facing(go,1,0)>.99 && facing(back,-1,0)>.99,"ida e volta deveriam estar viradas para lados opostos");
        check(MineLayout.hubPortal(back.x(),back.y(),back.z())==null,"retorno dispara outra rodada");
        Map<Long,String> world=new HashMap<>();
        HubLayout.build((x,y,z,id)->{
            if(y<HubLayout.FLOOR || y>HubLayout.FLOOR+11)return;
            long key=pos(x,y,z);
            if(id.equals("minecraft:air")||id.equals("air"))world.remove(key);else world.put(key,id);
        });
        var blocks=world.keySet();
        for(var sector:HubLayout.Sector.values()){
            var p=sector.pos;
            check(stand(blocks,p),"destino sem piso ou obstruído: "+sector+" "+p);
            check(NexusPlan.islandContains(sector,p.x(),p.z()),"destino fora da própria fundação: "+sector+" "+p);
        }
        // Primeiro segmento do desembarque antes da bifurcação: não usar o próprio gatilho de Ferro.
        for(int x=back.x();x>=60;x--){
            var p=new HubLayout.Point(x,back.y(),back.z(),back.yaw());
            check(stand(blocks,p),"corredor inicial de retorno obstruído: "+p);
            check(MineLayout.hubPortal(p.x(),p.y(),p.z())==null,"a venda passaria sobre um portal");
        }
        verifyGuidedRoutes(blocks);
        verifyPreparation(blocks);
        verifyPortalApproaches(blocks);
        verifyFreightLandmarks(world);
        verifyIronExitStrip();
        recoverReceipt();
        for(int size:new int[]{40,56}){
            var art=NexusNavigation.chart(size);
            var pins=art.stream().filter(i->i.w()==3&&i.h()==3).toList();
            check(pins.size()==6,"seis destinos no minimapa, tamanho "+size);
            for(var sector:HubLayout.Sector.values()){
                var p=sector.pos;int x=NexusNavigation.project(p.x(),size),z=NexusNavigation.project(p.z(),size);
                check(pins.stream().filter(i->i.x()+1==x&&i.z()+1==z).count()==1,"pin fora do destino "+sector);
            }
            for(var i:art)check(Math.abs(i.x())<=size/2 && Math.abs(i.z())<=size/2,"pintura fora do minimapa");
            // Exige que cada dobra do percurso real, inclusive ramais assimétricos, seja desenhada.
            for(var route:NexusPlan.walkingLines())for(var point:route){
                int x=NexusNavigation.project(point.x(),size),z=NexusNavigation.project(point.z(),size);
                check(art.stream().anyMatch(i->i.w()==1&&i.h()==1&&i.argb()==0xFF9396AE&&i.x()==x&&i.z()==z),
                        "minimapa perdeu segmento "+point);
            }
        }
        System.out.println("Jornada do Nexus: 6 destinos seguros, pavilhão à frente/esquerda, saída voltada para o ramal sem portal e minimapa nas larguras 40/56.");
    }
    private NexusJourneyTest(){}
}

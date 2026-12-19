import br.com.mineflux.core.Economy;
import br.com.mineflux.core.ExtractionDecision;
import br.com.mineflux.core.ExtractionDecision.Contract;
import br.com.mineflux.core.ExtractionDecision.Recommendation;
import br.com.mineflux.core.FerroUnstableVein;
import br.com.mineflux.core.FerroUnstableVein.End;
import br.com.mineflux.core.FerroUnstableVein.Phase;
import br.com.mineflux.core.MineDynamics;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.core.ReceiptJourney;
import br.com.mineflux.core.StrataSample;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Exercita a cadeia de regras que o jogo usa, sem servidor, jogador falso, rede, ou relógio da máquina. */
public final class ExtractionJourneyTest {
    private static final Mine IRON=Mine.IRON;
    private static final int FLOOR=MineLayout.FLOOR;
    private static final int BAG=128;
    private static final long END_MS=90_000L;

    record Cell(int x,int y,int z) {}
    private static void require(boolean ok,String description){
        if(!ok)throw new AssertionError(description);
    }
    private static boolean exit(Cell pos){return MineLayout.onExit(IRON,pos.x(),pos.y(),pos.z());}
    private static String drop(String block){
        return switch(block) {
            case "minecraft:coal_ore" -> "minecraft:coal";
            case "minecraft:iron_ore" -> "minecraft:raw_iron";
            default -> throw new AssertionError("fixture fora da coleta nativa usada: "+block);
        };
    }

    private static final class Route {
        final Map<Cell,String> room=new HashMap<>();
        final Map<Cell,String> pit=new HashMap<>();
        final List<Cell> ores;
        final Cell goal;
        Route(int zone){
            MineLayout.buildRoom(IRON,(x,y,z,id)->{
                var pos=new Cell(x,y,z);
                if(id.equals("minecraft:air"))room.remove(pos);else room.put(pos,id);
            });
            MineLayout.fillPit(IRON,42L,(x,y,z,id)->pit.put(new Cell(x,y,z),id));
            ores=pit.entrySet().stream().filter(e->e.getKey().y()==FLOOR)
                    .filter(e->MineDynamics.zoneAt(e.getKey().x()-IRON.originX(),e.getKey().z())==zone)
                    .filter(e->e.getValue().equals("minecraft:coal_ore")||e.getValue().equals("minecraft:iron_ore"))
                    .map(Map.Entry::getKey).sorted(Comparator.comparingInt(Cell::z).thenComparingInt(Cell::x)).limit(2).toList();
            require(ores.size()==2,"dois minérios nativos e distintos no quadrante gerado");
            for(Cell ore:ores)
                require(StrataSample.isNativeOre(pit.get(ore))&&MineLayout.isMineable(IRON,ore.x(),ore.y(),ore.z()),
                        "checkpoint chega a minério válido, não no piso decorativo");
            // Com prova do percurso estável, o ramo de sucesso não seleciona PHYSICAL_EXIT numa célula arbitrária.
            var spawn=IRON.spawn();
            var start=new Cell(spawn.x(),spawn.y(),spawn.z());
            int ladderZ=MineLayout.PIT;
            for(int y=FLOOR-MineLayout.DEPTH+1;y<=FLOOR;y++)
                require("minecraft:ladder[facing=north]".equals(room.get(new Cell(IRON.originX(),y,ladderZ))),
                        "todos os apoios de subida existem");
            var landing=new Cell(IRON.originX(),FLOOR+1,ladderZ+1);
            goal=new Cell(IRON.originX(),FLOOR+1,MineLayout.ROOM-2);
            int startToLanding=walk(start,landing);
            int landingToExit=walk(landing,goal);
            require(startToLanding>0&&landingToExit>0,"patamar e saída conectados sem pisar nos minérios");
            require(!exit(start)&&!exit(landing)&&exit(goal)
                    &&!exit(new Cell(goal.x(),goal.y()+1,goal.z())),"gatilho no bloco e nível reais da saída, não na chegada");
        }

        private int walk(Cell start,Cell goal){
            var queue=new ArrayDeque<Cell>();
            var dist=new HashMap<Cell,Integer>();
            queue.add(start);dist.put(start,0);
            int[][] directions={{1,0},{-1,0},{0,1},{0,-1}};
            while(!queue.isEmpty()){
                var at=queue.remove();
                if(at.equals(goal))return dist.get(at);
                for(var d:directions){
                    var to=new Cell(at.x()+d[0],at.y(),at.z()+d[1]);
                    int r=Math.max(Math.abs(to.x()-IRON.originX()),Math.abs(to.z()));
                    if(r<=MineLayout.PIT||r>=MineLayout.ROOM||room.containsKey(to)
                            ||room.containsKey(new Cell(to.x(),to.y()+1,to.z()))
                            ||!room.containsKey(new Cell(to.x(),to.y()-1,to.z())))continue;
                    if(dist.putIfAbsent(to,dist.get(at)+1)==null)queue.add(to);
                }
            }
            return -1;
        }
    }

    private static final class Attempt {
        final MineDynamics dynamics=new MineDynamics(IRON,0L,2);
        final FerroUnstableVein vein=new FerroUnstableVein("qa-ferro");
        final long warning,active,pulseEnd;
        final Route route;
        MiningRound round=new MiningRound("qa-ferro",IRON.ordinal(),0,END_MS,BAG,1,1,Map.of(),-1,0,false,"",0);
        Attempt(){
            warning=first(MineDynamics.Phase.WARNING);active=first(MineDynamics.Phase.ACTIVE);
            var open=dynamics.state(warning);pulseEnd=active+dynamics.state(active).ticksRemaining();
            route=new Route(open.zone());
            require(hud(warning-1, (warning-1)*50L)==FerroUnstableVein.HUD_NONE
                    &&hud(warning,warning*50L)==FerroUnstableVein.HUD_OFFERED
                    &&vein.offered(round,warning*50L,open),"o HUD mostra a opção só no aviso verdadeiro");
            require(vein.accept(round,warning*50L,warning,open)&&vein.phase()==Phase.STABILIZING,
                    "aceitar traz uma tentativa para a própria rodada");
            require(hud(warning,warning*50L)==FerroUnstableVein.HUD_IN_PROGRESS
                    &&!vein.accept(round,warning*50L,warning,open),"não aceitar duas vezes ou mostrar prêmio garantido");
            require(!vein.ore(round,round.id(),warning*50L,warning,open,route.ores.getFirst().x(),
                    route.ores.getFirst().z(),1L,true,1),"aviso não equivale a pulso ativo");
        }
        private long first(MineDynamics.Phase phase){
            for(long tick=0L;tick<MineDynamics.CYCLE_TICKS;tick++)if(dynamics.state(tick).phase()==phase)return tick;
            throw new AssertionError("fase não encontrada: "+phase);
        }
        int hud(long tick,long now){return vein.hudStatus(round,now,tick,dynamics.state(tick));}
        Recommendation advise(long tick,long now){
            var status=switch(hud(tick,now)){
                case FerroUnstableVein.HUD_STABILIZED -> Contract.CONFIRMED;
                case FerroUnstableVein.HUD_IN_PROGRESS -> Contract.IN_PROGRESS;
                default -> Contract.NONE;
            };
            return ExtractionDecision.evaluate(round,round.secondsLeft(now),status);
        }
        void mine(int index){
            var pos=route.ores.get(index);
            long tick=active+10+index;
            var before=round;
            round=round.collect(Map.of(drop(route.pit.get(pos)),1),tick*50L);
            require(round.used()==before.used()+1,"minério aceito na mochila");
            require(vein.ore(round,round.id(),tick*50L,tick,dynamics.state(tick),pos.x()-IRON.originX(),pos.z(),
                    index+1,true,round.used()-before.used()),"coleta da veia atribuída após aceitar o recurso");
            require(!vein.ore(round,round.id(),tick*50L,tick,dynamics.state(tick),pos.x()-IRON.originX(),pos.z(),
                    index+1,true,round.used()-before.used()),"duplicata de checkpoint não adianta o contrato");
        }
        MiningRound settle(End end,long now,long expectedBonus){
            if(end==End.PHYSICAL_EXIT)require(exit(route.goal),"extra só é avaliado num gatilho encontrado na planta");
            long bonus=vein.finish(round,now,end);
            var receipt=round.finish(now,Economy.PRICES,bonus);
            require(bonus==expectedBonus&&receipt.exitBonus()==expectedBonus&&vein.phase()==Phase.CLOSED,
                    "resultado do contrato: "+end+" @"+now);
            long base=round.baseValue(Economy.PRICES);
            require(base>0&&receipt.payout()==base+expectedBonus&&receipt.resources().equals(round.resources()),
                    "perder o extra não perde o minério nem a venda base");
            require(hud(now/50L,now)==FerroUnstableVein.HUD_NONE,"fechou: HUD deve parar de recomendar pelo contrato");
            require(vein.finish(round,now,end)==0&&receipt.finish(now,Economy.PRICES,bonus)==receipt,
                    "fechar o contrato/recibo duas vezes não paga nem recalcula");
            require(ReceiptJourney.destination(receipt,true,1,0,0,500)==ReceiptJourney.Destination.DOCK
                    &&ReceiptJourney.saleMatches(receipt,receipt,true)&&!ReceiptJourney.saleMatches(receipt,receipt,false),
                    "recibo pendente aponta à venda somente no Nexus");
            var sold=receipt.sell(receipt.id());
            require(sold.sold()&&sold.payout()==receipt.payout()&&sold.sell(sold.id())==sold
                    &&!ReceiptJourney.saleMatches(receipt,sold,true),"venda antiga consome o mesmo recibo exatamente uma vez");
            return receipt;
        }
    }

    public static void main(String[] args){
        var physical=new Attempt();
        require(physical.advise(physical.warning,physical.warning*50L)==Recommendation.CONTINUE,
                "mochila vazia e tempo disponível não mandam extrair");
        require(physical.advise((END_MS-50L)/50L,END_MS-50L)==Recommendation.EXTRACT_TIME,
                "faltando um tick, prioriza a extração");
        var full=physical.round.collect(Map.of("minecraft:raw_iron",BAG+5),10_000);
        require(full.used()==BAG
                &&ExtractionDecision.evaluate(full,full.secondsLeft(10_000),Contract.IN_PROGRESS)==Recommendation.EXTRACT_CAPACITY,
                "coleta real que enche a mochila é motivo explícito de extração");
        physical.mine(0);
        require(physical.vein.phase()==Phase.STABILIZING
                &&physical.advise(physical.active+10,(physical.active+10)*50L)==Recommendation.CONTINUE,
                "um minério aceito ainda não confirma o bônus nem precipita uma extração");
        physical.mine(1);
        require(physical.vein.phase()==Phase.STABILIZED
                &&physical.hud(physical.pulseEnd+16,(physical.pulseEnd+16)*50L)==FerroUnstableVein.HUD_STABILIZED
                &&physical.advise(physical.pulseEnd+16,(physical.pulseEnd+16)*50L)==Recommendation.EXTRACT_CONTRACT,
                "dois minérios qualificam a recomendação (a condição ainda é sair)");
        var success=physical.settle(End.PHYSICAL_EXIT,physical.pulseEnd*50L+800,FerroUnstableVein.BONUS);
        var menu=new Attempt();
        menu.mine(0);menu.mine(1);
        var noExtra=menu.settle(End.OTHER,menu.pulseEnd*50L+800,0);
        require(success.payout()-noExtra.payout()==FerroUnstableVein.BONUS,
                "mesma rodada base: diferença exata do adicional físico");

        var missed=new Attempt();
        missed.mine(0);
        require(missed.hud(missed.pulseEnd,missed.pulseEnd*50L)==FerroUnstableVein.HUD_NONE
                &&missed.vein.expire(missed.pulseEnd)&&missed.vein.phase()==Phase.LOST,
                "perdeu a janela de estabilizar; HUD não pode recomendar por um contrato vencido");
        missed.settle(End.PHYSICAL_EXIT,missed.pulseEnd*50L+800,0);

        var timeout=new Attempt();
        timeout.mine(0);timeout.mine(1);
        require(timeout.hud(END_MS/50L,END_MS)==FerroUnstableVein.HUD_NONE,"às portas do tempo limite não há bônus garantido");
        timeout.settle(End.PHYSICAL_EXIT,END_MS,0);
        System.out.println("Extração Ferro: decisão, quatro finais, saída física navegável, recibo/venda base e bônus confirmados no núcleo.");
    }
}

import br.com.mineflux.core.*;
import java.util.*;
/** Cava simulada de dois blocos (semente 13). O resgate apenas escolhe uma posição da mesma sala. */
public class RimRescueTest {
    record P(int x,int y,int z) {}
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    // Static adapter contract; not a NeoForge execution.
    static void adapterContract() throws java.io.IOException {
        String src=java.nio.file.Files.readString(java.nio.file.Path.of("src/main/java/br/com/mineflux/mine/MineManager.java"));
        String handler=src.substring(src.indexOf("public static void returnToRim("),src.indexOf("static void finishExit("));
        String hint=src.substring(src.indexOf("static Component fullBagNotice(ServerPlayer"),src.indexOf("private static RimRescue.Site rescueSite("));
        for(String adapter:List.of(handler,hint)){
            check(adapter.contains("RimRescue.canReturn("),"contrato estático: adaptador deve usar a regra comum");
            check(!adapter.contains(".cosmic")&&!adapter.contains(".powers()"),"contrato estático: resgate não consulta poder cósmico");
        }
    }
    /** Simula o algoritmo de pouso em sala compartilhada, não teleporte ou colisão no NeoForge. */
    static void pairedRescue() {
        int scenarios=0;
        for(var mine:MineLayout.Mine.values()){
            var world=new HashMap<P,String>();
            MineLayout.buildRoom(mine,(x,y,z,block)->{
                var pos=new P(x-mine.originX(),y,z);
                if(block.equals("minecraft:air"))world.remove(pos);else world.put(pos,block);
            });
            for(int fromZ:List.of(-5,5)){
                var a=new MiningRound("a",mine.ordinal(),0,180000,128,1,1,Map.of("minecraft:coal",128),-1,0,false,"",0);
                var b=new MiningRound("b",mine.ordinal(),0,180000,128,1,1,Map.of("minecraft:coal",128),-1,0,false,"",0);
                var partial=new MiningRound("b",mine.ordinal(),0,180000,128,1,1,Map.of("minecraft:coal",127),-1,0,false,"",0);
                var site=new RimRescue.Site(mine.ordinal(),true,5,63,fromZ);
                check(RimRescue.canReturn(a,"a",100,site) && RimRescue.canReturn(b,"b",100,site),"dupla elegível "+mine);
                check(!RimRescue.canReturn(a,"b",100,site) && !RimRescue.canReturn(b,"a",100,site),"IDs individuais");
                check(!RimRescue.canReturn(partial,"b",100,site),"a mochila do parceiro cheio não libera a parcial");
                var occupied=new HashSet<RimRescue.Landing>();
                java.util.function.BiPredicate<Integer,Integer> clear=(x,z)->{
                    int floor=MineLayout.FLOOR;
                    return !occupied.contains(new RimRescue.Landing(x,z)) && world.containsKey(new P(x,floor,z))
                            && !world.containsKey(new P(x,floor+1,z)) && !world.containsKey(new P(x,floor+2,z));
                };
                var first=RimRescue.landing(fromZ,clear);
                check(first!=null,"primeiro pouso"); occupied.add(first);
                var second=RimRescue.landing(fromZ,clear);
                check(second!=null && !second.equals(first),"segundo pouso distinto"); occupied.add(second);
                check(!RimRescue.canReturn(a,"a",100,new RimRescue.Site(mine.ordinal(),true,first.x(),65,first.z())),"pedido repetido na borda");
                check(!RimRescue.canReturn(b,"b",100,new RimRescue.Site(mine.ordinal(),true,second.x(),65,second.z())),"pedido repetido do parceiro");
                check(a.active() && b.active() && a.used()==128 && b.used()==128 && a.payout()==0 && b.payout()==0
                        && a.endsAt()==180000 && b.endsAt()==180000,"modelo de resgate não altera recibos separados");
                var receipt=a.finish(80000,Economy.PRICES);
                check(!receipt.active() && receipt.payout()>0 && b.active() && b.payout()==0,"fim de A não encerra B");
                check(receipt.finish(80000,Economy.PRICES).equals(receipt),"encerramento idempotente no modelo");
                scenarios++;
            }
        }
        System.out.println("Resgate compartilhado: "+scenarios+" cenários geométricos nas oito minas; sem colisão real ou LAN.");
    }
    public static void main(String[]args) throws java.io.IOException {
        pairedRescue();
        adapterContract();
        var mine=MineLayout.Mine.IRON;var world=new HashMap<P,String>();
        HubLayout.Sink sink=(x,y,z,b)->{var p=new P(x,y,z);if(b.equals("minecraft:air"))world.remove(p);else world.put(p,b);};
        MineLayout.buildRoom(mine,sink);MineLayout.fillPit(mine,13,sink);
        var round=new MiningRound("r",0,0,180000,128,1,1,Map.of("minecraft:coal",126),-1,0,false,"",0);
        var time=new MineDynamics(mine,0,3);var vein=new FerroUnstableVein("r");
        check(vein.accept(round,15000,300,time.state(300)),"contrato aceito");
        int i=0;
        for(var step:List.of(new P(5,64,5),new P(5,63,5))){
            String ore=world.remove(step);check(ore.equals(i==0?"minecraft:coal_ore":"minecraft:iron_ore"),"veios fixture");
            check(!RimRescue.canReturn(round,"r",150,new RimRescue.Site(mine.ordinal(),true,5,step.y,5)),
                    "pedido antes de encher a mochila");
            long t=325+i*40;round=round.collect(Map.of(i==0?"minecraft:coal":"minecraft:raw_iron",1),t*50);
            check(vein.ore(round,"r",t*50,t,time.state(t),5,5,++i,true,1),"coleta");
        }
        check(vein.phase()==FerroUnstableVein.Phase.STABILIZED&&round.used()==128,"condição real");
        check(RimRescue.eligible(round,"r",round.secondsLeft(19000),5,63,5),"cava");
        // Mesmo recorte da câmara nas três fases. Nenhum estado de poder entra na decisão do servidor.
        var site=new RimRescue.Site(mine.ordinal(),true,5,63,5);
        for(var phase:List.of(CosmicSacrifice.Phase.READY,CosmicSacrifice.Phase.SACRIFICE,
                CosmicSacrifice.Phase.LIGHT,CosmicSacrifice.Phase.SHADOW)){
            var sacrifice=new CosmicSacrifice();
            long now=19000; // A mochila já está cheia no relógio da rodada.
            if(phase!=CosmicSacrifice.Phase.READY){
                check(sacrifice.start(now,phase==CosmicSacrifice.Phase.SHADOW?0:.5),"iniciar sacrifício "+phase);
                if(phase!=CosmicSacrifice.Phase.SACRIFICE){
                    now+=CosmicSacrifice.SACRIFICE_MS;
                    sacrifice.advance(now);
                }
            }
            check(sacrifice.phase()==phase && sacrifice.blocked(now)==(phase==CosmicSacrifice.Phase.SACRIFICE),
                    "precondição: estado do poder no relógio da rodada "+phase);
            check(RimRescue.canReturn(round,"r",round.secondsLeft(now),site),"mochila cheia; "+phase);
            check(sacrifice.phase()==phase,"resgate não alterou o poder");
        }
        check(!RimRescue.canReturn(round.finish(19000,Economy.PRICES),"r",160,site),"pedido de rodada encerrada");
        check(!RimRescue.canReturn(round,"r",160,new RimRescue.Site(mine.ordinal(),false,5,63,5)),"fora da câmara");
        check(!RimRescue.canReturn(round,"r",160,new RimRescue.Site(mine.ordinal(),true,20,63,5)),"fora do poço");
        check(!RimRescue.canReturn(round,"r",160,new RimRescue.Site(MineLayout.Mine.CRYSTAL.ordinal(),true,5,63,5)),"outra mina");
        check(!RimRescue.canReturn(round,"r",round.secondsLeft(180000),site),"pedido no prazo esgotado");
        check(!RimRescue.canReturn(round,"antiga",160,site),"pedido de outra rodada");
        check(!RimRescue.canReturn(round,"r",160,null),"nenhuma câmara atribuída");
        check(!RimRescue.eligible(round,"r",round.secondsLeft(180000),5,63,5),"tempo");
        check(!RimRescue.eligible(round,"antiga",160,5,63,5),"rodada errada");
        check(!RimRescue.eligible(round,"r",160,5,65,5)&&!RimRescue.eligible(round,"r",160,9,63,0)
                &&!RimRescue.eligible(round,"r",160,0,52,0)&&!RimRescue.eligible(round,"r",160,0,63,-9),"limites");
        check(!RimRescue.eligible(round.finish(19000,Economy.PRICES),"r",160,5,63,5),"encerrada");
        var near=RimRescue.landing(5,(x,z)->true);check(near.x()==0&&near.z()==9,"escada mais perto");
        var fallback=RimRescue.landing(-5,(x,z)->z>0&&x==1);
        check(fallback!=null&&fallback.x()==1&&fallback.z()==9,"ocupação pelo parceiro/obstrução: alternativa");
        check(RimRescue.landing(-5,(x,z)->false)==null,"tudo ocupado: recusar");
        for(var m:MineLayout.Mine.values()){
            var w=new HashMap<P,String>();MineLayout.buildRoom(m,(x,y,z,s)->{var p=new P(x-m.originX(),y,z);if(!s.equals("minecraft:air"))w.put(p,s);else w.remove(p);});
            for(int z:new int[]{-9,9})for(int x=-1;x<=1;x++){
                check(w.containsKey(new P(x,64,z))&&!w.containsKey(new P(x,65,z))&&!w.containsKey(new P(x,66,z)),"pouso livre "+m);
                check(!MineLayout.onExit(m,m.originX()+x,65,z),"pouso nunca fecha rodada");
                check(!RimRescue.eligible(round,"r",160,x,65,z),"reenvio na borda");
            }
        }
        check(round.active()&&round.endsAt()==180000&&round.used()==128&&round.payout()==0,"resgate sem alterar recibo");
        check(vein.phase()==FerroUnstableVein.Phase.STABILIZED&&MineLayout.onExit(mine,0,65,12),"a saída continua física");
        check(vein.finish(round,25000,FerroUnstableVein.End.PHYSICAL_EXIT)==24,"bônus apenas na saída física");
        check(vein.finish(round,25000,FerroUnstableVein.End.PHYSICAL_EXIT)==0,"sem repetição");
        System.out.println("Resgate à borda: cava Ferro seed 13; 48 pousos das 8 minas; sessão, prazo, ocupação, duplicata e saída física.");
    }
}

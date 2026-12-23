import br.com.mineflux.core.*;
import java.util.*;
/** Cava real de dois blocos (semente 13). O resgate apenas escolhe uma posição da mesma sala. */
public class RimRescueTest {
    record P(int x,int y,int z) {}
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    public static void main(String[]args){
        var mine=MineLayout.Mine.IRON;var world=new HashMap<P,String>();
        HubLayout.Sink sink=(x,y,z,b)->{var p=new P(x,y,z);if(b.equals("minecraft:air"))world.remove(p);else world.put(p,b);};
        MineLayout.buildRoom(mine,sink);MineLayout.fillPit(mine,13,sink);
        var round=new MiningRound("r",0,0,180000,128,1,1,Map.of("minecraft:coal",126),-1,0,false,"",0);
        var time=new MineDynamics(mine,0,3);var vein=new FerroUnstableVein("r");
        check(vein.accept(round,15000,300,time.state(300)),"contrato aceito");
        int i=0;
        for(var step:List.of(new P(5,64,5),new P(5,63,5))){
            String ore=world.remove(step);check(ore.equals(i==0?"minecraft:coal_ore":"minecraft:iron_ore"),"veios fixture");
            check(!RimRescue.eligible(round,"r",150,5,step.y,5),"não oferecer antes de encher");
            long t=325+i*40;round=round.collect(Map.of(i==0?"minecraft:coal":"minecraft:raw_iron",1),t*50);
            check(vein.ore(round,"r",t*50,t,time.state(t),5,5,++i,true,1),"coleta");
        }
        check(vein.phase()==FerroUnstableVein.Phase.STABILIZED&&round.used()==128,"condição real");
        check(RimRescue.eligible(round,"r",round.secondsLeft(19000),5,63,5),"cava");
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

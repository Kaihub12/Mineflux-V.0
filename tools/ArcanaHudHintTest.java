import br.com.mineflux.client.ArcanaHudHint;
import br.com.mineflux.client.ArcanaHudHint.Action;
import br.com.mineflux.client.ArcanaHudHint.Kind;
import br.com.mineflux.client.ArcanaHudHint.Status;
import br.com.mineflux.core.ActivePower;
import br.com.mineflux.core.ArcanaHudLayout;
import br.com.mineflux.core.FluxCard;
import br.com.mineflux.core.MiningRound;
import java.util.Map;

/** Verifica o contrato visual, sem simular consumo no servidor. */
public final class ArcanaHudHintTest {
    private static final MiningRound RUN=new MiningRound("atual",0,0,60_000,4,1,1,Map.of(),-1,0,false,"",0);
    private static int checks;
    private static void check(boolean ok,String label){checks++;if(!ok)throw new AssertionError(label);}
    private static ArcanaHudHint.Readiness ready(MiningRound r,String id,ActivePower p,long ready,int energy,
                                               boolean loan,int seconds,String raw){
        return ArcanaHudHint.readiness(r,true,id,p,ready,100,energy,25,loan,seconds,ArcanaHudHint.effect(r,true,raw));
    }
    public static void main(String[] args){
        check(ArcanaHudHint.inChamber(1280,1280.5,65,.5)&&!ArcanaHudHint.inChamber(Integer.MIN_VALUE,1280.5,65,.5)
                &&!ArcanaHudHint.inChamber(1280,1024.5,65,.5),"câmara sincronizada, não a de outra rodada");
        check(ArcanaHudHint.effect(RUN,true,"speed|1,30").kind()==Kind.PASSIVE,"Carro é equipado passivo");
        check(ArcanaHudHint.effect(RUN,true,"fortune|1,25").kind()==Kind.CONDITIONAL,"Roda não é multiplicador garantido");
        var shadow=ArcanaHudHint.effect(RUN,true,"!judgement|7");
        check(shadow.kind()==Kind.SHADOW&&shadow.card()==FluxCard.JUDGEMENT&&shadow.seconds()==7,"duração vem do snapshot");
        check(ArcanaHudHint.effect(RUN,true,"!judgement|sem-data").kind()==Kind.UNKNOWN
                &&ArcanaHudHint.effect(RUN,true,"@STRIKE|10").kind()==Kind.UNKNOWN,"sem inventar duração ou bênção");
        var cosmic=ArcanaHudHint.effect(RUN,true,"#SACRIFICE");
        check(cosmic.kind()==Kind.COSMIC&&cosmic.seconds()==0,"fase sem prazo publicado");
        check(ArcanaHudHint.effect(RUN,false,"speed|1,3").kind()==Kind.NONE
                &&ArcanaHudHint.effect(MiningRound.EMPTY,true,"speed|1,3").kind()==Kind.NONE,"sem efeito antigo fora da rodada");
        check(ArcanaHudHint.source(ActivePower.ABUNDANCE)==FluxCard.TRIPLICATION,"poder selecionado tem Arcano próprio");
        check(ready(RUN,"anterior",ActivePower.ABUNDANCE,0,90,true,30,"").status()==Status.ABSENT,"pacote de rodada velha não oferece poder");
        var cooldown=ready(RUN,"atual",ActivePower.ABUNDANCE,121,90,true,30,"");
        check(cooldown.status()==Status.COOLDOWN&&cooldown.cooldownSeconds()==2,"recarga calculada do tick sincronizado");
        check(ready(RUN,"atual",ActivePower.AWAKENING,Long.MAX_VALUE/2,90,true,30,"").status()==Status.SPENT,
                "sentinela de uma vez não vira contagem absurda");
        check(ready(RUN,"atual",ActivePower.ABUNDANCE,0,90,false,30,"").status()==Status.TOOL,"arma vinculada na mão");
        var low=ready(RUN,"atual",ActivePower.ABUNDANCE,0,24,true,30,"");
        check(low.status()==Status.ENERGY&&low.energyMissing()==1,"falta calculada do custo efetivo recebido");
        var full=RUN.collect(Map.of("minecraft:raw_iron",4),500);
        check(ready(full,"atual",ActivePower.ABUNDANCE,0,90,true,30,"").status()==Status.SPACE,"mochila impede uso");
        check(ready(RUN,"atual",ActivePower.ABUNDANCE,0,90,true,0,"").status()==Status.TIME,"terminou a rodada");
        check(ready(RUN,"atual",ActivePower.ABUNDANCE,0,90,true,30,"@REBIRTH|3").status()==Status.EFFECT
                &&ready(RUN,"atual",ActivePower.ABUNDANCE,0,90,true,30,"!judgement|7").status()==Status.EFFECT,
                "não instrui ativação enquanto informação multiplexada contém efeito");
        var conditional=ready(RUN,"atual",ActivePower.FRACTURE,0,90,true,30,"");
        check(conditional.status()==Status.TARGET&&ArcanaHudHint.action(conditional,true,true,false)==Action.REFERENCE,
                "tecla como referência não afirma que o alvo foi validado");
        check(ArcanaHudHint.action(ready(RUN,"atual",ActivePower.COSMIC_SACRIFICE,0,90,true,30,""),true,true,false)==Action.NONE,
                "Sacrifício não recebe convite de ativação");
        var live=ready(RUN,"atual",ActivePower.ABUNDANCE,0,25,true,30,"speed|1,3");
        check(live.status()==Status.READY&&ArcanaHudHint.action(live,true,true,false)==Action.PRESS,"convite com custo e requisitos visíveis");
        check(ArcanaHudHint.action(live,false,true,false)==Action.NONE&&ArcanaHudHint.action(live,true,false,false)==Action.NONE
                &&ArcanaHudHint.action(live,true,true,true)==Action.NONE,"ajuda desligada, sem tecla ou agachado (troca)");
        for(int rows=0;rows<6;rows++)for(int items=0;items<=4;items++)for(boolean energy:new boolean[]{false,true}) {
            var plan=ArcanaHudLayout.plan(144,rows,items,energy);
            int limit=Math.clamp(rows,0,3);
            check(plan.count()<=items && plan.count()+(plan.header()?1:0)<=limit
                            &&plan.height()<= (limit==0?0:14+10*(limit-1)),
                    "altura respeita o painel em todas as combinações de linhas e slots");
        }
        check(ArcanaHudLayout.plan(47,3,3,true).height()==0,"sem painel quando não cabe o glifo e um fato");
        check(!ArcanaHudLayout.plan(96,1,3,true).header()&&ArcanaHudLayout.plan(96,1,3,true).count()==1,
                "linha única preserva o estado primário, não o título");
        check(ArcanaHudLayout.plan(144,3,3,true).header()&&ArcanaHudLayout.plan(144,3,3,true).count()==2,
                "energia e dois estados em altura normal");
        check(!ArcanaHudLayout.plan(144,3,1,false).header()&&ArcanaHudLayout.plan(144,3,1,false).height()==14,
                "somente passivo não deixa painel vazio");
        check(!ArcanaHudLayout.fitsEnergy(70,44,100)&&ArcanaHudLayout.fitsEnergy(140,44,100),
                "o número nunca empurra a instrução para fora em tela estreita");
        System.out.printf("Arcanos no HUD: %d verificações de efeito e pré-condição.",checks);
    }
}

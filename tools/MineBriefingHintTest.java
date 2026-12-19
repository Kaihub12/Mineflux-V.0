import br.com.mineflux.client.MineBriefingHint;
import br.com.mineflux.client.MineBriefingHint.Cue;
import br.com.mineflux.core.ExtractionDecision.Recommendation;
import br.com.mineflux.core.FerroUnstableVein;
import br.com.mineflux.core.MineDynamics.Phase;
import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.core.StrataSample;
import java.util.Map;

public final class MineBriefingHintTest {
    private static final String ORE = "minecraft:raw_iron";
    private static final int OFFER = FerroUnstableVein.HUD_OFFERED, ACCEPTED = FerroUnstableVein.HUD_IN_PROGRESS,
            STABLE = FerroUnstableVein.HUD_STABILIZED, DONE = StrataSample.STARTED | 7;
    private static final MiningRound IRON = new MiningRound("briefing",Mine.IRON.ordinal(),0,0,8,1,1,
            Map.of(),-1,0,false,"",0);
    private static int count;

    public static void main(String[] ignored) {
        var offered = check(IRON,55,OFFER,-1,Phase.WARNING,2,0,Cue.VEIN_OFFER,Cue.NONE);
        assertThat(offered.decision()==Recommendation.CONTINUE&&!offered.showEndHint(),"oferta não aceita nem encerra");
        check(IRON,55,OFFER,-1,Phase.ACTIVE,2,0,Cue.VEIN_OFFER,Cue.NONE);
        check(IRON,55,OFFER,-1,Phase.ACTIVE,4,0,Cue.NONE,Cue.NONE);
        check(IRON,55,OFFER,-1,Phase.WAITING,2,0,Cue.NONE,Cue.NONE);
        check(IRON,55,ACCEPTED,2,Phase.WARNING,2,0,Cue.VEIN_WAIT,Cue.NONE);
        check(IRON,55,ACCEPTED,2,Phase.ACTIVE,1,0,Cue.VEIN_WAIT,Cue.NONE);
        check(IRON,55,ACCEPTED,-1,Phase.ACTIVE,-1,0,Cue.VEIN_WAIT,Cue.NONE);
        check(IRON,55,ACCEPTED,2,Phase.ACTIVE,2,0,Cue.VEIN_MINE,Cue.NONE);
        check(IRON,55,0,-1,Phase.WAITING,-1,0,Cue.NONE,Cue.NONE);

        int twoBands=StrataSample.STARTED|5;
        var sample = check(IRON,55,0,-1,Phase.WAITING,-1,twoBands,Cue.SAMPLE_MINE,Cue.NONE);
        assertThat(sample.band().equals(StrataSample.nextMissingBand(twoBands))&&sample.sampleCount()==2,"reusa faixa real não coletada");
        var seal = check(IRON,55,0,-1,Phase.WAITING,-1,DONE,Cue.SAMPLE_READY,Cue.NONE);
        assertThat(seal.band()==null&&seal.sampleCount()==3&&seal.decision()==Recommendation.CONTINUE,
                "selo não exige saída física nem pressa");
        check(IRON,55,OFFER,-1,Phase.WARNING,2,twoBands,Cue.SAMPLE_MINE,Cue.VEIN_OFFER);
        check(IRON,55,OFFER,-1,Phase.WARNING,2,DONE,Cue.SAMPLE_READY,Cue.VEIN_OFFER);
        check(IRON,55,ACCEPTED,2,Phase.ACTIVE,2,twoBands,Cue.VEIN_MINE,Cue.SAMPLE_INCOMPLETE);
        check(IRON,55,ACCEPTED,2,Phase.ACTIVE,2,DONE,Cue.VEIN_MINE,Cue.SAMPLE_READY);
        var physical = check(IRON,55,STABLE,2,Phase.WAITING,2,DONE,Cue.VEIN_EXIT,Cue.SAMPLE_READY);
        assertThat(physical.decision()==Recommendation.EXTRACT_CONTRACT&&!physical.showEndHint(),
                "veia pronta sem CTA de atalho concorrente");
        var urgent = check(IRON,12,STABLE,2,Phase.WAITING,2,DONE,Cue.VEIN_EXIT,Cue.SAMPLE_READY);
        assertThat(urgent.urgent()&&urgent.decision()==Recommendation.EXTRACT_TIME&&urgent.showDirection(),
                "pressa não tira a condição física nem inventa prazo");
        var time = check(IRON,12,OFFER,-1,Phase.ACTIVE,2,twoBands,Cue.EXIT_TIME,Cue.SAMPLE_INCOMPLETE);
        assertThat(time.band()==null&&time.showEndHint(),"retorno não aponta para nova faixa ou oferece novo contrato");
        check(IRON,12,ACCEPTED,2,Phase.ACTIVE,2,0,Cue.EXIT_TIME,Cue.VEIN_INCOMPLETE);
        check(new MiningRound("full",Mine.IRON.ordinal(),0,0,8,1,1,Map.of(ORE,8),-1,0,false,"",0),
                55,0,-1,Phase.WAITING,-1,DONE,Cue.EXIT_FULL,Cue.SAMPLE_READY);
        var timedOut = check(IRON,0,STABLE,2,Phase.ACTIVE,2,DONE,Cue.TIME_OUT,Cue.SAMPLE_READY);
        assertThat(!timedOut.showDirection()&&!timedOut.showEndHint(),"tempo esgotado não orienta correr para ganhar bônus");
        check(IRON,-1,STABLE,2,Phase.ACTIVE,2,DONE,Cue.NONE,Cue.NONE);
        check(MiningRound.EMPTY,55,STABLE,2,Phase.ACTIVE,2,DONE,Cue.NONE,Cue.NONE);
        check(null,55,STABLE,2,Phase.ACTIVE,2,DONE,Cue.NONE,Cue.NONE);
        check(new MiningRound("crystal",Mine.CRYSTAL.ordinal(),0,0,8,1,1,Map.of(),-1,0,false,"",0),
                55,STABLE,2,Phase.ACTIVE,2,DONE,Cue.NONE,Cue.NONE);
        System.out.println("Briefing de mina: "+count+" verificações (prioridade em uma linha, pré-condições e estados simultâneos).");
    }

    private static MineBriefingHint.View check(MiningRound round,int seconds,int vein,int veinZone,Phase phase,int pulse,
                                              int sample,Cue primary,Cue secondary){
        var view=MineBriefingHint.from(round,seconds,vein,veinZone,phase,pulse,sample);
        assertThat(primary==view.primary()&&secondary==view.secondary(),"esperava "+primary+"/"+secondary+", veio "+view);
        return view;
    }

    private static void assertThat(boolean pass,String label){ if(!pass)throw new AssertionError(label); count++; }
}

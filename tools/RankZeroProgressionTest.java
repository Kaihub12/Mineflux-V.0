import br.com.mineflux.core.*;
import java.util.List;
import java.util.Map;

/** Compatibilidade sem mutação do save real: zero nunca foi um ponto gasto. */
public final class RankZeroProgressionTest {
    static void need(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    static void check(ProgressionData state){
        var kit=GearLoadout.EMPTY.withLevel(Gear.CRYSTAL,1).select(Gear.CRYSTAL);
        var id=FluxCard.FORTUNE.id();
        var deck=new CardAlbum(Map.of(id,1),Map.of(),List.of(id),3,0,0);
        need(state.skillRank("fortune_1")==0 && state.nodesIn(ProgressionCatalog.Path.FORTUNE)==0,"rank zero conta como nó");
        need(state.skillBonus(ProgressionCatalog.Effect.FORTUNE)==0 && MiningAttributes.activeSynergy(state,kit,deck)==null,"bônus ou sinergia fantasma");
        need(state.learnedSkillCount()==1 && state.nodesIn(ProgressionCatalog.Path.SPEED)==1 && state.skillBonus(ProgressionCatalog.Effect.SPEED)==.03,"nó legítimo não preservado");
        need(ProgressionCatalog.resetCost(state)==ProgressionCatalog.resetCost(5,1),"cobrança de nó desconhecido ou inativo");
        var after=state.resetSkills();
        need(after.level()==5 && after.experience()==71 && after.skillPoints()==3 && after.upgrades().equals(state.upgrades()),"refund/estado indevido");
        need(after.skills().equals(Map.of("future_opaque",1,"future_zero",0)) && after.learnedSkillCount()==0,"perdeu marcador desconhecido");
        need(after.resetSkills()==after,"reset de perfil sem nós deve ser inócuo");
        need(state.skillPoints()==2 && state.skillRank("speed_1")==1,"reset modificou o registro anterior");
        var bought=state.buySkill("fortune_1");
        need(bought.skillPoints()==1 && bought.skillRank("fortune_1")==1 && bought.skillBonus(ProgressionCatalog.Effect.FORTUNE)==.025,"bloqueio da recompra legítima");
        need(MiningAttributes.activeSynergy(bought,kit,deck)==ProgressionCatalog.Synergy.CRYSTAL_RESONANCE,"perdeu sinergia legítima");
    }
    public static void main(String[] args){
        var input=new java.util.HashMap<>(Map.of("fortune_1",0,"speed_1",1,"future_opaque",1,"future_zero",0));
        var state=new ProgressionData(5,71,2,input,Map.of("bag_capacity",2));
        check(state);need(input.containsKey("fortune_1"),"alterou a fonte durante normalização");
        need(ProgressionData.EMPTY.resetSkills()==ProgressionData.EMPTY,"reset alterou perfil novo");
        var zero=new ProgressionData(5,0,0,Map.of("fortune_1",0),Map.of());
        need(zero.learnedSkillCount()==0 && zero.resetSkills()==zero && zero.skillPoints()==0,"zero sozinho permite artefato de reset");
        var invalid=new ProgressionData(5,0,0,Map.of("speed_1",-1,"fortune_1",2),Map.of());
        need(invalid.learnedSkillCount()==0 && invalid.resetSkills()==invalid,"valor binário inválido concedeu bônus");
        System.out.println("Progressão: zero, compra real, sinergia, pontos, preço e IDs desconhecidos OK.");
    }
}

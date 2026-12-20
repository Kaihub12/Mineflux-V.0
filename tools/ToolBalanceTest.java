import br.com.mineflux.core.*;
import br.com.mineflux.core.MiningPattern.Axis;
import br.com.mineflux.core.MiningPattern.Point;
import br.com.mineflux.core.ProgressionCatalog.Synergy;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/** Exercita a compra e os alvos do golpe, sem confundir a passiva com poderes ativados. */
public final class ToolBalanceTest {
    private static final Point CENTER = new Point(0,60,0);
    private static final Arsenal MODULES = Arsenal.EMPTY.unlock(ToolModule.WIDE_HEAD).unlock(ToolModule.FOCUSED_HEAD);
    private static final CardAlbum STACK = new CardAlbum(Map.of("fracture",2,"domino",2),Map.of(),
            List.of("fracture","fracture","domino","domino"),4,0,0);
    private static final ProgressionData POWER = new ProgressionData(30,0,1,
            Map.of("destruction_1",1,"destruction_2",1),Map.of());

    private static MiningAttributes with(Gear gear, int rank, ToolModule module, CardAlbum deck) {
        return new MiningAttributes(gear, rank, POWER, deck, null,
                module == null ? MODULES : MODULES.install(gear,module));
    }

    private static int cut(int targets) {
        var points = MiningPattern.cut(CENTER,Axis.Z,Axis.X,targets,p -> true);
        require(new HashSet<>(points).size()==points.size() && !points.contains(CENTER)
                && points.stream().allMatch(p -> p.z()==0 && Math.abs(p.x())+Math.abs(p.y()-60)<=2),
                "sem centro repetido, duplicata ou alvo fora do plano");
        return 1+points.size();
    }

    public static void main(String[] args) {
        var first = ProgressionCatalog.node("destruction_1");
        var early = new ProgressionData(2,0,1,Map.of(),Map.of());
        require(!MiningAttributes.canLearn(early,first,null) && !MiningAttributes.canLearn(early,first,Gear.VOLCANIC)
                && MiningAttributes.canLearn(early,ProgressionCatalog.node("speed_1"),null), "primeiro ponto sem área gratuita");
        var ready = new ProgressionData(12,0,5,Map.of(),Map.of());
        require(!MiningAttributes.canLearn(ready,first,Gear.INDUSTRIAL) && MiningAttributes.canLearn(ready,first,Gear.VOLCANIC)
                && !MiningAttributes.canLearn(ready,ProgressionCatalog.node("destruction_2"),Gear.VOLCANIC)
                && !MiningAttributes.canLearn(ready.buySkill(first.id()),first,Gear.VOLCANIC), "ferramenta, pré-requisito e compra repetida");
        var legacy = new MiningAttributes(null,0,early.buySkill(first.id()),CardAlbum.EMPTY,null);
        require(legacy.areaTargets(0,null)==1 && legacy.chain(0,null)==0, "Fratura I antiga não cria área no serviço");
        var service = new MiningAttributes(null,0,POWER,STACK,null);
        require(service.areaTargets(0,null)==1 && service.chain(0,null)==0, "cópias e talentos não criam uma ferramenta");
        var invalid = new ProgressionData(30,0,2,Map.of("destruction_1",0,"destruction_2",0),Map.of());
        var tool = GearLoadout.EMPTY.advance(Gear.VOLCANIC,0).select(Gear.VOLCANIC);
        require(MiningAttributes.activeSynergy(invalid,tool,STACK)==null
                && MiningAttributes.activeSynergy(POWER,tool,STACK)==Synergy.ERUPTION, "sinergia exige investimento");
        require(new MiningAttributes(Gear.VOLCANIC,1,invalid,CardAlbum.EMPTY,null).areaTargets(0,null)==5,
                "chave de rank zero não gera bônus");
        for (var gear:Gear.values()) for (int rank=1;rank<=Gear.MAX_LEVEL;rank++) {
            var plain=with(gear,rank,null,CardAlbum.EMPTY);
            var wide=with(gear,rank,ToolModule.WIDE_HEAD,CardAlbum.EMPTY);
            var stacked=with(gear,rank,ToolModule.WIDE_HEAD,STACK);
            int base=gear==Gear.VOLCANIC?4+rank:1;
            require(cut(plain.areaTargets())==base && cut(wide.areaTargets())==base+2,"Varredura soma dois alvos em "+gear);
            require(plain.chain()==wide.chain() && plain.speed()==wide.speed(),"módulo não altera corrente ou velocidade");
            if (gear!=Gear.VOLCANIC) require(stacked.areaTargets(0,null)==3,"cartas não transformam linha em plano");
            if (gear!=Gear.ABYSSAL) require(stacked.chain(0,null)==0,"sem cadeia fora do Extrator");
            require(cut(stacked.areaTargets(0,Synergy.ERUPTION))<=13 && stacked.chain(0,Synergy.ABYSSAL_COLLAPSE)<=18,
                    "limites após empilhar bônus");
        }
        var volcano=with(Gear.VOLCANIC,1,null,CardAlbum.EMPTY);
        require(volcano.areaTargets(.049,null)==7 && volcano.areaTargets(.05,null)==5
                && volcano.areaTargets(1,Synergy.ERUPTION)==7,"5% vira chance, Erupção não soma um raio");
        var abyss=with(Gear.ABYSSAL,1,null,CardAlbum.EMPTY);
        require(abyss.chain(.079,null)==6 && abyss.chain(.08,null)==4 && abyss.chain(1,Synergy.ABYSSAL_COLLAPSE)==10,
                "8% vira chance, Colapso mantém o bônus de seis");
        require(MiningAttributes.cardExtras(STACK,FluxCard.FRACTURE)==4
                && ArcanaDeckPreview.Metric.CHAIN.value(STACK)==4,"baralho exibe quantidades limitadas");
        var two=MiningPattern.cut(CENTER,Axis.Y,Axis.Z,3,p->p.z()>0);
        require(two.equals(List.of(new Point(0,60,1))),"segue eixo lateral, filtra vizinho protegido");
        require(MiningPattern.cut(CENTER,Axis.X,Axis.Z,3,p->p.y()!=60).isEmpty(),"não substitui o vizinho por diagonal");
        require(cut(100)==13 && MiningPattern.area(CENTER,Axis.Z,2,p->true).size()==24,"limite não corta o ativo");
        var chain=MiningPattern.chain(CENTER, Gear.ABYSSAL.stats(1).chainLimit(), p->p.x()==0&&p.y()==60&&p.z()>0);
        require(chain.size()==4&&new HashSet<>(chain).size()==4,"corrente segue minério adjacente");
        var all = new MiningPattern.Passive(13,18,true,8).points(CENTER,Axis.Y,Axis.X,
                p->p.y()>=60, p->true, p->true);
        require(all.size()==18 && all.size()==new HashSet<>(all).size() && !all.contains(CENTER)
                && all.stream().noneMatch(p->p.y()<60), "limite após a união e proteção para todas as fontes");
        var blast = new MiningPattern.Passive(1,0,true,0);
        require(blast.points(CENTER,Axis.X,Axis.Z,p->true,p->false,p->false).size()==6,
                "detonação só atinge as seis faces");
        var pull = new MiningPattern.Passive(3,0,true,8).points(CENTER,Axis.Z,Axis.X,
                p->true,p->false,p->p.x()>=0);
        require(pull.size()==14 && pull.stream().filter(p->p.x()<0).count()==1,
                "atração não repete alvos do corte ou da detonação");
        require(abyss.passive(false,null,()->0).chainLimit()==0,"a corrente precisa de um minério central");
        var training = new TrainingSession(Gear.VOLCANIC,1,List.of(),3);
        require(training.mine(17)==5,"mesmo corte no tabuleiro de treino");
        var focused=with(Gear.PLASMA,1,ToolModule.FOCUSED_HEAD,CardAlbum.EMPTY);
        var wide=with(Gear.PLASMA,1,ToolModule.WIDE_HEAD,CardAlbum.EMPTY);
        var resistance=new MineralResistance();
        int diamond=MineralResistance.integrity("minecraft:deepslate_diamond_ore");
        require(resistance.strike(11,diamond,wide.power(),wide.criticalChance(),.10).remaining()==2
                && resistance.strike(12,diamond,focused.power(),focused.criticalChance(),.10).remaining()==0,
                "a Lente mantém a escolha de crítico no golpe manual");
        require(ToolModule.byId("wide_head")==ToolModule.WIDE_HEAD && ToolModule.WIDE_HEAD.price==900,
                "módulo mantém ID e preço");
        System.out.println("Poder: talentos, perfis antigos, 30 combinações de ferramenta e nível, cartas e limites OK.");
    }
    private static void require(boolean ok,String desc){if(!ok)throw new AssertionError(desc);}
}

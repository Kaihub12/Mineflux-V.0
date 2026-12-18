import br.com.mineflux.core.Arsenal;
import br.com.mineflux.core.CardAlbum;
import br.com.mineflux.core.Gear;
import br.com.mineflux.core.MineralResistance;
import br.com.mineflux.core.MiningAttributes;
import br.com.mineflux.core.MiningPattern;
import br.com.mineflux.core.MiningPattern.Axis;
import br.com.mineflux.core.MiningPattern.Point;
import br.com.mineflux.core.ProgressionData;
import br.com.mineflux.core.ToolModule;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/** Compara formas do golpe passivo real; sem supor ticks de quebra, renda ou minérios garantidos. */
public final class ToolBalanceTest {
    private static final Point CENTER=new Point(0,60,0);
    private static final Arsenal MODULES=Arsenal.EMPTY.unlock(ToolModule.WIDE_HEAD).unlock(ToolModule.FOCUSED_HEAD);
    private static MiningAttributes with(Gear gear,int rank,ToolModule module,CardAlbum deck){
        return new MiningAttributes(gear,rank,ProgressionData.EMPTY,deck,null,
                module==null?MODULES:MODULES.install(gear,module));
    }
    private static int before(MiningAttributes a){
        return 1+MiningPattern.area(CENTER,Axis.Z,a.area(),p->true).size();
    }
    private static int after(MiningAttributes a){
        return 1+MiningPattern.toolArea(CENTER,Axis.Z,Axis.X,a.area(),a.wideOnly(),p->true).size();
    }
    public static void main(String[] args){
        for(var gear:Gear.values())for(int rank=1;rank<=Gear.MAX_LEVEL;rank++){
            var plain=with(gear,rank,null,CardAlbum.EMPTY);
            var wide=with(gear,rank,ToolModule.WIDE_HEAD,CardAlbum.EMPTY);
            require(before(plain)==after(plain),"muda ferramenta sem módulo: "+gear);
            if(gear==Gear.VOLCANIC){
                require(before(wide)==after(wide) && after(wide)==(rank<4?25:49) && !wide.wideOnly(),
                        "muda identidade da Vulcânica no nível "+rank);
            }else{
                require(before(wide)==9 && after(wide)==3 && wide.wideOnly(),
                        "módulo sozinho deve varrer uma faixa: "+gear+" "+rank);
            }
            require(plain.chain()==wide.chain()&&plain.speed()==wide.speed(),"altera corrente ou velocidade");
        }
        var fracture=new CardAlbum(Map.of("fracture",1), Map.of(),List.of("fracture"),0,0,0);
        var stacked=with(Gear.PLASMA,1,ToolModule.WIDE_HEAD,fracture);
        require(!stacked.wideOnly() && stacked.area()>1 && before(stacked)==after(stacked),"área real da carta deixa de escalar");
        var two=MiningPattern.toolArea(CENTER,Axis.Y,Axis.Z,1,true,p->p.z()>0);
        require(two.equals(List.of(new Point(0,60,1))),"segue eixo lateral, filtra vizinho protegido");
        require(MiningPattern.toolArea(CENTER,Axis.Z,Axis.X,1,true,p->false).isEmpty(),"não substitui o vizinho por diagonal");
        var chain=MiningPattern.chain(CENTER, Gear.ABYSSAL.stats(1).chainLimit(), p->p.x()==0&&p.y()==60&&p.z()>0);
        require(chain.size()==4&&new HashSet<>(chain).size()==4,"corrente deixa de seguir minério adjacente");
        var focused=with(Gear.PLASMA,1,ToolModule.FOCUSED_HEAD,CardAlbum.EMPTY);
        var wide=with(Gear.PLASMA,1,ToolModule.WIDE_HEAD,CardAlbum.EMPTY);
        var resistance=new MineralResistance();
        int diamond=MineralResistance.integrity("minecraft:deepslate_diamond_ore");
        require(resistance.strike(11,diamond,wide.power(),wide.criticalChance(),.10).remaining()==2
                && resistance.strike(12,diamond,focused.power(),focused.criticalChance(),.10).remaining()==0,
                "Lente precisa preservar a decisão de crítico no golpe manual");
        require(ToolModule.byId("wide_head")==ToolModule.WIDE_HEAD && ToolModule.WIDE_HEAD.price==900,
                "módulo não pode perder ID ou valor de compra");
        System.out.println("Padrão passivo com espaço e alvos suficientes (inclui alvo central):");
        System.out.println("Manual sem módulo 1→1 · Plasma/Quântico com Wide 9→3 · Vulcânica com Wide nív. 1: 25→25, nív. 4: 49→49");
        System.out.println("Corrente Abissal nív. 1: 4 vizinhos do mesmo minério → 4 · 30 níveis/ferramentas, filtro e crítico preservados.");
    }
    private static void require(boolean ok,String desc){if(!ok)throw new AssertionError(desc);}
}

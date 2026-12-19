import br.com.mineflux.core.EvolutionSanctuary;
import br.com.mineflux.core.HubLayout;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/** Verifica a geometria FINAL do servidor (inclusive remapeamento de blocos e sobreposições). */
public final class NexusDistrictsTest {
    record P(int x,int h,int z){}
    record Check(String state,String motivo){}
    public static void main(String[] args){
        Map<P,Check> checks=new HashMap<>();
        class Fixture {
            void at(int x,int h,int z,String state,String label){
                if(!state.contains(":"))state="minecraft:"+state;
                P pos=new P(x,h,z);Check item=new Check(state,label);
                if(checks.put(pos,item)!=null)throw new AssertionError("Coordenada duplicada: "+pos);
            }
        }
        var f=new Fixture();
        for(int cx:new int[]{-98,-78}){
            f.at(cx,5,-10,"magma_block","interior do forno");f.at(cx,5,-9,"orange_stained_glass","proteção do forno");
        }
        f.at(-89,3,8,"gray_concrete","rolete da linha de montagem");
        f.at(-98,4,8,"raw_iron_block","peça sobre a linha");
        for(int h=7;h<=12;h++)f.at(-84,h,5,"air","curso livre do pistão animado");
        for(int x:new int[]{-96,-80})f.at(x,3,2,x==-96?"mineflux:atelier_forge":"mineflux:atelier_modules","bancada de serviço");
        for(int x:new int[]{-105,-88,-72}){
            f.at(x,41,-11,"ochre_froglight","baliza do pórtico da oficina");
            f.at(x,41,10,"ochre_froglight","baliza do pórtico da oficina");
        }
        f.at(-92,30,3,"chain","berço ligado à ponte rolante");
        f.at(-88,21,5,"raw_iron_block","peça suspensa sobre a linha");
        f.at(-97,17,5,"air","abertura na cobertura da oficina");
        f.at(-78,2,0,"air","caminho da oficina sem pilares");
        // Doca do Mercado: seis balcões, recebimento norte, guincho e vão de retorno.
        f.at(60,28,54,"ochre_froglight","farol do guindaste do cais");
        f.at(30,27,48,"polished_basalt","extremidade da lança sobre o novo pátio");
        f.at(36,18,49,"chain","carga do guincho");
        f.at(37,13,49,"raw_iron_block","lote suspenso do cais");
        f.at(43,9,35,"ochre_froglight","marco da entrada da doca");
        f.at(59,9,14,"ochre_froglight","berço que distingue o caminho de volta");
        f.at(59,2,16,"air","vão de retorno desobstruído");
        for(int side:new int[]{-1,1})for(int row=0;row<3;row++){
            int z=43+8*row;
            f.at(43+15*side,2,z,"mineflux:atelier_"+new String[]{"sell","bag","receipt","balance","album","talents"}[row+(side<0?0:3)],"balcão de carga");
            for(int h=1;h<=2;h++)f.at(43+12*side,h,z,"air","acesso ao balcão");
        }
        // O curador encontra o visitante antes dos expositores; nenhum dos lados é parede de cartas.
        var curator=HubLayout.Role.CURATOR.pos;
        f.at(curator.x(),curator.y()-HubLayout.FLOOR,curator.z(),"air","vão de atendimento do curador");
        for(var stand:br.com.mineflux.core.ArcanaPavilion.drawStands()){
            f.at(stand.x(),2,stand.z(),"mineflux:flux_reinforced_frame","base do pedestal de sorteio");
            f.at(stand.x(),3,stand.z(),"mineflux:atelier_oracle_"+((12-stand.z())/4),"marcador do pedestal");
            f.at(stand.approachX(),2,stand.z(),"air","face do pedestal acessível");
            f.at(stand.x(),3,stand.z()+1,"air","pedestais separados por vão livre");
        }
        for(var e:br.com.mineflux.core.ArcanaPavilion.EXHIBITS){
            f.at(e.x(),4,e.z(),e.card().arcanaNumber()==12?"amethyst_block":"calcite","coroamento de expositor "+e.card());
            f.at(e.x(),3,e.approachZ(),"air","visita ao expositor "+e.card());
        }
        for(int z:new int[]{3,8,13})f.at(-21,13,z,"pearlescent_froglight","losango da fachada aberta");
        f.at(-56,6,8,"amethyst_block","Enforcado no extremo oposto à chegada");
        // Antigo calendário e antiga ponte rolante não podem formar prédios-fantasma.
        f.at(20,44,101,"air","sem guindaste no cais antigo");
        f.at(0,14,95,"air","sem balança solta no mercado antigo");
        f.at(-61,50,-58,"air","sem pórtico no endereço antigo do Arquivo");
        f.at(-61,15,-92,"air","sem calendário fora do pavilhão");
        f.at(61,12,-77,"stripped_dark_oak_wood","tronco enxertado");
        int idx=0;
        for(var a:EvolutionSanctuary.ALTARS){
            double n=Math.hypot(a.x()-61,a.z()+77);
            int x=61+(int)Math.round(16*(a.x()-61)/n),z=-77+(int)Math.round(16*(a.z()+77)/n);
            int h=37+(idx++%3)*4;
            f.at(x,h-7,z,a.color(),"fruto do enxerto "+a.path());
            f.at(x,h-6,z,"mineflux:flux_crystal_cluster","pedúnculo do cristal");
            f.at(x,h-5,z,"dark_oak_wood","sustentação do enxerto");
            f.at(a.approachX(),1,a.approachZ(),"air","aproximação livre de raízes");
            f.at(a.x(),3,a.z(),a.color(),"altar correspondente");
        }
        var found=new HashMap<P,String>();
        int[] skyline=new int[4];int[] cols=new int[4];
        int[] shoulders={35,18,10,35};
        // Medir voxels não-ar que RESTARAM na geometria, não escritas transitórias cobertas/apagadas.
        var upper=new HashMap<P,Integer>();
        HubLayout.build((x,y,z,b)->{
            int i=x<=-68&&z>=-17&&z<=14?0:x>=23&&x<=64&&z>=32&&z<=65?1
                :x>=-60&&x<=-21&&z>=-8&&z<=24?2:x>=37&&x<=85&&z>=-98&&z<=-55?3:-1;
            var pos=new P(x,y-HubLayout.FLOOR,z);
            if(i>=0&&pos.h()>shoulders[i]){
                if(b.equals("minecraft:air"))upper.remove(pos);else upper.put(pos,i);
            }
            if(checks.containsKey(pos))found.put(pos,b);
        });
        var visible=new java.util.HashSet<String>();
        upper.forEach((p,i)->{
            skyline[i]=Math.max(skyline[i],p.h());
            if(visible.add(i+":"+p.x()+":"+p.z()))cols[i]++;
        });
        for(var entry:checks.entrySet()){
            var pos=entry.getKey();var item=entry.getValue();
            String actual=found.getOrDefault(pos,"minecraft:air");
            if(!actual.equals(item.state()))throw new AssertionError(item.motivo()+" "+pos+": "+actual+" != "+item.state());
        }
        if(!Arrays.equals(skyline,new int[]{41,28,17,60}))
            throw new AssertionError("Alturas dos marcos: "+Arrays.toString(skyline));
        int[] minimum={100,80,100,650};
        for(int i=0;i<4;i++)if(cols[i]<minimum[i])
            throw new AssertionError("Massa do marco "+i+": "+cols[i]+" colunas visíveis");
        System.out.println("Distritos: "+checks.size()+" verificações, marcos em "+Arrays.toString(skyline)
            +" acima do piso e massa em "+Arrays.toString(cols)+" colunas.");

    }
}

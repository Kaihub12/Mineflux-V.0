import br.com.mineflux.core.EvolutionSanctuary;
import br.com.mineflux.core.HubLayout;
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
        for(int x:new int[]{-96,-80})f.at(x,3,2,"smithing_table","bancada de forja");
        f.at(0,14,95,"ochre_froglight","balança suspensa do cais");
        for(int side:new int[]{-1,1}){
            for(int row=0;row<3;row++){
                int z=81+12*row;
                f.at(15*side,2,z,new String[]{"raw_iron_block","amethyst_block","raw_gold_block"}[row],"balcão de carga");
                for(int h=1;h<=2;h++)f.at(12*side,h,z,"air","acesso ao balcão");
            }
            f.at(side*4,9,95,"chain","suspensão do prato");
            f.at(side*4,7,95,"polished_andesite","prato da balança");
        }
        f.at(-61,20,-61,"amethyst_block","lombada sobre a entrada do arquivo");
        f.at(-61,24,-77,"tinted_glass","eixo de vidro da cobertura");
        f.at(-78,9,-90,"mineflux:flux_library_panel","livros em galeria elevada");
        f.at(-61,15,-92,"calcite","lâmina do calendário");
        f.at(61,12,-77,"stripped_dark_oak_wood","tronco enxertado");
        int idx=0;
        for(var a:EvolutionSanctuary.ALTARS){
            double n=Math.hypot(a.x()-61,a.z()+77);
            int x=61+(int)Math.round(11*(a.x()-61)/n),z=-77+(int)Math.round(11*(a.z()+77)/n);
            int h=18+(idx++%3)*2;
            f.at(x,h-3,z,a.color(),"fruto do enxerto "+a.path());
            f.at(x,h-2,z,"mineflux:flux_crystal_cluster","pedúnculo do cristal");
            f.at(a.x(),3,a.z(),a.color(),"altar correspondente");
        }
        var found=new HashMap<P,String>();
        HubLayout.build((x,y,z,b)->{
            var pos=new P(x,y-HubLayout.FLOOR,z);
            if(checks.containsKey(pos))found.put(pos,b);
        });
        for(var entry:checks.entrySet()){
            var pos=entry.getKey();var item=entry.getValue();
            String actual=found.getOrDefault(pos,"minecraft:air");
            if(!actual.equals(item.state()))throw new AssertionError(item.motivo()+" "+pos+": "+actual+" != "+item.state());
        }
        System.out.println("Distritos: "+checks.size()+" verificações no layout final.");
    }
}

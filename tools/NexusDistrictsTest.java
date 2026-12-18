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
        for(int x:new int[]{-96,-80})f.at(x,3,2,"smithing_table","bancada de forja");
        for(int x:new int[]{-105,-88,-72}){
            f.at(x,41,-11,"ochre_froglight","baliza do pórtico da oficina");
            f.at(x,41,10,"ochre_froglight","baliza do pórtico da oficina");
        }
        f.at(-92,30,3,"chain","berço ligado à ponte rolante");
        f.at(-88,21,5,"raw_iron_block","peça suspensa sobre a linha");
        f.at(-97,17,5,"air","abertura na cobertura da oficina");
        f.at(-78,2,0,"air","caminho da oficina sem pilares");
        f.at(20,44,101,"ochre_froglight","farol do guindaste");
        f.at(-15,40,90,"polished_basalt","extremidade da lança");
        f.at(-10,25,92,"chain","guincho suspende cápsula do terminal");
        f.at(-9,17,92,"amethyst_block","mineral carregado no terminal");
        f.at(0,2,102,"air","eixo do cais livre sob o guindaste");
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
        f.at(-61,50,-58,"ochre_froglight","coroamento do pórtico arcano");
        f.at(-61,41,-60,"calcite","travessa superior da ampulheta");
        f.at(-61,32,-60,"ochre_froglight","areia na cintura da ampulheta");
        f.at(-64,32,-60,"air","vão vazado separa ampulheta dos arcos");
        f.at(-61,3,-58,"air","entrada do arquivo livre sob o pórtico");
        f.at(-61,20,-61,"amethyst_block","lombada sobre a entrada do arquivo");
        f.at(-61,24,-77,"tinted_glass","eixo de vidro da cobertura");
        f.at(-78,9,-90,"mineflux:flux_library_panel","livros em galeria elevada");
        f.at(-61,15,-92,"calcite","lâmina do calendário");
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
        // A massa, não só um lampião isolado, precisa aparecer acima dos telhados da versão anterior.
        var visible=new java.util.HashSet<String>();
        HubLayout.build((x,y,z,b)->{
            int i=x<=-68&&z>=-17&&z<=14?0:Math.abs(x)<=26&&z>=76&&z<=115?1
                :x<=-41&&x>=-82&&z>=-97&&z<=-56?2:x>=37&&x<=85&&z>=-98&&z<=-55?3:-1;
            if(i>=0&&y>HubLayout.FLOOR+35&&!b.equals("minecraft:air")){
                skyline[i]=Math.max(skyline[i],y-HubLayout.FLOOR);
                if(visible.add(i+":"+x+":"+z))cols[i]++;
            }
            var pos=new P(x,y-HubLayout.FLOOR,z);
            if(checks.containsKey(pos))found.put(pos,b);
        });
        for(var entry:checks.entrySet()){
            var pos=entry.getKey();var item=entry.getValue();
            String actual=found.getOrDefault(pos,"minecraft:air");
            if(!actual.equals(item.state()))throw new AssertionError(item.motivo()+" "+pos+": "+actual+" != "+item.state());
        }
        if(!Arrays.equals(skyline,new int[]{41,44,50,60}))
            throw new AssertionError("Alturas dos marcos: "+Arrays.toString(skyline));
        int[] minimum={100,100,110,650};
        for(int i=0;i<4;i++)if(cols[i]<minimum[i])
            throw new AssertionError("Massa do marco "+i+": "+cols[i]+" colunas visíveis");
        System.out.println("Distritos: "+checks.size()+" verificações, marcos em "+Arrays.toString(skyline)
            +" acima do piso e massa em "+Arrays.toString(cols)+" colunas.");

    }
}

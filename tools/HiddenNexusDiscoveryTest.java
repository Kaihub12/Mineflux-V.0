import br.com.mineflux.core.HiddenNexusDiscovery;
import br.com.mineflux.core.HubLayout;

public final class HiddenNexusDiscoveryTest {
    static void need(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    public static void main(String[] args){
        int[][] sites=HubLayout.secretSites();
        // ID histórico 1 da recompensa de 5.000 FC; o ID 2 é de 7.500 FC.
        need(HiddenNexusDiscovery.find(-19,65,16,false,sites)==-1,"passagem sem agachar não é descoberta deliberada");
        need(HiddenNexusDiscovery.find(-19,65,16,true,sites)==1,"ID do segredo histórico de 5000 FC não foi encontrado");
        int cases=0;
        for(int i=0;i<sites.length;i++){
            int[] s=sites[i];
            for(int dy=-2;dy<=2;dy++)for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)
                for(boolean crouching:new boolean[]{false,true}){
                    int expected=crouching && Math.abs(dy)<=1 && dx*dx+dz*dz<=1 ? i : -1;
                    need(HiddenNexusDiscovery.find(s[0]+dx,s[1]+dy,s[2]+dz,crouching,sites)==expected,
                            "postura, raio, altura ou ID incorreto: "+i+" / "+dx+","+dy+","+dz+" / "+crouching);
                    cases++;
                }
            for(int offset:new int[]{65536,-65536,29_000_000,-29_000_000}){
                need(HiddenNexusDiscovery.find(s[0]+offset,s[1],s[2],true,sites)==-1,"distância X transbordou");
                need(HiddenNexusDiscovery.find(s[0],s[1],s[2]+offset,true,sites)==-1,"distância Z transbordou");
            }
        }
        // Diferenças máximas de int: a subtração também não pode transbordar.
        int[][] extreme={{Integer.MIN_VALUE,0,Integer.MIN_VALUE},
                         {0,Integer.MIN_VALUE,0}};
        need(HiddenNexusDiscovery.find(Integer.MAX_VALUE,0,Integer.MIN_VALUE,true,extreme)==-1,
                "subtração X transbordou");
        need(HiddenNexusDiscovery.find(Integer.MIN_VALUE,0,Integer.MAX_VALUE,true,extreme)==-1,
                "subtração Z transbordou");
        need(HiddenNexusDiscovery.find(0,Integer.MAX_VALUE,0,true,extreme)==-1,
                "subtração Y transbordou");
        need(HiddenNexusDiscovery.find(-19,65,16,true,null)==-1,"lista ausente não ativa recompensa");
        System.out.println("Descoberta secreta: "+cases+" combinações dos quatro IDs reais, raio 1, altura ±1, agachamento e limites numéricos validados.");
    }
}

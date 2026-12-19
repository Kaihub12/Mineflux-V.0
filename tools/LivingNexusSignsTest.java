import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.NexusLore;
import br.com.mineflux.core.NexusStations;
import java.util.*;

/** Testa a grade gerada, os cliques de leitura e a aproximação do jogador sem usar cor ou HUD. */
public final class LivingNexusSignsTest {
    private record P(int x,int y,int z){}
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    public static void main(String[] args){
        // Estes são os endereços históricos, na ordem das seis ações independentes.
        final List<P> old=List.of(new P(-1,64,23),new P(43,64,37),new P(-88,65,10),
                                  new P(-20,64,15),new P(88,64,0),new P(61,64,-63));
        HashSet<P> checks=new HashSet<>(), anchors=new HashSet<>();
        var ids=new HashSet<String>(); int i=0;
        for(var s:NexusLore.SITES){
            check(old.get(i++).equals(new P(s.x(),s.y(),s.z())),"Posição histórica: "+s);
            check(ids.add(s.block()),"Dois distritos com o mesmo símbolo");
            check(anchors.add(new P(s.x(),s.y(),s.z())),"Âncora sobreposta");
            if(s.hasApron()){
                check(anchors.add(new P(s.apronX(),s.y(),s.apronZ())),"Placa repetida");
                check(Math.abs(s.dx())+Math.abs(s.dz())==2,"Placa longe do atendimento");
            }
            P arrival=new P(s.apronX(),s.y()+1,s.apronZ());
            check(Arrays.stream(HubLayout.Role.values()).noneMatch(r -> r.pos.x()==arrival.x && r.pos.y()==arrival.y && r.pos.z()==arrival.z),
                  "NPC encobre o único símbolo legível: "+s);
        }
        check(anchors.size()==9 && ids.size()==6,"Apenas seis temas em nove pisos");
        for(P p:anchors) for(int dy=0;dy<=2;dy++)checks.add(new P(p.x,p.y+dy,p.z));
        Map<P,String> sampled=new HashMap<>();
        final int[] born={0};
        HubLayout.build((x,y,z,state)->{
            if(state.startsWith("mineflux:district_seal_")) born[0]++;
            if(y<64 || y>67)return;
            var p=new P(x,y,z);
            if(checks.contains(p))sampled.put(p,state);
        });
        for(P p:anchors){
            var s=NexusLore.at(p.x,p.y,p.z);
            check(s!=null && ("mineflux:"+s.block()).equals(sampled.get(p)),"Piso trocado: "+p);
            check(s.near(p.x+.5,p.y+2.62,p.z+.5) && !s.near(p.x+20,p.y,p.z),"Alcance de leitura: "+p);
            check(NexusStations.at(p.x,p.y,p.z)==null && HubLayout.cardStandSlot(p.x,p.y,p.z)<0,
                  "Uma placa de história intercepta uma estação ou pedestal: "+p);
            for(int dy=1;dy<=2;dy++){
                check(sampled.getOrDefault(new P(p.x,p.y+dy,p.z),"minecraft:air").equals("minecraft:air"),"Piso sem passagem: "+p);
                check(NexusLore.at(p.x,p.y+dy,p.z)==null,"Clique no ar aceito");
            }
        }
        check(born[0]==9,"Escrita extra de placas fora dos 9 alvos");
        System.out.println("OK: 6 origens, 3 acessos fora dos NPCs, 9 pisos com cabeça livre; nenhuma estação interceptada.");
    }
}

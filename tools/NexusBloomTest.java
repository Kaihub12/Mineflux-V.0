import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.BloomPulse;
import br.com.mineflux.core.NexusDevices;
import br.com.mineflux.core.NexusStations;
import br.com.mineflux.core.NexusSnapshots;
import java.util.*;

/** Compara a grade inteira, inclusive posições em que a migração não escreveu. */
public final class NexusBloomTest {
    private static final int SIDE=257;
    private static final int LENGTH=128*SIDE*SIDE;
    private static final Map<String,Short> ids=new HashMap<>();
    private static int index(int x,int y,int z) {
        if(Math.abs(x)>128 || Math.abs(z)>128 || y<0 || y>=128)
            throw new AssertionError("Célula fora da máscara");
        return (y*SIDE+z+128)*SIDE+x+128;
    }
    private static short id(String block) {
        if(block.equals("minecraft:air")) return 0;
        return ids.computeIfAbsent(block,k->(short)(ids.size()+1));
    }
    private static void check(boolean ok,String msg) {
        if(!ok) throw new AssertionError(msg);
    }
    public static void main(String[] args) {
        int[] expected={0,30,60,240};
        for(int intensity=0;intensity<=3;intensity++) {
            int[] count={0};
            for(int phase=0;phase<120;phase++) {
                int start=count[0];
                BloomPulse.draw(phase,intensity,(x,y,z,gold)->{
                    check(Math.abs(x-.5)>1.5 && Math.abs(x-.5)<6,"Brilho fora da lateral");
                    check(y>=65 && y<66 && z>=12 && z<33,"Brilho fora do caminho");
                    count[0]++;
                });
                check(count[0]-start<=4,"Orçamento de partículas por tick");
            }
            check(count[0]==expected[intensity],"Orçamento por ciclo de chegada");
        }
        short[] target=new short[LENGTH], current=new short[LENGTH];
        HubLayout.build((x,y,z,s)->target[index(x,y,z)]=id(s));
        for(var station:NexusStations.ALL) {
            String device=NexusDevices.at(station.x(),station.y(),station.z());
            check(device!=null && target[index(station.x(),station.y(),station.z())]==id("mineflux:"+device),
                "Representação ausente em "+station);
        }
        for(int pass=29;pass<=41;pass++) {
            final boolean bloom=pass==40, living=pass==41; // mantém os dois gates históricos
            int revision=bloom?35:living?36:pass;
            java.util.function.Consumer<HubLayout.Sink> next=bloom
                    ? sink->NexusSnapshots.baseline(36,sink) : living
                    ? sink->NexusSnapshots.baseline(37,sink) : HubLayout::build;
            if(bloom||living){
                Arrays.fill(target,(short)0);
                next.accept((x,y,z,s)->target[index(x,y,z)]=id(s));
            }
            Arrays.fill(current,(short)0);
            NexusSnapshots.baseline(revision,(x,y,z,s)->current[index(x,y,z)]=id(s));
            int[] summary=new int[3];
            if(bloom) {
                for(int x=-128;x<=128;x++) for(int z=-128;z<=128;z++) {
                    if(current[index(x,64,z)]==0) continue;
                    for(int y=65;y<=68;y++) {
                        int pos=index(x,y,z);
                        check(current[pos]==target[pos] || current[pos]!=0 && target[pos]!=0
                            && NexusDevices.at(x,y,z)!=null,"Passagem de quatro blocos alterada");
                    }
                }
            }
            NexusSnapshots.changes(revision,next,(x,y,z,oldState,newState)->{
                int pos=index(x,y,z);
                check(current[pos]==id(oldState),"Origem inesperada ou posição repetida");
                check(target[pos]==id(newState),"Destino divergente");
                int type=id(oldState)==0?0:id(newState)==0?1:2;
                summary[type]++;
                if(living) check(type!=1,"Living Nexus não deve remover blocos da Garden 2");
                if(revision==37 && type==1) check(x==29&&y==66&&z==-11,"Remoção fora da nova passagem");
                if(bloom) {
                    check(type!=1,"O jardim não deve remover blocos existentes");
                    if(newState.startsWith("mineflux:atelier_")) {
                        check(type==2 && newState.equals("mineflux:"+NexusDevices.at(x,y,z)),
                              "Estação sobre espaço livre ou fora da posição aprovada");
                        current[pos]=id(newState);
                        return;
                    }
                    check(type!=2 || y==64,"Só deve substituir piso");
                    if(type==2) check(Set.of("mineflux:flux_steel_block","mineflux:flux_steel_tiles",
                            "mineflux:flux_dark_panels","minecraft:gray_concrete").contains(oldState),
                            "Material protegido substituído");
                    if(newState.contains("_leaves")) check(newState.contains("persistent=true"),"Folha temporária");
                }
                current[pos]=id(newState);
            });
            check(Arrays.equals(current,target),"Resultado incorreto na revisão "+revision);
            if(revision==36) check(summary[0]>0 && summary[2]>0,"Living Nexus sem alterações verificáveis");
            if(bloom) check(summary[0]>25000 && summary[0]<40000 && summary[2]>1000,"Escala do jardim");
            System.out.printf("Nexus v%d -> v%d: %d adições, %d remoções, %d trocas. Grade equivalente.%n",
                revision,bloom?36:living?37:HubLayout.VERSION,summary[0],summary[1],summary[2]);
        }
    }
}

import br.com.mineflux.core.*;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.SplittableRandom;

/** Compara a picareta de serviço antes/depois de Fratura I isolando a geometria do corte. */
public final class CutPace {
    private static final Path CONFIG=Path.of("src/main/java/br/com/mineflux/mine/MiningConfig.java");
    private static final int JOURNEYS=65_536;

    private static long xpTo(int level) {
        long xp=0;
        for(int i=1;i<level;i++)xp+=ProgressionCatalog.experienceForNextLevel(i);
        return xp;
    }

    private static void report(int pace,String label,int targets,BalanceMatrix.Result[] initial,BalanceMatrix.Result[] cuts){
        long ms=0,xp=0,coins=0,units=0,full=0;
        for(var r:cuts){
            ms+=r.millis(); xp+=r.xp(); coins+=r.payout(); units+=r.units();
            if(r.full())full++;
        }
        // Mesmas sequências de poços em cada cenário, com reposição. A mudança vale na rodada seguinte.
        var random=new SplittableRandom(0x4D494E45464C5558L);
        long threshold=xpTo(2),goal=xpTo(5),timeToFive=0;
        for(int journey=0;journey<JOURNEYS;journey++){
            var series=random.split();
            long progress=0;
            for(int round=0;progress<goal;round++){
                if(round==1000)throw new AssertionError("Sem progresso até o nível 5");
                var result=(progress<threshold?initial:cuts)[series.nextInt(cuts.length)];
                progress+=result.xp();
                timeToFive+=result.millis();
            }
        }
        double min=ms/60_000.0;
        System.out.printf(Locale.ROOT,"%3d %-14s %5d %8.1f %8.1f %8.1f %8.1f %9.2f%n",
                pace,label,targets,units/(double)cuts.length,xp/min,coins/min,100.0*full/cuts.length,
                timeToFive/(60_000.0*JOURNEYS));
    }

    public static void main(String[] args) throws IOException {
        int trials=args.length==0?256:Integer.parseInt(args[0]);
        if(trials<1||trials>4096)throw new IllegalArgumentException("Use 1–4096 poços.");
        var service=new MiningAttributes(null,0,ProgressionData.EMPTY,CardAlbum.EMPTY,null);
        var saved=new ProgressionData(2,0,0,Map.of("destruction_1",1),Map.of());
        var fracture=new MiningAttributes(null,0,saved,CardAlbum.EMPTY,null);
        int current=fracture.areaTargets();
        if(service.areaTargets()!=1||current!=1||fracture.areaTargets(0,null)!=1)
            throw new AssertionError("Fratura I criou área na picareta de serviço");
        System.out.printf("Ferro · %d poços por cenário · %d percursos simulados · sem outras compras%n",trials,JOURNEYS);
        System.out.println("Ritmo de referência/min antes de atributos. Tempos incluem entrada 6 s, saída 8 s e Nexus 24 s.");
        System.out.println("As taxas comparam Fratura I salva na versão atual, o antigo 3×3 e duas hipóteses de geometria.");
        System.out.println("Tempo médio do Nv 1 até o retorno com Nv 5. Cada cenário começa após o retorno com Nv 2.");
        System.out.println("Ref Cenário        Alvos Itens/rod   XP/min   FC/min   Cheia%  Min Nv 5");
        for(int pace:new int[]{30,45,60}){
            var initial=BalanceMatrix.serviceCuts(CONFIG,service,pace,trials,1);
            report(pace,"Atual",current,initial,BalanceMatrix.serviceCuts(CONFIG,fracture,pace,trials,current));
            report(pace,"0.36 (3×3)",9,initial,BalanceMatrix.serviceCuts(CONFIG,service,pace,trials,9));
            for(int targets:new int[]{3,25})
                report(pace,"Hipótese",targets,initial,BalanceMatrix.serviceCuts(CONFIG,service,pace,trials,targets));
        }
    }
}

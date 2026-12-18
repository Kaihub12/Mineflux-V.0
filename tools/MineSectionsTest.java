import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.MineTheme;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Teste sem cliente/NeoForge: perfis de corte, espaço de jogo e saída da geração real. */
public final class MineSectionsTest {
    private static final Set<String> HAZARD = Set.of("lava","magma_block","fire","soul_fire","campfire","soul_campfire",
            "powder_snow","cactus","sweet_berry_bush","pointed_dripstone");
    private record P(int x,int h,int z){
        int radius(){return Math.max(Math.abs(x),Math.abs(z));}
        P step(int dx,int dz){return new P(x+dx,h,z+dz);}
    }
    private static void require(boolean b,String info){ if(!b)throw new AssertionError(info); }

    private static Set<P> validate(MineLayout.Mine mine,Path output)throws IOException{
        Map<P,String> voxels=new HashMap<>();
        int origin=mine.originX(),floor=MineLayout.FLOOR;
        HubLayout.Sink sink=(x,y,z,id)->{
            P p=new P(x-origin,y-floor,z);
            require(p.radius()<=MineLayout.SCENIC_ROOM && y>=floor-MineLayout.DEPTH &&
                    y<=MineLayout.SCENIC_CEIL,"escrita fora da câmara: "+mine+" "+p);
            if(id.equals("minecraft:air")) voxels.remove(p); else voxels.put(p,id);
        };
        MineLayout.buildRoom(mine,sink);
        for(var e:voxels.entrySet()){
            var p=e.getKey();
            require(!MineLayout.isMineable(mine,origin+p.x,floor+p.h,p.z),"cenografia no poço: "+p);
            if(p.h>=0)require(!HAZARD.contains(e.getValue().split(":")[1].split("\\[")[0]),"risco "+e);
        }
        for (int x=-14;x<=14;x++)for(int z=-14;z<=14;z++){
            if(Math.max(Math.abs(x),Math.abs(z))!=14)continue;
            require("mineflux:steel_casing".equals(voxels.get(new P(x,1,z))) &&
                    MineTheme.of(mine).glass.equals(voxels.get(new P(x,2,z))),"guarda removida");
        }
        var walkable=new HashSet<P>();
        for(int x=-13;x<=13;x++)for(int z=-13;z<=13;z++){
            P p=new P(x,0,z);
            if(p.radius()<=8)continue;
            require(voxels.containsKey(p),"faltou piso");
            if(!voxels.containsKey(new P(x,1,z))&&!voxels.containsKey(new P(x,2,z)))walkable.add(p);
        }
        var spawn=mine.spawn();
        require(spawn.y()==floor+1&&spawn.z()==10&&spawn.x()==origin,"ponto de chegada deslocado");
        var q=new ArrayDeque<P>();
        var seen=new HashSet<P>();
        q.add(new P(0,0,10));
        while(!q.isEmpty()){
            P p=q.remove();
            if(!walkable.contains(p)||!seen.add(p))continue;
            q.add(p.step(1,0)); q.add(p.step(-1,0)); q.add(p.step(0,1)); q.add(p.step(0,-1));
        }
        require(seen.size()==435 && seen.equals(walkable),"circulação reduzida: "+mine);
        for(int x=-1;x<=1;x++){
            require(seen.contains(new P(x,0,12))&&MineLayout.onExit(mine,x+origin,floor+1,12),"saída alterada");
        }
        for(int side:new int[]{-1,1}){
            require(seen.contains(new P(0,0,side*9)),"escada inacessível");
            String id="minecraft:ladder[facing="+(side<0?"south":"north")+"]";
            for(int h=-11;h<=0;h++)require(id.equals(voxels.get(new P(0,h,side*8))),"degrau alterado");
        }
        // Linha baixa da janela do observador; o marco está no fundo, não na frente do spawn.
        for(int x=-2;x<=2;x++)for(int z=-7;z<=10;z++)for(int h=3;h<=6;h++)
            require(!voxels.containsKey(new P(x,h,z)),"janela central obstruída: "+mine);
        int[] ores={0};
        MineLayout.fillPit(mine,42,(x,y,z,id)->{
            require(MineLayout.isMineable(mine,x,y,z)&&mine.generates(id),"minério fora do poço");
            ores[0]++;
            sink.set(x,y,z,id);
        });
        require(ores[0]==3444,"volume minerável alterado");
        // Compara ocupação entre minas, reduzida à faixa interna onde a rocha comum nunca escreve.
        var section=new HashSet<P>();
        for(P p:voxels.keySet())if(p.radius()<=14&&p.h>=5&&p.h<=36)section.add(p);
        require(section.size()>=240,"perfil de seção superficial");
        if(output!=null){
            try(var w=Files.newBufferedWriter(output.resolve(mine.name()+".tsv"))){
                for(var e:voxels.entrySet()){
                    var p=e.getKey();w.write(p.x+"\t"+p.h+"\t"+p.z+"\t"+e.getValue()+"\n");
                }
            }
        }
        System.out.printf("%s · %d posições na seção interna · 435 pisos e 3.444 minérios%n",mine,section.size());
        return section;
    }

    public static void main(String[] args)throws IOException{
        Path output=args.length==0?null:Files.createDirectories(Path.of(args[0]));
        var masks=new ArrayList<Set<P>>();
        for(var mine:MineLayout.Mine.values())masks.add(validate(mine,output));
        int minDistance=Integer.MAX_VALUE;
        for(int i=0;i<masks.size();i++)for(int j=i+1;j<masks.size();j++){
            var left=masks.get(i);
            var right=masks.get(j);
            int shared=0;
            for(P p:left)if(right.contains(p))shared++;
            minDistance=Math.min(minDistance,left.size()+right.size()-2*shared);
        }
        require(minDistance>=400,"seções excessivamente semelhantes: "+minDistance);
        System.out.printf("Oito seções distintas; menor diferença de ocupação interna: %d posições.%n",minDistance);
    }
}

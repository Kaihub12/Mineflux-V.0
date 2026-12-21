import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.MineLayout;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HexFormat;

/** Este ciclo de equilíbrio não deve mexer no mapa publicado pela 0.22. */
public final class BalanceGeometryCompat {
    private static String digest(java.util.function.Consumer<HubLayout.Sink> layout) throws Exception {
        var cells=new HashMap<Integer,String>();
        layout.accept((x,y,z,state)->{
            if(x< -128||x>128||z< -128||z>128||y<0||y>127)throw new AssertionError("posição fora da fixture");
            cells.put((y*257+z+128)*257+x+128,state);
        });
        var sha=MessageDigest.getInstance("SHA-256");
        var coords=ByteBuffer.allocate(4);
        for(int key:cells.keySet().stream().mapToInt(Integer::intValue).sorted().toArray()){
            coords.clear();coords.putInt(key);
            sha.update(coords.array());
            sha.update(cells.get(key).getBytes(StandardCharsets.UTF_8));
            sha.update((byte)0);
        }
        return HexFormat.of().formatHex(sha.digest());
    }

    public static void main(String[] args)throws Exception{
        System.out.println("Nexus "+digest(HubLayout::build));
        for(var mine:MineLayout.Mine.values()){
            int origin=mine.originX();
            var h=digest(sink->{
                HubLayout.Sink local=(x,y,z,state)->{
                    if(args.length==0 || z!=-19 || y<69 || y>98 || Math.abs(x-origin)>18)
                        sink.set(x-origin,y,z,state);
                };
                MineLayout.buildRoom(mine,local);
                MineLayout.fillPit(mine,42L,local);
            });
            System.out.println(mine+" "+origin+" "+h);
        }
    }
}

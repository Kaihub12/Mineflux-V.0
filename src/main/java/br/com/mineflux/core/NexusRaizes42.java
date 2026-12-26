package br.com.mineflux.core;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.zip.GZIPInputStream;

/**
 * Isolated virgin-only geometry for mineflux:nexus_v2. No world selection, migration,
 * deletion, entity creation, loot, or progression. The resource is authored by
 * tools/nexus42/model.py and contains canonical final cells, RLE along the Y axis.
 * Every state is parsed and authenticated before the first sink call.
 */
public final class NexusRaizes42 {
    public static final int VERSION=42;
    public static final String DIMENSION="mineflux:nexus_v2";
    public record Cell(int x,int y,int z) {}
    public record Bounds(int minX,int minY,int minZ,int maxX,int maxY,int maxZ) {}
    public record Sign(int x,int y,int z,String translation) {}
    /** Only initialize these signs while staging an authenticated virgin layout. */
    public static List<Sign> labels(){
        return Arrays.stream(MineLayout.Mine.values()).map(m->{
            int[] center=MineLayout.portalCenter(m);int z=MineLayout.portalPlaneZ(m);
            return new Sign(center[0]+5,68,z-Integer.signum(z),"mine.mineflux."+MineTheme.of(m).key);
        }).toList();
    }
    public record Node(int x,int z) {}
    public record Route(String id, int width, List<Node> centerline) {
        public Route {centerline=List.copyOf(centerline);}
    }
    private static Route route(String id,int width,int... xy) {
        var nodes=new ArrayList<Node>();for(int i=0;i<xy.length;i+=2)nodes.add(new Node(xy[i],xy[i+1]));
        return new Route(id,width,nodes);
    }
    /** Navigation manifest, exactly the centerlines compiled from plan.json. */
    public static List<Route> routes(){return List.of(
        route("ida",7,0,34,10,25,23,8,27,-7,42,-8,58,-8,65,-4,88,0),
        route("retorno",7,88,0,65,4,59,8,59,24,53,30,43,35),
        route("mercado",5,0,34,18,38,36,39,41,39),
        route("cartas",5,0,34,-16,25,-21,16,-22,8),
        route("oficina",7,0,34,-35,34,-68,34,-74,14,-74,0),
        route("templo",5,-22,8,-22,-9,-40,-21,-61,-52,-61,-59),
        route("evolucao",5,42,-8,46,-24,51,-40,61,-60,61,-63));
    }
    public record View(String id,double x,double y,double z,float yaw,float pitch) {}
    private static View view(String id,int x,int y,int z,double tx,double ty,double tz){
        double px=x+.5,pz=z+.5,dx=tx-px,dz=tz-pz,dy=ty-(y+1.62);
        return new View(id,px,y,pz,(float)Math.toDegrees(Math.atan2(-dx,dz)),(float)-Math.toDegrees(Math.atan2(dy,Math.hypot(dx,dz))));
    }
    /** Real reachable floor poses; integration still must authorize QA and verify runtime collision. */
    public static List<View> inspectionPoints(){return List.of(
        view("chegada",0,65,34,18,78,4),
        view("fenda",0,65,18,.5,73,.5),
        view("cartas",-22,66,8,-42.5,68.5,8.5),
        view("mercado",43,65,42,28.5,67.5,43.5),
        view("portais",86,65,3,82.5,71.5,-13.5),
        view("arvore",26,65,-6,32.5,79.5,-15.5),
        view("oficina",-74,66,0,-88.5,72.5,2.5),
        view("evolucao",61,65,-63,61.5,69.5,-76.5),
        view("templo",-61,65,-54,-61,68,-87)
    );}
    private record Run(int x,int z,int bottom,int top,String state) {}
    private record Shape(List<Run> runs, Bounds bounds, Set<Long> chunks, int blocks, String digest) {}
    private static final String RESOURCE="/data/mineflux/geometry/nexus_raizes_42.rle.gz";
    private static final String EXPECTED="1e03b9d6914bbade14b7e8d1d7ad46a6403a036af646b93689323dab9935740f";
    private static final Bounds LIMIT=new Bounds(-128,0,-128,128,127,128);
    private static final class Loaded {static final Shape SHAPE=load();}
    public static Bounds bounds(){return Loaded.SHAPE.bounds();}
    /** Minecraft ChunkPos.asLong addressing, X low 32 bits and Z high 32 bits. */
    public static Set<Long> chunks(){return Loaded.SHAPE.chunks();}
    public static String digest(){return Loaded.SHAPE.digest();}
    public static int size(){return Loaded.SHAPE.blocks();}
    public static void build(HubLayout.Sink sink) {
        Objects.requireNonNull(sink);
        // Immutable compressed structure shares a low-memory, repeatable traversal for all callers.
        for(var r:Loaded.SHAPE.runs())for(int y=r.bottom();y<=r.top();y++)sink.set(r.x(),y,r.z(),r.state());
    }
    /** Intended for offline QA; runtime build emits compressed runs without constructing a second voxel map. */
    public static Map<Cell,String> snapshot(){
        var m=new LinkedHashMap<Cell,String>(size()*4/3+1);
        build((x,y,z,b)->m.put(new Cell(x,y,z),b));return Collections.unmodifiableMap(m);
    }
    private static Shape load(){
        try(InputStream raw=Objects.requireNonNull(NexusRaizes42.class.getResourceAsStream(RESOURCE),"Nexus42 resource missing");
            var reader=new BufferedReader(new InputStreamReader(new GZIPInputStream(raw),StandardCharsets.UTF_8))){
            var message=MessageDigest.getInstance("SHA-256");
            var runs=new ArrayList<Run>(90_000);var chunks=new LinkedHashSet<Long>();var states=new HashMap<String,String>();
            int blocks=0,xmin=999,ymin=999,zmin=999,xmax=-999,ymax=-999,zmax=-999;
            String line;Run prev=null;
            while((line=reader.readLine())!=null){
                if(line.length()>180||runs.size()>=160_000)throw new IllegalStateException("Invalid Nexus42 resource size");
                String[] f=line.split(" ",5);if(f.length!=5)throw new IllegalStateException("Invalid Nexus42 row");
                int x=Integer.parseInt(f[0]),z=Integer.parseInt(f[1]),lo=Integer.parseInt(f[2]),hi=Integer.parseInt(f[3]);String b=f[4];
                if(x<LIMIT.minX||x>LIMIT.maxX||z<LIMIT.minZ||z>LIMIT.maxZ||lo<LIMIT.minY||hi>LIMIT.maxY||lo>hi||
                   !b.matches("(?:minecraft|mineflux):[a-z0-9_]+(?:\\[[a-z0-9_=,]+\\])?")||b.equals("minecraft:air"))
                    throw new IllegalStateException("Invalid Nexus42 state/span "+line);
                if(prev!=null&&(x<prev.x||x==prev.x&&(z<prev.z||z==prev.z&&lo<=prev.top)))
                    throw new IllegalStateException("Nexus42 overlapping or unordered span "+line);
                if(b.startsWith("mineflux:")&&!b.startsWith("mineflux:atelier_")&&!b.startsWith("mineflux:district_seal_"))
                    throw new IllegalStateException("Nexus42 undeclared custom geometry");
                b=states.computeIfAbsent(b,k->k);
                prev=new Run(x,z,lo,hi,b);runs.add(prev);
                xmin=Math.min(xmin,x);xmax=Math.max(xmax,x);ymin=Math.min(ymin,lo);ymax=Math.max(ymax,hi);zmin=Math.min(zmin,z);zmax=Math.max(zmax,z);
                chunks.add(((long)(x>>4)&0xffffffffL)|((long)(z>>4)<<32));
                blocks+=hi-lo+1;if(blocks>360_000)throw new IllegalStateException("Nexus42 block budget exceeded");
                for(int y=lo;y<=hi;y++)message.update((x+" "+y+" "+z+" "+b+"\n").getBytes(StandardCharsets.UTF_8));
            }
            String check=HexFormat.of().formatHex(message.digest());
            if(!check.equals(EXPECTED))throw new IllegalStateException("Nexus42 digest mismatch "+check);
            return new Shape(List.copyOf(runs),new Bounds(xmin,ymin,zmin,xmax,ymax,zmax),Collections.unmodifiableSet(chunks),blocks,check);
        }catch(IOException|NoSuchAlgorithmException|NumberFormatException e){throw new IllegalStateException("Nexus42 malformed geometry",e);}
    }
    private NexusRaizes42(){}
}

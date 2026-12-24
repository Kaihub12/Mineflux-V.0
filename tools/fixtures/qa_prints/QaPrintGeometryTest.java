import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.NexusGallery41;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.HiddenNexusDiscovery;
import br.com.mineflux.core.qa.QaViews;
import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;

/** Independent geometric gate using actual v40/v41 and mine room generators.
 * No Minecraft renderer, collision shapes, entities, actual generated chunks,
 * shader or camera-FOV assertion. Intended subject targets come from artist TSV;
 * block clearance and view vector are measured independently. */
public final class QaPrintGeometryTest {
    private record Block(int x,int y,int z){}
    private record Target(double x,double y,double z,String floor){}
    private static int checks,rays;
    static void check(boolean b,String name){if(!b)throw new AssertionError(name);checks++;}
    static Block cell(double x,double y,double z){return new Block((int)Math.floor(x),(int)Math.floor(y),(int)Math.floor(z));}
    static Map<Block,String> model(Consumer<HubLayout.Sink> render){
        var m=new HashMap<Block,String>();
        render.accept((x,y,z,s)->{var p=new Block(x,y,z);if(s.equals("minecraft:air")||s.equals("air"))m.remove(p);else m.put(p,s);});
        return m;
    }
    static String safeFloor(Map<Block,String> m,Block b){
        String s=m.get(new Block(b.x,b.y-1,b.z));
        return s==null||s.contains("lava")||s.contains("water")||s.contains("cactus")||s.contains("magma_block")||s.contains("campfire")||s.contains("powder_snow")||s.contains("fire")?null:s;
    }
    static void sight(QaViews.View v,Target target,Map<Block,String> m,int ox){
        double x=v.x()+ox,y=v.y(),z=v.z();
        Block c=cell(x,y,z);
        check(!m.containsKey(c)&&!m.containsKey(new Block(c.x,c.y+1,c.z)),v.id()+" blocked feet/head");
        check(Objects.equals(safeFloor(m,c),target.floor)&&safeFloor(m,c)!=null,v.id()+" wrong/unsafe floor");
        double dx=target.x+ox-x,dy=target.y-(y+1.62),dz=target.z-z;
        double distance=Math.sqrt(dx*dx+dy*dy+dz*dz);
        double yaw=Math.toRadians(v.yaw()),pitch=Math.toRadians(v.pitch());
        double vx=-Math.sin(yaw)*Math.cos(pitch),vy=-Math.sin(pitch),vz=Math.cos(yaw)*Math.cos(pitch);
        check((vx*dx+vy*dy+vz*dz)/distance>0.999999,v.id()+" angle doesn't point to named subject");
        Set<Block> crossed=new HashSet<>();
        for(double t=.02;t<distance-2;t+=.05)crossed.add(cell(x+vx*t,y+1.62+vy*t,z+vz*t));
        for(var b:crossed)check(!m.containsKey(b),v.id()+" early obstruction "+b+" "+m.get(b));
        rays++;
    }
    public static void main(String[] args)throws Exception {
        var all=QaViews.all();var ids=new HashSet<String>();var byRows=new HashMap<String,Target>();
        for(var t:Files.readAllLines(Path.of(args[0])).stream().skip(1).toList()){
            var a=t.split("\t");
            check(a.length==10,"malformed geometry record");
            var hit=new Target(Double.parseDouble(a[6]),Double.parseDouble(a[7]),Double.parseDouble(a[8]),a[5]);
            check(byRows.put(a[0]+"/"+a[1],hit)==null,"duplicate proof "+a[0]);
        }
        for(var v:all){
            check(v.id().matches("[a-z][a-z0-9_]{0,39}")&&ids.add(v.id()),"invalid/duplicate id");
            check(QaViews.find(v.id()).orElseThrow()==v,"lookup not exact");
            check(Double.isFinite(v.x())&&Double.isFinite(v.y())&&Double.isFinite(v.z())&&Float.isFinite(v.yaw())&&Float.isFinite(v.pitch())
                    &&Math.abs(v.pitch())<=90&&Math.abs(v.yaw())<=180,"nonfinite or out-of-range pose");
            check(!v.manual() == (v.zone()==QaViews.Zone.HUB || v.zone()==QaViews.Zone.SANCTUARY),"unsafe automatic zone");
            if(v.zone()==QaViews.Zone.HUB){
                var b=cell(v.x(),v.y(),v.z());
                check(MineLayout.hubPortal(b.x(),b.y(),b.z())==null,"automatic portal trigger "+v.id());
                check(HiddenNexusDiscovery.find(b.x(),b.y(),b.z(),true,HubLayout.secretSites())<0,"automatic discovery trigger "+v.id());
            }
        }
        check(QaViews.find(null).isEmpty()&&QaViews.find("0,65,0").isEmpty()&&QaViews.find("../").isEmpty()
                &&QaViews.find("NEXUS_ARRIVAL").isEmpty(),"strict server identifiers");
        for(boolean newer:new boolean[]{false,true}){
            var name=newer?"v41":"v40";
            var m=model(newer?NexusGallery41::build:HubLayout::build);
            for(var v:all)if(v.zone()==QaViews.Zone.HUB)sight(v,Objects.requireNonNull(byRows.get(v.id()+"/"+name)),m,0);
        }
        for(var mine:MineLayout.Mine.values()){
            int n=mine.ordinal()+1;var m=model(s->MineLayout.buildRoom(mine,s));
            var pts=all.stream().filter(v->v.zone()==QaViews.Zone.MINE&&v.mine()==n).toList();
            check(pts.size()==2&&pts.get(0).stage()!=pts.get(1).stage(),"two separate manual frames for "+mine);
            for(var v:pts)sight(v,Objects.requireNonNull(byRows.get(v.id()+"/mine-local")),m,mine.originX());
        }
        System.out.printf("QA_PRINT_GEOMETRY_OK %d views, %d geometric rays, %d assertions; pure Java maps, not client\n",all.size(),rays,checks);
    }
}

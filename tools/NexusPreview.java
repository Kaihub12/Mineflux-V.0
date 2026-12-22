import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.LivingCore;
import java.nio.ByteBuffer;
import br.com.mineflux.core.MineLayout;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.io.*;
import java.util.*;
import java.util.zip.GZIPOutputStream;

/** Exporta a geometria final do MESMO gerador usado pelo servidor, sem inicializar o Minecraft. */
public final class NexusPreview {
    record Pos(int x,int y,int z) implements Comparable<Pos> {
        public int compareTo(Pos o) {
            int c=Integer.compare(y,o.y);if(c==0)c=Integer.compare(z,o.z);if(c==0)c=Integer.compare(x,o.x);return c;
        }
    }
    static TreeMap<Pos,String> generate() {
        var world=new TreeMap<Pos,String>();
        HubLayout.build((x,y,z,state)->{
            var p=new Pos(x,y,z);
            if(state.equals("minecraft:air"))world.remove(p);else world.put(p,state);
        });
        return world;
    }
    static String json(String s) {return "\""+s.replace("\\","\\\\").replace("\"","\\\"").replace("\n","\\n")+"\"";}
    static void require(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
    static String marker(String label,int x,int y,int z) {
        return "["+json(label)+","+x+","+y+","+z+"]";
    }
    public static void main(String[] args)throws Exception{
        Path template=Path.of(args.length>0?args[0]:"tools/nexus-preview.html");
        Path output=Path.of(args.length>1?args[1]:"build/nexus-preview/index.html");
        var world=generate();
        require(!world.isEmpty(),"gerador vazio");
        require(world.equals(generate()),"geração não determinística");
        require(world.keySet().stream().allMatch(p->Math.abs(p.x)<=HubLayout.HALF&&Math.abs(p.z)<=HubLayout.HALF&&p.y>=-64&&p.y<320),"bloco fora dos limites");
        var palette=new ArrayList<>(new TreeSet<>(world.values()));
        require(palette.size()<65536,"paleta excede formato");
        Map<String,Integer> ids=new HashMap<>();for(int i=0;i<palette.size();i++)ids.put(palette.get(i),i);
        int minY=world.firstKey().y,maxY=world.lastKey().y;
        var bytes=new ByteArrayOutputStream();
        try(var data=new DataOutputStream(bytes)){
            for(var e:world.entrySet()){
                var p=e.getKey();data.writeShort(p.x);data.writeShort(p.y);data.writeShort(p.z);data.writeShort(ids.get(e.getValue()));
            }
        }
        require(bytes.size()==world.size()*8,"registro de voxel inválido");
        var points=new ArrayList<String>();
        var spawn=HubLayout.SPAWN;points.add(marker("Spawn",spawn.x(),spawn.y(),spawn.z()));
        require(world.containsKey(new Pos(spawn.x(),spawn.y()-1,spawn.z())),"spawn sem piso");
        for(var role:HubLayout.Role.values()){
            var p=role.pos;require(world.containsKey(new Pos(p.x(),p.y()-1,p.z())),"NPC sem piso: "+role);
            points.add(marker(role.name(),p.x(),p.y(),p.z()));
        }
        for(var mine:MineLayout.Mine.values()){
            int[] p=MineLayout.portalCenter(mine);
            points.add(marker("Portal "+mine.name(),p[0],HubLayout.FLOOR+1,p[1]));
        }
        for(var station:br.com.mineflux.core.NexusStations.ALL){
            String title=switch(station.kind()){
                case ARCANA -> br.com.mineflux.core.FluxCard.values()[station.index()].title;
                case GEAR -> "Ferramenta "+br.com.mineflux.core.Gear.values()[station.index()].id;
                case PORTAL -> "Informações "+MineLayout.Mine.byId(station.index()).name();
                default -> station.id();
            };
            points.add(marker(title,station.x(),station.y(),station.z()));
        }
        var frames=new ArrayList<String>();
        for(int t=0;t<LivingCore.PERIOD;t++){
            var frame=ByteBuffer.allocate(2048*9);
            LivingCore.draw(t,(x,y,z,c)->frame.putShort((short)Math.round(x*256))
                    .putShort((short)Math.round(y*256)).putShort((short)Math.round(z*256))
                    .put((byte)(c>>16)).put((byte)(c>>8)).put((byte)c));
            frames.add(json(Base64.getEncoder().encodeToString(Arrays.copyOf(frame.array(),frame.position()))));
        }
        String data="{\"version\":"+HubLayout.VERSION+",\"floor\":"+HubLayout.FLOOR+",\"half\":"+HubLayout.HALF+
            ",\"coreFrames\":["+String.join(",",frames)+"]"+
            ",\"reactorHeight\":"+HubLayout.REACTOR_HEIGHT+
            ",\"minY\":"+minY+",\"maxY\":"+maxY+",\"count\":"+world.size()+
            ",\"commit\":"+json(System.getenv().getOrDefault("GITHUB_SHA","local"))+
            ",\"palette\":["+String.join(",",palette.stream().map(NexusPreview::json).toList())+
            "],\"markers\":["+String.join(",",points)+"],\"voxels\":"+json(Base64.getEncoder().encodeToString(bytes.toByteArray()))+"}";
        var portals=new ArrayList<String>();
        for(var mine:MineLayout.Mine.values()){
            int[] c=MineLayout.portalCenter(mine);
            String name=mine.name().toLowerCase(Locale.ROOT);
            Path texture=Path.of("src/main/resources/assets/mineflux/textures/item/portals_reborn",name+".png");
            byte[] image=Files.readAllBytes(texture);
            var decoded=javax.imageio.ImageIO.read(new ByteArrayInputStream(image));
            require(decoded!=null&&decoded.getWidth()==256&&decoded.getHeight()==2048,"folha inválida "+name);
            require(Files.isRegularFile(Path.of(texture.toString()+".mcmeta")),"metadados ausentes "+name);
            portals.add("{\"id\":"+json(name)+",\"x\":"+(c[0]+.5)+",\"y\":"+(HubLayout.FLOOR+7.1)+",\"z\":"+(MineLayout.portalPlaneZ(mine)+.5)+",\"side\":"+(mine.ordinal()<4?1:-1)+",\"image\":"+json("data:image/png;base64,"+Base64.getEncoder().encodeToString(image))+"}");
        }
        data=data.substring(0,data.length()-1)+",\"portals\":["+String.join(",",portals)+"]}";
        var tracks=new ArrayList<String>();
        for(var t:br.com.mineflux.core.NexusMotion.TRACKS){
            tracks.add("["+json(t.name())+","+t.x()+","+t.y()+","+t.z()+","+t.radius()+","+t.plane()+","+t.count()+","+t.speed()+","+t.phase()+","+t.size()+","+json(t.material())+","+t.bob()+"]");
        }
        data=data.substring(0,data.length()-1)+",\"tracks\":["+String.join(",",tracks)+"]}";
        var exhibits=new ArrayList<String>();
        for(var e:br.com.mineflux.core.ArcanaPavilion.EXHIBITS){
            var card=e.card();
            byte[] image=Files.readAllBytes(Path.of("src/main/resources/assets/mineflux/textures/gui/cards",card.id()+".png"));
            require(javax.imageio.ImageIO.read(new ByteArrayInputStream(image))!=null,"arte inválida "+card.id());
            exhibits.add("{\"name\":"+json(card.numeral+" · "+card.title)+",\"rarity\":"+json(br.com.mineflux.core.FluxCard.RARITIES[card.rarity])+",\"ability\":"+json(card.ability)+",\"x\":"+e.x()+",\"y\":"+e.y()+",\"z\":"+e.z()+",\"image\":"+json("data:image/png;base64,"+Base64.getEncoder().encodeToString(image))+"}");
        }
        data=data.substring(0,data.length()-1)+",\"exhibits\":["+String.join(",",exhibits)+"]}";
        var portalModels=new ArrayList<String>();
        for(var mine:MineLayout.Mine.values()){
            String id=mine.name().toLowerCase(Locale.ROOT);
            portalModels.add(Files.readString(Path.of("src/main/resources/assets/mineflux/models/item/portals_reborn",id+".json"),StandardCharsets.UTF_8));
        }
        var rotors=new ArrayList<String>();
        for(var r:br.com.mineflux.core.NexusRotors.ALL){
            String model=Files.readString(Path.of("src/main/resources/assets/mineflux/models/item/nexus_rotors",r.id()+".json"),StandardCharsets.UTF_8);
            rotors.add("{\"id\":"+json(r.id())+",\"x\":"+r.x()+",\"y\":"+r.y()+",\"z\":"+r.z()+",\"size\":"+r.size()+",\"yaw\":"+r.yaw()+",\"speed\":"+r.speed()+",\"model\":"+model+"}");
        }
        data=data.substring(0,data.length()-1)+",\"portalModels\":["+String.join(",",portalModels)+"],\"rotors\":["+String.join(",",rotors)+"]}";
        // Average RGB of real custom textures, not invented gray stand-ins.
        var materialColors=new ArrayList<String>();
        for(String state:palette){
            if(!state.startsWith("mineflux:"))continue;
            String name=state.substring(9).split("\\[",2)[0];
            Path texture=Path.of("src/main/resources/assets/mineflux/textures/block",name+".png");
            if(!Files.isRegularFile(texture))continue;
            var image=javax.imageio.ImageIO.read(texture.toFile());
            if(image==null)continue;
            long r=0,g=0,b=0,w=0;
            for(int y=0;y<image.getHeight();y++)for(int x=0;x<image.getWidth();x++){
                int pixel=image.getRGB(x,y),alpha=pixel>>>24;
                r+=((pixel>>>16)&255)*alpha;g+=((pixel>>>8)&255)*alpha;b+=(pixel&255)*alpha;w+=alpha;
            }
            if(w>0)materialColors.add(json(name)+":"+json(String.format(Locale.ROOT,"#%02x%02x%02x",r/w,g/w,b/w)));
        }
        data=data.substring(0,data.length()-1)+",\"materialColors\":{"+String.join(",",materialColors)+"}}";
        String sky=Files.readString(Path.of("src/main/resources/data/mineflux/dimension_type/hub.json"));
        var clock=java.util.regex.Pattern.compile("\"fixed_time\"\\s*:\\s*(\\d+)").matcher(sky);
        boolean daylight=clock.find() && Integer.parseInt(clock.group(1))<12000;
        data=data.substring(0,data.length()-1)+",\"daylight\":"+daylight+"}";
        String html=Files.readString(template,StandardCharsets.UTF_8);
        require(html.indexOf("/*__NEXUS_DATA__*/null")>=0,"template inválido");
        Files.createDirectories(output.toAbsolutePath().getParent());
        Files.writeString(output,html.replace("/*__NEXUS_DATA__*/null",data),StandardCharsets.UTF_8);
        System.out.printf(Locale.ROOT,"Nexus v%d: %d blocos finais, %d estados, altura %d..%d, %d marcadores. %s%n",
            HubLayout.VERSION,world.size(),palette.size(),minY,maxY,points.size(),output);
    }
}

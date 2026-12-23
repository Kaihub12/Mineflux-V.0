package br.com.mineflux.core;

import java.util.*;

/** Nexus Reborn. O teto do HUB inclui os demais setores e os layouts antigos. */
public final class HubLayout {
    public static final int VERSION=39, FLOOR=64, HALF=128, CEIL=FLOOR+42, REACTOR_HEIGHT=36;
    @FunctionalInterface public interface Sink {void set(int x,int y,int z,String blockState);}
    public record Point(int x,int y,int z,float yaw){}
    public record GearDisplay(Gear gear,int x,int y,int z){}
    public static final Point SPAWN=new Point(0,FLOOR+1,NexusPlan.SPAWN_Z,180f);
    public enum Role {
        GUIDE(new Point(3,FLOOR+1,NexusPlan.SPAWN_Z,180f)),
        MERCHANT(new Point(NexusPlan.MARKET_X,FLOOR+1,37,180f)),
        ENGINEER(new Point(-82,FLOOR+2,-2,-90f)),
        CURATOR(ArcanaPavilion.CURATOR),
        OPERATOR(new Point(88,FLOOR+1,0,90f)),
        PROGRESSION(new Point(65,FLOOR+1,-61,0f));
        public final Point pos; Role(Point p){pos=p;}
        public static Role byId(int id){return id>=0&&id<values().length?values()[id]:GUIDE;}
    }
    public enum Sector {
        PLAZA(SPAWN), MARKET(new Point(NexusPlan.MARKET_X,FLOOR+1,35,0f)), WORKSHOP(new Point(-74,FLOOR+2,0,90f)),
        ARCHIVE(ArcanaPavilion.ENTRY), PORTALS(new Point(86,FLOOR+1,0,-90f)), EVOLUTION(new Point(61,FLOOR+1,-63,0f));
        public final Point pos; Sector(Point p){pos=p;}
        public static Sector at(double x,double z){
            int[][] centers={{0,0},{NexusPlan.MARKET_X,NexusPlan.MARKET_Z},{-88,0},
                    {NexusPlan.ARCHIVE_X,NexusPlan.ARCHIVE_Z},{88,0},{61,-77}};
            double best=Double.POSITIVE_INFINITY;int index=0;
            for(int i=0;i<centers.length;i++){double d=Math.hypot(x-centers[i][0],z-centers[i][1]);if(d<best){best=d;index=i;}}
            return values()[index];
        }
    }
    public static List<GearDisplay> gearDisplays(){
        return List.of(new GearDisplay(Gear.INDUSTRIAL,-104,FLOOR+2,-10),new GearDisplay(Gear.CRYSTAL,-104,FLOOR+2,-7),
                new GearDisplay(Gear.VOLCANIC,-104,FLOOR+2,-2),new GearDisplay(Gear.PLASMA,-104,FLOOR+2,2),
                new GearDisplay(Gear.ABYSSAL,-104,FLOOR+2,7),new GearDisplay(Gear.QUANTUM,-104,FLOOR+2,10));
    }
    /** Índices e recompensas antigos permanecem; apenas as localizações mudam. */
    public static int[][] secretSites(){return new int[][]{{-101,66,11},{-19,65,16},{60,65,62},{88,65,20}};}
    public static int cardStandSlot(int x,int y,int z){return ArcanaPavilion.drawSlot(x,y,z);}
    /** Mesma geometria para o jogo e o exportador offline; estados vanilla normalizados. */
    public static void build(Sink s){
        compose(s,true);
    }

    private static void compose(Sink s, boolean materials) {
        var garden = new NexusBloom();
        buildGeometry((x,y,z,b)->{
            String material=NexusMaterials.at(x,y,z,b);
            garden.observe(x,y,z,material);
            s.set(x,y,z,materials?garden.paving(x,y,z,material):b);
        });
        garden.build(s);
        if(materials) NexusDevices.build(s);
        LivingNexusCanopy.build(s);
        LivingNexusCanopy.buildCourt(s);
        FluxHeritage.build(s);
    }
    // Os geradores puros misturam nomes vanilla curtos e IDs próprios completos.
    // O prefixo deve ser aplicado uma única vez, inclusive antes da paleta.
    private static String blockState(String state){
        int property=state.indexOf('[');
        int separator=state.indexOf(':');
        return separator>=0 && (property<0 || separator<property) ? state : "minecraft:"+state;
    }
    private static void buildGeometry(Sink s){
        NexusCandidate.build((x,y,z,b)->s.set(x,y,z,blockState(b)));
        NexusArchitecture.build((x,y,z,b)->s.set(x,y,z,blockState(b)));
        NexusFinishing.build((x,y,z,b)->s.set(x,y,z,blockState(b)));
        NexusOreRoute.build(s);
        RamalInterrompido.hub(s);
        String[] markers={"minecraft:gilded_blackstone","minecraft:amethyst_block","minecraft:gold_block","minecraft:sea_lantern"};
        var sites=secretSites();for(int i=0;i<sites.length;i++){var p=sites[i];s.set(p[0],p[1]-1,p[2],markers[i]);}
        NexusLore.build(s);
        LivingArchitecture.build(s);
    }
    /** Limpeza restrita ao volume gerado pelo layout anterior; não mexe nas outras dimensões. */
    public static void clearLegacy(Sink s){
        for(int x=-72;x<=72;x++)for(int z=-72;z<=72;z++)if(x*x+z*z<=72*72)
            for(int y=FLOOR-2;y<=FLOOR+32;y++)s.set(x,y,z,"minecraft:air");
    }
    /** V11: remove only the three provisional buildings, then rebuild from current layout. */
    public static void clearProvisionalDistricts(Sink s){
        NexusCandidate.Sink erase=(x,y,z,b)->s.set(x,y,z,"minecraft:air");
        NexusCandidate.market(erase,0,93);NexusCandidate.workshop(erase,-88,0);NexusCandidate.portals(erase,88,0);
    }
    public static void clearProvisionalEvolution(Sink s){
        NexusCandidate.tree((x,y,z,b)->s.set(x,y,z,"minecraft:air"),61,-77);
    }
    public static int validate(){
        Map<NexusCandidate.P,String> world=new HashMap<>();
        compose((x,y,z,b)->{var p=new NexusCandidate.P(x,y,z);if(b.equals("minecraft:air"))world.remove(p);else world.put(p,b.startsWith("minecraft:")?b.substring("minecraft:".length()):b);},false);
        if(world.keySet().stream().anyMatch(p->Math.abs(p.x())>HALF||Math.abs(p.z())>HALF||p.y()<0||p.y()>=256))throw new IllegalStateException("Bloco fora do Nexus");
        int count=NexusConnections.validate(world);NexusFoundations.validate(world);
        DimensionalGallery.validate(world);NexusArrival.validate(world);
        FluxReactor.validate(world);ArcanaPavilion.validate(world);NexusAtmosphere.validate(world);NexusMotion.validate();NexusRotors.validate();NexusSkyline.validate(world);
        for(var display:gearDisplays()){
            if(!world.containsKey(new NexusCandidate.P(display.x()-1,display.y(),display.z()))||
                !world.containsKey(new NexusCandidate.P(display.x(),display.y()-1,display.z()))||
                world.containsKey(new NexusCandidate.P(display.x(),display.y(),display.z())))throw new IllegalStateException("Suporte de vitrine inválido "+display.gear());
        }
        for(var mine:MineLayout.Mine.values()){
            int[] c=MineLayout.portalCenter(mine);
            if(world.containsKey(new NexusCandidate.P(c[0],FLOOR+4,MineLayout.portalPlaneZ(mine))))throw new IllegalStateException("Abertura de portal bloqueada "+mine);
            if(!world.containsKey(new NexusCandidate.P(c[0]-5,FLOOR+5,MineLayout.portalPlaneZ(mine))))throw new IllegalStateException("Moldura de portal ausente "+mine);
        }
        return count;
    }
    private HubLayout(){}
}

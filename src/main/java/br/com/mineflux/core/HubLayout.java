package br.com.mineflux.core;

import java.util.*;

/** Nexus Reborn. O teto do HUB inclui os demais setores e os layouts antigos. */
public final class HubLayout {
    public static final int VERSION=34, FLOOR=64, HALF=128, CEIL=FLOOR+42, REACTOR_HEIGHT=36;
    public static final int CARD_WALL_X=-55, CARD_WALL_Y=FLOOR+2, CARD_WALL_Z=-79;
    @FunctionalInterface public interface Sink {void set(int x,int y,int z,String blockState);}
    public record Point(int x,int y,int z,float yaw){}
    public record GearDisplay(Gear gear,int x,int y,int z){}
    public static final Point SPAWN=new Point(0,FLOOR+1,23,180f);
    public enum Role {
        GUIDE(new Point(3,FLOOR+1,23,180f)),
        MERCHANT(new Point(0,FLOOR+1,82,180f)),
        ENGINEER(new Point(-82,FLOOR+2,-2,-90f)),
        CURATOR(new Point(-54,FLOOR+2,-82,0f)),
        OPERATOR(new Point(88,FLOOR+1,0,90f)),
        PROGRESSION(new Point(61,FLOOR+1,-63,0f));
        public final Point pos; Role(Point p){pos=p;}
        public static Role byId(int id){return id>=0&&id<values().length?values()[id]:GUIDE;}
    }
    public enum Sector {
        PLAZA(SPAWN), MARKET(new Point(0,FLOOR+1,80,0f)), WORKSHOP(new Point(-74,FLOOR+2,0,90f)),
        ARCHIVE(new Point(-54,FLOOR+2,-83,0f)), PORTALS(new Point(86,FLOOR+1,0,-90f)), EVOLUTION(new Point(61,FLOOR+1,-63,0f));
        public final Point pos; Sector(Point p){pos=p;}
        public static Sector at(double x,double z){
            int[][] centers={{0,0},{0,93},{-88,0},{-61,-77},{88,0},{61,-77}};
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
    public static int[][] secretSites(){return new int[][]{{-101,66,11},{-69,65,-58},{17,65,107},{88,65,20}};}
    public static int cardWallSlot(int x,int y,int z){
        int dx=x-CARD_WALL_X;
        return z==CARD_WALL_Z&&y>=CARD_WALL_Y&&y<=CARD_WALL_Y+2&&Math.abs(dx)<=2?Integer.signum(dx)+1:-1;
    }
    /** Mesma geometria para o jogo e o exportador offline; estados vanilla normalizados. */
    public static void build(Sink s){
        buildGeometry((x,y,z,b)->s.set(x,y,z,NexusMaterials.at(x,y,z,b)));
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
        for(int dx=-2;dx<=2;dx++)for(int dy=0;dy<=2;dy++)
            s.set(CARD_WALL_X+dx,CARD_WALL_Y+dy,CARD_WALL_Z,dy==0?"minecraft:crying_obsidian":"minecraft:purpur_block");
        for(int dx=-2;dx<=2;dx++)s.set(CARD_WALL_X+dx,CARD_WALL_Y-1,CARD_WALL_Z-1,"minecraft:sea_lantern");
        String[] markers={"minecraft:gilded_blackstone","minecraft:amethyst_block","minecraft:gold_block","minecraft:sea_lantern"};
        var sites=secretSites();for(int i=0;i<sites.length;i++){var p=sites[i];s.set(p[0],p[1]-1,p[2],markers[i]);}
        NexusLore.build(s);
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
        buildGeometry((x,y,z,b)->{var p=new NexusCandidate.P(x,y,z);if(b.equals("minecraft:air"))world.remove(p);else world.put(p,b.startsWith("minecraft:")?b.substring("minecraft:".length()):b);});
        if(world.keySet().stream().anyMatch(p->Math.abs(p.x())>HALF||Math.abs(p.z())>HALF||p.y()<0||p.y()>=256))throw new IllegalStateException("Bloco fora do Nexus");
        int count=NexusConnections.validate(world);NexusFoundations.validate(world);
        DimensionalGallery.validate(world);NexusArrival.validate(world);
        FluxReactor.validate(world);ArcanaSanctuary.validate(world);NexusAtmosphere.validate(world);NexusMotion.validate();NexusRotors.validate();NexusSkyline.validate(world);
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

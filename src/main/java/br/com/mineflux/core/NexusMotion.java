package br.com.mineflux.core;
import java.util.*;
/** Trajetórias puras compartilhadas com a prévia; os elementos são decorativos, sem colisão. */
public final class NexusMotion {
    public record Track(String name,double x,double y,double z,double radius,int plane,int count,double speed,double phase,double size,String material,double bob){}
    public record Pose(double x,double y,double z){}
    /** Uma única semente: distinta dos cristais antigos do altar de evolução distante. */
    public static final Track AMBER_SEED = new Track("living_amber_seed",LivingNexusCanopy.ORBIT_X,
        LivingNexusCanopy.ORBIT_Y,LivingNexusCanopy.ORBIT_Z,LivingNexusCanopy.ORBIT_RADIUS,
        0,1,2*Math.PI/360,.7,.62,"ochre_froglight",.38);
    public static final List<Track> TRACKS=List.of(
        AMBER_SEED,
        new Track("forge_piston",-83.5,75,5.5,0,0,1,.07,0,1.1,"iron_block",1.2),
        new Track("tree_crystals",61.5,87.5,-76.5,14,0,7,.018,.7,.8,"amethyst_block",1.7),
        new Track("tree_light",61.5,94,-76.5,9,0,6,-.025,1,.6,"sea_lantern",.9)
    );
    public static boolean visible(Track t, double d2, boolean active, boolean fineEffects) {
        // O primeiro enquadramento do spawn vê a copa a ~61 blocos. Sem manter
        // a semente fora da distância de desenho nem reter display no perfil mínimo.
        if(t==AMBER_SEED) return fineEffects && d2 <= (active ? 72*72 : 64*64);
        return NexusMaintenance.visibleTrack(d2,active);
    }
    public static Pose pose(Track t,int index,double tick){
        double a=t.phase+t.speed*tick+index*Math.PI*2/t.count,u=t.radius*Math.cos(a),v=t.radius*Math.sin(a),b=t.bob*Math.sin(a*2);
        return switch(t.plane){
            case 0 -> new Pose(t.x+u,t.y+b,t.z+v);
            case 1 -> new Pose(t.x+u,t.y+v+b,t.z);
            default -> new Pose(t.x,t.y+u+b,t.z+v);
        };
    }
    public static void validate(){
        int count=TRACKS.stream().mapToInt(Track::count).sum();
        if(count>100)throw new IllegalStateException("Orçamento de animações");
        for(var t:TRACKS)
            if(Math.hypot(t.x, t.z) - t.radius - t.size/2 <= FluxReactor.PLAZA_RADIUS)
                throw new IllegalStateException("Trajetória sobre a praça: "+t.name);
        for(var t:TRACKS)for(int i=0;i<t.count;i++)for(int tick=0;tick<400;tick+=11){
            var p=pose(t,i,tick);
            if(!Double.isFinite(p.x)||!Double.isFinite(p.y)||!Double.isFinite(p.z)||Math.abs(p.x)>128||Math.abs(p.z)>128||p.y<72||p.y>110)throw new IllegalStateException("Trajetória inválida "+t.name);
        }
    }
    private NexusMotion(){}
}

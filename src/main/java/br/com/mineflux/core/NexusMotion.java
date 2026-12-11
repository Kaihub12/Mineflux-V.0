package br.com.mineflux.core;
import java.util.*;
/** Trajetórias puras compartilhadas com a prévia; os elementos são decorativos, sem colisão. */
public final class NexusMotion {
    public record Track(String name,double x,double y,double z,double radius,int plane,int count,double speed,double phase,double size,String material,double bob){}
    public record Pose(double x,double y,double z){}
    public static final List<Track> TRACKS=List.of(
        new Track("reactor_inner",.5,85.5,.5,13,0,24,.035,0,.72,"sea_lantern",.35),
        new Track("reactor_outer",.5,86.5,.5,16,0,28,-.022,.3,.65,"amethyst_block",.8),
        new Track("forge_gear", -87.5,81.5,-15.8,5.8,1,16,.045,0,.85,"cut_copper",0),
        new Track("forge_small", -77.5,79.5,-15.8,2.8,1,10,-.085,0,.65,"waxed_oxidized_cut_copper",0),
        new Track("forge_piston",-83.5,75,5.5,0,0,1,.07,0,1.1,"iron_block",1.2),
        new Track("tree_crystals",61.5,87.5,-76.5,14,0,7,.018,.7,.8,"amethyst_block",1.7),
        new Track("tree_light",61.5,94,-76.5,9,0,6,-.025,1,.6,"sea_lantern",.9)
    );
    public static Pose pose(Track t,int index,double tick){
        double a=t.phase+t.speed*tick+index*Math.PI*2/t.count,u=t.radius*Math.cos(a),v=t.radius*Math.sin(a),b=t.bob*Math.sin(a*2);
        return switch(t.plane){
            case 0 -> new Pose(t.x+u,t.y+b,t.z+v);
            case 1 -> new Pose(t.x+u,t.y+v+b,t.z);
            default -> new Pose(t.x,t.y+u+b,t.z+v);
        };
    }
    public static void validate(){
        int count=TRACKS.stream().mapToInt(Track::count).sum();if(count>100)throw new IllegalStateException("Orçamento de animações");
        for(var t:TRACKS)for(int i=0;i<t.count;i++)for(int tick=0;tick<400;tick+=11){
            var p=pose(t,i,tick);
            if(!Double.isFinite(p.x)||!Double.isFinite(p.y)||!Double.isFinite(p.z)||Math.abs(p.x)>128||Math.abs(p.z)>128||p.y<72||p.y>110)throw new IllegalStateException("Trajetória inválida "+t.name);
        }
    }
    private NexusMotion(){}
}

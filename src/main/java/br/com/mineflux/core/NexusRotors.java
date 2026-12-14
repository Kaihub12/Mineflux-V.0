package br.com.mineflux.core;
import java.util.*;
/** Complete rigid decorative models; local poses and browser export use the same anchors. */
public final class NexusRotors {
    public record Rotor(String id,int model,double x,double y,double z,float size,float yaw,float speed){}
    public static final List<Rotor> ALL=List.of(
        new Rotor("forge_large",11,-87.5,81.5,-16.7,13f,90f,2.6f),
        new Rotor("forge_small",12,-77.5,79.5,-16.7,7f,90f,-5.2f));
    public static float angle(Rotor rotor,double tick){return (float)((tick*rotor.speed())%360);}
    public static void validate(){
        if(ALL.size()!=2||ALL.stream().map(Rotor::model).distinct().count()!=ALL.size())
            throw new IllegalStateException("Rotores inválidos");
        for(var r:ALL)
            if(Math.hypot(r.x(), r.z()) - r.size()/2 <= FluxReactor.PLAZA_RADIUS)
                throw new IllegalStateException("Rotor sobre a praça: "+r.id());
        for(var r:ALL)if(r.size()<=0||r.y()-r.size()/2<65||r.y()+r.size()/2>110||Math.abs(r.x())+r.size()/2>128||!Float.isFinite(angle(r,12345)))throw new IllegalStateException("Rotor fora dos limites "+r.id());
    }
    private NexusRotors(){}
}

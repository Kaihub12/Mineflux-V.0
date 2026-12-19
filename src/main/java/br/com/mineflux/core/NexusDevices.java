package br.com.mineflux.core;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Catálogo físico de serviço. As ações continuam indexadas pelas estações originais. */
public final class NexusDevices {
    private static final Map<NexusCandidate.P,String> MODELS = new LinkedHashMap<>();
    private static void mark(int x,int y,int z,String id) {
        if(MODELS.put(new NexusCandidate.P(x,y,z),"atelier_"+id)!=null)
            throw new IllegalStateException("Duas peças ocupam o mesmo ponto");
    }
    static {
        for(var s:NexusStations.ALL) {
            String id=switch(s.kind()) {
                case SELL,BAG,RECEIPT,BALANCE,ALBUM,TALENTS,WORKSHOP -> s.id();
                case GEAR -> "rack_"+s.index();
                case ARCANA -> "folio_"+(s.approachZ()<s.z()?"n":"s")+FluxCard.values()[s.index()].rarity;
                case PORTAL -> "gate_"+s.index();
                case NAVIGATION -> "compass";
                default -> throw new IllegalStateException("Estação sem peça "+s.id());
            };
            mark(s.x(),s.y(),s.z(),id);
            // As abas de madeira viram gavetas e nichos da oficina de cada comerciante.
            if(s.y()==66 && (s.x()==28 || s.x()==58)) {
                mark(s.x(),s.y(),s.z()-1,"supply_"+s.id());
                mark(s.x(),s.y(),s.z()+1,s.x()==28?"drawer_e":"drawer_w");
            }
        }
        int i=0;
        for(var s:ArcanaPavilion.drawStands()) mark(s.x(),s.y()+1,s.z(),"oracle_"+i++);
    }
    public static final List<String> IDS=MODELS.values().stream().distinct().toList();

    public static void build(HubLayout.Sink sink) {
        MODELS.forEach((pos,id)->sink.set(pos.x(),pos.y(),pos.z(),"mineflux:"+id));
    }
    public static String at(int x,int y,int z) {
        return MODELS.get(new NexusCandidate.P(x,y,z));
    }
    public static boolean moving(String id) {
        return switch(id) {
            case "atelier_sell","atelier_bag","atelier_receipt","atelier_balance",
                 "atelier_album","atelier_talents","atelier_forge","atelier_modules",
                 "atelier_oracle_0","atelier_oracle_1","atelier_oracle_2","atelier_compass" -> true;
            default -> false;
        };
    }
    private NexusDevices(){}
}

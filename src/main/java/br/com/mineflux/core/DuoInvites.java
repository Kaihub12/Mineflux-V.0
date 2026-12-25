package br.com.mineflux.core;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Uma proposta por participante. O identificador impede aceitar uma proposta substituta. */
public final class DuoInvites {
    public static boolean cancelRequired(boolean participantPresent, boolean participantAvailable,
                                         boolean counterpartPresent, boolean counterpartAvailable,
                                         long now, long expires) {
        return !participantPresent || !participantAvailable || !counterpartPresent || !counterpartAvailable
                || now >= expires;
    }

    public record Offer(UUID host,UUID guest,int mine,long expires,UUID token){
        public UUID other(UUID id){return host.equals(id)?guest:host;}
    }
    private final Map<UUID,Offer> pending=new HashMap<>();
    public boolean maintenanceBusy(){return !pending.isEmpty();}
    public Offer get(UUID id){return pending.get(id);}
    public Offer create(UUID host,UUID guest,int mine,long now){
        if(host.equals(guest)||mine<0||mine>=MineLayout.Mine.values().length
                ||get(host)!=null||get(guest)!=null)return null;
        var offer=new Offer(host,guest,mine,now+600,UUID.randomUUID());
        pending.put(host,offer);pending.put(guest,offer);
        return offer;
    }
    /** Cancela o convite ainda associado ao participante e libera as duas entradas de uma vez. */
    public Offer cancelUnavailable(UUID participant, boolean participantPresent, boolean participantAvailable,
                                  boolean counterpartPresent, boolean counterpartAvailable, long now) {
        var offer=get(participant);
        if (offer==null || !cancelRequired(participantPresent,participantAvailable,
                counterpartPresent,counterpartAvailable,now,offer.expires())) return null;
        return remove(participant,offer.token(),false,now);
    }
    public Offer remove(UUID player,UUID token,boolean accept,long now){
        var o=get(player);
        if(o==null||!o.token.equals(token)||accept&&(!o.guest.equals(player)||now>=o.expires))return null;
        pending.remove(o.host);pending.remove(o.guest);
        return o;
    }
}

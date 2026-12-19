package br.com.mineflux.client;

import br.com.mineflux.core.ActivePower;
import br.com.mineflux.core.ArcanaBoon;
import br.com.mineflux.core.CosmicSacrifice;
import br.com.mineflux.core.FluxCard;
import br.com.mineflux.core.MineLayout;
import br.com.mineflux.core.MiningRound;
import java.util.EnumMap;
import java.util.Map;

/** Só interpreta dados já sincronizados; a autorização continua sendo do servidor. */
public final class ArcanaHudHint {
    public enum Kind { NONE, UNKNOWN, PASSIVE, CONDITIONAL, BOON, COSMIC, SHADOW }
    public enum Status { ABSENT, COOLDOWN, SPENT, TOOL, ENERGY, SPACE, TIME, SACRIFICE, TARGET, EFFECT, READY }
    public enum Action { NONE, REFERENCE, PRESS }
    public record Effect(Kind kind,FluxCard card,ActivePower power,CosmicSacrifice.Phase phase,int seconds) {}
    public record Readiness(Status status,long cooldownSeconds,int energyMissing) {}
    private static final Effect NONE=new Effect(Kind.NONE,null,ActivePower.NONE,null,0);
    private static final Effect UNKNOWN=new Effect(Kind.UNKNOWN,null,ActivePower.NONE,null,0);
    private static final Readiness ABSENT=new Readiness(Status.ABSENT,0,0);
    private static final Map<ActivePower,FluxCard> CARD_BY_POWER=cardByPower();
    private ArcanaHudHint() {}

    private static Map<ActivePower,FluxCard> cardByPower(){
        var map=new EnumMap<ActivePower,FluxCard>(ActivePower.class);
        for(var card:FluxCard.values()){
            var power=ActivePower.fromCard(card);
            if(power!=ActivePower.NONE)map.put(power,card);
        }
        return Map.copyOf(map);
    }

    public static FluxCard source(ActivePower power){return power==null?null:CARD_BY_POWER.get(power);}

    public static boolean inChamber(int chamberX,double x,double y,double z){
        return chamberX!=Integer.MIN_VALUE&&Math.abs(x-chamberX-.5)<=MineLayout.ROOM+1
                &&Math.abs(z-.5)<=MineLayout.ROOM+1&&y>=MineLayout.FLOOR-MineLayout.DEPTH-7&&y<=MineLayout.CEIL+2;
    }

    public static boolean current(MiningRound round,boolean inChamber,String powerRound){
        return inChamber&&round!=null&&round.active()&&round.id().equals(powerRound);
    }

    public static Effect effect(MiningRound round,boolean inChamber,String deckBonus){
        if(!inChamber||round==null||!round.active())return NONE;
        if(deckBonus==null)return UNKNOWN;
        if(deckBonus.isEmpty())return NONE;
        int split=deckBonus.indexOf('|');
        if(deckBonus.startsWith("#")){
            try {
                var phase=CosmicSacrifice.Phase.valueOf(deckBonus.substring(1));
                return switch(phase){
                    case SACRIFICE,LIGHT,SHADOW -> new Effect(Kind.COSMIC,FluxCard.TIME,ActivePower.COSMIC_SACRIFICE,phase,0);
                    default -> UNKNOWN;
                };
            }catch(IllegalArgumentException ignored){return UNKNOWN;}
        }
        if(split<1||split==deckBonus.length()-1)return UNKNOWN;
        if(deckBonus.startsWith("!")||deckBonus.startsWith("@")){
            if(split<2)return UNKNOWN;
            int seconds;
            try {seconds=Integer.parseInt(deckBonus.substring(split+1));}
            catch(NumberFormatException ignored){return UNKNOWN;}
            if(seconds<=0)return UNKNOWN;
            String name=deckBonus.substring(1,split);
            if(deckBonus.startsWith("!")){
                var card=FluxCard.byId(name);
                return card==null?UNKNOWN:new Effect(Kind.SHADOW,card,ActivePower.NONE,null,seconds);
            }
            try {
                var power=ActivePower.valueOf(name);
                return ArcanaBoon.supports(power)?new Effect(Kind.BOON,source(power),power,null,seconds):UNKNOWN;
            }catch(IllegalArgumentException ignored){return UNKNOWN;}
        }
        var card=FluxCard.byId(deckBonus.substring(0,split));
        if(card==null)return UNKNOWN;
        Kind kind=switch(card){
            case FOOL,ECHO,FORTUNE,JUSTICE,TIME,DEATH,ALCHEMY,UNSTABLE,DOMINO,FRACTURE,STAR,SINGULARITY -> Kind.CONDITIONAL;
            default -> Kind.PASSIVE;
        };
        // Neste marcador o fator é do catálogo, não o ganho efetivo daquela quebra.
        return new Effect(kind,card,ActivePower.NONE,null,0);
    }

    public static Readiness readiness(MiningRound round,boolean inChamber,String powerRound,ActivePower power,
                                      long readyAt,long tick,int energy,int cost,boolean loan,int secondsLeft,Effect effect){
        if(!current(round,inChamber,powerRound)||power==null||power==ActivePower.NONE
                ||readyAt<0||tick<0||energy<0||cost<1)return ABSENT;
        if((power==ActivePower.AWAKENING||power==ActivePower.COSMIC_SACRIFICE)&&readyAt>=Long.MAX_VALUE/2)
            return status(Status.SPENT);
        if(secondsLeft<=0)return status(Status.TIME);
        if(readyAt>tick){long left=readyAt-tick;return new Readiness(Status.COOLDOWN,1+(left-1)/20,0);}
        if(!loan)return status(Status.TOOL);
        if(round.capacity()<=0||round.used()>=round.capacity())return status(Status.SPACE);
        if(energy<cost)return new Readiness(Status.ENERGY,0,cost-energy);
        // O pacote de efeito é um campo multiplexado: Sombra/efeitos ocultam outros bloqueios.
        if(effect==null||switch(effect.kind()){case UNKNOWN,BOON,COSMIC,SHADOW -> true; default -> false;})
            return status(Status.EFFECT);
        if(power==ActivePower.COSMIC_SACRIFICE)return status(Status.SACRIFICE);
        if(!ArcanaBoon.supports(power))return status(Status.TARGET);
        return status(Status.READY);
    }

    public static Action action(Readiness readiness,boolean help,boolean bound,boolean crouching){
        if(!help||!bound||crouching)return Action.NONE;
        return switch(readiness.status()){
            case READY -> Action.PRESS;
            case TARGET -> Action.REFERENCE; // Não confirma que o alvo é válido no servidor.
            default -> Action.NONE;
        };
    }

    private static Readiness status(Status status){return new Readiness(status,0,0);}
}

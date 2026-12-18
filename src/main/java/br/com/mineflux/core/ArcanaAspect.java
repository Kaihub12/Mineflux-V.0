package br.com.mineflux.core;

import java.util.Map;
import java.util.function.DoubleSupplier;

/** Sombra de uma aquisição, consumida na próxima rodada, independente do deck. */
public final class ArcanaAspect {
    public static final double SHADOW_CHANCE=.03;
    public static final long DURATION=30_000;
    public static final double WHEEL_BONUS_CAP=.45;
    public final FluxCard card;
    private long started;
    private boolean purified,settled;
    public ArcanaAspect(FluxCard card) { this.card=card; }
    public void begin(long now) { started=now; }
    public boolean active(long now) { return card!=null && !purified && now>=started && now-started<DURATION; }
    public void purify() { purified=true; }
    public boolean settle(long now) {
        if(card==null||settled||active(now))return false;
        settled=true;return true;
    }
    public int remaining(long now) { return active(now)?(int)((DURATION-(now-started)+999)/1000):0; }
    public static String description(FluxCard card) {
        return switch(card) {
            case FOOL -> "Imprudência: 10% de chance de perder a nova coleta";
            case DUPLICATION -> "Má execução: coleta -15%";
            case ECHO -> "Intuição bloqueada: recursos raros -25%";
            case TRIPLICATION -> "Escassez: recursos comuns -25%";
            case OVERLOAD -> "Rigidez: velocidade -20%";
            case HIEROPHANT -> "Dogmatismo: XP -20%";
            case DOMINO -> "Desunião: sem coleta derivada";
            case SPEED -> "Descontrole: velocidade -25%";
            case EXPANSION -> "Insegurança: velocidade -10% e golpes menos fortes";
            case HERMIT -> "Isolamento: recarga de energia reduzida";
            case FORTUNE -> "Ciclo adverso: alterna velocidade e coleta -20%";
            case JUSTICE -> "Desequilíbrio: sem golpes críticos";
            case TIME -> "Estagnação: coleta -10%; Sacrifício Cósmico em Sombra se usado";
            case DEATH -> "Resistência à mudança: recursos valiosos -20%";
            case ALCHEMY -> "Excesso: poderes custam 10 EN a mais";
            case UNSTABLE -> "Apego: coleta -35%";
            case FRACTURE -> "Colapso: sem expansão automática";
            case STAR -> "Desânimo: sem carga de combo";
            case SINGULARITY -> "Ilusão: 20% de chance de reduzir a coleta pela metade";
            case MIDAS -> "Excesso solar: velocidade -30%";
            case JUDGEMENT -> "Paralisia: poderes indisponíveis";
            case INFINITE -> "Incompletude: coleta e velocidade -20%";
        };
    }
    public double speed(long now) {
        if(!active(now))return 1;
        return switch(card) {
            case OVERLOAD -> .80;
            case EXPANSION -> .90;
            case SPEED -> .75;
            case MIDAS -> .70;
            case INFINITE -> .80;
            case FORTUNE -> ((now-started)/10_000)%2==0?.80:1;
            default -> 1;
        };
    }
    public double xp(long now) { return active(now)&&card==FluxCard.HIEROPHANT?.8:1; }
    public boolean suppressDerived(long now) { return active(now)&&card==FluxCard.DOMINO; }
    public boolean suppressExpansion(long now) { return active(now)&&card==FluxCard.FRACTURE; }
    public boolean suppressCritical(long now) { return active(now)&&card==FluxCard.JUSTICE; }
    public boolean suppressCombo(long now) { return active(now)&&card==FluxCard.STAR; }
    public boolean suppressPower(long now) { return active(now)&&card==FluxCard.JUDGEMENT; }
    public int energyExtra(long now) { return active(now)&&card==FluxCard.ALCHEMY?10:0; }
    public int recharge(int base,long now) { return active(now)&&card==FluxCard.HERMIT?Math.max(1,base/2):base; }
    public double resistancePower(double power,long now) { return active(now)&&card==FluxCard.EXPANSION?Math.max(1,power-1):power; }
    public void applyDrops(Map<String,Integer> drops,long now,DoubleSupplier random) {
        if(!active(now))return;
        if(card==FluxCard.FOOL && random.getAsDouble()<.10) { drops.clear(); return; }
        boolean illusion=card==FluxCard.SINGULARITY && random.getAsDouble()<.20;
        drops.replaceAll((id,n)->{
            long price=Economy.PRICES.getOrDefault(id,0L);
            double factor=switch(card) {
                case DUPLICATION -> .85;
                case ECHO -> price>=50?.75:1;
                case TRIPLICATION -> price<12?.75:1;
                case TIME -> .90;
                case DEATH -> price>=12?.80:1;
                case UNSTABLE -> .65;
                case FORTUNE -> ((now-started)/10_000)%2==1?.80:1;
                case SINGULARITY -> illusion?.50:1;
                case INFINITE -> .80;
                default -> 1;
            };
            return factor==1?n:CosmicSacrifice.scale(n,factor,random.getAsDouble());
        });
    }
    /** Ciclos favoráveis em Luz: alterna velocidade e coleta sem perder saldo. */
    public static double wheelSpeed(CardAlbum deck,long elapsed) {
        return (Math.max(0,elapsed)/30_000)%2==0?1+deck.boundedBonus(FluxCard.FORTUNE,WHEEL_BONUS_CAP):1;
    }
    public static double wheelYield(CardAlbum deck,long elapsed) {
        return (Math.max(0,elapsed)/30_000)%2==1?1+deck.boundedBonus(FluxCard.FORTUNE,WHEEL_BONUS_CAP):1;
    }
}

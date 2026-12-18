import br.com.mineflux.core.*;
import java.util.*;
import static br.com.mineflux.core.FluxCard.*;

/** Amostragem deterministicamente emparelhada; não mede movimento, poderes ativos, quebra derivada nem diversão. */
public final class ArcanaBalanceSim {
    private static final int SEEDS=128;
    private static final long ROUND_MS=180_000;
    private record Stage(String label, MineLayout.Mine mine, Gear gear, int gearLevel, int tier,
                         int cardLevel, double breaksPerMinute, int maxRarity, Loadout... decks) {}
    private record Loadout(String label, FluxCard... cards) {}
    private record Result(double coins, double units, double xp, double elapsed, double sale) {}
    private enum Model { BASE, LEVE, FORTE }

    private static CardAlbum deck(Loadout loadout,int level,int maxRarity) {
        var copies = new HashMap<String,Integer>();
        var levels = new HashMap<String,Integer>();
        var chosen = new ArrayList<String>();
        for(var c:loadout.cards){
            if(c.rarity>maxRarity)throw new IllegalArgumentException("Carta não liberada no cenário "+c);
            chosen.add(c.id());copies.merge(c.id(),1,Integer::sum);levels.put(c.id(),level);
        }
        if(chosen.size()>CardAlbum.MAX_SLOTS)throw new IllegalArgumentException("Deck maior que o limite");
        return new CardAlbum(copies,levels,chosen,Math.max(3,chosen.size()),0,0);
    }

    private static double sale(CardAlbum deck,Model model) {
        if(model==Model.LEVE)return deck.sale();
        double raw=1;
        for(var c:FluxCard.values())if(c.kind==FluxCard.Kind.VENDA)raw*=deck.factor(c);
        if(model==Model.BASE)return Math.min(24,raw);
        return raw<=12?raw:18-72/raw;
    }

    private static double wheel(CardAlbum deck,Model model,long elapsed,boolean speed) {
        if(model!=Model.BASE)return speed?ArcanaAspect.wheelSpeed(deck,elapsed):ArcanaAspect.wheelYield(deck,elapsed);
        return ((elapsed/30_000)%2==0)==speed?1+deck.boundedBonus(FORTUNE,.25):1;
    }

    private static String sampleDrop(String state) {
        return switch(state.replace("deepslate_", "")) {
            case "minecraft:coal_ore" -> "minecraft:coal";
            case "minecraft:copper_ore" -> "minecraft:raw_copper";
            case "minecraft:iron_ore" -> "minecraft:raw_iron";
            case "minecraft:gold_ore" -> "minecraft:raw_gold";
            case "minecraft:diamond_ore" -> "minecraft:diamond";
            case "minecraft:emerald_ore" -> "minecraft:emerald";
            case "minecraft:redstone_ore" -> "minecraft:redstone";
            case "minecraft:lapis_ore" -> "minecraft:lapis_lazuli";
            case "minecraft:nether_quartz_ore" -> "minecraft:quartz";
            case "minecraft:glowstone" -> "minecraft:glowstone_dust";
            case "minecraft:ancient_debris" -> "minecraft:ancient_debris";
            default -> "";
        };
    }

    private static Result play(Stage stage, CardAlbum deck,Model model) {
        var attributes=new MiningAttributes(stage.gear,stage.gearLevel,ProgressionData.EMPTY,deck,null);
        // Mochilas padrão do 0.22, sem pontos de progressão ou sinergias para isolar a carta.
        int capacity=(int)Math.ceil((128+stage.tier*96)*Math.min(CardAlbum.CAPACITY_CAP,
                deck.factor(EXPANSION)*(1+deck.boundedBonus(OVERLOAD,.15))));
        double sale=sale(deck,model),coins=0,units=0,xp=0,seconds=0;
        for(int seed=0;seed<SEEDS;seed++){
            var pits=new ArrayList<String>();
            MineLayout.fillPit(stage.mine,seed,(x,y,z,b)->pits.add(sampleDrop(b)));
            var random=new Random(41689+seed);
            var round=new MiningRound("model",stage.mine.ordinal(),0,ROUND_MS,capacity,
                    1+.25*stage.mine.ordinal(),stage.gear.stats(stage.gearLevel).payout()*(1+.10*stage.tier),
                    Map.of(),-1,0,false,stage.gear.id,stage.gearLevel,sale);
            long now=0;
            for(int n=0;n<pits.size()&&now<ROUND_MS&&round.used()<capacity;n++) {
                now+=Math.max(1,Math.round(60_000/(stage.breaksPerMinute*attributes.speed()*wheel(deck,model,now,true))));
                if(now>=ROUND_MS)break;
                String ore=pits.get(n);
                if(ore.isEmpty())continue;
                int count=stage.gear.bonusCount(1,stage.gearLevel,random.nextDouble());
                var drops=new LinkedHashMap<>(Map.of(ore,count));
                deck.applyDrops(drops,random::nextDouble);
                // Conversões e quantidade, não acionamento de poderes, cooldown ou cadeia.
                double yield=wheel(deck,model,now,false);
                if(yield!=1)drops.replaceAll((item,total)->CosmicSacrifice.scale(total,yield,random.nextDouble()));
                int before=round.used();
                round=round.collect(drops,now);
                int gain=round.used()-before;
                xp+=Economy.payout(gain*Balance.xpPerUnit(stage.mine.ordinal()),1+deck.boundedBonus(HIEROPHANT,.50));
            }
            coins+=round.finish(now,Economy.PRICES).payout(); units+=round.used();seconds+=Math.min(now,ROUND_MS)/1000.;
        }
        return new Result(coins/SEEDS,units/SEEDS,xp/SEEDS,seconds/SEEDS,sale);
    }

    private static Loadout loadout(String label,FluxCard... cards) {return new Loadout(label,cards);}
    private static Stage[] scenarios() {
        return new Stage[]{
            new Stage("Ferro I · nível 5 / 3 espaços",MineLayout.Mine.IRON,Gear.INDUSTRIAL,1,0,1,45,1,
                loadout("vazio"),loadout("venda",DUPLICATION,DUPLICATION,DUPLICATION),
                loadout("misto",DUPLICATION,FORTUNE,SPEED),loadout("coleta/XP",FORTUNE,FORTUNE,HIEROPHANT)),
            new Stage("Cristal II · nível 20 / 6 espaços",MineLayout.Mine.CRYSTAL,Gear.CRYSTAL,3,4,2,45,4,
                loadout("venda",OVERLOAD,TRIPLICATION,DUPLICATION,DUPLICATION,DUPLICATION,DUPLICATION),
                loadout("misto",OVERLOAD,TRIPLICATION,DUPLICATION,FORTUNE,FORTUNE,SPEED),
                loadout("coleta/XP",FORTUNE,FORTUNE,EXPANSION,ECHO,HIEROPHANT,SPEED)),
            new Stage("Fluxo VII · nível 60 / 12 espaços",MineLayout.Mine.FLUX,Gear.QUANTUM,5,8,5,45,6,
                loadout("venda",Collections.nCopies(12,INFINITE).toArray(FluxCard[]::new)),
                loadout("misto",INFINITE,TRIPLICATION,DUPLICATION,FORTUNE,FORTUNE,SPEED,EXPANSION,ECHO,ALCHEMY,DEATH,HIEROPHANT,STAR),
                loadout("coleta/XP",FORTUNE,FORTUNE,SPEED,EXPANSION,EXPANSION,ECHO,ECHO,ALCHEMY,ALCHEMY,HIEROPHANT,HIEROPHANT,DEATH))
        };
    }
    public static void main(String[] args){
        Locale.setDefault(Locale.ROOT);
        System.out.println("ArcanaBalanceSim: "+SEEDS+" poços fixos por cenário, 180 s; aproximação de coleta manual.");
        for(Stage stage:scenarios()){
            System.out.println(stage.label);
            for(Loadout loadout:stage.decks){
                var album=deck(loadout,stage.cardLevel,stage.maxRarity);
                var old=play(stage,album,Model.BASE);
                var mild=play(stage,album,Model.LEVE);
                var hard=play(stage,album,Model.FORTE);
                System.out.printf("  %-10s venda ×%.2f→×%.2f (forte ×%.2f) | FC %.0f→%.0f (forte %.0f) | unidades %.0f→%.0f | XP %.0f→%.0f | %ds→%ds%n",
                        loadout.label,old.sale,mild.sale,hard.sale,old.coins,mild.coins,hard.coins,old.units,mild.units,old.xp,mild.xp,
                        Math.round(old.elapsed),Math.round(mild.elapsed));
                if(mild.sale<1||mild.sale>CardAlbum.SALE_CAP)throw new AssertionError("Venda sem limite");
            }
        }
    }
}

package br.com.mineflux.core;

import java.util.LinkedHashMap;
import java.util.Map;

/** Estado da mochila e do recibo de uma rodada, mantidos no mesmo perfil que o saldo. */
public record MiningRound(String id, int mine, long startedAt, long endsAt, int capacity,
                          double mineMultiplier, double equipmentMultiplier,
                          Map<String, Integer> resources, int duration, long payout, boolean sold,
                          String toolId, int toolLevel, double cardMultiplier,
                          double progressionMultiplier, double synergyMultiplier, String activeSynergy,
                          long exitBonus) {
    public MiningRound(String id,int mine,long startedAt,long endsAt,int capacity,double mineMultiplier,
                       double equipmentMultiplier,Map<String,Integer> resources,int duration,long payout,
                       boolean sold,String toolId,int toolLevel,double cardMultiplier,double progressionMultiplier,
                       double synergyMultiplier,String activeSynergy) {
        this(id,mine,startedAt,endsAt,capacity,mineMultiplier,equipmentMultiplier,resources,duration,payout,sold,
                toolId,toolLevel,cardMultiplier,progressionMultiplier,synergyMultiplier,activeSynergy,0);
    }
    public MiningRound(String id,int mine,long startedAt,long endsAt,int capacity,double mineMultiplier,
                       double equipmentMultiplier,Map<String,Integer> resources,int duration,long payout,
                       boolean sold,String toolId,int toolLevel) {
        this(id,mine,startedAt,endsAt,capacity,mineMultiplier,equipmentMultiplier,resources,duration,payout,sold,
                toolId,toolLevel,1,1,1,"");
    }
    public MiningRound(String id,int mine,long startedAt,long endsAt,int capacity,double mineMultiplier,
                       double equipmentMultiplier,Map<String,Integer> resources,int duration,long payout,
                       boolean sold,String toolId,int toolLevel,double cardMultiplier) {
        this(id,mine,startedAt,endsAt,capacity,mineMultiplier,equipmentMultiplier,resources,duration,payout,sold,
                toolId,toolLevel,cardMultiplier,1,1,"");
    }
    public static final MiningRound EMPTY =
            new MiningRound("", 0, 0, 0, 0, 1, 1, Map.of(), 0, 0, false, "", 0, 1, 1, 1, "");

    public MiningRound {
        resources = Map.copyOf(resources);
        exitBonus = duration < 0 || mine != MineLayout.Mine.IRON.ordinal() ? 0
                : Math.clamp(exitBonus, 0, Math.clamp(payout, 0, FerroUnstableVein.BONUS));
    }

    public boolean exists() { return !id.isEmpty(); }
    public boolean active() { return exists() && duration < 0; }
    public boolean pending() { return exists() && !active() && payout > 0 && !sold; }
    public double totalMultiplier() {
        return Economy.totalMultiplier(mineMultiplier, equipmentMultiplier, cardMultiplier,
                progressionMultiplier, synergyMultiplier);
    }

    public int used() {
        long total=resources.values().stream().mapToLong(value -> Math.max(0,value)).sum();
        return (int)Math.min(Integer.MAX_VALUE,total);
    }

    public int secondsLeft(long now) {
        return (int) Math.max(0, (endsAt - now + 999) / 1000);
    }

    public MiningRound dimensionalStorage(int slots) {
        if (!active() || slots<=0) return this;
        return new MiningRound(id,mine,startedAt,endsAt,Math.clamp((long)capacity+slots,0,Integer.MAX_VALUE),
                mineMultiplier,equipmentMultiplier,resources,duration,payout,sold,toolId,toolLevel,
                cardMultiplier,progressionMultiplier,synergyMultiplier,activeSynergy);
    }

    public MiningRound extend(long milliseconds) {
        if (!active() || milliseconds <= 0) return this;
        return new MiningRound(id, mine, startedAt, Economy.saturatedAdd(endsAt, milliseconds), capacity,
                mineMultiplier, equipmentMultiplier, resources, duration, payout, sold, toolId, toolLevel,
                cardMultiplier, progressionMultiplier, synergyMultiplier, activeSynergy);
    }

    public MiningRound collect(Map<String, Integer> drops, long now) {
        if (!active() || now >= endsAt) return this;
        int remaining = capacity - used();
        Map<String, Integer> next = new LinkedHashMap<>(resources);
        for (String item : Economy.PRICES.keySet()) {
            int amount = Math.min(remaining, drops.getOrDefault(item, 0));
            if (amount <= 0) continue;
            next.merge(item, amount, Integer::sum);
            remaining -= amount;
        }
        if (remaining == capacity - used()) return this;
        return new MiningRound(id, mine, startedAt, endsAt, capacity, mineMultiplier,
                equipmentMultiplier, next, duration, payout, sold, toolId, toolLevel, cardMultiplier,
                progressionMultiplier, synergyMultiplier, activeSynergy);
    }

    public long baseValue(Map<String, Long> prices) {
        long total=0;
        for(var entry:resources.entrySet()) {
            long price=Math.max(0,prices.getOrDefault(entry.getKey(),0L));
            long quantity=Math.max(0,entry.getValue());
            total=Economy.saturatedAdd(total,Economy.saturatedMultiply(price,quantity));
        }
        return Math.max(0,total);
    }

    public MiningRound finish(long now, Map<String, Long> prices) {
        return finish(now, prices, 0);
    }

    public MiningRound finish(long now, Map<String, Long> prices, long fixedBonus) {
        if (!active()) return this;
        long base = Economy.payout(baseValue(prices), totalMultiplier());
        long offered = now < endsAt && mine == MineLayout.Mine.IRON.ordinal()
                ? Math.clamp(fixedBonus, 0, FerroUnstableVein.BONUS) : 0;
        long paid = Economy.saturatedAdd(base, offered);
        int elapsed = (int) (Math.max(0, Math.min(now, endsAt) - startedAt) / 1000);
        return new MiningRound(id, mine, startedAt, endsAt, capacity, mineMultiplier,
                equipmentMultiplier, resources, elapsed,
                paid, false, toolId, toolLevel, cardMultiplier,
                progressionMultiplier, synergyMultiplier, activeSynergy, paid - base);
    }

    public MiningRound sell(String expectedId) {
        if (!pending() || !id.equals(expectedId)) return this;
        return new MiningRound(id, mine, startedAt, endsAt, capacity, mineMultiplier,
                equipmentMultiplier, resources, duration, payout, true, toolId, toolLevel, cardMultiplier,
                progressionMultiplier, synergyMultiplier, activeSynergy, exitBonus);
    }
}

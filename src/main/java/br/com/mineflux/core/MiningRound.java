package br.com.mineflux.core;

import java.util.LinkedHashMap;
import java.util.Map;

/** Estado da mochila e do recibo de uma rodada, mantidos no mesmo perfil que o saldo. */
public record MiningRound(String id, int mine, long startedAt, long endsAt, int capacity,
                          double mineMultiplier, double equipmentMultiplier,
                          Map<String, Integer> resources, int duration, long payout, boolean sold,
                          String toolId, int toolLevel, double cardMultiplier) {
    public MiningRound(String id,int mine,long startedAt,long endsAt,int capacity,double mineMultiplier,
                       double equipmentMultiplier,Map<String,Integer> resources,int duration,long payout,
                       boolean sold,String toolId,int toolLevel) {
        this(id,mine,startedAt,endsAt,capacity,mineMultiplier,equipmentMultiplier,resources,duration,payout,sold,toolId,toolLevel,1);
    }
    public static final MiningRound EMPTY =
            new MiningRound("", 0, 0, 0, 0, 1, 1, Map.of(), 0, 0, false, "", 0);

    public MiningRound {
        resources = Map.copyOf(resources);
    }

    public boolean exists() { return !id.isEmpty(); }
    public boolean active() { return exists() && duration < 0; }
    public boolean pending() { return exists() && !active() && payout > 0 && !sold; }
    public double totalMultiplier() {
        return Economy.totalMultiplier(mineMultiplier, equipmentMultiplier,cardMultiplier);
    }

    public int used() { return resources.values().stream().mapToInt(Integer::intValue).sum(); }

    public int secondsLeft(long now) {
        return (int) Math.max(0, (endsAt - now + 999) / 1000);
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
                equipmentMultiplier, next, duration, payout, sold, toolId, toolLevel, cardMultiplier);
    }

    public long baseValue(Map<String, Long> prices) {
        return resources.entrySet().stream()
                .mapToLong(e -> e.getValue() * prices.getOrDefault(e.getKey(), 0L)).sum();
    }

    public MiningRound finish(long now, Map<String, Long> prices) {
        if (!active()) return this;
        long base = baseValue(prices);
        int elapsed = (int) (Math.max(0, Math.min(now, endsAt) - startedAt) / 1000);
        return new MiningRound(id, mine, startedAt, endsAt, capacity, mineMultiplier,
                equipmentMultiplier, resources, elapsed,
                Economy.payout(base, totalMultiplier()), false, toolId, toolLevel, cardMultiplier);
    }

    public MiningRound sell(String expectedId) {
        if (!pending() || !id.equals(expectedId)) return this;
        return new MiningRound(id, mine, startedAt, endsAt, capacity, mineMultiplier,
                equipmentMultiplier, resources, duration, payout, true, toolId, toolLevel, cardMultiplier);
    }
}

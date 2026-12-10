package br.com.mineflux.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Catálogo determinístico de 40 nós, oito melhorias permanentes e cinco sinergias. */
public final class ProgressionCatalog {
    public enum Path {
        SPEED("speed", 0xFF22D3EE), FORTUNE("fortune", 0xFF34D399),
        DESTRUCTION("destruction", 0xFFFB7185), ECONOMY("economy", 0xFFFACC15),
        TECHNOLOGY("technology", 0xFFA78BFA);
        private final String id;
        public final int color;
        Path(String id, int color) { this.id = id; this.color = color; }
        public String id() { return id; }
        public static Path byId(String id) {
            for (Path path : values()) if (path.id.equals(id)) return path;
            return null;
        }
    }

    public enum Effect { SPEED, FORTUNE, AREA, CHAIN, SALE, CAPACITY, DURATION, RARE, CARD_SLOTS, COOLDOWN, FRENZY }
    public record Node(String id, Path path, int index, int requiredLevel, int pointCost,
                       String prerequisite, Effect effect, double amount) {}
    public record Upgrade(String id, int maxLevel, long baseCost, Effect effect, double amount) {
        public long costAt(int currentLevel) {
            if (currentLevel < 0 || currentLevel >= maxLevel) return Long.MAX_VALUE;
            double cost = baseCost * Math.pow(1.65, currentLevel);
            return !Double.isFinite(cost) || cost >= Long.MAX_VALUE ? Long.MAX_VALUE : (long) Math.ceil(cost);
        }
    }
    public enum Synergy {
        CRYSTAL_RESONANCE("crystal_resonance", "crystalline_pickaxe", FluxCard.FORTUNE, Path.FORTUNE, 1, 1.10, 0.10, 1, 0),
        ERUPTION("eruption", "volcanic_pickaxe", FluxCard.FRACTURE, Path.DESTRUCTION, 2, 1.15, 0, 1, 0),
        HYPERDRIVE("hyperdrive", "plasma_drill", FluxCard.SPEED, Path.SPEED, 2, 1.08, 0, 0, 0),
        ABYSSAL_COLLAPSE("abyssal_collapse", "abyssal_extractor", FluxCard.DOMINO, Path.DESTRUCTION, 2, 1.12, 0, 0, 6),
        DIMENSIONAL_RIFT("dimensional_rift", "quantum_shredder", FluxCard.INFINITE, Path.TECHNOLOGY, 2, 1.25, 0.15, 0, 0);
        public final String id, gearId;
        public final FluxCard card;
        public final Path path;
        public final int requiredNodes;
        public final double saleFactor, rareChance;
        public final int extraDrops, extraChain;
        Synergy(String id, String gearId, FluxCard card, Path path, int requiredNodes,
                double saleFactor, double rareChance, int extraDrops, int extraChain) {
            this.id=id; this.gearId=gearId; this.card=card; this.path=path; this.requiredNodes=requiredNodes;
            this.saleFactor=saleFactor; this.rareChance=rareChance; this.extraDrops=extraDrops; this.extraChain=extraChain;
        }
        public String nameKey() { return "synergy.mineflux." + id + ".name"; }
        public String descKey() { return "synergy.mineflux." + id + ".desc"; }
    }

    private static final Map<String, Node> NODES = new LinkedHashMap<>();
    private static final Map<String, Upgrade> UPGRADES = new LinkedHashMap<>();
    static {
        addPath(Path.SPEED, Effect.SPEED, new double[]{.04,.04,.05,.05,.06,.06,.08,.10});
        addPath(Path.FORTUNE, Effect.FORTUNE, new double[]{.025,.025,.03,.035,.04,.045,.05,.06});
        addPath(Path.DESTRUCTION, null, new double[]{.05,.08,.05,.10,.08,.12,.10,.15});
        addPath(Path.ECONOMY, Effect.SALE, new double[]{.04,.05,.06,.07,.08,.10,.12,.15});
        addPath(Path.TECHNOLOGY, null, new double[]{16,8,.03,1,24,12,.04,1});
        addUpgrade("bag_capacity", 20, 350, Effect.CAPACITY, 24);
        addUpgrade("round_duration", 20, 550, Effect.DURATION, 10);
        addUpgrade("mining_speed", 20, 600, Effect.SPEED, .035);
        addUpgrade("fortune", 20, 850, Effect.FORTUNE, .02);
        addUpgrade("sale_multiplier", 20, 1200, Effect.SALE, .06);
        addUpgrade("rare_chance", 20, 1800, Effect.RARE, .008);
        addUpgrade("card_slots", 6, 5000, Effect.CARD_SLOTS, 1);
        addUpgrade("ability_cooldown", 20, 2400, Effect.COOLDOWN, .025);
        addUpgrade("mining_frenzy", 5, 3200, Effect.FRENZY, 1);
    }

    private static void addPath(Path path, Effect singleEffect, double[] values) {
        for (int i=0;i<8;i++) {
            Effect effect = singleEffect;
            if (path == Path.DESTRUCTION) effect = i % 2 == 0 ? Effect.AREA : Effect.CHAIN;
            if (path == Path.TECHNOLOGY) effect = switch (i) {
                case 0, 4 -> Effect.CAPACITY;
                case 1, 5 -> Effect.DURATION;
                case 2, 6 -> Effect.COOLDOWN;
                case 3, 7 -> Effect.CARD_SLOTS;
                default -> throw new IllegalStateException();
            };
            String id = path.id + "_" + (i+1);
            NODES.put(id, new Node(id,path,i,2+i*2,i < 4 ? 1 : i < 7 ? 2 : 3,
                    i == 0 ? "" : path.id + "_" + i, effect, values[i]));
        }
    }
    private static void addUpgrade(String id,int max,long cost,Effect effect,double amount) {
        UPGRADES.put(id,new Upgrade(id,max,cost,effect,amount));
    }

    public static List<Node> nodes() { return List.copyOf(NODES.values()); }
    public static List<Node> nodes(Path path) { return NODES.values().stream().filter(n -> n.path()==path).toList(); }
    public static Node node(String id) { return NODES.get(id); }
    public static List<Upgrade> upgrades() { return List.copyOf(UPGRADES.values()); }
    public static Upgrade upgrade(String id) { return UPGRADES.get(id); }
    public static int requiredLevelMine(int mine) { return switch (mine) { case 0 -> 1; case 1 -> 5; case 2 -> 12; case 3 -> 20; case 4 -> 30; case 5 -> 40; case 6 -> 50; case 7 -> 60; default -> Integer.MAX_VALUE; }; }
    public static int requiredLevelGear(String id) { return switch (id == null ? "" : id) {
        case "industrial_pickaxe" -> 1; case "crystalline_pickaxe" -> 5; case "volcanic_pickaxe" -> 12;
        case "plasma_drill" -> 15; case "abyssal_extractor" -> 22; case "quantum_shredder" -> 30;
        default -> Integer.MAX_VALUE;
    }; }
    public static int requiredLevelCard(FluxCard card) { return card == null ? Integer.MAX_VALUE : 1 + card.rarity * 4; }
    public static int maximumCardRarity(int level) { return Math.clamp((Math.max(1,level)-1)/4,0,6); }
    public static boolean canBuy(ProgressionData data, Node node) {
        return node != null && data.level() >= node.requiredLevel() && data.skillPoints() >= node.pointCost()
                && data.skillRank(node.id()) == 0 && (node.prerequisite().isEmpty() || data.skillRank(node.prerequisite()) > 0);
    }
    public static long resetCost(ProgressionData data) {
        return resetCost(data.level(),data.skills().size());
    }
    public static long resetCost(int level,int nodes) {
        return Economy.saturatedAdd(2_500L, Economy.saturatedMultiply(250L, (long)Math.max(1,level) + Math.max(0,nodes)));
    }
    public static long experienceForNextLevel(int level) {
        if (level < 1) return 100;
        double value = 100.0 + 50.0 * level + 25.0 * level * level;
        return !Double.isFinite(value) || value >= Long.MAX_VALUE ? Long.MAX_VALUE : (long)value;
    }
    public static long levelReward(int level) {
        double value = 100.0 + 100.0 * level + 25.0 * level * level;
        return !Double.isFinite(value) || value >= Long.MAX_VALUE ? Long.MAX_VALUE : (long)value;
    }
    public static Synergy synergy(String id) {
        if (id == null || id.isEmpty()) return null;
        for (Synergy s : Synergy.values()) if (s.id.equals(id)) return s;
        return null;
    }
    public static List<Synergy> activeSynergies(ProgressionData data, GearLoadout gear, CardAlbum album) {
        Gear equipped=gear.active();
        if(equipped==null) return List.of();
        List<String> deck=album.deck();
        List<Synergy> active=new ArrayList<>();
        for(Synergy s:Synergy.values()) if(s.gearId.equals(equipped.id) && deck.contains(s.card.id())
                && data.nodesIn(s.path)>=s.requiredNodes) active.add(s);
        return List.copyOf(active);
    }

    private ProgressionCatalog() {}
}

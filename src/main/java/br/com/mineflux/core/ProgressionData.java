package br.com.mineflux.core;

import java.util.LinkedHashMap;
import java.util.Map;

/** Estado persistente da progressão avançada; compatível com perfis anteriores via campo opcional. */
public record ProgressionData(int level, long experience, int skillPoints,
                              Map<String, Integer> skills, Map<String, Integer> upgrades) {
    public static final ProgressionData EMPTY = new ProgressionData(1, 0, 0, Map.of(), Map.of());

    public ProgressionData {
        level = Math.max(1, level);
        experience = Math.max(0, experience);
        skillPoints = Math.max(0, skillPoints);
        // Rank 0 is legal in old saves: it means unlearned, just like an absent key.
        // Keep unknown IDs opaque so opening/resetting an older client never erases them.
        if (skills.entrySet().stream().anyMatch(e -> ProgressionCatalog.node(e.getKey()) != null && e.getValue() != 1)) {
            var knownAndOpaque = new LinkedHashMap<>(skills);
            knownAndOpaque.entrySet().removeIf(e -> ProgressionCatalog.node(e.getKey()) != null && e.getValue() != 1);
            skills = knownAndOpaque;
        }
        skills = Map.copyOf(skills);
        upgrades = Map.copyOf(upgrades);
    }

    public long experienceForNextLevel() { return ProgressionCatalog.experienceForNextLevel(level); }
    public int skillRank(String id) { return skills.getOrDefault(id, 0); }
    public int upgradeLevel(String id) { return upgrades.getOrDefault(id, 0); }
    /** Only recognised, purchased nodes count; unknown save entries round-trip unchanged. */
    public int learnedSkillCount() {
        return (int) skills.keySet().stream().filter(id -> ProgressionCatalog.node(id) != null).count();
    }
    public int nodesIn(ProgressionCatalog.Path path) {
        return (int) skills.keySet().stream().filter(id -> ProgressionCatalog.node(id) != null
                && ProgressionCatalog.node(id).path() == path).count();
    }
    public double skillBonus(ProgressionCatalog.Effect effect) {
        return skills.keySet().stream().map(ProgressionCatalog::node).filter(java.util.Objects::nonNull)
                .filter(node -> node.effect() == effect).mapToDouble(ProgressionCatalog.Node::amount).sum();
    }
    public double upgradeBonus(ProgressionCatalog.Effect effect) {
        return upgrades.entrySet().stream().mapToDouble(entry -> {
            ProgressionCatalog.Upgrade upgrade = ProgressionCatalog.upgrade(entry.getKey());
            return upgrade == null || upgrade.effect() != effect ? 0
                    : upgrade.amount() * Math.clamp(entry.getValue(), 0, upgrade.maxLevel());
        }).sum();
    }

    public Gain gainExperience(long amount) {
        if (amount <= 0) return new Gain(this, 0, 0);
        long remaining = amount;
        long current = experience;
        long reward = 0;
        int nextLevel = level;
        int points = skillPoints;
        int gained = 0;
        while (remaining > 0 && nextLevel < Integer.MAX_VALUE) {
            long required = ProgressionCatalog.experienceForNextLevel(nextLevel);
            long missing = required == Long.MAX_VALUE ? Long.MAX_VALUE : Math.max(1, required - current);
            if (remaining < missing) {
                current = Economy.saturatedAdd(current, remaining);
                remaining = 0;
            } else {
                remaining -= missing;
                nextLevel++;
                gained++;
                points = (int) Math.min(Integer.MAX_VALUE, (long) points + 1 + (nextLevel % 10 == 0 ? 1 : 0));
                reward = Economy.saturatedAdd(reward, ProgressionCatalog.levelReward(nextLevel));
                current = 0;
            }
        }
        return new Gain(new ProgressionData(nextLevel, current, points, skills, upgrades), gained, reward);
    }

    public ProgressionData buySkill(String id) {
        if (skillRank(id) > 0) return this;
        ProgressionCatalog.Node node = ProgressionCatalog.node(id);
        if (node == null || skillPoints < node.pointCost()) return this;
        Map<String, Integer> next = new LinkedHashMap<>(skills);
        next.put(id, 1);
        return new ProgressionData(level, experience, skillPoints - node.pointCost(), next, upgrades);
    }

    public ProgressionData buyUpgrade(String id) {
        ProgressionCatalog.Upgrade definition = ProgressionCatalog.upgrade(id);
        int old = upgradeLevel(id);
        if (definition == null || old >= definition.maxLevel()) return this;
        Map<String, Integer> next = new LinkedHashMap<>(upgrades);
        next.put(id, old + 1);
        return new ProgressionData(level, experience, skillPoints, skills, next);
    }

    public ProgressionData resetSkills() {
        int refunded = skills.keySet().stream().map(ProgressionCatalog::node).filter(java.util.Objects::nonNull)
                .mapToInt(ProgressionCatalog.Node::pointCost).sum();
        if (refunded == 0) return this;
        var preserved = new LinkedHashMap<>(skills);
        preserved.keySet().removeIf(id -> ProgressionCatalog.node(id) != null);
        return new ProgressionData(level, experience, (int)Math.min(Integer.MAX_VALUE,(long)skillPoints+refunded), preserved, upgrades);
    }

    public record Gain(ProgressionData state, int levels, long rewardCoins) {}
}

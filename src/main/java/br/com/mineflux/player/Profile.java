package br.com.mineflux.player;

import br.com.mineflux.net.Network;
import br.com.mineflux.core.MiningRound;
import br.com.mineflux.core.Gear;
import br.com.mineflux.core.GearLoadout;
import br.com.mineflux.core.Arsenal;
import br.com.mineflux.core.ToolModule;
import java.util.Map;
import java.util.List;
import br.com.mineflux.core.CardAlbum;
import br.com.mineflux.core.ProgressionData;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Progresso persistente do jogador (imutável; altere com os métodos with*).
 * previousMode: GameType salvo ao entrar no HUB, -1 se nenhum.
 */
public record Profile(long coins, boolean visited, int previousMode,
                      String returnDimension, double returnX, double returnY, double returnZ, int unlocked, int tier,
                      MiningRound round, GearLoadout gear, CardAlbum cards, ProgressionData progression,
                      Map<String, Long> masteryBlocks, Map<String, Long> masteryOres, Map<String, Long> masteryFlux) {
    public static final Profile EMPTY = new Profile(0, false, -1, "minecraft:overworld", 0, 0, 0, 0, 0,
            MiningRound.EMPTY, GearLoadout.EMPTY, CardAlbum.EMPTY, ProgressionData.EMPTY, Map.of(), Map.of(), Map.of());

    public Profile(long coins, boolean visited, int previousMode, String returnDimension,
                   double returnX, double returnY, double returnZ, int unlocked, int tier,
                   MiningRound round, GearLoadout gear, CardAlbum cards) {
        this(coins, visited, previousMode, returnDimension, returnX, returnY, returnZ,
                unlocked, tier, round, gear, cards, ProgressionData.EMPTY, Map.of(), Map.of(), Map.of());
    }

    public Profile {
        masteryBlocks = validMastery(masteryBlocks);
        masteryOres = validMastery(masteryOres);
        masteryFlux = validMastery(masteryFlux);
    }

    private static Map<String, Long> validMastery(Map<String, Long> source) {
        Map<String, Long> valid = new java.util.HashMap<>();
        for (Gear gear : Gear.values()) {
            long value = source.getOrDefault(gear.id, 0L);
            if (value > 0) valid.put(gear.id, value);
        }
        return Map.copyOf(valid);
    }

    private record RoundAdvancement(double progressionMultiplier, double synergyMultiplier, String activeSynergy) {
        static final RoundAdvancement EMPTY = new RoundAdvancement(1,1,"");
    }
    private static final Codec<RoundAdvancement> ROUND_ADVANCEMENT_CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.DOUBLE.optionalFieldOf("progressionMultiplier",1.0).forGetter(RoundAdvancement::progressionMultiplier),
            Codec.DOUBLE.optionalFieldOf("synergyMultiplier",1.0).forGetter(RoundAdvancement::synergyMultiplier),
            Codec.STRING.optionalFieldOf("activeSynergy","").forGetter(RoundAdvancement::activeSynergy)
    ).apply(i, RoundAdvancement::new));
    private static final Codec<MiningRound> ROUND_CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(MiningRound::id),
            Codec.intRange(0, 7).fieldOf("mine").forGetter(MiningRound::mine),
            Codec.LONG.fieldOf("startedAt").forGetter(MiningRound::startedAt),
            Codec.LONG.fieldOf("endsAt").forGetter(MiningRound::endsAt),
            Codec.INT.fieldOf("capacity").forGetter(MiningRound::capacity),
            Codec.DOUBLE.fieldOf("mineMultiplier").forGetter(MiningRound::mineMultiplier),
            Codec.DOUBLE.fieldOf("equipmentMultiplier").forGetter(MiningRound::equipmentMultiplier),
            Codec.unboundedMap(Codec.STRING, Codec.intRange(1, Integer.MAX_VALUE))
                    .optionalFieldOf("resources", Map.of()).forGetter(MiningRound::resources),
            Codec.INT.fieldOf("duration").forGetter(MiningRound::duration),
            Codec.LONG.fieldOf("payout").forGetter(MiningRound::payout),
            Codec.BOOL.fieldOf("sold").forGetter(MiningRound::sold),
            Codec.STRING.optionalFieldOf("toolId", "").forGetter(MiningRound::toolId),
            Codec.intRange(0, Gear.MAX_LEVEL).optionalFieldOf("toolLevel", 0).forGetter(MiningRound::toolLevel),
            Codec.DOUBLE.optionalFieldOf("cardMultiplier",1.0).forGetter(MiningRound::cardMultiplier),
            ROUND_ADVANCEMENT_CODEC.optionalFieldOf("advancement",RoundAdvancement.EMPTY)
                    .forGetter(round -> new RoundAdvancement(round.progressionMultiplier(),round.synergyMultiplier(),round.activeSynergy()))
    ).apply(i, Profile::decodeRound));

    private static MiningRound decodeRound(String id, int mine, long startedAt, long endsAt, int capacity,
            double mineMultiplier, double equipmentMultiplier, Map<String,Integer> resources, int duration,
            long payout, boolean sold, String toolId, int toolLevel, double cardMultiplier, RoundAdvancement advancement) {
        return new MiningRound(id,mine,startedAt,endsAt,capacity,mineMultiplier,equipmentMultiplier,resources,
                duration,payout,sold,toolId,toolLevel,cardMultiplier,advancement.progressionMultiplier(),
                advancement.synergyMultiplier(),advancement.activeSynergy());
    }

    private static final Codec<Arsenal.ModuleSet> MODULE_SET_CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("head", "").forGetter(Arsenal.ModuleSet::head),
            Codec.STRING.optionalFieldOf("core", "").forGetter(Arsenal.ModuleSet::core),
            Codec.STRING.optionalFieldOf("socket", "").forGetter(Arsenal.ModuleSet::socket)
    ).apply(i, Arsenal.ModuleSet::new));
    private static final Codec<Arsenal> ARSENAL_CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.listOf(0, ToolModule.values().length).optionalFieldOf("blueprints", List.of())
                    .forGetter(arsenal -> arsenal.blueprints().stream().sorted().toList()),
            Codec.unboundedMap(Codec.STRING, MODULE_SET_CODEC).optionalFieldOf("installed", Map.of())
                    .forGetter(Arsenal::installed)
    ).apply(i, (blueprints, installed) -> new Arsenal(java.util.Set.copyOf(blueprints), installed)));
    private static final Codec<GearLoadout> GEAR_CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("selected", "").forGetter(GearLoadout::selected),
            Codec.unboundedMap(Codec.STRING, Codec.intRange(1, Gear.MAX_LEVEL))
                    .optionalFieldOf("levels", Map.of()).forGetter(GearLoadout::levels),
            ARSENAL_CODEC.optionalFieldOf("arsenal", Arsenal.EMPTY).forGetter(GearLoadout::arsenal)
    ).apply(i, GearLoadout::new));
    private static final Codec<br.com.mineflux.core.FluxBuilds.FluxBuild> FLUX_BUILD_CODEC =
            RecordCodecBuilder.create(i -> i.group(
                    Codec.BOOL.optionalFieldOf("saved", false).forGetter(br.com.mineflux.core.FluxBuilds.FluxBuild::saved),
                    Codec.STRING.optionalFieldOf("gear", "").forGetter(br.com.mineflux.core.FluxBuilds.FluxBuild::gearId),
                    Codec.STRING.listOf(0, CardAlbum.MAX_SLOTS).optionalFieldOf("deck", List.of())
                            .forGetter(br.com.mineflux.core.FluxBuilds.FluxBuild::deck)
            ).apply(i,br.com.mineflux.core.FluxBuilds.FluxBuild::new));
    public static final Codec<br.com.mineflux.core.FluxBuilds> BUILDS_CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.list(FLUX_BUILD_CODEC).optionalFieldOf("slots",List.of()).forGetter(br.com.mineflux.core.FluxBuilds::slots),
            Codec.LONG.optionalFieldOf("revision",0L).forGetter(br.com.mineflux.core.FluxBuilds::revision)
    ).apply(i,br.com.mineflux.core.FluxBuilds::new));

    public static final Codec<CardAlbum> CARDS = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(Codec.STRING,Codec.intRange(0,100000)).fieldOf("copies").forGetter(CardAlbum::copies),
            Codec.unboundedMap(Codec.STRING,Codec.intRange(1,5)).fieldOf("levels").forGetter(CardAlbum::levels),
            Codec.STRING.listOf().fieldOf("deck").forGetter(CardAlbum::deck),
            Codec.intRange(3,12).fieldOf("slots").forGetter(CardAlbum::slots),
            Codec.intRange(0,1000).fieldOf("packs").forGetter(CardAlbum::packs),
            Codec.LONG.fieldOf("revision").forGetter(CardAlbum::revision),
            Codec.STRING.listOf(0, 3).optionalFieldOf("pending", List.of()).forGetter(CardAlbum::pending),
            BUILDS_CODEC.optionalFieldOf("builds",br.com.mineflux.core.FluxBuilds.EMPTY)
                    .forGetter(CardAlbum::builds)
    ).apply(i,(copies,levels,deck,slots,packs,revision,pending,builds)->
            new CardAlbum(copies,levels,deck,slots,packs,revision,pending,builds)));

    private static final Codec<ProgressionData> PROGRESSION_CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(1, Integer.MAX_VALUE).fieldOf("level").forGetter(ProgressionData::level),
            Codec.LONG.fieldOf("experience").forGetter(ProgressionData::experience),
            Codec.intRange(0, Integer.MAX_VALUE).fieldOf("skillPoints").forGetter(ProgressionData::skillPoints),
            Codec.unboundedMap(Codec.STRING, Codec.intRange(0, 1)).fieldOf("skills").forGetter(ProgressionData::skills),
            Codec.unboundedMap(Codec.STRING, Codec.intRange(0, 20)).fieldOf("upgrades").forGetter(ProgressionData::upgrades)
    ).apply(i, ProgressionData::new));
    private static final Codec<Map<String, Long>> MASTERY_CODEC = Codec.unboundedMap(Codec.STRING, Codec.LONG);

    public Profile withCards(CardAlbum next,long cost) {
        return new Profile(coins-cost,visited,previousMode,returnDimension,returnX,returnY,returnZ,
                unlocked,tier,round,gear,next,progression,masteryBlocks,masteryOres,masteryFlux);
    }

    public static final Codec<Profile> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.optionalFieldOf("coins", 0L).forGetter(Profile::coins),
            Codec.BOOL.optionalFieldOf("visited", false).forGetter(Profile::visited),
            Codec.INT.optionalFieldOf("previousMode", -1).forGetter(Profile::previousMode),
            Codec.STRING.optionalFieldOf("returnDimension", "minecraft:overworld").forGetter(Profile::returnDimension),
            Codec.DOUBLE.optionalFieldOf("returnX", 0.0).forGetter(Profile::returnX),
            Codec.DOUBLE.optionalFieldOf("returnY", 0.0).forGetter(Profile::returnY),
            Codec.DOUBLE.optionalFieldOf("returnZ", 0.0).forGetter(Profile::returnZ),
            Codec.INT.optionalFieldOf("unlocked", 0).forGetter(Profile::unlocked),
            Codec.intRange(0, 10).optionalFieldOf("tier", 0).forGetter(Profile::tier),
            ROUND_CODEC.optionalFieldOf("round", MiningRound.EMPTY).forGetter(Profile::round),
            GEAR_CODEC.optionalFieldOf("gear", GearLoadout.EMPTY).forGetter(Profile::gear),
            CARDS.optionalFieldOf("fluxCards",CardAlbum.EMPTY).forGetter(Profile::cards),
            PROGRESSION_CODEC.optionalFieldOf("progression", ProgressionData.EMPTY).forGetter(Profile::progression),
            MASTERY_CODEC.optionalFieldOf("masteryBlocks", Map.of()).forGetter(Profile::masteryBlocks),
            MASTERY_CODEC.optionalFieldOf("masteryOres", Map.of()).forGetter(Profile::masteryOres),
            MASTERY_CODEC.optionalFieldOf("masteryFlux", Map.of()).forGetter(Profile::masteryFlux)
    ).apply(i, Profile::new));

    public Profile withCoins(long value) {
        return new Profile(value, visited, previousMode, returnDimension, returnX, returnY, returnZ, unlocked, tier, round, gear, cards, progression, masteryBlocks, masteryOres, masteryFlux);
    }

    public Profile withVisited() {
        return new Profile(coins, true, previousMode, returnDimension, returnX, returnY, returnZ, unlocked, tier, round, gear, cards, progression, masteryBlocks, masteryOres, masteryFlux);
    }

    public Profile withPreviousMode(int mode) {
        return new Profile(coins, visited, mode, returnDimension, returnX, returnY, returnZ, unlocked, tier, round, gear, cards, progression, masteryBlocks, masteryOres, masteryFlux);
    }

    public Profile withReturn(String dimension, double x, double y, double z) {
        return new Profile(coins, visited, previousMode, dimension, x, y, z, unlocked, tier, round, gear, cards, progression, masteryBlocks, masteryOres, masteryFlux);
    }

    public Profile withUnlocked(int mask) {
        return new Profile(coins, visited, previousMode, returnDimension, returnX, returnY, returnZ, mask, tier, round, gear, cards, progression, masteryBlocks, masteryOres, masteryFlux);
    }

    public Profile withRound(MiningRound value) {
        return new Profile(coins, visited, previousMode, returnDimension, returnX, returnY, returnZ, unlocked, tier, value, gear, cards, progression, masteryBlocks, masteryOres, masteryFlux);
    }

    public Profile upgraded(long cost) {
        return new Profile(coins - cost, visited, previousMode, returnDimension, returnX, returnY, returnZ, unlocked, tier + 1, round, gear, cards, progression, masteryBlocks, masteryOres, masteryFlux);
    }

    public Profile withGear(GearLoadout loadout, long cost) {
        return new Profile(coins - cost, visited, previousMode, returnDimension, returnX, returnY, returnZ,
                unlocked, tier, round, loadout, cards, progression, masteryBlocks, masteryOres, masteryFlux);
    }

    public Profile withMastery(GearLoadout loadout, java.util.Map<String, Long> blocks,
                               java.util.Map<String, Long> ores, java.util.Map<String, Long> flux) {
        return new Profile(coins, visited, previousMode, returnDimension, returnX, returnY, returnZ,
                unlocked, tier, round, loadout, cards, progression, blocks, ores, flux);
    }

    public Profile withProgression(ProgressionData value) {
        return new Profile(coins, visited, previousMode, returnDimension, returnX, returnY, returnZ,
                unlocked, tier, round, gear, cards, value, masteryBlocks, masteryOres, masteryFlux);
    }

    public static Profile of(ServerPlayer player) {
        return ProfileStore.load(player);
    }

    public static void save(ServerPlayer player, Profile profile) {
        ProfileStore.write(player, profile);
        sync(player);
    }

    public static void sync(ServerPlayer player) {
        Profile profile=of(player);
        PacketDistributor.sendToPlayer(player, new Network.ProfileSync(profile.coins(), profile.unlocked(),
                profile.progression().level(),profile.progression().experience(),
                profile.progression().experienceForNextLevel(),profile.progression().skillPoints()));
    }
}

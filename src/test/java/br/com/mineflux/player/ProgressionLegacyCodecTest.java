package br.com.mineflux.player;

import br.com.mineflux.core.ProgressionCatalog;
import br.com.mineflux.core.ProgressionData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;

import java.util.Map;

/** Usa o codec real do perfil com NBT sintético: nenhuma pasta de mundo é consultada. */
public final class ProgressionLegacyCodecTest {
    private ProgressionLegacyCodecTest() {}

    private static CompoundTag encode(Profile profile) {
        return (CompoundTag) Profile.CODEC.encodeStart(NbtOps.INSTANCE, profile).getOrThrow();
    }

    private static Profile decode(CompoundTag tag) {
        return Profile.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        var opaque = Map.of("future_opaque", 1, "future_zero", 0);
        var upgrades = Map.of("bag_capacity", 2);
        var expected = Profile.EMPTY.withCoins(6543).withProgression(
                new ProgressionData(5, 71, 2, Map.of("speed_1", 1, "future_opaque", 1, "future_zero", 0), upgrades));

        // Escreve a forma antiga no TAG, não no construtor que já a normalizaria.
        var legacy = encode(expected);
        legacy.getCompound("progression").getCompound("skills").putInt("fortune_1", 0);
        var untouched = legacy.copy();
        var loaded = decode(legacy);
        require(untouched.equals(legacy), "ler o save não deve modificar o NBT de origem");
        require(loaded.equals(expected), "rank zero deve ser equivalente a uma chave ausente");
        require(decode(encode(loaded)).equals(expected), "reescrita alterou o perfil normalizado");
        var state = loaded.progression();
        require(state.learnedSkillCount() == 1 && state.skillRank("speed_1") == 1
                        && state.nodesIn(ProgressionCatalog.Path.FORTUNE) == 0
                        && state.skillBonus(ProgressionCatalog.Effect.FORTUNE) == 0,
                "a leitura concedeu ou removeu um talento");
        require(ProgressionCatalog.resetCost(state) == ProgressionCatalog.resetCost(5, 1),
                "preço precisa contar só o nó aprendido");

        var after = loaded.withProgression(state.resetSkills());
        var reloaded = decode(encode(after));
        var expectedAfter = expected.withProgression(new ProgressionData(5, 71, 3, opaque, upgrades));
        require(reloaded.equals(expectedAfter), "reembolso duplicado ou perda de saldo, XP, melhorias ou IDs futuros");
        require(reloaded.progression().resetSkills().equals(reloaded.progression()),
                "um segundo reset após recarregar o perfil não deve dar pontos");
        require(decode(encode(Profile.EMPTY)).equals(Profile.EMPTY), "perfil novo não deve ganhar progressão");
        System.out.println("Progressão: NBT real validou rank zero legado, perfil novo e reabertura após redistribuir.");
    }
}

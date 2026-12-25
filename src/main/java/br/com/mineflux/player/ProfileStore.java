package br.com.mineflux.player;

import br.com.mineflux.registry.ModContent;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.channels.FileChannel;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

/** Uma única substituição atômica persiste saldo, rodada, recibo e melhorias juntos. */
final class ProfileStore {
    private static final Map<ServerPlayer, Profile> CACHE = new WeakHashMap<>();

    static Profile load(ServerPlayer player) {
        return CACHE.computeIfAbsent(player, ProfileStore::read);
    }

    private static Profile read(ServerPlayer player) {
        try {
            CompoundTag tag = NbtIo.readCompressed(path(player), NbtAccounter.create(1_048_576));
            return Profile.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
        } catch (NoSuchFileException e) {
            return player.getData(ModContent.PROFILE);
        } catch (IOException e) {
            throw new UncheckedIOException("Falha ao ler perfil MineFlux de " + player.getUUID(), e);
        }
    }

    static void write(ServerPlayer player, Profile profile) {
        if(!br.com.mineflux.hub.LegacyMaintenanceFence.actor(player))throw new IllegalStateException("MineFlux exclusive maintenance: profile write refused");
        if (profile.equals(load(player))) return;
        Path target = path(player);
        try {
            Files.createDirectories(target.getParent());
            Path temporary = Files.createTempFile(target.getParent(), "profile-", ".tmp");
            try {
                CompoundTag tag = (CompoundTag) Profile.CODEC.encodeStart(NbtOps.INSTANCE, profile).getOrThrow();
                NbtIo.writeCompressed(tag, temporary);
                try (FileChannel file = FileChannel.open(temporary, StandardOpenOption.WRITE)) {
                    file.force(true);
                }
                try {
                    Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Falha ao salvar perfil MineFlux de " + player.getUUID(), e);
        }
        CACHE.put(player, profile);
        player.setData(ModContent.PROFILE, profile);
    }

    private static Path path(ServerPlayer player) {
        return player.server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve("mineflux")
                .resolve(player.getUUID() + ".dat");
    }

    private ProfileStore() {}
}

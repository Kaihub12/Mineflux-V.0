package br.com.mineflux.mine;

import br.com.mineflux.core.MineLayout.Mine;
import br.com.mineflux.core.MineTheme;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** Assinatura de entrada por mina: um único som no canal Ambiente e um rótulo discreto. */
final class MineArrival {
    record Cue(SoundEvent event, float volume, float pitch) {}

    static Cue cue(Mine mine) {
        return switch(mine) {
            case IRON -> new Cue(SoundEvents.ANVIL_USE,.34F,.72F);
            case CRYSTAL -> new Cue(SoundEvents.AMETHYST_BLOCK_CHIME,.45F,1.18F);
            case MAGMA -> new Cue(SoundEvents.FIRECHARGE_USE,.38F,.69F);
            case GLACIAL -> new Cue(SoundEvents.GLASS_HIT,.54F,.82F);
            case RADIOACTIVE -> new Cue(SoundEvents.RESPAWN_ANCHOR_CHARGE,.30F,1.12F);
            case ABYSSAL -> new Cue(SoundEvents.NOTE_BLOCK_BASS.value(),.35F,.76F);
            case COSMIC -> new Cue(SoundEvents.BEACON_POWER_SELECT,.34F,1.31F);
            case FLUX -> new Cue(SoundEvents.PORTAL_TRAVEL,.24F,.66F);
        };
    }

    static void play(ServerPlayer player, Mine mine) {
        var theme=MineTheme.of(mine);
        var cue=cue(mine);
        player.playNotifySound(cue.event(),SoundSource.AMBIENT,cue.volume(),cue.pitch());
        String key="mine.mineflux.arrival.workface."+theme.key;
        player.displayClientMessage(Component.translatable(key)
                .withStyle(style->style.withColor(theme.color & 0xFFFFFF)),true);
    }
    private MineArrival(){}
}

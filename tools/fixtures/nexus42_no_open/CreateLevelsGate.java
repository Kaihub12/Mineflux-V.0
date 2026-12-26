package br.com.mineflux.noopenqa.mixin;

import br.com.mineflux.noopenqa.NoOpenWitness;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.progress.ChunkProgressListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Proof at the precise method that creates ServerLevel(s), before the original first opcode. */
@Mixin(MinecraftServer.class)
public abstract class CreateLevelsGate {
    @Inject(method="createLevels(Lnet/minecraft/server/level/progress/ChunkProgressListener;)V",
            at=@At("HEAD"),require=1)
    private void mineflux_noopen_atHead(ChunkProgressListener listener, CallbackInfo ci) {
        NoOpenWitness.beforeLevels((MinecraftServer)(Object)this);
    }
}

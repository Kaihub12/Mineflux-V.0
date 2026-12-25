package br.com.mineflux.mixin.server;

import br.com.mineflux.hub.LegacyMaintenanceFence;
import com.mojang.authlib.GameProfile;
import java.net.SocketAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Before Vanilla/NeoForge admits an actor, and before any profile or player creation. */
@Mixin(PlayerList.class)
abstract class PlayerListAdmissionMixin {
    @Shadow @Final private MinecraftServer server;
    @Inject(method="canPlayerLogin(Ljava/net/SocketAddress;Lcom/mojang/authlib/GameProfile;)Lnet/minecraft/network/chat/Component;",
            at=@At("HEAD"),cancellable=true,require=1)
    private void mineflux$holdAdmission(SocketAddress address,GameProfile profile,CallbackInfoReturnable<Component> ret){
        if(!LegacyMaintenanceFence.admit(server))ret.setReturnValue(LegacyMaintenanceFence.deniedLogin());
    }
}

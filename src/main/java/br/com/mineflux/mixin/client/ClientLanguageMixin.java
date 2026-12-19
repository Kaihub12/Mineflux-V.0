package br.com.mineflux.mixin.client;

import br.com.mineflux.client.MineFluxLocale;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Completa o catálogo ANTES de o LanguageManager entregá-lo a I18n, Components e busca. Apenas cliente. */
@Mixin(ClientLanguage.class)
abstract class ClientLanguageMixin {
    @Shadow @Final @Mutable private Map<String,String> storage;
    // Campo adicionado pelo NeoForge 21.1 para traduções que contêm componentes.
    @Shadow(remap = false) @Final @Mutable private Map<String,Component> componentStorage;

    @Inject(method = "loadFrom", at = @At("RETURN"))
    private static void mineflux$load(ResourceManager manager, List<String> vanillaLanguages, boolean rtl,
                                      CallbackInfoReturnable<ClientLanguage> cir) {
        MineFluxLocale.Overlay overlay = MineFluxLocale.overlay(manager);
        if (!overlay.texts().isEmpty())
            ((ClientLanguageMixin)(Object)cir.getReturnValue()).mineflux$overlay(overlay);
    }

    @Unique
    private void mineflux$overlay(MineFluxLocale.Overlay overlay) {
        var text = new HashMap<>(storage);
        text.putAll(overlay.texts());
        storage = Map.copyOf(text);
        var rich = new HashMap<>(componentStorage);
        overlay.texts().keySet().forEach(rich::remove);
        rich.putAll(overlay.rich());
        componentStorage = Map.copyOf(rich);
    }
}

package br.com.mineflux.client;

import br.com.mineflux.core.InterfaceLanguage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.fml.loading.FMLPaths;

/** Seleção local ao cliente; o servidor continua enviando Components traduzíveis normalmente. */
public final class MineFluxLocale {
    private static final System.Logger LOG = System.getLogger("MineFlux/Idioma");
    private static final Path FILE = FMLPaths.CONFIGDIR.get().resolve("mineflux-language.txt");
    private static volatile InterfaceLanguage selected = read();

    private MineFluxLocale() {}
    private static InterfaceLanguage read() {
        try { return InterfaceLanguage.read(FILE); }
        catch (IOException error) {
            LOG.log(System.Logger.Level.WARNING, "Não foi possível ler o idioma do MineFlux; usando PT-BR.", error);
            return InterfaceLanguage.PT_BR;
        }
    }
    public static String code() { return selected.code; }
    public static Locale locale() { return selected.locale; }
    static String optionKey() { return "gui.mineflux.locale." + code(); }

    static boolean toggle(Minecraft mc) {
        InterfaceLanguage next = selected.other();
        try { next.write(FILE); }
        catch (IOException error) {
            LOG.log(System.Logger.Level.WARNING, "Não foi possível salvar o idioma do MineFlux.", error);
            return false;
        }
        selected = next;
        // A mesma troca de catálogo do cliente invalida o cache de Component e preserva
        // o idioma do Minecraft. Não recarrega texturas/modelos nem escreve options.txt.
        mc.getLanguageManager().onResourceManagerReload(mc.getResourceManager());
        return true;
    }

    public record Overlay(Map<String,String> texts, Map<String,Component> rich) {}
    /** Só lê mineflux:lang, na ordem dos packs; uma tradução simples remove um componente rico anterior. */
    public static Overlay overlay(ResourceManager manager) {
        String code = code();
        var file = ResourceLocation.fromNamespaceAndPath("mineflux", "lang/" + code + ".json");
        Map<String,String> texts = new HashMap<>();
        Map<String,Component> rich = new HashMap<>();
        for (var resource : manager.getResourceStack(file)) {
            try (var stream = resource.open()) {
                Map<String,String> layer = new HashMap<>();
                Map<String,Component> components = new HashMap<>();
                Language.loadFromJson(stream, (key, value) -> {
                    if (InterfaceLanguage.owns(key)) layer.put(key, value);
                }, (key, value) -> {
                    if (InterfaceLanguage.owns(key)) components.put(key, value);
                });
                layer.keySet().forEach(rich::remove);
                texts.putAll(layer);
                rich.putAll(components);
            } catch (RuntimeException | IOException error) {
                LOG.log(System.Logger.Level.WARNING, "Ignorando arquivo de idioma inválido em " + resource.sourcePackId(), error);
            }
        }
        return new Overlay(texts,rich);
    }
}

package br.com.mineflux.player;

import br.com.mineflux.core.Arsenal;
import br.com.mineflux.core.CardAlbum;
import br.com.mineflux.core.FluxBuilds;
import br.com.mineflux.core.Gear;
import br.com.mineflux.core.GearLoadout;
import br.com.mineflux.core.ToolModule;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import java.util.List;
import java.util.Map;

/** Testa o codec usado no perfil e no pacote do Curador com a DataFixerUpper do jogo. */
public final class FluxBuildCodecTest {
    private FluxBuildCodecTest() {}

    private static FluxBuilds decode(String json) { return decode(JsonParser.parseString(json)); }
    private static FluxBuilds decode(JsonElement value) {
        return FluxBuildPresetCodec.BUILDS.parse(JsonOps.INSTANCE,value).getOrThrow();
    }
    private static JsonElement encode(FluxBuilds builds) {
        return FluxBuildPresetCodec.BUILDS.encodeStart(JsonOps.INSTANCE,builds).getOrThrow();
    }
    private static void check(boolean condition,String msg) { if(!condition) throw new AssertionError(msg); }

    public static void main(String[] args) {
        var gear=Gear.INDUSTRIAL;
        var arsenal=Arsenal.EMPTY.unlock(ToolModule.OVERCLOCK_CORE).install(gear,ToolModule.OVERCLOCK_CORE);
        var with=new GearLoadout(gear.id,Map.of(gear.id,1),arsenal);
        var album=new CardAlbum(Map.of("fortune",1),Map.of(),List.of("fortune"),3,1,0);
        var empty=with.withArsenal(arsenal.remove(gear,ToolModule.Slot.CORE));
        var presets=FluxBuilds.EMPTY.save(0,with,album,0).save(1,empty,album,1);
        var persisted=encode(presets);
        var entries=persisted.getAsJsonObject().getAsJsonArray("slots");
        check(entries.get(1).getAsJsonObject().get("modules").getAsJsonObject().isEmpty(),
                "preset vazio grava modules:{} em vez de omitir campo");
        var loaded=decode(persisted);
        check(loaded.equals(presets)&&loaded.apply(1,with,album,3,2).gear().arsenal().equipped(gear).empty(),
                "round-trip de configuração completa e vazia");

        String save="{\"slots\":[{\"saved\":true,\"gear\":\"industrial_pickaxe\",\"deck\":[\"fortune\"]%s}]}";
        var legacy=decode(save.formatted(""));
        check(legacy.at(0).modules().isEmpty()&&legacy.apply(0,with,album,3,0).gear().arsenal()==arsenal
                &&!encode(legacy).getAsJsonObject().getAsJsonArray("slots").get(0).getAsJsonObject().has("modules"),
                "campo ausente continua legado, até depois de regravar");

        for(String payload:List.of("27","[]","{\"head\":7}","{\"head\":\"value_core\"}",
                "{\"core\":\"falso\"}","{\"core\":\"value_core\"}")) {
            var bad=decode(save.formatted(",\"modules\":"+payload));
            check(bad.at(0).modules().isPresent()&&bad.apply(0,with,album,3,0)==null,
                    "preset inválido preserva os demais slots, mas não se aplica: "+payload);
            check(decode(encode(bad)).apply(0,with,album,3,0)==null,
                    "regravar um preset inválido não o torna aplicável: "+payload);
        }
        System.out.println("Presets: DFU/JsonOps validou round-trip, legado, vazio explícito, posse e seis snapshots inválidos.");
    }
}

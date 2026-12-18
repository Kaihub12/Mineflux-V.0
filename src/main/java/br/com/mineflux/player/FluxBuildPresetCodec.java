package br.com.mineflux.player;

import br.com.mineflux.core.CardAlbum;
import br.com.mineflux.core.FluxBuilds;
import br.com.mineflux.core.FluxBuilds.FluxBuild;
import br.com.mineflux.core.FluxBuilds.ModuleSnapshot;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;

/** Mesmo formato para persistência do perfil e visualização do álbum. */
final class FluxBuildPresetCodec {
    private static final Codec<ModuleSnapshot> FIELDS = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("head", "").forGetter(ModuleSnapshot::head),
            Codec.STRING.optionalFieldOf("core", "").forGetter(ModuleSnapshot::core),
            Codec.STRING.optionalFieldOf("socket", "").forGetter(ModuleSnapshot::socket)
    ).apply(i, ModuleSnapshot::new));

    // Dado presente mas malformado não é legado nem esvazia a configuração;
    // o slot fica inválido sem impedir a leitura do álbum e do restante do perfil.
    private static final Codec<ModuleSnapshot> MODULES = Codec.either(FIELDS, Codec.PASSTHROUGH)
            .xmap(value -> value.map(snapshot -> snapshot, ignored -> ModuleSnapshot.INVALID), Either::left);

    private static final Codec<FluxBuild> SLOT = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.optionalFieldOf("saved", false).forGetter(FluxBuild::saved),
            Codec.STRING.optionalFieldOf("gear", "").forGetter(FluxBuild::gearId),
            Codec.STRING.listOf(0, CardAlbum.MAX_SLOTS).optionalFieldOf("deck", List.of()).forGetter(FluxBuild::deck),
            MODULES.optionalFieldOf("modules").forGetter(FluxBuild::modules)
    ).apply(i, FluxBuild::new));

    static final Codec<FluxBuilds> BUILDS = RecordCodecBuilder.create(i -> i.group(
            Codec.list(SLOT).optionalFieldOf("slots", List.of()).forGetter(FluxBuilds::slots),
            Codec.LONG.optionalFieldOf("revision", 0L).forGetter(FluxBuilds::revision)
    ).apply(i, FluxBuilds::new));

    private FluxBuildPresetCodec() {}
}

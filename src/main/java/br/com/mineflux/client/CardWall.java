package br.com.mineflux.client;

import br.com.mineflux.core.CardAlbum;
import br.com.mineflux.core.FluxCard;
import br.com.mineflux.core.ArcanaPavilion;
import br.com.mineflux.core.ArcanaPedestalFlow;
import br.com.mineflux.core.ArcanaDeckPreview;
import br.com.mineflux.hub.HubManager;
import br.com.mineflux.net.Curator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;

/** Private, client-side projections. Right-clicks hit the three physical pedestals. */
final class CardWall {
    private static final int[] COLORS = {0xD9ECFF, 0x87F8A9, 0x77CFFF, 0xD4A9FF, 0xFFD787, 0xFF97B8, 0x93F8F9};
    private static final Display.TextDisplay[] CARDS = new Display.TextDisplay[3];
    private static final Display.ItemDisplay[] ART = new Display.ItemDisplay[3];
    private static Curator.View view;
    private static ClientLevel level;
    private static List<String> choices = List.of();
    private static int displayedPacks = -1;
    private static long clientTicks, revealAt;
    private static int previewSlot = -1;
    private static Component previewKey, previewHint;

    private static ArcanaPedestalFlow.Decision decision(int slot) {
        var mining=ClientHandlers.mining;
        boolean editable=mining!=null?!mining.round().active():view!=null&&view.editable();
        return ArcanaPedestalFlow.inspect(slot,view==null?null:view.album(),editable,ClientHandlers.coins,clientTicks-revealAt);
    }

    static Component hint(int slot,Minecraft mc) {
        var key=mc.options.keyUse.getTranslatedKeyMessage();
        var d=decision(slot);
        return switch(d.cue()){
            case NONE -> null;
            case SYNCING -> Component.translatable("wall.mineflux.syncing");
            case ROUND_ACTIVE -> Component.translatable("wall.mineflux.round_active");
            case CENTER_ONLY -> Component.translatable("wall.mineflux.center_only");
            case OPEN_PACK -> Component.translatable("wall.mineflux.open",key);
            case BUY_DRAW -> Component.translatable("wall.mineflux.buy",key,d.value());
            case SHORT_COINS -> Component.translatable("wall.mineflux.need_coins",d.value());
            case REVEALING -> Component.translatable("wall.mineflux.revealing");
            case CHOOSE -> choiceHint(slot, key, d.value());
        };
    }

    private static Component choiceHint(int slot, Component key, long choice) {
        if(previewSlot==slot&&key.equals(previewKey))return previewHint;
        var album=view.album();
        var card=FluxCard.byId(album.pending().get(slot));
        var p=ArcanaDeckPreview.redeem(album,card,view.maxSlots());
        if(p.operation()==ArcanaDeckPreview.Operation.UNCHANGED || card==null)
            return ArcanaPreviewText.t("unavailable");
        var hint=Component.translatable("wall.mineflux.choose",key,choice)
                .append(" · ").append(ArcanaText.name(card))
                .append("\n").append(ArcanaPreviewText.action(p))
                .append(" · ").append(ArcanaPreviewText.occupancy(p));
        if(p.changesDeck()){
            var deltas=ArcanaDeckPreview.compare(p);
            var delta=deltas.stream().filter(ArcanaDeckPreview.Delta::changes).findFirst();
            if(delta.isPresent())hint.append("\n").append(ArcanaPreviewText.metric(delta.get()));
            else if(!deltas.isEmpty())hint.append("\n").append(ArcanaPreviewText.t("same_metrics"));
        }
        hint.append("\n").append(Component.translatable("wall.mineflux.choice_aspect"));
        previewSlot=slot;
        previewKey=key;
        previewHint=hint;
        return hint;
    }

    static void click(int slot) {
        var action=decision(slot).action();
        if(action==null || view==null)return;
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                new Curator.Request(action.ordinal(),slot,view.album().revision()));
    }

    static CardAlbum album(){return view==null?null:view.album();}

    static void receive(Curator.View next) {
        // Mudar de câmera, distância ou tela não recomeça a escolha já sincronizada.
        if(view==null || !view.album().pending().equals(next.album().pending()))revealAt=clientTicks;
        view=next;
        previewSlot=-1;
        ArcanaReveal.albumUpdated(next.album());
    }

    static void clear() {
        removeCards();
        ArcanaReveal.clear();
        level = null;
        view = null;
        clientTicks=revealAt=0;
        choices=List.of();
        previewSlot=-1;
        previewKey=previewHint=null;
    }

    private static void removeCards() {
        for (int i = 0; i < CARDS.length; i++) {
            if (CARDS[i] != null) CARDS[i].discard();
            CARDS[i] = null;
            if (ART[i] != null) ART[i].discard();
            ART[i] = null;
        }
        displayedPacks = -1;
    }

    static void tick(Minecraft mc) {
        clientTicks++;
        if (mc.level != level) {
            removeCards();
            level = mc.level;
        }
        var center=ArcanaPavilion.drawStands().get(1);
        if (view == null || level == null || mc.player == null || level.dimension() != HubManager.HUB
                || mc.player.distanceToSqr(center.x()+.5,center.y(),center.z()+.5) > 144) {
            if (displayedPacks >= 0) removeCards();
            return;
        }
        var album = view.album();
        if (displayedPacks != album.packs() || !choices.equals(album.pending())) {
            removeCards();
            displayedPacks = album.packs();
            choices = album.pending();
            if (choices.isEmpty()) {
                add(1, Component.translatable("wall.mineflux.title").withColor(0xD4A9FF)
                        .append(Component.literal("\n"))
                        .append(album.packs() > 0 ? Component.translatable("wall.mineflux.open", mc.options.keyUse.getTranslatedKeyMessage())
                                : Component.translatable("wall.mineflux.buy", mc.options.keyUse.getTranslatedKeyMessage(), CardAlbum.PACK_COST)));
            }
        }
        for (int slot = 0; slot < 3; slot++) {
            long age=clientTicks-revealAt-slot*5L;
            if (!choices.isEmpty() && slot < choices.size() && age >= 0 && CARDS[slot] == null) {
                FluxCard card = FluxCard.byId(choices.get(slot));
                if (card != null) {
                    addArt(slot, card);
                    add(slot,Component.translatable("wall.mineflux.option_name",slot+1,ArcanaText.name(card))
                            .append("\n").append(ArcanaText.rarity(card.rarity)).append(" · ")
                            .append(ArcanaText.ability(card)).withColor(COLORS[card.rarity]));
                }
            }
            if (CARDS[slot] != null) {
                double rise = choices.isEmpty() ? 0 : Math.min(1.0, Math.max(0.0, age / 10.0));
                var stand=ArcanaPavilion.drawStands().get(slot);
                double x=stand.projectionX(),z=stand.projectionZ();
                double y=stand.y()+(choices.isEmpty()?1.15:.70)+.20*rise+.075*Mth.sin(level.getGameTime()*.12F+slot);
                CARDS[slot].setPos(x, y, z);
                if (ART[slot] != null) ART[slot].setPos(x, y + 1.16, z);
            }
        }
    }

    private static CompoundTag projectionStyle() {
        CompoundTag style = new CompoundTag();
        style.putString("billboard", "vertical");
        style.putFloat("view_range", 0.3F);
        CompoundTag brightness = new CompoundTag();
        brightness.putInt("sky", 15);
        brightness.putInt("block", 15);
        style.put("brightness", brightness);
        return style;
    }

    private static void addArt(int slot, FluxCard card) {
        var art = new Display.ItemDisplay(EntityType.ITEM_DISPLAY, level);
        var stack = new net.minecraft.world.item.ItemStack(br.com.mineflux.registry.ModContent.CARD_PROJECTION.get());
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA,
                new net.minecraft.world.item.component.CustomModelData(card.ordinal() + 1));
        CompoundTag style = projectionStyle();
        style.put("item", stack.save(level.registryAccess()));
        style.putString("item_display", "fixed");
        art.load(style);
        art.setId(-art.getId());
        var stand=ArcanaPavilion.drawStands().get(slot);
        art.setPos(stand.projectionX(),stand.y()+1.5,stand.projectionZ());
        level.addEntity(art);
        ART[slot] = art;
    }

    private static void add(int slot, Component text) {
        Display.TextDisplay card = new Display.TextDisplay(EntityType.TEXT_DISPLAY, level);
        CompoundTag style = projectionStyle();
        style.putString("id", "minecraft:text_display");
        style.putString("text", Component.Serializer.toJson(text, level.registryAccess()));
        style.putInt("line_width", 112);
        style.putString("alignment", "center");
        var transform = new com.mojang.math.Transformation(null, null, new org.joml.Vector3f(0.58F), null);
        style.put("transformation", com.mojang.math.Transformation.EXTENDED_CODEC
                .encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, transform).getOrThrow());
        style.putInt("background", 0xEC211331);
        style.putBoolean("shadow", true);
        card.load(style);
        card.setId(-card.getId());
        var stand=ArcanaPavilion.drawStands().get(slot);
        card.setPos(stand.projectionX(),stand.y()+1,stand.projectionZ());
        level.addEntity(card);
        CARDS[slot] = card;
    }

    private CardWall() {}
}

package br.com.mineflux.client;

import br.com.mineflux.core.CardAlbum;
import br.com.mineflux.core.FluxCard;
import br.com.mineflux.core.HubLayout;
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

/** Private, client-side projections. Right-clicks hit the physical wall behind them. */
final class CardWall {
    private static final int[] COLORS = {0xD9ECFF, 0x87F8A9, 0x77CFFF, 0xD4A9FF, 0xFFD787, 0xFF97B8, 0x93F8F9};
    private static final Display.TextDisplay[] CARDS = new Display.TextDisplay[3];
    private static final Display.ItemDisplay[] ART = new Display.ItemDisplay[3];
    private static Curator.View view;
    private static ClientLevel level;
    private static List<String> choices = List.of();
    private static int displayedPacks = -1;
    private static long revealTime;

    static boolean choosing() {
        return view != null && !view.album().pending().isEmpty();
    }

    static void click(int slot) {
        if (view == null) return;
        if (choosing() && level!=null && level.getGameTime()-revealTime<20) { revealTime=level.getGameTime()-40; return; }
        var action = choosing() ? CardAlbum.Action.CHOOSE : CardAlbum.Action.OPEN;
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                new Curator.Request(action.ordinal(), slot, view.album().revision()));
    }

    static void receive(Curator.View next) {
        view = next;
    }

    static void clear() {
        removeCards();
        level = null;
        view = null;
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
        if (mc.level != level) {
            removeCards();
            level = mc.level;
        }
        if (view == null || level == null || mc.player == null || level.dimension() != HubManager.HUB
                || mc.player.distanceToSqr(HubLayout.CARD_WALL_X + 0.5, HubLayout.CARD_WALL_Y, HubLayout.CARD_WALL_Z) > 144) {
            if (displayedPacks >= 0) removeCards();
            return;
        }
        var album = view.album();
        if (displayedPacks != album.packs() || !choices.equals(album.pending())) {
            removeCards();
            displayedPacks = album.packs();
            choices = album.pending();
            revealTime = level.getGameTime();
            if (choices.isEmpty()) {
                add(1, Component.translatable("wall.mineflux.title").withColor(0xD4A9FF)
                        .append(Component.literal("\n"))
                        .append(album.packs() > 0 ? Component.translatable("wall.mineflux.open", mc.options.keyUse.getTranslatedKeyMessage())
                                : Component.translatable("wall.mineflux.buy", mc.options.keyUse.getTranslatedKeyMessage(), CardAlbum.PACK_COST)));
            }
        }
        for (int slot = 0; slot < 3; slot++) {
            long age = level.getGameTime() - revealTime - slot * 5L;
            if (!choices.isEmpty() && slot < choices.size() && age >= 0 && CARDS[slot] == null) {
                FluxCard card = FluxCard.byId(choices.get(slot));
                if (card != null) {
                    addArt(slot, card);
                    add(slot, Component.literal(card.numeral+" · "+card.title + "\n" + FluxCard.RARITIES[card.rarity] + " · " + card.ability + " ×"
                            + RoundScreen.multiplier(card.factor(album.level(card)))).withColor(COLORS[card.rarity]));
                }
            }
            if (CARDS[slot] != null) {
                double rise = choices.isEmpty() ? 0 : Math.min(1.0, Math.max(0.0, age / 10.0));
                double x = HubLayout.CARD_WALL_X + 1.5 * (slot - 1) + 0.5;
                double y = HubLayout.CARD_WALL_Y - 1 + (choices.isEmpty() ? 1.95 : 1.34) + 0.20 * rise + 0.075 * Mth.sin(level.getGameTime() * 0.12F + slot);
                double z = HubLayout.CARD_WALL_Z - 0.50;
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
        art.setPos(HubLayout.CARD_WALL_X + 1.5 * (slot - 1) + 0.5, HubLayout.CARD_WALL_Y + 1.5, HubLayout.CARD_WALL_Z - 0.5);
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
        card.setPos(HubLayout.CARD_WALL_X + 1.5 * (slot - 1) + 0.5, HubLayout.CARD_WALL_Y + 1, HubLayout.CARD_WALL_Z - 0.65);
        level.addEntity(card);
        CARDS[slot] = card;
    }

    private CardWall() {}
}

package br.com.mineflux.item;

import br.com.mineflux.mine.MineManager;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.level.Level;

/** Picareta emprestada: inquebrável e só existe dentro das minas. */
public class ServicePickaxe extends PickaxeItem {
    public ServicePickaxe() {
        super(Tiers.DIAMOND, new Item.Properties()
                .attributes(PickaxeItem.createAttributes(Tiers.DIAMOND, 1.0F, -2.8F))
                .component(DataComponents.UNBREAKABLE, new Unbreakable(false)));
    }

    public static final String ROUND = "mineflux_round";

    public static ItemStack bind(ItemStack stack, String roundId) {
        CompoundTag data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        data.putString(ROUND, roundId);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        return stack;
    }

    public static boolean belongsTo(ItemStack stack, String roundId) {
        return stack.getItem() instanceof ServicePickaxe && !roundId.isEmpty()
                && roundId.equals(stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString(ROUND));
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (entity instanceof ServerPlayer player && !MineManager.validLoan(player, stack)) stack.setCount(0);
    }
}

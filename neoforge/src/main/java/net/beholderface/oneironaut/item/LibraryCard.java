package net.beholderface.oneironaut.item;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.item.IotaHolderItem;
import at.petrak.hexcasting.common.lib.HexDataComponents;
import net.beholderface.oneironaut.casting.iotatypes.DimIota;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.function.Consumer;

public final class LibraryCard extends Item implements IotaHolderItem {
    public LibraryCard(Properties properties) { super(properties); }

    @Override public @Nullable DimIota readIota(ItemStack stack) {
        return IotaHolderItem.super.readIota(stack) instanceof DimIota address ? address : null;
    }

    @Override public boolean writeable(ItemStack stack) { return true; }

    @Override public boolean canWrite(ItemStack stack, @Nullable Iota datum) {
        return datum == null || datum instanceof DimIota;
    }

    @Override public void writeDatum(ItemStack stack, @Nullable Iota datum) {
        if (datum == null) stack.remove(HexDataComponents.IOTA_HOLDER_IOTA.get());
        else if (datum instanceof DimIota) stack.set(HexDataComponents.IOTA_HOLDER_IOTA.get(), datum);
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                         Consumer<Component> tooltip, TooltipFlag flag) {
        var lines = new ArrayList<Component>();
        IotaHolderItem.appendHoverText(this, stack, lines, flag);
        lines.forEach(tooltip);
    }

    public static ServerLevel lookupLevel(CastingEnvironment env, ServerLevel local) {
        if (!(env.getCastingEntity() instanceof ServerPlayer player)) return local;
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            var target = resolve(inventory.getItem(i), local);
            if (target != null) return target;
        }
        var offhand = resolve(player.getOffhandItem(), local);
        return offhand == null ? local : offhand;
    }

    private static @Nullable ServerLevel resolve(ItemStack stack, ServerLevel local) {
        if (!(stack.getItem() instanceof LibraryCard card)) return null;
        var address = card.readIota(stack);
        return address == null ? null : address.toWorld(local.getServer());
    }
}

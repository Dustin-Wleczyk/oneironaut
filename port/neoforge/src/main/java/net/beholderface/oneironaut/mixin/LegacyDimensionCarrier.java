package net.beholderface.oneironaut.mixin;

import at.petrak.hexcasting.common.items.storage.ItemFocus;
import at.petrak.hexcasting.common.lib.HexDataComponents;
import net.beholderface.oneironaut.casting.iotatypes.DimIota;
import net.beholderface.oneironaut.item.LibraryCard;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.util.Unit;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemStack.class)
abstract class LegacyDimensionCarrier {
    @Inject(method = "<init>(Lnet/minecraft/core/Holder;ILnet/minecraft/core/component/DataComponentPatch;)V", at = @At("RETURN"))
    private void oneironaut$restoreDimension(Holder<Item> item, int count, DataComponentPatch components, CallbackInfo callback) {
        boolean focus = item.value() instanceof ItemFocus;
        if (!focus && !(item.value() instanceof LibraryCard)) return;
        var stack = (ItemStack) (Object) this;
        var custom = stack.get(DataComponents.CUSTOM_DATA);
        if (custom == null || stack.has(HexDataComponents.IOTA_HOLDER_IOTA.get())) return;
        var retained = custom.copyTag();
        var envelope = retained.getCompoundOrEmpty("data");
        if (!envelope.getStringOr("hexcasting:type", "").equals("oneironaut:dim")) return;
        var payload = envelope.getCompound("hexcasting:data").orElse(null);
        if (payload == null) return;
        var address = DimIota.TYPE.codec().codec().parse(NbtOps.INSTANCE, payload).result().orElse(null);
        if (address == null || address.getWorldKey().identifier().getPath().isEmpty()) return;
        stack.set(HexDataComponents.IOTA_HOLDER_IOTA.get(), address);
        retained.remove("data");
        if (focus) {
            retained.getBoolean("sealed").ifPresent(sealed -> {
                if (sealed) stack.set(HexDataComponents.SEALED_IOTA_HOLDER.get(), Unit.INSTANCE);
                retained.remove("sealed");
            });
            int variant = retained.getIntOr("variant", -1);
            if (variant >= 0 && variant < ItemFocus.NUM_VARIANTS && !stack.has(HexDataComponents.ITEM_VARIANT.get())) {
                stack.set(HexDataComponents.ITEM_VARIANT.get(), variant);
                retained.remove("variant");
            }
        }
        if (retained.isEmpty()) stack.remove(DataComponents.CUSTOM_DATA);
        else stack.set(DataComponents.CUSTOM_DATA, CustomData.of(retained));
    }
}

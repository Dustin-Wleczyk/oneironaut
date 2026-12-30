package net.beholderface.oneironaut.client;

import at.petrak.hexcasting.api.client.ScryingLensOverlayRegistry;
import at.petrak.hexcasting.api.misc.MediaConstants;
import at.petrak.hexcasting.common.items.magic.ItemCreativeUnlocker;
import at.petrak.hexcasting.common.lib.HexItems;
import com.mojang.datafixers.util.Pair;
import net.beholderface.oneironaut.Oneironaut;
import net.beholderface.oneironaut.block.WispBatteryEntity;
import net.beholderface.oneironaut.block.WispDevices;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

import java.text.NumberFormat;

@EventBusSubscriber(modid = Oneironaut.MOD_ID, value = Dist.CLIENT)
final class WispDevicesClient {
    @SubscribeEvent
    static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ScryingLensOverlayRegistry.addDisplayer(WispDevices.BATTERY.get(),
            (lines, state, pos, observer, level, face) -> {
                if (!(level.getBlockEntity(pos) instanceof WispBatteryEntity battery)) return;
                long media = battery.media();
                var text = media < 0 ? ItemCreativeUnlocker.infiniteMedia(level)
                    : Component.translatable("oneironaut.wisp_battery.media",
                        NumberFormat.getNumberInstance().format((double) media / MediaConstants.DUST_UNIT));
                lines.add(Pair.of(new ItemStack(HexItems.AMETHYST_DUST.get()), text));
            }));
    }
}

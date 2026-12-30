package net.beholderface.oneironaut.client;

import at.petrak.hexcasting.api.client.ScryingLensOverlayRegistry;
import at.petrak.hexcasting.api.misc.MediaConstants;
import at.petrak.hexcasting.common.items.magic.ItemCreativeUnlocker;
import at.petrak.hexcasting.common.lib.HexItems;
import com.mojang.datafixers.util.Pair;
import java.text.NumberFormat;
import net.beholderface.oneironaut.Oneironaut;
import net.beholderface.oneironaut.block.ConceptCore;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(modid = Oneironaut.MOD_ID, value = Dist.CLIENT)
final class ConceptCoreClient {
    @SubscribeEvent
    static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ScryingLensOverlayRegistry.addDisplayer(ConceptCore.CORE.get(),
            (lines, state, pos, observer, level, face) -> {
                if (!(level.getBlockEntity(pos) instanceof ConceptCore.CoreEntity core)) return;
                var amount = core.media() < 0 ? ItemCreativeUnlocker.infiniteMedia(level)
                    : Component.translatable("hexcasting.tooltip.media",
                        NumberFormat.getNumberInstance().format((double) core.media() / MediaConstants.DUST_UNIT));
                lines.add(Pair.of(new ItemStack(HexItems.AMETHYST_DUST.get()), amount));
                var profile = core.profile();
                if (profile == null) {
                    lines.add(Pair.of(new ItemStack(Items.BARRIER),
                        Component.translatable("hexcasting.tooltip.lens.impetus.redstone.bound.none")));
                } else {
                    var head = new ItemStack(Items.PLAYER_HEAD);
                    head.set(DataComponents.PROFILE, ResolvableProfile.createResolved(profile));
                    lines.add(Pair.of(head, Component.translatable("hexcasting.tooltip.lens.impetus.redstone.bound", profile.name())));
                }
            }));
    }
}

package net.beholderface.oneironaut.client;

import net.beholderface.oneironaut.Oneironaut;
import net.beholderface.oneironaut.item.OneironautPigments;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(modid = Oneironaut.MOD_ID, value = Dist.CLIENT)
public final class PigmentClockClient {
    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        OneironautPigments.setClockPhase(() -> {
            var client = Minecraft.getInstance();
            var level = client.level;
            if (!client.isSameThread() || level == null) return 12000.0;
            return Math.floorMod(level.getDefaultClockTime() + 3000, 24000) / 24000.0;
        });
    }
}

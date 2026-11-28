package net.beholderface.oneironaut.client;

import net.beholderface.oneironaut.Oneironaut;
import net.beholderface.oneironaut.block.ThoughtSlurry;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.client.fluid.FluidTintSources;

@EventBusSubscriber(modid = Oneironaut.MOD_ID, value = Dist.CLIENT)
final class SlurryClient {
    @SubscribeEvent
    public static void registerModels(RegisterFluidModelsEvent event) {
        var still = new Material(Oneironaut.id("block/thought_slurry"), true);
        var flowing = new Material(Oneironaut.id("block/thought_slurry_flowing"), true);
        var model = new FluidModel.Unbaked(still, flowing, null, FluidTintSources.constant(0xFF8621C2));
        event.register(model, ThoughtSlurry.SOURCE, ThoughtSlurry.FLOWING);
    }
}

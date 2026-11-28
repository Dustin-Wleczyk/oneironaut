package net.beholderface.oneironaut.mixin;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(CastingEnvironment.class)
interface ConceptMediaAccess {
    @Invoker(value = "extractMediaEnvironment", remap = false)
    long oneironaut$extractRawMedia(long amount, boolean simulate);
}

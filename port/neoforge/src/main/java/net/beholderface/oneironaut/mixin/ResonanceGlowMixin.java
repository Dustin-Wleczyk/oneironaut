package net.beholderface.oneironaut.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.beholderface.oneironaut.casting.detection.UpliftingResonance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntity.class)
abstract class ResonanceGlowMixin {
    @ModifyReturnValue(method = "isCurrentlyGlowing", at = @At("RETURN"))
    private boolean oneironaut$glowDuringResonance(boolean original) {
        return original || UpliftingResonance.marked((LivingEntity) (Object) this);
    }
}

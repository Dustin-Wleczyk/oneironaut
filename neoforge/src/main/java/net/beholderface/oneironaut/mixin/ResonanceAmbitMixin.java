package net.beholderface.oneironaut.mixin;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.beholderface.oneironaut.casting.detection.UpliftingResonance;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CastingEnvironment.class, remap = false)
abstract class ResonanceAmbitMixin {
    @ModifyReturnValue(method = "isEntityInRange(Lnet/minecraft/world/entity/Entity;)Z", at = @At("RETURN"))
    private boolean oneironaut$recognizeMarkedEntities(boolean original, Entity entity) {
        return original || UpliftingResonance.extendsAmbit((CastingEnvironment) (Object) this, entity);
    }

    @Inject(method = "assertEntityInRange", at = @At("HEAD"), cancellable = true)
    private void oneironaut$permitMarkedEntities(Entity entity, CallbackInfo callback) {
        if (UpliftingResonance.extendsAmbit((CastingEnvironment) (Object) this, entity)) callback.cancel();
    }
}

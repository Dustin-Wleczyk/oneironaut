package net.beholderface.oneironaut.mixin;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import net.beholderface.oneironaut.block.SeerImpetus;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "at.petrak.hexcasting.common.casting.actions.spells.sentinel.OpCreateSentinel$Spell", remap = false)
abstract class SentinelTrapMixin {
    @Shadow @Final private Vec3 target;

    @Inject(method = "cast", at = @At("TAIL"))
    private void oneironaut$notifySeerImpetuses(CastingEnvironment env, CallbackInfo callback) {
        SeerImpetus.sentinelPlaced(env, target);
    }
}

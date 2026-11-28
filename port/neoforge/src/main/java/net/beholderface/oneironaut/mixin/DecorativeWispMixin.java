package net.beholderface.oneironaut.mixin;

import at.petrak.hexcasting.api.misc.MediaConstants;
import net.beholderface.oneironaut.casting.idea.IdeaEntities;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ram.talia.hexal.common.entities.WanderingWisp;

@Mixin(WanderingWisp.class)
abstract class DecorativeWispMixin {
    @Inject(method = "getMedia", at = @At("HEAD"), cancellable = true, remap = false)
    private void oneironaut$decorativeMedia(CallbackInfoReturnable<Long> cir) {
        var wisp = (WanderingWisp) (Object) this;
        if (wisp.getPersistentData().getBooleanOr(IdeaEntities.DECORATIVE, false)) {
            cir.setReturnValue((long) MediaConstants.SHARD_UNIT);
        }
    }
}

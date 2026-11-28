package net.beholderface.oneironaut.mixin;

import at.petrak.hexcasting.forge.casting.SpellPermissions;
import net.beholderface.oneironaut.Oneironaut;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SpellPermissions.class, remap = false)
abstract class SpellBreakImmunityMixin {
    @Inject(method = "isBreakingAllowed", at = @At("HEAD"), cancellable = true)
    private static void oneironaut$protectTaggedBlocks(ServerLevel level, BlockPos pos, BlockState state,
            @Nullable Player player, CallbackInfoReturnable<Boolean> result) {
        if (state.is(Oneironaut.HEX_BREAK_IMMUNE)) result.setReturnValue(false);
    }
}

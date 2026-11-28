package net.beholderface.oneironaut.mixin;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.forge.casting.SpellPermissions;
import net.beholderface.oneironaut.item.Monkfruit;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "at.petrak.hexcasting.common.casting.actions.spells.OpEdifySapling$Spell", remap = false)
abstract class EdifyBerryBushResultMixin {
    @Shadow @Final private BlockPos pos;

    @Inject(method = "cast", at = @At("HEAD"), cancellable = true)
    private void oneironaut$growMonkfruit(CastingEnvironment env, CallbackInfo callback) {
        var world = env.getWorld();
        var current = world.getBlockState(pos);
        if (!current.is(Blocks.SWEET_BERRY_BUSH)) return;
        var player = env.getCastingEntity() instanceof ServerPlayer caster ? caster : null;
        if (env.canEditBlockAt(pos) && SpellPermissions.isBreakingAllowed(world, pos, current, player)) {
            world.setBlockAndUpdate(pos, Monkfruit.BUSH.get().defaultBlockState().setValue(SweetBerryBushBlock.AGE, 1));
        }
        callback.cancel();
    }
}

package net.beholderface.oneironaut.mixin;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.NullIota;
import at.petrak.hexcasting.api.casting.iota.Vec3Iota;
import at.petrak.hexcasting.common.casting.actions.raycast.OpBlockAxisRaycast;
import at.petrak.hexcasting.common.casting.actions.raycast.OpBlockRaycast;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.List;
import net.beholderface.oneironaut.block.RaycastBlockers;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = {OpBlockRaycast.class, OpBlockAxisRaycast.class}, remap = false)
abstract class BlockRaycastImmunityMixin {
    @ModifyReturnValue(method = "execute", at = @At("RETURN"))
    private List<Iota> oneironaut$hideBlockingBlock(List<Iota> result,
            @Local(argsOnly = true) CastingEnvironment env, @Local BlockHitResult hit) {
        if (result.getFirst() instanceof Vec3Iota
                && env.getWorld().getBlockState(hit.getBlockPos()).is(RaycastBlockers.BLOCKS_RAYCAST)) {
            return List.of(new NullIota());
        }
        return result;
    }
}

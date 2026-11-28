package net.beholderface.oneironaut.mixin;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.common.casting.actions.raycast.OpEntityRaycast;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.function.Predicate;
import net.beholderface.oneironaut.block.RaycastBlockers;
import net.beholderface.oneironaut.casting.detection.DetectionShielding;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = OpEntityRaycast.class, remap = false)
abstract class EntityRaycastImmunityMixin {
    @ModifyArg(method = "execute", index = 5, at = @At(value = "INVOKE",
            target = "Lat/petrak/hexcasting/common/casting/actions/raycast/OpEntityRaycast;getEntityHitResult("
                    + "Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/phys/Vec3;"
                    + "Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;D)"
                    + "Lnet/minecraft/world/phys/EntityHitResult;"))
    private Predicate<Entity> oneironaut$skipShrouded(Predicate<Entity> original) {
        return original.and(entity -> !DetectionShielding.shrouded(entity));
    }

    @ModifyVariable(method = "execute", at = @At("STORE"), ordinal = 0)
    private @Nullable EntityHitResult oneironaut$hideEntitiesBehindBlocker(@Nullable EntityHitResult hit,
            @Local(argsOnly = true) CastingEnvironment env, @Local(ordinal = 0) Vec3 origin) {
        if (hit == null) return null;
        // Test the voxels before the hit, without asking the server to load missing chunks.
        boolean blocked = BlockGetter.traverseBlocks(origin, hit.getLocation(), env.getWorld(),
                (world, pos) -> world.hasChunkAt(pos) && world.getBlockState(pos).is(RaycastBlockers.BLOCKS_RAYCAST)
                        ? Boolean.TRUE : null, world -> false);
        return blocked ? null : hit;
    }
}

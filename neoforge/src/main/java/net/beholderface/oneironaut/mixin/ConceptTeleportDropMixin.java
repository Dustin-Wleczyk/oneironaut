package net.beholderface.oneironaut.mixin;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.beholderface.oneironaut.casting.concept.ConceptModifiers;
import net.beholderface.oneironaut.casting.concept.ConceptModifiers.Kind;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "at.petrak.hexcasting.common.casting.actions.spells.great.OpTeleport$Spell")
abstract class ConceptTeleportDropMixin {
    @WrapOperation(
        method = "cast(Lat/petrak/hexcasting/api/casting/eval/CastingEnvironment;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;length()D"),
        remap = false
    )
    private double oneironaut$adjustDropDistance(Vec3 delta, Operation<Double> original, @Local(argsOnly = true) CastingEnvironment env) {
        double distance = original.call(delta);
        if (!(env.getCastingEntity() instanceof ServerPlayer player)) return distance;
        var modifier = ConceptModifiers.get(env.getWorld()).find(player.getUUID(), Kind.TELEPORT_DROP);
        return modifier == null ? distance : Math.max(0, distance - modifier.amount());
    }
}

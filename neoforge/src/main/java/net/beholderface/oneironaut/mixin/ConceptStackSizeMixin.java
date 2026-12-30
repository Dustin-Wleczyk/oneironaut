package net.beholderface.oneironaut.mixin;

import at.petrak.hexcasting.api.casting.eval.vm.CastingVM;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.IotaType;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.beholderface.oneironaut.casting.concept.ConceptModifiers;
import net.beholderface.oneironaut.casting.concept.ConceptModifiers.Kind;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CastingVM.class)
abstract class ConceptStackSizeMixin {
    @WrapOperation(method = "queueExecuteAndWrapIotas", at = @At(value = "INVOKE",
        target = "Lat/petrak/hexcasting/api/casting/iota/IotaType;isTooLargeToSerialize(Ljava/lang/Iterable;)Z"), remap = false)
    private boolean oneironaut$paidStackLimit(Iterable<Iota> stack, Operation<Boolean> original) {
        return oneironaut$checkStack(stack, original, false);
    }

    @WrapOperation(method = "executeOriginal", at = @At(value = "INVOKE",
        target = "Lat/petrak/hexcasting/api/casting/iota/IotaType;isTooLargeToSerialize(Ljava/lang/Iterable;)Z"), remap = false)
    private boolean oneironaut$previewStackLimit(Iterable<Iota> stack, Operation<Boolean> original) {
        return oneironaut$checkStack(stack, original, true);
    }

    @Unique
    private boolean oneironaut$checkStack(Iterable<Iota> stack, Operation<Boolean> original, boolean simulate) {
        var env = ((CastingVM) (Object) this).getEnv();
        if (!(env.getCastingEntity() instanceof ServerPlayer player)
                || ConceptModifiers.get(env.getWorld()).find(player.getUUID(), Kind.STACK_SIZE) == null) {
            return original.call(stack);
        }
        long size = 0;
        long normal = IotaType.MAX_SERIALIZATION_TOTAL;
        for (Iota datum : stack) {
            if (datum.depth() >= IotaType.MAX_SERIALIZATION_DEPTH || datum.size() >= normal) return true;
            size += datum.size();
            if (size > 2 * normal) return true;
        }
        long fee = size - normal;
        if (fee <= 0) return false;

        var intake = (ConceptMediaAccess) env;
        if (intake.oneironaut$extractRawMedia(fee, true) > 0) return true;
        return !simulate && intake.oneironaut$extractRawMedia(fee, false) > 0;
    }
}

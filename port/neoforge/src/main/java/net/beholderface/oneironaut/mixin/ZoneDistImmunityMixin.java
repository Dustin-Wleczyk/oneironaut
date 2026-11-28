package net.beholderface.oneironaut.mixin;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.iota.EntityIota;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.ListIota;
import at.petrak.hexcasting.common.casting.actions.selectors.OpGetEntitiesBy;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.List;
import net.beholderface.oneironaut.casting.detection.DetectionShielding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ram.talia.moreiotas.common.casting.actions.types.OpGetEntitiesByDyn;

@Mixin(value = {OpGetEntitiesBy.class, OpGetEntitiesByDyn.class}, remap = false)
abstract class ZoneDistImmunityMixin {
    @ModifyReturnValue(method = "execute", at = @At("RETURN"))
    private List<Iota> oneironaut$excludeShroudedFromZone(List<Iota> original,
            @Local(argsOnly = true) CastingEnvironment environment) {
        if (!(original.getFirst() instanceof ListIota selected)) return original;
        var retained = selected.getList().stream().filter(iota -> !(iota instanceof EntityIota reference)
                || !DetectionShielding.shrouded(reference.getEntity(environment.getWorld()))).toList();
        return retained.size() == selected.getList().size() ? original : List.of(new ListIota(retained));
    }
}

package net.beholderface.oneironaut.mixin;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.iota.EntityIota;
import at.petrak.hexcasting.api.casting.iota.Iota;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.beholderface.oneironaut.casting.concept.ConceptModifiers;
import net.beholderface.oneironaut.casting.concept.ConceptModifiers.Kind;
import net.beholderface.oneironaut.casting.concept.ConceptModifiers.Modifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(EntityIota.class)
abstract class ConceptReferenceMixin {
    @WrapMethod(method = "isTruthy", remap = false)
    private boolean oneironaut$applyFalsy(@Nullable CastingEnvironment environment, Operation<Boolean> original) {
        var self = (EntityIota) (Object) this;
        if (environment != null && environment.getWorld().getServer().isSameThread()
                && self.getEntity(environment.getWorld()) instanceof ServerPlayer player
                && ConceptModifiers.get(environment.getWorld()).find(player.getUUID(), Kind.FALSY) != null) return false;
        return original.call(environment);
    }

    @WrapMethod(method = "toleratesOther", remap = false)
    private boolean oneironaut$applyComparison(Iota other, Operation<Boolean> original) {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread()) return original.call(other);
        var surface = server.overworld();
        if (surface == null) return original.call(other);
        var modifiers = ConceptModifiers.get(surface);
        var self = oneironaut$activeComparison(server, modifiers, (EntityIota) (Object) this);
        var target = other instanceof EntityIota entity ? oneironaut$activeComparison(server, modifiers, entity) : null;
        if (self == null && target == null) return original.call(other);
        if (self == null) return target.comparison();
        return self.comparison() && (target == null || target.comparison());
    }

    @Unique
    private static @Nullable Modifier oneironaut$activeComparison(MinecraftServer server, ConceptModifiers modifiers, EntityIota reference) {
        var entry = modifiers.find(reference.getEntityId(), Kind.COMPARISON);
        if (entry == null) return null;
        for (var level : server.getAllLevels()) {
            if (reference.getEntity(level) instanceof ServerPlayer) return entry;
        }
        return null;
    }
}

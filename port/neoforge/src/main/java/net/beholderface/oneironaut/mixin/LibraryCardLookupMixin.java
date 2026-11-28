package net.beholderface.oneironaut.mixin;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.common.casting.actions.akashic.OpAkashicRead;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.beholderface.oneironaut.item.LibraryCard;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = OpAkashicRead.class,
    targets = "ram.talia.hexal.common.casting.actions.everbook.OpEverbookWrite", remap = false)
abstract class LibraryCardLookupMixin {
    // Both actions obtain the block first and then read that block's library. Everbook keeps
    // its later save operation and its ambit check in the original casting environment.
    @ModifyExpressionValue(method = "execute", at = {
        @At(value = "INVOKE", ordinal = 0,
            target = "Lat/petrak/hexcasting/api/casting/eval/CastingEnvironment;getWorld()Lnet/minecraft/server/level/ServerLevel;"),
        @At(value = "INVOKE", ordinal = 1,
            target = "Lat/petrak/hexcasting/api/casting/eval/CastingEnvironment;getWorld()Lnet/minecraft/server/level/ServerLevel;")
    }, require = 2, expect = 2)
    private ServerLevel oneironaut$readSelectedLibrary(ServerLevel local, @Local(argsOnly = true) CastingEnvironment env) {
        return LibraryCard.lookupLevel(env, local);
    }
}

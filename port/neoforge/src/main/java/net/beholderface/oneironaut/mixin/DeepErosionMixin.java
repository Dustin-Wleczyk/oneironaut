package net.beholderface.oneironaut.mixin;

import net.beholderface.oneironaut.casting.erosion.DeepErosion;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
abstract class DeepErosionMixin {
    @Inject(method = "tickChunk", at = @At("TAIL"))
    private void oneironaut$erode(LevelChunk chunk, int speed, CallbackInfo ci) {
        DeepErosion.tickChunk((ServerLevel) (Object) this, chunk, speed);
    }
}

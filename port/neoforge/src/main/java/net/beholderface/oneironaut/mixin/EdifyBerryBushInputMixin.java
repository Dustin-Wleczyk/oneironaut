package net.beholderface.oneironaut.mixin;

import at.petrak.hexcasting.common.casting.actions.spells.OpEdifySapling;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = OpEdifySapling.class, remap = false)
abstract class EdifyBerryBushInputMixin {
    @WrapOperation(method = "execute", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/tags/TagKey;)Z"))
    private boolean oneironaut$acceptSweetBerries(BlockState state, TagKey<Block> tag, Operation<Boolean> original) {
        return state.is(Blocks.SWEET_BERRY_BUSH) || original.call(state, tag);
    }
}

package net.beholderface.oneironaut.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.beholderface.oneironaut.Oneironaut;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChorusFlowerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChorusFlowerBlock.class)
abstract class EternalChorusMixin extends Block {
    @Unique private static final BooleanProperty oneironaut$ETERNAL = BooleanProperty.create("eternal");

    protected EternalChorusMixin(Properties properties) { super(properties); }

    @Inject(method = "createBlockStateDefinition", at = @At("TAIL"))
    private void oneironaut$addEternalState(StateDefinition.Builder<Block, BlockState> builder, CallbackInfo callback) {
        builder.add(oneironaut$ETERNAL);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void oneironaut$defaultToOrdinaryFlower(CallbackInfo callback) {
        registerDefaultState(defaultBlockState().setValue(oneironaut$ETERNAL, false));
    }

    @WrapOperation(method = "randomTick", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/block/ChorusFlowerBlock;placeGrownFlower(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;I)V"))
    private void oneironaut$growWithoutAging(ChorusFlowerBlock flower, Level level, BlockPos pos, int age,
                                          Operation<Void> original, @Local(argsOnly = true) BlockState growing) {
        if (oneironaut$isEternal(growing)) oneironaut$renew(flower, level, pos);
        else original.call(flower, level, pos, age);
    }

    @WrapOperation(method = "randomTick", at = @At(value = "INVOKE", ordinal = 0,
        target = "Lnet/minecraft/world/level/block/ChorusFlowerBlock;placeDeadFlower(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V"))
    private void oneironaut$retryBlockedBranches(ChorusFlowerBlock flower, Level level, BlockPos pos,
                                                Operation<Void> original, @Local(argsOnly = true) BlockState growing) {
        if (!oneironaut$isEternal(growing)) original.call(flower, level, pos);
    }

    @WrapOperation(method = "randomTick", at = @At(value = "INVOKE", ordinal = 1,
        target = "Lnet/minecraft/world/level/block/ChorusFlowerBlock;placeDeadFlower(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V"))
    private void oneironaut$renewAtMaximumAge(ChorusFlowerBlock flower, Level level, BlockPos pos,
                                            Operation<Void> original, @Local(argsOnly = true) BlockState growing) {
        if (oneironaut$isEternal(growing)) oneironaut$renew(flower, level, pos);
        else original.call(flower, level, pos);
    }

    @Unique private static boolean oneironaut$isEternal(BlockState state) {
        return state.getValue(oneironaut$ETERNAL) && Oneironaut.canGrowEternalChorus();
    }

    @Unique private static void oneironaut$renew(ChorusFlowerBlock flower, Level level, BlockPos pos) {
        level.setBlock(pos, flower.defaultBlockState().setValue(oneironaut$ETERNAL, true), Block.UPDATE_CLIENTS);
        level.levelEvent(1033, pos, 0);
    }
}

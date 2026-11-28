package net.beholderface.oneironaut.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FrostedIceBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

public final class FrostedMediaIceBlock extends FrostedIceBlock {
    public FrostedMediaIceBlock(Properties properties) { super(properties); }

    @Override protected void melt(BlockState state, Level level, BlockPos pos) {
        if (level.environmentAttributes().getValue(EnvironmentAttributes.WATER_EVAPORATES, pos)) {
            level.removeBlock(pos, false);
            return;
        }
        var slurry = ThoughtSlurry.BLOCK.get();
        level.setBlockAndUpdate(pos, slurry.defaultBlockState());
        level.neighborChanged(pos, slurry, null);
    }

    @Override public void playerDestroy(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state,
                                       @Nullable BlockEntity entity, ItemStack tool) {
        super.playerDestroy(level, player, pos, state, entity, tool);
        if (!EnchantmentHelper.hasTag(tool, EnchantmentTags.PREVENTS_ICE_MELTING)
                && level.getBlockState(pos).is(Blocks.WATER)) {
            melt(state, level, pos);
        }
    }
}

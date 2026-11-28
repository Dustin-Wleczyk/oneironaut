package net.beholderface.oneironaut.block;

import at.petrak.hexcasting.common.misc.AkashicTreeGrower;
import net.beholderface.oneironaut.Oneironaut;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

public final class EdifiedTreeSpawner extends Block implements EntityBlock {
    public EdifiedTreeSpawner(Properties properties) { super(properties); }

    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }

    @Override public Marker newBlockEntity(BlockPos pos, BlockState state) { return new Marker(pos, state); }

    @Override public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (!(level instanceof ServerLevel world) || type != Oneironaut.EDIFIED_TREE_SPAWNER_ENTITY.get()) return null;
        return (ignored, pos, current, marker) -> {
            if (world.hasChunksAt(pos.offset(-6, 0, -6), pos.offset(6, 0, 6))) {
                AkashicTreeGrower.INSTANCE.growTree(world, world.getChunkSource().getGenerator(), pos, current, world.getRandom());
            }
        };
    }

    public static final class Marker extends BlockEntity {
        public Marker(BlockPos pos, BlockState state) {
            super(Oneironaut.EDIFIED_TREE_SPAWNER_ENTITY.get(), pos, state);
        }
    }
}

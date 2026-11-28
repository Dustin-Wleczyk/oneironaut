package net.beholderface.oneironaut.block;

import net.beholderface.oneironaut.Oneironaut;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

public final class MediaCell extends Block implements EntityBlock {
    public MediaCell(Properties properties) { super(properties); }

    @Override public CellEntity newBlockEntity(BlockPos pos, BlockState state) { return new CellEntity(pos, state); }

    @Override public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (!(level instanceof ServerLevel world) || type != Oneironaut.CELL_ENTITY.get()) return null;
        return (ignored, pos, current, entity) -> {
            if (entity instanceof CellEntity cell && !cell.initialPos.equals(pos)) world.removeBlock(pos, false);
        };
    }

    public static final class CellEntity extends BlockEntity {
        private BlockPos initialPos;
        private boolean verified;

        public CellEntity(BlockPos pos, BlockState state) {
            super(Oneironaut.CELL_ENTITY.get(), pos, state);
            initialPos = pos.immutable();
        }

        public boolean isVerified() { return verified; }

        public void verify() {
            if (!verified) {
                verified = true;
                setChanged();
            }
        }

        @Override protected void loadAdditional(ValueInput input) {
            super.loadAdditional(input);
            initialPos = input.read("initialPos", BlockPos.CODEC).orElseGet(this::getBlockPos);
            verified = input.getBooleanOr("verified", false);
        }

        @Override protected void saveAdditional(ValueOutput output) {
            super.saveAdditional(output);
            output.store("initialPos", BlockPos.CODEC, initialPos);
            output.putBoolean("verified", verified);
        }
    }
}

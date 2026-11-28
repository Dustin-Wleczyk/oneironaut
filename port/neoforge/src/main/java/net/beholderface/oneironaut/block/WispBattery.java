package net.beholderface.oneironaut.block;

import at.petrak.hexcasting.common.particles.ConjureParticleOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED;

public final class WispBattery extends Block implements EntityBlock {
    private static final VoxelShape SHAPE = Shapes.or(box(0, 0, 0, 16, 8, 16), box(3, 8, 3, 13, 10, 13),
        box(5, 8, 5, 11, 11, 11), box(7, 8, 7, 9, 16, 9));
    private final boolean decorative;

    public WispBattery(Properties properties, boolean decorative) {
        super(properties);
        this.decorative = decorative;
        registerDefaultState(stateDefinition.any().setValue(POWERED, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(POWERED);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(POWERED, context.getLevel().hasNeighborSignal(context.getClickedPos()));
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (old.getBlock() != this && level instanceof ServerLevel) updatePower(state, level, pos);
    }

    @Override protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor,
                                             @Nullable Orientation orientation, boolean moved) {
        if (level instanceof ServerLevel) updatePower(state, level, pos);
    }

    private static void updatePower(BlockState state, Level level, BlockPos pos) {
        boolean powered = level.hasNeighborSignal(pos);
        if (state.getValue(POWERED) != powered) level.setBlock(pos, state.setValue(POWERED, powered), UPDATE_CLIENTS);
    }

    @Override protected boolean isSignalSource(BlockState state) { return true; }
    @Override protected boolean hasAnalogOutputSignal(BlockState state) { return !decorative; }

    @Override protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        if (decorative || !(level.getBlockEntity(pos) instanceof WispBatteryEntity battery)) return 0;
        long media = battery.media();
        return media < 0 ? (int) ((level.getGameTime() / 2) % 15) : (int) (15 * media / WispBatteryEntity.CAPACITY);
    }

    @Override public WispBatteryEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WispBatteryEntity(pos, state, decorative);
    }

    @Override public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (!(level instanceof ServerLevel server) || type != (decorative ? WispDevices.DECORATIVE_ENTITY.get() : WispDevices.BATTERY_ENTITY.get())) {
            return null;
        }
        return (world, pos, current, entity) -> ((WispBatteryEntity) entity).tick(server, pos, current);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter view, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(POWERED)) return;
        var point = Vec3.atCenterOf(pos).add(0, 0.5, 0);
        var pigment = WispBatteryEntity.randomPigment(random);
        level.addParticle(new ConjureParticleOptions(pigment.getColorProvider().getColor(level.getGameTime(), point)),
            point.x, point.y, point.z, (random.nextDouble() - 0.5) * 0.0125,
            (random.nextDouble() - 0.5) * 0.0125, (random.nextDouble() - 0.5) * 0.0125);
    }
}

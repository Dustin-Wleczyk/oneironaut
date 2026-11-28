package net.beholderface.oneironaut.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;

public final class CircleMarker extends Block {
    private static final VoxelShape[] OUTLINES = shapes(1);
    private static final VoxelShape[] COLLISIONS = shapes(0.1);

    public CircleMarker(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace());
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter view, BlockPos pos, CollisionContext context) {
        return OUTLINES[state.getValue(FACING).ordinal()];
    }

    @Override protected VoxelShape getCollisionShape(BlockState state, BlockGetter view, BlockPos pos, CollisionContext context) {
        return COLLISIONS[state.getValue(FACING).ordinal()];
    }

    private static VoxelShape[] shapes(double thickness) {
        var shapes = new VoxelShape[Direction.values().length];
        shapes[Direction.DOWN.ordinal()] = box(0, 16 - thickness, 0, 16, 16, 16);
        shapes[Direction.UP.ordinal()] = box(0, 0, 0, 16, thickness, 16);
        shapes[Direction.NORTH.ordinal()] = box(0, 0, 16 - thickness, 16, 16, 16);
        shapes[Direction.SOUTH.ordinal()] = box(0, 0, 0, 16, 16, thickness);
        shapes[Direction.WEST.ordinal()] = box(16 - thickness, 0, 0, 16, 16, 16);
        shapes[Direction.EAST.ordinal()] = box(0, 0, 0, thickness, 16, 16);
        return shapes;
    }
}

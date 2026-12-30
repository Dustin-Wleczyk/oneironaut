package net.beholderface.oneironaut.block;

import at.petrak.hexcasting.api.HexRegistries;
import at.petrak.hexcasting.api.block.circle.BlockCircleComponent;
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.eval.vm.ImageComponentType;
import at.petrak.hexcasting.common.lib.HexBlocks;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.function.Supplier;
import net.beholderface.oneironaut.Oneironaut;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;

public final class ExtradimensionalBoundary extends BlockCircleComponent {
    private static final int CORNERS = 8;
    private static final int MAX_RECORDED = CORNERS + 1;
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Oneironaut.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Oneironaut.MOD_ID);
    private static final DeferredRegister<ImageComponentType<?>> COMPONENTS =
            DeferredRegister.create(HexRegistries.IMAGE_COMPONENT, Oneironaut.MOD_ID);
    private static final VoxelShape DOWN = box(0, 8, 0, 16, 16, 16);
    private static final VoxelShape UP = box(0, 0, 0, 16, 8, 16);
    private static final VoxelShape NORTH = box(0, 0, 8, 16, 16, 16);
    private static final VoxelShape SOUTH = box(0, 0, 0, 16, 16, 8);
    private static final VoxelShape WEST = box(8, 0, 0, 16, 16, 16);
    private static final VoxelShape EAST = box(0, 0, 0, 8, 16, 16);
    private static final Supplier<ImageComponentType<List<BlockPos>>> VISITED =
            COMPONENTS.register("corners", () -> new ImageComponentType<>(BlockPos.CODEC.listOf(0, MAX_RECORDED),
                    BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_RECORDED)), false));

    static {
        var block = BLOCKS.registerBlock("extradimensional_border", ExtradimensionalBoundary::new,
                () -> Properties.ofFullCopy(HexBlocks.SLATE_BLOCK.get()).noOcclusion()
                        .lightLevel(state -> state.getValue(ENERGIZED) ? 14 : 0));
        ITEMS.registerSimpleBlockItem(block);
    }

    public static void register(IEventBus bus) {
        COMPONENTS.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
    }

    private ExtradimensionalBoundary(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ENERGIZED, false).setValue(FACING, Direction.UP));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace());
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case DOWN -> DOWN;
            case UP -> UP;
            case NORTH -> NORTH;
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            case EAST -> EAST;
        };
    }

    @Override public ControlFlow acceptControlFlow(CastingImage image, CircleCastEnv env, Direction enterDir,
            BlockPos pos, BlockState state, ServerLevel world) {
        var component = VISITED.get();
        var old = image.getComponent(component);
        var points = old == null ? List.<BlockPos>of() : old;
        if (points.size() < MAX_RECORDED && !points.contains(pos)) {
            var updated = new ArrayList<>(points);
            updated.add(pos.immutable());
            image = image.withComponent(component, List.copyOf(updated));
        }
        var exits = possibleExitDirections(pos, state, world);
        exits.remove(enterDir.getOpposite());
        return new ControlFlow.Continue(image, exits.stream().map(dir -> exitPositionFromDirection(pos, dir)).toList());
    }

    @Override public boolean canEnterFromDirection(Direction enterDir, BlockPos pos, BlockState state, ServerLevel world) {
        return enterDir != state.getValue(FACING).getOpposite();
    }

    @Override public EnumSet<Direction> possibleExitDirections(BlockPos pos, BlockState state, Level world) {
        var exits = EnumSet.allOf(Direction.class);
        exits.remove(state.getValue(FACING));
        return exits;
    }

    @Override public Direction normalDir(BlockPos pos, BlockState state, Level world, int recursionLeft) {
        return state.getValue(FACING);
    }

    @Override public float particleHeight(BlockPos pos, BlockState state, Level world) {
        return 0.125f;
    }

    public static CastingImage clearCorners(CastingImage image) {
        return image.withoutComponent(VISITED.get());
    }

    public static @Nullable AABB bounds(CastingImage image, ServerLevel source, ServerLevel destination) {
        var corners = image.getComponent(VISITED.get());
        if (corners == null || corners.size() != CORNERS) return null;
        var min = corners.getFirst();
        var max = min;
        for (var point : corners) {
            min = BlockPos.min(min, point);
            max = BlockPos.max(max, point);
        }
        if (min.getX() == max.getX() || min.getY() == max.getY() || min.getZ() == max.getZ()) return null;
        for (int x : new int[]{min.getX(), max.getX()}) {
            for (int y : new int[]{min.getY(), max.getY()}) {
                for (int z : new int[]{min.getZ(), max.getZ()}) {
                    var corner = new BlockPos(x, y, z);
                    if (!corners.contains(corner) || !source.hasChunkAt(corner)
                            || !(source.getBlockState(corner).getBlock() instanceof ExtradimensionalBoundary)) return null;
                }
            }
        }
        double scale = source.dimensionType().coordinateScale() / destination.dimensionType().coordinateScale();
        return new AABB(min.getX() * scale, min.getY(), min.getZ() * scale,
                max.getX() * scale, max.getY(), max.getZ() * scale);
    }
}

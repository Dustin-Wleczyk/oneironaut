package net.beholderface.oneironaut.block;

import at.petrak.hexcasting.common.lib.HexBlocks;
import at.petrak.hexcasting.forge.casting.CastingPlayerData;
import net.beholderface.oneironaut.Oneironaut;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

public final class SentinelSensor extends Block implements EntityBlock {
    private static final IntegerProperty LEVEL = IntegerProperty.create("level", 0, 15);
    private static final BooleanProperty GREAT = BooleanProperty.create("great");
    private static final VoxelShape SHAPE = box(0, 0, 0, 16, 6, 16);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Oneironaut.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Oneironaut.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Oneironaut.MOD_ID);
    private static final DeferredBlock<SentinelSensor> SENSOR =
            BLOCKS.registerBlock("sentinel_sensor", SentinelSensor::new,
                    () -> Properties.ofFullCopy(HexBlocks.SLATE_BLOCK.get()).noOcclusion());
    private static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SensorEntity>> SENSOR_ENTITY =
            ENTITIES.register("sentinel_sensor_entity", () -> new BlockEntityType<>(SensorEntity::new, SENSOR.get()));

    static {
        ITEMS.registerSimpleBlockItem(SENSOR);
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
    }

    private SentinelSensor(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LEVEL, 0).setValue(GREAT, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LEVEL, GREAT);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override protected int getSignal(BlockState state, BlockGetter world, BlockPos pos, Direction to) {
        return state.getValue(LEVEL);
    }

    @Override protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return state.getValue(GREAT) ? 15 : 0;
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SensorEntity(pos, state);
    }

    @Override public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (!(level instanceof ServerLevel server) || type != SENSOR_ENTITY.get()) return null;
        return (world, pos, current, entity) -> {
            if (server.getGameTime() % 4 == 0) updateSignal(server, pos, current);
        };
    }

    private static void updateSignal(ServerLevel level, BlockPos pos, BlockState state) {
        var center = Vec3.atCenterOf(pos);
        int output = 0;
        boolean great = false;
        for (var player : level.getServer().getPlayerList().getPlayers()) {
            var sentinel = CastingPlayerData.getSentinel(player);
            if (sentinel == null || !sentinel.dimension().equals(level.dimension())) continue;
            double distance = center.distanceToSqr(sentinel.position());
            if (distance >= 16 * 16) continue;
            int prospective = (int) Math.abs(Math.sqrt(distance) - 15);
            if (prospective > output) {
                output = prospective;
                great = sentinel.extendsRange();
            }
        }
        var next = state.setValue(LEVEL, output).setValue(GREAT, great);
        if (next != state) {
            level.setBlockAndUpdate(pos, next);
            level.updateNeighbourForOutputSignal(pos, state.getBlock());
        }
    }

    private static final class SensorEntity extends BlockEntity {
        private SensorEntity(BlockPos pos, BlockState state) {
            super(SENSOR_ENTITY.get(), pos, state);
        }
    }
}

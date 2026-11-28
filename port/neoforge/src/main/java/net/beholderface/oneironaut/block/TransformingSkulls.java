package net.beholderface.oneironaut.block;

import net.beholderface.oneironaut.Oneironaut;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.WallSkullBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

public final class TransformingSkulls {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Oneironaut.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Oneironaut.MOD_ID);
    private static final DeferredBlock<Standing> STANDING =
        BLOCKS.registerBlock("transformingskull", Standing::new, () -> BlockBehaviour.Properties.ofFullCopy(Blocks.ZOMBIE_HEAD));
    private static final DeferredBlock<Wall> WALL =
        BLOCKS.registerBlock("transformingskull_wall", Wall::new, () -> BlockBehaviour.Properties.ofFullCopy(Blocks.ZOMBIE_WALL_HEAD));
    private static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Pending>> ENTITY =
        ENTITIES.register("transformingskull_entity", () -> new BlockEntityType<>(Pending::new, STANDING.get(), WALL.get()));

    private TransformingSkulls() {}

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ENTITIES.register(bus);
    }

    private static final class Standing extends SkullBlock {
        private Standing(Properties properties) { super(Types.PLAYER, properties); }

        @Override public Pending newBlockEntity(BlockPos pos, BlockState state) { return new Pending(pos, state); }
        @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }
        @Override public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                                        BlockEntityType<T> type) {
            return ticker(level, type);
        }
    }

    private static final class Wall extends WallSkullBlock {
        private Wall(Properties properties) { super(SkullBlock.Types.PLAYER, properties); }

        @Override public Pending newBlockEntity(BlockPos pos, BlockState state) { return new Pending(pos, state); }
        @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }
        @Override public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                                        BlockEntityType<T> type) {
            return ticker(level, type);
        }
    }

    private static <T extends BlockEntity> @Nullable BlockEntityTicker<T> ticker(Level level, BlockEntityType<T> type) {
        if (!(level instanceof ServerLevel world) || type != ENTITY.get()) return null;
        return (ignored, pos, state, entity) -> transform(world, pos, state);
    }

    private static void transform(ServerLevel world, BlockPos pos, BlockState state) {
        var center = Vec3.atCenterOf(pos);
        ServerPlayer nearest = null;
        double nearestDistance = 32 * 32;
        for (var player : world.players()) {
            double distance = player.getEyePosition().distanceToSqr(center);
            if (distance <= nearestDistance && (nearest == null || distance < nearestDistance)) {
                nearest = player;
                nearestDistance = distance;
            }
        }
        var wall = state.is(WALL.get());
        var output = wall
            ? (nearest == null ? Blocks.ZOMBIE_WALL_HEAD : Blocks.PLAYER_WALL_HEAD).defaultBlockState()
                .setValue(WallSkullBlock.FACING, state.getValue(WallSkullBlock.FACING))
            : (nearest == null ? Blocks.ZOMBIE_HEAD : Blocks.PLAYER_HEAD).defaultBlockState()
                .setValue(SkullBlock.ROTATION, state.getValue(SkullBlock.ROTATION));
        if (!world.setBlockAndUpdate(pos, output)) return;
        if (nearest != null && world.getBlockEntity(pos) instanceof SkullBlockEntity skull) {
            var profile = Items.PLAYER_HEAD.getDefaultInstance();
            profile.set(DataComponents.PROFILE, ResolvableProfile.createResolved(nearest.getGameProfile()));
            skull.applyComponentsFromItemStack(profile);
            skull.setChanged();
            world.sendBlockUpdated(pos, output, output, Block.UPDATE_CLIENTS);
        }
    }

    private static final class Pending extends BlockEntity {
        private Pending(BlockPos pos, BlockState state) { super(ENTITY.get(), pos, state); }
    }
}

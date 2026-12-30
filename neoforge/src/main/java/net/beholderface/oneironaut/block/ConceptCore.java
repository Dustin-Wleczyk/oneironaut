package net.beholderface.oneironaut.block;

import at.petrak.hexcasting.api.block.HexBlockEntity;
import at.petrak.hexcasting.api.casting.iota.BooleanIota;
import at.petrak.hexcasting.api.casting.iota.DoubleIota;
import at.petrak.hexcasting.api.casting.iota.EntityIota;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.IotaType;
import at.petrak.hexcasting.api.item.IotaHolderItem;
import at.petrak.hexcasting.api.misc.MediaConstants;
import at.petrak.hexcasting.common.lib.HexBlocks;
import at.petrak.hexcasting.common.lib.HexDataComponents;
import com.mojang.authlib.GameProfile;
import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.beholderface.oneironaut.Oneironaut;
import net.beholderface.oneironaut.casting.concept.ConceptModifiers;
import net.beholderface.oneironaut.casting.concept.ConceptModifiers.Kind;
import net.beholderface.oneironaut.casting.concept.ConceptModifiers.Modifier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED;

public final class ConceptCore extends Block implements EntityBlock {
    private static final long CAPACITY = 1_000_000 * MediaConstants.DUST_UNIT;
    private static final Map<Axis, VoxelShape> SHAPES = Map.of(
        Axis.X, box(0, 2, 2, 16, 14, 14), Axis.Y, box(2, 0, 2, 14, 16, 14), Axis.Z, box(2, 2, 0, 14, 14, 16));
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Oneironaut.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Oneironaut.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Oneironaut.MOD_ID);

    public static final DeferredBlock<ConceptCore> CORE =
        BLOCKS.registerBlock("concept_core", ConceptCore::new, ConceptCore::conceptProperties);
    private static final DeferredBlock<Connector> CONNECTOR =
        BLOCKS.registerBlock("concept_connector", Connector::new, ConceptCore::conceptProperties);
    private static final DeferredBlock<ModifierBlock> ANTI_EROSION = registerModifier(Kind.ANTI_EROSION);
    private static final DeferredBlock<ModifierBlock> FALSY = registerModifier(Kind.FALSY);
    private static final DeferredBlock<ModifierBlock> COMPARISON = registerModifier(Kind.COMPARISON);
    private static final DeferredBlock<ModifierBlock> GRID_SIZE = registerModifier(Kind.GRID_SIZE);
    private static final DeferredBlock<ModifierBlock> MAX_HEALTH = registerModifier(Kind.MAX_HEALTH);
    private static final DeferredBlock<ModifierBlock> TELEPORT_DROP = registerModifier(Kind.TELEPORT_DROP);
    private static final DeferredBlock<ModifierBlock> STACK_SIZE = registerModifier(Kind.STACK_SIZE);
    private static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CoreEntity>> CORE_ENTITY =
        ENTITIES.register("concept_core_entity", () -> new BlockEntityType<>(CoreEntity::new, CORE.get()));
    private static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ModifierEntity>> MODIFIER_ENTITY =
        ENTITIES.register("concept_modifier_entity", () -> new BlockEntityType<>(ModifierEntity::new,
            ANTI_EROSION.get(), FALSY.get(), COMPARISON.get(), GRID_SIZE.get(), MAX_HEALTH.get(), TELEPORT_DROP.get(), STACK_SIZE.get()));

    static {
        ITEMS.registerItem("concept_core", properties -> new CoreItem(CORE.get(), properties.stacksTo(1)));
        ITEMS.registerSimpleBlockItem(CONNECTOR);
    }

    private static DeferredBlock<ModifierBlock> registerModifier(Kind kind) {
        var name = "concept_modifier_" + kind.getSerializedName();
        var block = BLOCKS.registerBlock(name, properties -> new ModifierBlock(properties, kind), ConceptCore::conceptProperties);
        ITEMS.registerItem(name, properties -> needsDatum(kind)
            ? new ModifierItem(block.get(), properties.stacksTo(1), kind)
            : new BlockItem(block.get(), properties.stacksTo(1)));
        return block;
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        ConceptModifiers.registerPlayerLifecycle();
        bus.addListener((RegisterCapabilitiesEvent event) ->
            event.registerBlockEntity(Capabilities.Item.BLOCK, CORE_ENTITY.get(), (core, side) -> core.intake));
    }

    private static Properties conceptProperties() {
        return Properties.ofFullCopy(HexBlocks.SLATE_BLOCK.get()).noOcclusion().lightLevel(state -> 15);
    }

    private ConceptCore(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(AXIS, Axis.Y).setValue(POWERED, false));
    }

    @Override public CoreEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CoreEntity(pos, state);
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, POWERED);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(AXIS, context.getClickedFace().getAxis());
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack item) {
        if (level instanceof ServerLevel world && level.getBlockEntity(pos) instanceof CoreEntity core
                && item.get(HexDataComponents.IOTA_HOLDER_IOTA.get()) instanceof EntityIota reference
                && (reference.uuidIsPlayer() || reference.getEntity(world) instanceof ServerPlayer)) {
            core.owner = reference.getEntityId();
            if (reference.getEntity(world) instanceof ServerPlayer player) core.profile = player.getGameProfile();
            core.sync();
        }
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(AXIS));
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(AXIS, rotation.rotate(Direction.fromAxisAndDirection(state.getValue(AXIS), Direction.AxisDirection.POSITIVE)).getAxis());
    }

    @Override protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor,
                                           @Nullable Orientation orientation, boolean movedByPiston) {
        if (!(level instanceof ServerLevel world)) return;
        boolean powered = world.hasNeighborSignal(pos);
        if (state.getValue(POWERED) == powered) return;
        world.setBlock(pos, state.setValue(POWERED, powered), UPDATE_CLIENTS);
        if (powered && world.getBlockEntity(pos) instanceof CoreEntity core) core.activate(world, state.getValue(AXIS));
    }

    @Override protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel world, BlockPos pos, boolean movedByPiston) {
        if (!world.getBlockState(pos).is(this)) ConceptModifiers.get(world).removeSource(world, pos);
    }

    private static List<Modifier> findModifiers(ServerLevel world, BlockPos core, Axis axis) {
        var pending = new ArrayDeque<Socket>();
        var seen = new HashSet<BlockPos>();
        var modifiers = new EnumMap<Kind, Modifier>(Kind.class);
        for (var side : Direction.values()) {
            if (side.getAxis() == axis) pending.add(new Socket(core.relative(side), side));
        }
        while (!pending.isEmpty()) {
            var connection = pending.removeFirst();
            if (!world.hasChunkAt(connection.pos)) continue;
            var state = world.getBlockState(connection.pos);
            if (!(state.getBlock() instanceof Connector || state.getBlock() instanceof ModifierBlock)
                    || state.getValue(FACING) != connection.outward || !seen.add(connection.pos)) continue;
            if (state.getBlock() instanceof ModifierBlock block) {
                if (world.getBlockEntity(connection.pos) instanceof ModifierEntity entity
                        && (!needsDatum(block.kind) || accepts(block.kind, entity.datum))) {
                    modifiers.putIfAbsent(block.kind, new Modifier(world.dimension(), core, connection.pos, block.kind,
                        entity.datum instanceof BooleanIota bool && bool.getBool(),
                        entity.datum instanceof DoubleIota amount ? amount.getDouble() : 0));
                }
            } else {
                for (var side : Direction.values()) {
                    if (side.getAxis() != connection.outward.getAxis()) pending.add(new Socket(connection.pos.relative(side), side));
                }
            }
        }
        return List.copyOf(modifiers.values());
    }

    private record Socket(BlockPos pos, Direction outward) {}

    private static boolean needsDatum(Kind kind) {
        return kind == Kind.COMPARISON || kind == Kind.GRID_SIZE || kind == Kind.MAX_HEALTH || kind == Kind.TELEPORT_DROP;
    }

    private static boolean accepts(Kind kind, @Nullable Iota datum) {
        if (kind == Kind.COMPARISON) return datum instanceof BooleanIota;
        if (!(datum instanceof DoubleIota number)) return false;
        if (kind == Kind.TELEPORT_DROP) return Double.isFinite(number.getDouble());
        double bound = kind == Kind.GRID_SIZE ? 2 : 10;
        return Math.abs(number.getDouble()) <= bound;
    }

    private static final class Connector extends ConceptDecoratorBlock {
        private static final Map<Axis, VoxelShape> SHAPES = Map.of(
            Axis.X, box(3, 0, 0, 13, 16, 16), Axis.Y, box(0, 3, 0, 16, 13, 16), Axis.Z, box(0, 0, 3, 16, 16, 13));

        private Connector(Properties properties) { super(properties); }

        @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
            return SHAPES.get(state.getValue(FACING).getAxis());
        }
    }

    private static final class ModifierBlock extends ConceptDecoratorBlock implements EntityBlock {
        private final Kind kind;

        private ModifierBlock(Properties properties, Kind kind) {
            super(properties);
            this.kind = kind;
        }

        @Override public ModifierEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new ModifierEntity(pos, state);
        }

        @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack item) {
            var datum = item.get(HexDataComponents.IOTA_HOLDER_IOTA.get());
            if (needsDatum(kind) && accepts(kind, datum) && level instanceof ServerLevel
                    && level.getBlockEntity(pos) instanceof ModifierEntity entity) {
                entity.datum = datum;
                entity.sync();
            }
        }

        @Override protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel world, BlockPos pos, boolean movedByPiston) {
            if (!world.getBlockState(pos).is(this)) ConceptModifiers.get(world).removeSource(world, pos);
        }
    }

    private static final class ModifierEntity extends HexBlockEntity {
        private @Nullable Iota datum;

        private ModifierEntity(BlockPos pos, BlockState state) { super(MODIFIER_ENTITY.get(), pos, state); }

        @Override protected void loadModData(ValueInput input) {
            datum = input.read("iota", IotaType.TYPED_CODEC).orElse(null);
        }

        @Override protected void saveModData(ValueOutput output) {
            if (datum != null) output.store("iota", IotaType.TYPED_CODEC, datum);
        }
    }

    private static final class ModifierItem extends BlockItem implements IotaHolderItem {
        private final Kind kind;

        private ModifierItem(Block block, Properties properties, Kind kind) {
            super(block, properties);
            this.kind = kind;
        }

        @Override public boolean writeable(ItemStack stack) { return true; }

        @Override public boolean canWrite(ItemStack stack, @Nullable Iota iota) {
            return accepts(kind, iota);
        }

        @Override public void writeDatum(ItemStack stack, @Nullable Iota iota) {
            if (canWrite(stack, iota)) stack.set(HexDataComponents.IOTA_HOLDER_IOTA.get(), iota);
        }
    }

    private static final class CoreItem extends BlockItem implements IotaHolderItem {
        private CoreItem(Block block, Properties properties) { super(block, properties); }

        @Override public boolean writeable(ItemStack stack) { return true; }

        @Override public boolean canWrite(ItemStack stack, @Nullable Iota iota) {
            return iota instanceof EntityIota ref && ref.uuidIsPlayer();
        }

        @Override public void writeDatum(ItemStack stack, @Nullable Iota iota) {
            if (canWrite(stack, iota)) stack.set(HexDataComponents.IOTA_HOLDER_IOTA.get(), iota);
        }
    }

    public static final class CoreEntity extends HexBlockEntity {
        private @Nullable UUID owner;
        private @Nullable GameProfile profile;
        private long media;
        private final MediaFuelIntake intake = new MediaFuelIntake(CAPACITY, () -> media, value -> media = value, this::sync);

        private CoreEntity(BlockPos pos, BlockState state) { super(CORE_ENTITY.get(), pos, state); }

        public long media() { return media; }
        public @Nullable GameProfile profile() { return profile; }

        private void activate(ServerLevel world, Axis axis) {
            if (owner == null || !(world.getEntity(owner) instanceof ServerPlayer player)) return;
            profile = player.getGameProfile();
            var saved = ConceptModifiers.get(world);
            var modifiers = findModifiers(world, getBlockPos(), axis);
            long debit = 0;
            long credit = 0;
            for (var modifier : modifiers) {
                long amount = modifier.kind().dust() * MediaConstants.DUST_UNIT;
                if (amount > 0) debit += amount;
                else credit -= amount;
            }
            long cost = Math.max(debit / 10, debit - credit) * (modifiers.size() + 1) / 2;
            if (media >= 0 && (cost <= 0 || media < cost) && !player.isCreative()) {
                saved.replace(owner, List.of());
                saved.applyAttributes(player);
                return;
            }
            if (media >= 0) media = Math.max(0, media - cost);
            saved.replace(owner, modifiers);
            saved.applyAttributes(player);
            sync();
        }

        @Override protected void saveModData(ValueOutput output) {
            if (owner != null) output.store("stored_player", UUIDUtil.CODEC, owner);
            if (profile != null) output.store("stored_player_profile", ExtraCodecs.STORED_GAME_PROFILE.codec(), profile);
            output.putLong("media", media);
        }

        @Override protected void loadModData(ValueInput input) {
            owner = input.read("stored_player", UUIDUtil.CODEC).orElse(null);
            profile = input.read("stored_player_profile", ExtraCodecs.STORED_GAME_PROFILE.codec()).orElse(null);
            media = Math.clamp(input.getLongOr("media", 0), -1, CAPACITY);
        }
    }
}

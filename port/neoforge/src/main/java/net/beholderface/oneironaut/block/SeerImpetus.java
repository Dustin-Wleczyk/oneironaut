package net.beholderface.oneironaut.block;

import at.petrak.hexcasting.api.block.circle.BlockAbstractImpetus;
import at.petrak.hexcasting.api.casting.circles.BlockEntityAbstractImpetus;
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import at.petrak.hexcasting.api.casting.iota.EntityIota;
import at.petrak.hexcasting.api.utils.TreeList;
import at.petrak.hexcasting.common.lib.HexBlocks;
import at.petrak.hexcasting.common.lib.HexSounds;
import at.petrak.hexcasting.forge.cap.HexCapabilities;
import com.mojang.authlib.GameProfile;
import com.mojang.datafixers.util.Pair;
import java.util.List;
import java.util.UUID;
import net.beholderface.oneironaut.Oneironaut;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

public final class SeerImpetus extends BlockAbstractImpetus {
    private static final int RANGE = 8;
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Oneironaut.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Oneironaut.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Oneironaut.MOD_ID);
    private static final DeferredBlock<SeerImpetus> IMPETUS = BLOCKS.registerBlock("sentinel_trap", SeerImpetus::new,
            () -> Properties.ofFullCopy(HexBlocks.SLATE_BLOCK.get()).strength(2.0f));
    private static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SeerEntity>> IMPETUS_ENTITY =
            ENTITIES.register("sentinel_trap_entity", () -> new BlockEntityType<>(SeerEntity::new, IMPETUS.get()));

    static {
        ITEMS.registerSimpleBlockItem(IMPETUS);
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
    }

    private SeerImpetus(Properties properties) {
        super(properties);
    }

    @Override public BlockEntityType<? extends BlockEntityAbstractImpetus> getBlockEntityType() {
        return IMPETUS_ENTITY.get();
    }

    @Override public SeerEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SeerEntity(pos, state);
    }

    @Override protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level world,
            BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        var carrier = stack.getCapability(HexCapabilities.Item.IOTA);
        if (carrier == null) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (world instanceof ServerLevel server && server.getBlockEntity(pos) instanceof SeerEntity seer
                && carrier.readIota() instanceof EntityIota iota && iota.getEntity(server) instanceof ServerPlayer owner) {
            seer.bind(owner.getGameProfile());
            world.playSound(null, pos, HexSounds.IMPETUS_REDSTONE_DING.value(), SoundSource.BLOCKS, 1f, 1f);
        }
        return InteractionResult.SUCCESS;
    }

    public static void sentinelPlaced(CastingEnvironment env, Vec3 target) {
        if (!(env.getCastingEntity() instanceof ServerPlayer caster)) return;
        var world = env.getWorld();
        var self = env instanceof CircleCastEnv circle ? circle.getImpetus() : null;
        var min = BlockPos.containing(target.subtract(RANGE, 0, RANGE));
        var max = BlockPos.containing(target.add(RANGE, 0, RANGE));
        for (int x = SectionPos.blockToSectionCoord(min.getX()); x <= SectionPos.blockToSectionCoord(max.getX()); x++) {
            for (int z = SectionPos.blockToSectionCoord(min.getZ()); z <= SectionPos.blockToSectionCoord(max.getZ()); z++) {
                var chunk = world.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (var entity : List.copyOf(chunk.getBlockEntities().values())) {
                    if (entity instanceof SeerEntity seer && seer != self && !seer.isRemoved()
                            && Vec3.atCenterOf(seer.getBlockPos()).distanceToSqr(target) < RANGE * RANGE) {
                        seer.trigger(world, caster);
                    }
                }
            }
        }
    }

    public static final class SeerEntity extends BlockEntityAbstractImpetus {
        private static final String OWNER = "stored_player";
        private static final String PROFILE = "stored_player_profile";
        private @Nullable UUID owner;
        private @Nullable GameProfile profile;

        private SeerEntity(BlockPos pos, BlockState state) {
            super(IMPETUS_ENTITY.get(), pos, state);
        }

        private void bind(GameProfile profile) {
            owner = profile.id();
            this.profile = profile;
            sync();
        }

        private void trigger(ServerLevel world, ServerPlayer caster) {
            if (getExecutionState() != null) return;
            var actor = owner == null ? null : world.getPlayerByUUID(owner);
            startExecution(actor instanceof ServerPlayer player ? player : null);
            var state = getExecutionState();
            if (state != null) {
                var image = state.currentImage;
                state.currentImage = image.copy(TreeList.from(List.of(new EntityIota(caster))), image.getParenCount(),
                        image.getParenthesized(), image.getEscapeNext(), image.getSimulateNext(),
                        image.getOpsConsumed(), image.getComponents());
                setChanged();
            }
        }

        @Override public void applyScryingLensOverlay(List<Pair<ItemStack, Component>> lines,
                BlockState state, BlockPos pos, Player observer, Level world, Direction face) {
            super.applyScryingLensOverlay(lines, state, pos, observer, world, face);
            if (profile == null) {
                lines.add(Pair.of(new ItemStack(Items.BARRIER),
                        Component.translatable("hexcasting.tooltip.lens.impetus.redstone.bound.none")));
                return;
            }
            var head = new ItemStack(Items.PLAYER_HEAD);
            head.set(DataComponents.PROFILE, ResolvableProfile.createResolved(profile));
            lines.add(Pair.of(head,
                    Component.translatable("hexcasting.tooltip.lens.impetus.redstone.bound", profile.name())));
        }

        @Override protected void saveModData(ValueOutput output) {
            super.saveModData(output);
            if (owner != null) output.store(OWNER, UUIDUtil.CODEC, owner);
            if (profile != null) output.store(PROFILE, ExtraCodecs.STORED_GAME_PROFILE.codec(), profile);
        }

        @Override protected void loadModData(ValueInput input) {
            super.loadModData(input);
            owner = input.read(OWNER, UUIDUtil.CODEC).orElse(null);
            profile = input.read(PROFILE, ExtraCodecs.STORED_GAME_PROFILE.codec()).orElse(null);
        }
    }
}

package net.beholderface.oneironaut.block;

import at.petrak.hexcasting.forge.casting.BrainsweepData;
import java.util.Map;
import java.util.WeakHashMap;
import net.beholderface.oneironaut.Oneironaut;
import net.beholderface.oneironaut.casting.MindRender;
import net.beholderface.oneironaut.item.Monkfruit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.entity.InsideBlockEffectApplier;

public final class MonkfruitBush extends SweetBerryBushBlock {
    public static final IntegerProperty THOUGHTS = IntegerProperty.create("thoughts", 0, 3);
    private static final TagKey<Block> GROWTH_MEDIA = TagKey.create(Registries.BLOCK, Oneironaut.id("growsmonkfruit"));
    private static final TagKey<net.minecraft.world.entity.EntityType<?>> NO_FEED =
            TagKey.create(Registries.ENTITY_TYPE, Oneironaut.id("monkfruit_blacklist"));
    private static final VoxelShape SMALL = box(3, 0, 3, 13, 8, 13);
    private static final VoxelShape GROWING = box(1, 0, 1, 15, 16, 15);
    private final Map<LivingEntity, Long> nextFeed = new WeakHashMap<>();

    public MonkfruitBush(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(THOUGHTS, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(THOUGHTS);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(AGE)) {
            case 0 -> SMALL;
            case 1, 2 -> GROWING;
            default -> super.getShape(state, world, pos, context);
        };
    }

    @Override protected ItemStack getCloneItemStack(LevelReader world, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(Monkfruit.FRUIT.get());
    }

    @Override public boolean isValidBonemealTarget(LevelReader world, BlockPos pos, BlockState state, BonemealSource source) {
        return false;
    }

    @Override public boolean isBonemealSuccess(Level world, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        return false;
    }

    @Override public void performBonemeal(ServerLevel world, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {}

    @Override protected void randomTick(BlockState state, ServerLevel world, BlockPos pos, RandomSource random) {
        if (state.getValue(AGE) == 3) return;
        boolean minds = !world.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(8, 3, 8), entity ->
                entity instanceof Mob mob && !BrainsweepData.isBrainswept(mob)
                        || entity instanceof Player player && !player.isSpectator()).isEmpty();
        boolean media = nearbyMedia(world, pos);
        if ((!minds && !media) || random.nextInt(minds ? (media ? 4 : 5) : 20) != 0) return;
        grow(world, pos, state, null, false);
        world.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.125f, 1f);
    }

    private static boolean nearbyMedia(ServerLevel world, BlockPos pos) {
        for (var spot : BlockPos.betweenClosed(pos.offset(-4, -2, -4), pos.offset(4, 2, 4))) {
            if (world.hasChunkAt(spot) && world.getBlockState(spot).is(GROWTH_MEDIA)) return true;
        }
        return false;
    }

    @Override protected void entityInside(BlockState state, Level world, BlockPos pos, Entity entity,
            InsideBlockEffectApplier applier, boolean direct) {
        if (!(entity instanceof LivingEntity target) || entity.getType() == EntityTypes.FOX || entity.getType() == EntityTypes.BEE) return;
        target.makeStuckInBlock(state, new Vec3(0.8, 0.75, 0.8));
        if (!(world instanceof ServerLevel server) || !target.isAlive()) return;
        var movement = target.isClientAuthoritative() ? target.getKnownMovement() : target.position().subtract(target.oldPosition());
        if (Math.abs(movement.x) < .003 && Math.abs(movement.z) < .003) return;
        long tick = server.getServer().overworld().getGameTime();
        if (tick < nextFeed.getOrDefault(target, Long.MIN_VALUE)) return;
        nextFeed.put(target, tick + 10);
        if (target instanceof Mob mob && BrainsweepData.isBrainswept(mob)) return;
        if (target instanceof Player) target.hurtServer(server, world.damageSources().sweetBerryBush(), .001f);
        MindRender.applyMindDamage(server, null, target, 2, false);
        if (state.getValue(AGE) == 3 || target.getType().builtInRegistryHolder().is(NO_FEED)) return;
        if (target instanceof Mob mob && BrainsweepData.isBrainswept(mob)) {
            grow(server, pos, state, target, true);
        } else if (server.getRandom().nextInt(target instanceof Player ? 9 : 3) == 0) {
            grow(server, pos, state, target, false);
        }
    }

    private static void grow(ServerLevel world, BlockPos pos, BlockState state, Entity source, boolean fullStage) {
        int thoughts = state.getValue(THOUGHTS);
        var next = fullStage || thoughts == 3
                ? state.setValue(AGE, state.getValue(AGE) + 1).setValue(THOUGHTS, 0)
                : state.setValue(THOUGHTS, thoughts + 1);
        world.setBlock(pos, next, UPDATE_CLIENTS);
        world.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(source, next));
    }

    @Override protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level world, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(Items.SHEARS) && state.getValue(AGE) == 3) return harvest(state, world, pos, player, hand, true);
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player, BlockHitResult hit) {
        return state.getValue(AGE) > 1 ? harvest(state, world, pos, player, InteractionHand.MAIN_HAND, false)
                : InteractionResult.PASS;
    }

    private static InteractionResult harvest(BlockState state, Level world, BlockPos pos, Player player,
            InteractionHand hand, boolean sheared) {
        if (world instanceof ServerLevel server) {
            if (server.getRandom().nextInt(3) == 0) MindRender.applyMindDamage(server, null, player, 1, false);
            int count = 1 + server.getRandom().nextInt(2);
            if (sheared) {
                popResource(world, pos, new ItemStack(Monkfruit.THORNS.get(), count));
                player.getItemInHand(hand).hurtAndBreak(1, player, hand);
            } else {
                popResource(world, pos, new ItemStack(Monkfruit.FRUIT.get(), count + (state.getValue(AGE) == 3 ? 1 : 0)));
            }
            world.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS,
                    1f, .8f + server.getRandom().nextFloat() * .4f);
            var next = state.setValue(AGE, sheared ? 0 : 1).setValue(THOUGHTS, 0);
            world.setBlock(pos, next, UPDATE_CLIENTS);
            world.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, next));
        }
        return InteractionResult.SUCCESS;
    }
}

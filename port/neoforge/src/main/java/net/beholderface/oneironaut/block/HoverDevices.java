package net.beholderface.oneironaut.block;

import at.petrak.hexcasting.common.lib.HexBlocks;
import at.petrak.hexcasting.common.misc.PlayerPositionRecorder;
import at.petrak.hexcasting.common.particles.ConjureParticleOptions;
import java.util.IdentityHashMap;
import java.util.Map;
import net.beholderface.oneironaut.Oneironaut;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class HoverDevices {
    static final int COLOR = 0x8932b8;
    static final int X = 1;
    static final int Y = 2;
    static final int Z = 4;
    private static final double AIM_THRESHOLD = 0.75;
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Oneironaut.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Oneironaut.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Oneironaut.MOD_ID);
    private static final Map<LivingEntity, Integer> RIDERS = new IdentityHashMap<>();

    public static final DeferredBlock<HoverElevatorBlock> ELEVATOR = BLOCKS.registerBlock("hover_elevator",
            HoverElevatorBlock::new, () -> BlockBehaviour.Properties.ofFullCopy(HexBlocks.SLATE_BLOCK.get())
                    .lightLevel(state -> state.getValue(BlockStateProperties.POWERED) ? 15 : 0));
    public static final DeferredBlock<Block> REPEATER = BLOCKS.registerBlock("hover_repeater",
            HoverRepeater::new, () -> BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE)
                    .instabreak().noOcclusion().noCollision());
    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HoverElevatorEntity>> ELEVATOR_ENTITY =
            ENTITIES.register("hover_elevator_entity", () -> new BlockEntityType<>(HoverElevatorEntity::new, ELEVATOR.get()));

    static {
        ITEMS.registerSimpleBlockItem(ELEVATOR);
        ITEMS.registerSimpleBlockItem(REPEATER);
    }

    private HoverDevices() {}

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
            RIDERS.forEach(HoverDevices::move);
            RIDERS.clear();
        });
    }

    static void mark(LivingEntity rider, int axis) {
        RIDERS.merge(rider, axis, (oldAxes, newAxis) -> oldAxes | newAxis);
    }

    private static void move(LivingEntity rider, int axes) {
        if (!rider.isAlive()) return;
        var look = rider.getLookAngle().normalize();
        boolean vertical = (axes & Y) != 0;
        boolean rising = vertical && look.y > 0 && proximity(look.y) <= AIM_THRESHOLD;
        var thrust = rider.isShiftKeyDown() ? Vec3.ZERO : new Vec3(
                (axes & X) == 0 ? 0 : thrust(look.x),
                vertical ? thrust(look.y) : 0,
                (axes & Z) == 0 ? 0 : thrust(look.z));
        if (!rising && (rider.level().getGameTime() % 10 == 0 || !rider.hasEffect(MobEffects.SLOW_FALLING))) {
            rider.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, rider.isShiftKeyDown() ? 60 : 11,
                    0, true, false, true));
        }

        var velocity = rider.getDeltaMovement();
        double observedY = rider instanceof ServerPlayer player ? PlayerPositionRecorder.getMotion(player).y : velocity.y;
        double lift = rising ? 0.08 : 0.01;
        if (thrust.y == 0) {
            if (observedY < -0.0125) lift += 0.025;
            else if (observedY > 0.01) lift = -observedY;
        }
        var next = velocity.add(thrust).add(0, lift, 0);
        rider.setDeltaMovement(next);
        if (rider instanceof ServerPlayer player) {
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
        }
    }

    private static double proximity(double alignment) {
        return Math.sqrt(Math.max(0, 2 - 2 * Math.abs(alignment)));
    }

    private static double thrust(double axis) {
        double proximity = proximity(axis);
        return proximity <= AIM_THRESHOLD ? axis * (1 - proximity) / 15 : 0;
    }

    private static final class HoverRepeater extends Block {
        private static final VoxelShape SHAPE = Shapes.or(box(7, 2, 7, 9, 12, 9),
                box(5, 3, 5, 11, 4, 11), box(6, 2, 6, 10, 3, 10));

        private HoverRepeater(Properties properties) {
            super(properties);
        }

        @Override protected VoxelShape getShape(BlockState state, BlockGetter view, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }

        @Override public void animateTick(BlockState state, Level world, BlockPos pos, RandomSource random) {
            var center = Vec3.atCenterOf(pos).add(0, 0.2, 0);
            for (int index = 0, count = 1 + random.nextInt(3); index < count; index++) {
                world.addParticle(new ConjureParticleOptions(COLOR),
                        center.x + random.nextGaussian() * 0.04, center.y + random.nextGaussian() * 0.04,
                        center.z + random.nextGaussian() * 0.04, 0, 0, 0);
            }
        }
    }
}

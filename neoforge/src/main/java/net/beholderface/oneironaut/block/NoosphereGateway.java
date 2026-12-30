package net.beholderface.oneironaut.block;

import at.petrak.hexcasting.common.particles.ConjureParticleOptions;
import net.beholderface.oneironaut.Oneironaut;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.Portal;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public class NoosphereGateway extends Block implements Portal {
    public static final ResourceKey<Level> NOOSPHERE = ResourceKey.create(Registries.DIMENSION, Oneironaut.id("noosphere"));

    public NoosphereGateway(Properties properties) {
        super(properties);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity,
                                InsideBlockEffectApplier effects, boolean precise) {
        if (!level.isClientSide() && entity instanceof ServerPlayer player && player.canUsePortal(false)) {
            player.setAsInsidePortal(this, pos);
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        Vec3 center = Vec3.atCenterOf(pos);
        boolean returning = level.dimension().equals(NOOSPHERE);
        for (int i = 0; i < 8; i++) {
            Vec3 direction = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
            Vec3 particle = center.add(direction.scale(random.nextDouble() + (returning ? 1 : 0)));
            Vec3 speed = direction.scale(returning ? -0.025 : 0.025 * random.nextDouble());
            level.addParticle(new ConjureParticleOptions(0x6a31d2), particle.x, particle.y, particle.z, speed.x, speed.y, speed.z);
        }
    }

    @Override
    public @Nullable TeleportTransition getPortalDestination(ServerLevel origin, Entity entity, BlockPos gatePos) {
        if (!(entity instanceof ServerPlayer player)) {
            return null;
        }
        if (origin.dimension().equals(NOOSPHERE)) {
            var config = player.getRespawnConfig();
            var respawn = config == null ? null : config.respawnData();
            var home = respawn == null ? null : origin.getServer().getLevel(respawn.dimension());
            if (home == null || home == origin) {
                home = origin.getServer().overworld();
                respawn = home.getRespawnData();
            }
            return transition(home, Vec3.atBottomCenterOf(respawn.pos()), player, false);
        }

        var destination = origin.getServer().getLevel(NOOSPHERE);
        if (destination == null) {
            return null;
        }
        double scale = origin.dimensionType().coordinateScale();
        var column = destination.getWorldBorder().clampToBounds(gatePos.getX() * scale, 0, gatePos.getZ() * scale);
        // Generate the destination chunk before consulting its heightmap.
        destination.getChunkAt(column);
        var landing = destination.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, column);
        if (destination.getBlockState(landing.below()).is(this)) {
            for (var direction : Direction.Plane.HORIZONTAL) {
                var neighbor = landing.relative(direction);
                if (destination.getWorldBorder().isWithinBounds(neighbor)
                    && destination.isEmptyBlock(neighbor) && destination.isEmptyBlock(neighbor.above())
                    && !destination.getBlockState(neighbor.below()).is(this)) {
                    landing = neighbor;
                    break;
                }
            }
        }
        boolean slowFall = landing.getY() <= destination.getMinY() || landing.getY() >= destination.getMaxY() - 2;
        if (slowFall) {
            landing = column.atY(destination.getMaxY() - 2);
        }
        return transition(destination, Vec3.atBottomCenterOf(landing), player, slowFall);
    }

    private static TeleportTransition transition(ServerLevel level, Vec3 position, ServerPlayer player, boolean slowFall) {
        return new TeleportTransition(level, position, Vec3.ZERO, player.getYRot(), player.getXRot(), entity -> {
            TeleportTransition.PLACE_PORTAL_TICKET.onTransition(entity);
            if (slowFall && entity instanceof ServerPlayer passenger) {
                passenger.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 1200));
            }
        });
    }
}

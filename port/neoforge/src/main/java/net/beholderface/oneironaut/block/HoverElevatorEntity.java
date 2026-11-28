package net.beholderface.oneironaut.block;

import at.petrak.hexcasting.common.particles.ConjureParticleOptions;
import net.beholderface.oneironaut.Oneironaut;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED;

public final class HoverElevatorEntity extends BlockEntity {
    private @Nullable BlockPos partner;
    private long nextSearch;
    private int signal;

    HoverElevatorEntity(BlockPos pos, BlockState state) {
        super(HoverDevices.ELEVATOR_ENTITY.get(), pos, state);
    }

    int signal() {
        return signal;
    }

    void tick(ServerLevel world, BlockPos pos, BlockState state) {
        long time = world.getGameTime();
        int riders = 0;
        if (state.getValue(POWERED)) {
            var facing = state.getValue(FACING);
            if (time >= nextSearch || (partner != null && !isPartner(world, partner, facing))) {
                partner = findPartner(world, pos, facing);
                nextSearch = time + 20;
            }
            if (partner != null) {
                var stream = new AABB(pos).minmax(new AABB(partner));
                var entities = world.getEntitiesOfClass(LivingEntity.class, stream,
                        rider -> rider.isAlive() && !(rider instanceof Player player
                                && (player.isSpectator() || player.getAbilities().flying)));
                int axis = switch (facing.getAxis()) {
                    case X -> HoverDevices.X;
                    case Y -> HoverDevices.Y;
                    case Z -> HoverDevices.Z;
                };
                for (var entity : entities) HoverDevices.mark(entity, axis);
                riders = Math.min(15, entities.size());
                if (world.getRandom().nextInt(10) < 3) particle(world, pos, facing);
            }
        } else {
            partner = null;
            nextSearch = time;
        }
        if (time % 10 == 0 && signal != riders) {
            signal = riders;
            world.updateNeighbourForOutputSignal(pos, getBlockState().getBlock());
        }
    }

    private static boolean isPartner(ServerLevel world, BlockPos pos, Direction facing) {
        if (!world.hasChunkAt(pos)) return false;
        var state = world.getBlockState(pos);
        return state.is(HoverDevices.ELEVATOR.get()) && state.getValue(POWERED)
                && state.getValue(FACING) == facing.getOpposite();
    }

    private static @Nullable BlockPos findPartner(ServerLevel world, BlockPos start, Direction facing) {
        int reach = facing.getAxis().isVertical() ? 128 : 64;
        int limit = reach + 1;
        int repeaters = 0;
        for (int distance = 1; distance <= limit; distance++) {
            var pos = start.relative(facing, distance);
            if (world.isOutsideBuildHeight(pos) || !world.hasChunkAt(pos)) break;
            var state = world.getBlockState(pos);
            if (state.is(HoverDevices.ELEVATOR.get())) {
                if (!state.getValue(POWERED)) continue;
                var otherFacing = state.getValue(FACING);
                if (otherFacing == facing.getOpposite()) return pos;
                if (otherFacing == facing) break;
            } else if (state.is(HoverDevices.REPEATER.get()) && repeaters < 3) {
                repeaters++;
                limit = distance + reach;
            } else if (state.is(Oneironaut.HEX_BREAK_IMMUNE) || state.is(RaycastBlockers.BLOCKS_RAYCAST)) {
                break;
            }
        }
        return null;
    }

    private static void particle(ServerLevel world, BlockPos pos, Direction facing) {
        var axis = Vec3.atLowerCornerOf(facing.getUnitVec3i());
        var center = Vec3.atCenterOf(pos).add(axis.scale(0.5));
        var velocity = axis.scale(0.25);
        world.sendParticles(new ConjureParticleOptions(HoverDevices.COLOR),
                center.x, center.y, center.z, 0, velocity.x, velocity.y, velocity.z, 1);
    }
}

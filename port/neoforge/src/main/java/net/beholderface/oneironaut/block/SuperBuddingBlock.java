package net.beholderface.oneironaut.block;

import at.petrak.hexcasting.common.particles.ConjureParticleOptions;
import net.beholderface.oneironaut.Oneironaut;
import net.beholderface.oneironaut.item.RiftResidueItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED;

public final class SuperBuddingBlock extends Block {
    public SuperBuddingBlock(Properties properties) { super(properties); }

    @Override public void randomTick(BlockState state, ServerLevel world, BlockPos pos, RandomSource random) {
        if (random.nextInt(3) != 0) return;
        var direction = Direction.getRandom(random);
        var at = pos.relative(direction);
        var current = world.getBlockState(at);
        var fluid = current.getFluidState();
        boolean water = fluid.getType() == Fluids.WATER;
        boolean space = current.isAir() || (current.is(Blocks.WATER) && fluid.isSource());
        boolean aligned = current.hasProperty(FACING) && current.getValue(FACING) == direction;
        boolean noosphere = world.dimension().equals(NoosphereGateway.NOOSPHERE)
            || world.dimension().equals(RiftResidueItem.DEEP_NOOSPHERE);
        Block next = null;
        if (noosphere) {
            if (space) next = Oneironaut.PSEUDO_BUD_SMALL.get();
            else if (aligned && current.is(Oneironaut.PSEUDO_BUD_SMALL.get())) next = Oneironaut.PSEUDO_BUD_MEDIUM.get();
            else if (aligned && current.is(Oneironaut.PSEUDO_BUD_MEDIUM.get())) next = Oneironaut.PSEUDO_BUD_LARGE.get();
            else if (aligned && current.is(Oneironaut.PSEUDO_BUD_LARGE.get())) next = Oneironaut.PSEUDOAMETHYST_CLUSTER.get();
        } else {
            if (space) next = Blocks.MEDIUM_AMETHYST_BUD;
            else if (aligned && current.is(Blocks.MEDIUM_AMETHYST_BUD)) next = Blocks.LARGE_AMETHYST_BUD;
            else if (aligned && current.is(Blocks.LARGE_AMETHYST_BUD)) next = Blocks.AMETHYST_CLUSTER;
        }
        if (next != null) world.setBlockAndUpdate(at, next.defaultBlockState().setValue(FACING, direction).setValue(WATERLOGGED, water));
    }

    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        var center = Vec3.atCenterOf(pos);
        for (int i = 0, count = 3 + random.nextInt(4); i < count; i++) {
            var point = center.add((2 * random.nextGaussian() - 1) / 7,
                (2 * random.nextGaussian() - 1) / 7, (2 * random.nextGaussian() - 1) / 7);
            level.addParticle(new ConjureParticleOptions(0x8932b8), point.x, point.y, point.z, 0, 0, 0);
        }
    }
}

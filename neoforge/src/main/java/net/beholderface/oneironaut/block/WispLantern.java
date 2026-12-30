package net.beholderface.oneironaut.block;

import at.petrak.hexcasting.api.HexAPI;
import at.petrak.hexcasting.api.pigment.FrozenPigment;
import at.petrak.hexcasting.common.particles.ConjureParticleOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class WispLantern extends Block implements EntityBlock {
    private static final VoxelShape SHAPE = Shapes.or(box(4, 0, 4, 12, 9, 12), box(5, 8, 5, 11, 10, 11));
    private final boolean tinted;

    public WispLantern(Properties properties, boolean tinted) {
        super(properties);
        this.tinted = tinted;
    }

    @Override public WispLanternEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WispLanternEntity(pos, state, tinted);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter view, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                     Player player, InteractionHand hand, BlockHitResult hit) {
        if (HexAPI.instance().findPigment(stack, player.getUUID()) == null
            || !(level.getBlockEntity(pos) instanceof WispLanternEntity lantern)) return InteractionResult.PASS;
        if (!level.isClientSide()) lantern.paint(new FrozenPigment(stack.copyWithCount(1), player.getUUID()));
        return InteractionResult.SUCCESS;
    }

    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof WispLanternEntity lantern)) return;
        var center = Vec3.atBottomCenterOf(pos).add(0, 0.2, 0);
        var color = lantern.pigment().getColorProvider().getColor(level.getGameTime(), center);
        level.addParticle(new ConjureParticleOptions(color),
            center.x + random.nextGaussian() / 50, center.y, center.z + random.nextGaussian() / 50,
            (random.nextDouble() - 0.5) / 100, (random.nextDouble() - 0.5) / 5000, (random.nextDouble() - 0.5) / 100);
    }
}

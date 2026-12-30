package net.beholderface.oneironaut.block;

import at.petrak.hexcasting.api.block.HexBlockEntity;
import at.petrak.hexcasting.api.misc.MediaConstants;
import at.petrak.hexcasting.api.pigment.FrozenPigment;
import at.petrak.hexcasting.common.lib.HexItems;
import net.beholderface.oneironaut.casting.idea.IdeaEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import ram.talia.hexal.common.entities.WanderingWisp;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED;

public final class WispBatteryEntity extends HexBlockEntity {
    public static final long CAPACITY = 6400L * MediaConstants.DUST_UNIT;
    private static final long SPAWN_COST = 2L * MediaConstants.CRYSTAL_UNIT;
    private static final DyeColor[] COLORS = DyeColor.values();
    private final boolean decorative;
    private final MediaFuelIntake intake;
    private long media;

    WispBatteryEntity(BlockPos pos, BlockState state, boolean decorative) {
        super(decorative ? WispDevices.DECORATIVE_ENTITY.get() : WispDevices.BATTERY_ENTITY.get(), pos, state);
        this.decorative = decorative;
        this.intake = new MediaFuelIntake(decorative ? 0 : CAPACITY, () -> media,
            value -> media = value, this::mediaChanged);
    }

    public long media() { return media; }
    public ResourceHandler<ItemResource> intake() { return intake; }

    void tick(ServerLevel level, BlockPos pos, BlockState state) {
        long time = level.getGameTime();
        if (media < 0 && time % 2 == 0) level.updateNeighbourForOutputSignal(pos, state.getBlock());
        if (!state.getValue(POWERED) || time % 80 != 0 || (!decorative && media >= 0 && media < SPAWN_COST)) return;
        var center = Vec3.atCenterOf(pos);
        if (level.getEntitiesOfClass(WanderingWisp.class, AABB.ofSize(center, 64, 64, 64), wisp -> wisp.isAlive()).size() >= 20) return;
        var wisp = new WanderingWisp(level, center.add(0, 1, 0));
        wisp.setPigment(randomPigment(level.getRandom()));
        if (decorative) wisp.getPersistentData().putBoolean(IdeaEntities.DECORATIVE, true);
        if (level.addFreshEntity(wisp) && !decorative && media >= 0) {
            media -= SPAWN_COST;
            mediaChanged();
        }
    }

    static FrozenPigment randomPigment(RandomSource random) {
        var dye = COLORS[random.nextInt(COLORS.length)];
        return new FrozenPigment(new ItemStack(HexItems.DYE_PIGMENTS.get(dye).get()), Util.NIL_UUID);
    }

    private void mediaChanged() {
        sync();
        if (level instanceof ServerLevel world) {
            world.updateNeighbourForOutputSignal(getBlockPos(), getBlockState().getBlock());
        }
    }

    @Override protected void loadModData(ValueInput input) {
        media = decorative ? 0 : Math.clamp(input.getLongOr("media", 0), -1, CAPACITY);
    }

    @Override protected void saveModData(ValueOutput output) {
        if (!decorative) output.putLong("media", media);
    }
}

package net.beholderface.oneironaut.block;

import at.petrak.hexcasting.api.block.HexBlockEntity;
import at.petrak.hexcasting.api.pigment.FrozenPigment;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class WispLanternEntity extends HexBlockEntity {
    private FrozenPigment pigment = FrozenPigment.DEFAULT.get();

    WispLanternEntity(BlockPos pos, BlockState state, boolean tinted) {
        super(tinted ? WispDevices.TINTED_ENTITY.get() : WispDevices.LANTERN_ENTITY.get(), pos, state);
    }

    public FrozenPigment pigment() { return pigment; }

    public void paint(FrozenPigment next) {
        pigment = next;
        sync();
    }

    @Override protected void loadModData(ValueInput input) {
        pigment = input.read("color", FrozenPigment.CODEC).orElseGet(FrozenPigment.DEFAULT);
    }

    @Override protected void saveModData(ValueOutput output) {
        output.store("color", FrozenPigment.CODEC, pigment);
    }
}

package net.beholderface.oneironaut.item;

import at.petrak.hexcasting.common.items.ItemStaff;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class EchoStaff extends ItemStaff {
    public EchoStaff(Properties properties) {
        super(properties);
    }

    @Override public InteractionResult use(Level world, Player player, InteractionHand hand) {
        var result = super.use(world, player, hand);
        if (result.consumesAction() && world.isClientSide() && !player.isShiftKeyDown()) {
            player.playSound(SoundEvents.SCULK_CLICKING, 0.5F, 1.0F);
        }
        return result;
    }

    @Override public void playResetSound(Player player, InteractionHand hand) {
        player.playSound(SoundEvents.SCULK_SHRIEKER_SHRIEK, 0.5F, 1.0F);
    }
}

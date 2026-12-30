package net.beholderface.oneironaut.item;

import at.petrak.hexcasting.api.addldata.ADPigment;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.item.IotaHolderItem;
import at.petrak.hexcasting.api.item.PigmentItem;
import at.petrak.hexcasting.api.mod.HexConfig;
import at.petrak.hexcasting.api.pigment.ColorProvider;
import net.beholderface.oneironaut.Oneironaut;
import net.beholderface.oneironaut.casting.iotatypes.DimIota;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.TimeZone;
import java.util.UUID;

public final class RiftResidueItem extends Item implements IotaHolderItem, PigmentItem {
    public static final ResourceKey<Level> DEEP_NOOSPHERE = ResourceKey.create(Registries.DIMENSION, Oneironaut.id("deep_noosphere"));
    private static final int[] SKY = {0x080085, 0xff4c00, 0x8bd4ff, 0x8bd4ff, 0x8bd4ff, 0xce3d00, 0x080085, 0x090092};
    private static final ColorProvider PIGMENT = new ColorProvider() {
        @Override protected int getRawColor(float time, Vec3 position) {
            long day = 86_400_000;
            float progress = Math.floorMod(System.currentTimeMillis() + TimeZone.getDefault().getRawOffset(), day) / (float) day;
            return ADPigment.morphBetweenColors(SKY, new Vec3(1, 1, 1), progress, Vec3.ZERO);
        }
    };

    public RiftResidueItem(Properties properties) {
        super(properties);
    }

    @Override public int getUseDuration(ItemStack stack, LivingEntity user) { return 128; }

    @Override public ItemUseAnimation getUseAnimation(ItemStack stack) { return ItemUseAnimation.EAT; }

    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (!(level instanceof ServerLevel origin)) return stack;
        var destination = origin.getServer().getLevel(DEEP_NOOSPHERE);
        if (destination == null || !HexConfig.server().canTeleportInThisDimension(DEEP_NOOSPHERE)) return stack;
        if (destination != origin) {
            double scale = origin.dimensionType().coordinateScale() / destination.dimensionType().coordinateScale();
            var position = destination.getWorldBorder().clampVec3ToBound(user.getX() * scale, 64, user.getZ() * scale);
            if (user.teleport(new TeleportTransition(destination, position, Vec3.ZERO, user.getYRot(), user.getXRot(),
                TeleportTransition.PLACE_PORTAL_TICKET)) == null) return stack;
        }
        if (!(user instanceof Player player) || !player.hasInfiniteMaterials()) stack.shrink(1);
        return stack;
    }

    @Override public Iota readIota(ItemStack stack) { return new DimIota(DEEP_NOOSPHERE); }
    @Override public boolean writeable(ItemStack stack) { return false; }
    @Override public boolean canWrite(ItemStack stack, @Nullable Iota iota) { return false; }
    @Override public void writeDatum(ItemStack stack, @Nullable Iota iota) {}
    @Override public ColorProvider provideColor(ItemStack stack, UUID owner) { return PIGMENT; }
}

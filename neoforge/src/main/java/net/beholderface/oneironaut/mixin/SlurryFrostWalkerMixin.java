package net.beholderface.oneironaut.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.beholderface.oneironaut.Oneironaut;
import net.beholderface.oneironaut.block.ThoughtSlurry;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.enchantment.EnchantedItemInUse;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.effects.EnchantmentLocationBasedEffect;
import net.minecraft.world.item.enchantment.effects.ReplaceDisk;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.blockpredicates.BlockPredicate;
import net.minecraft.world.level.levelgen.feature.stateproviders.SimpleStateProvider;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

@Mixin(Enchantment.class)
abstract class SlurryFrostWalkerMixin {
    @WrapOperation(method = "runLocationChangedEffects", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/effects/EnchantmentLocationBasedEffect;onChangedBlock(Lnet/minecraft/server/level/ServerLevel;ILnet/minecraft/world/item/enchantment/EnchantedItemInUse;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Z)V"))
    private void oneironaut$freezeSlurry(EnchantmentLocationBasedEffect effect, ServerLevel world, int level,
                                       EnchantedItemInUse item, Entity entity, Vec3 position, boolean active,
                                       Operation<Void> original) {
        original.call(effect, world, level, item, entity, position, active);
        if (!(effect instanceof ReplaceDisk disk)
                || !(disk.blockState().value() instanceof SimpleStateProvider state)
                || !state.state().is(Blocks.FROSTED_ICE)
                || world.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                    .get(Enchantments.FROST_WALKER).map(Holder::value).orElse(null) != (Object) this) return;

        var slurry = BlockPredicate.allOf(
            BlockPredicate.matchesTag(Direction.UP, BlockTags.AIR),
            BlockPredicate.matchesBlocks(ThoughtSlurry.BLOCK.get()),
            BlockPredicate.matchesFluids(ThoughtSlurry.SOURCE.get()),
            BlockPredicate.unobstructed());
        var frost = new ReplaceDisk(disk.radius(), disk.height(), disk.offset(), Optional.of(slurry),
            Holder.direct(new SimpleStateProvider(Oneironaut.FROSTED_MEDIA_ICE.get().defaultBlockState())),
            disk.triggerGameEvent());
        frost.apply(world, level, item, entity, position);
    }
}

package net.beholderface.oneironaut.casting.erosion;

import net.beholderface.oneironaut.Oneironaut;
import net.beholderface.oneironaut.casting.concept.ConceptModifiers;
import net.beholderface.oneironaut.block.ThoughtSlurry;
import net.beholderface.oneironaut.item.RiftResidueItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class DeepErosion {
    private static final TagKey<Block> IMMUNE = TagKey.create(Registries.BLOCK, Oneironaut.id("deeperosionimmune"));
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, Oneironaut.MOD_ID);
    public static final DeferredHolder<MobEffect, MobEffect> DISINTEGRATION = EFFECTS.register("disintegration",
        () -> new Disintegration().addAttributeModifier(Attributes.MAX_HEALTH, Oneironaut.id("disintegration"),
            -1, AttributeModifier.Operation.ADD_VALUE));
    public static final DeferredHolder<MobEffect, Protection> PROTECTION = EFFECTS.register("disintegration_protection", Protection::new);

    private DeepErosion() {}

    public static void register(IEventBus bus) {
        EFFECTS.register(bus);
        NeoForge.EVENT_BUS.addListener(DeepErosion::afterEntityTick);
    }

    private static boolean exempt(LivingEntity entity) {
        return entity instanceof Player player && (player.isCreative() || player.isSpectator());
    }

    private static void afterEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity entity) || !entity.isAlive()
            || !(entity.level() instanceof ServerLevel level) || !level.dimension().equals(RiftResidueItem.DEEP_NOOSPHERE)
            || level.getGameTime() % 20 != 0 || exempt(entity)) return;

        boolean shielded = ErosionShields.get(level).absorb(level, entity.getEyePosition(), 2);
        if (shielded || entity instanceof ServerPlayer player && ConceptModifiers.get(level).protects(player)) {
            var protectedEffect = entity.getEffect(PROTECTION);
            if (protectedEffect == null || protectedEffect.getDuration() <= 40) {
                entity.removeEffect(DISINTEGRATION);
                entity.addEffect(new MobEffectInstance(PROTECTION, 100, 0, true, true));
            }
        } else if (!entity.hasEffect(PROTECTION)) {
            var effect = entity.getEffect(DISINTEGRATION);
            if (effect == null || effect.getDuration() <= 40) {
                int amplifier = effect == null ? 0 : effect.getAmplifier();
                entity.addEffect(new MobEffectInstance(DISINTEGRATION, 100, amplifier, true, true));
            }
        }
    }

    public static void tickChunk(ServerLevel level, LevelChunk chunk, int randomTickSpeed) {
        if (!level.dimension().equals(RiftResidueItem.DEEP_NOOSPHERE)) return;
        var random = level.getRandom();
        var base = chunk.getPos().getBlockAt(0, level.getMinY(), 0);
        for (int i = 0; i < randomTickSpeed / 3; i++) {
            var pos = base.offset(random.nextInt(16), random.nextInt(level.getHeight()), random.nextInt(16));
            var state = chunk.getBlockState(pos);
            if (state.isAir() || state.is(IMMUNE) || state.is(ThoughtSlurry.BLOCK.get())
                || state.getDestroySpeed(level, pos) < 0) continue;
            if (!ErosionShields.get(level).absorb(level, Vec3.atCenterOf(pos), 1)) {
                level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            }
        }
    }

    private static final class Disintegration extends MobEffect {
        Disintegration() { super(MobEffectCategory.HARMFUL, 0x8f6b94); }

        @Override public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) { return duration % 30 == 0; }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier) {
            if (exempt(entity) || entity.hasEffect(PROTECTION)) return true;
            var attribute = entity.getAttribute(Attributes.MAX_HEALTH);
            if (attribute == null) return true;
            var id = Oneironaut.id("disintegration");
            var current = attribute.getModifier(id);
            double reduction = (current == null ? 0 : current.amount()) - (amplifier + 1);
            if (entity.getMaxHealth() <= amplifier + 1) {
                entity.hurtServer(level, entity.damageSources().genericKill(), Float.MAX_VALUE);
            } else {
                attribute.removeModifier(id);
                attribute.addPermanentModifier(new AttributeModifier(id, reduction, AttributeModifier.Operation.ADD_VALUE));
                if (entity.getHealth() > entity.getMaxHealth()) entity.setHealth(entity.getMaxHealth());
            }
            return true;
        }
    }

    public static final class Protection extends MobEffect {
        Protection() { super(MobEffectCategory.BENEFICIAL, 0x8d6acc); }
        @Override public void onEffectStarted(LivingEntity entity, int amplifier) { entity.removeEffect(DISINTEGRATION); }
    }
}

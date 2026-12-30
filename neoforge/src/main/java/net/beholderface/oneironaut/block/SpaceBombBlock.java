package net.beholderface.oneironaut.block;

import at.petrak.hexcasting.api.block.HexBlockEntity;
import at.petrak.hexcasting.api.block.circle.BlockCircleComponent;
import at.petrak.hexcasting.api.casting.mishaps.Mishap;
import at.petrak.hexcasting.common.lib.HexDamageTypes;
import at.petrak.hexcasting.common.particles.ConjureParticleOptions;
import at.petrak.hexcasting.forge.casting.BrainsweepData;
import net.beholderface.oneironaut.Oneironaut;
import net.beholderface.oneironaut.item.RiftResidueItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import ram.talia.hexal.HexalNative;

import static at.petrak.hexcasting.api.block.circle.BlockCircleComponent.ENERGIZED;

public final class SpaceBombBlock extends Block implements EntityBlock {
    public SpaceBombBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(ENERGIZED, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockCircleComponent.ENERGIZED);
    }

    @Override public Charge newBlockEntity(BlockPos pos, BlockState state) { return new Charge(pos, state); }

    @Override public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                                     BlockEntityType<T> type) {
        if (type != Oneironaut.SPACE_BOMB_ENTITY.get()) return null;
        return (world, pos, current, entity) -> {
            if (entity instanceof Charge charge) charge.tick(world, pos, current);
        };
    }

    public static final class Charge extends HexBlockEntity {
        public static final int COUNTDOWN_LENGTH = 600;
        private static final int IMMINENT = 100;
        private static final double REACH = 16;
        private static final TagKey<EntityType<?>> AUTOSPARE = TagKey.create(Registries.ENTITY_TYPE, Oneironaut.id("render_autospare"));
        private static final TagKey<EntityType<?>> FLAY_WHITELIST = TagKey.create(Registries.ENTITY_TYPE, Oneironaut.id("render_flay_whitelist"));
        private static final TagKey<EntityType<?>> FLAY_BLACKLIST = TagKey.create(Registries.ENTITY_TYPE, Oneironaut.id("render_flay_blacklist"));
        private BlockPos origin;
        private int countdown = COUNTDOWN_LENGTH;

        public Charge(BlockPos pos, BlockState state) {
            super(Oneironaut.SPACE_BOMB_ENTITY.get(), pos, state);
            origin = pos.immutable();
        }

        public int countdown() { return countdown; }

        private void tick(Level level, BlockPos pos, BlockState state) {
            if (!pos.equals(origin)) {
                if (level instanceof ServerLevel world) {
                    origin = pos.immutable();
                    countdown = COUNTDOWN_LENGTH;
                    world.setBlockAndUpdate(pos, state.setValue(ENERGIZED, false));
                    sync();
                }
                return;
            }
            boolean armed = state.getValue(ENERGIZED);
            boolean imminent = countdown < IMMINENT;
            if (armed && countdown > 0) countdown--;
            else if (!armed && countdown < COUNTDOWN_LENGTH && level.getGameTime() % 10 == 0) countdown++;
            else if (!armed && countdown == COUNTDOWN_LENGTH) return;

            if (!(level instanceof ServerLevel world)) {
                showParticles(level, pos, armed, imminent);
                return;
            }
            setChanged();
            if (armed && countdown > 0 && countdown % 20 == 0) {
                var sound = imminent ? SoundEvents.BELL_BLOCK : SoundEvents.UI_BUTTON_CLICK.value();
                float pitch = imminent ? 1f : (COUNTDOWN_LENGTH - countdown) * 1.25f / COUNTDOWN_LENGTH;
                world.playSound(null, pos, sound, SoundSource.BLOCKS, imminent ? 0.75f : 1f, pitch);
                sync();
            }
            if (!armed && countdown % 20 == 0) sync();
            if (!armed || !imminent) return;
            var center = Vec3.atCenterOf(pos);
            var nearby = world.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(REACH),
                entity -> entity.isAlive() && entity.position().distanceToSqr(center) <= REACH * REACH);
            for (var entity : nearby) entity.push(entity.getEyePosition().subtract(center).normalize().scale(0.025));
            if (countdown == 0) {
                world.removeBlock(pos, false);
                world.explode(null, pos.getX(), pos.getY(), pos.getZ(), 5, Level.ExplosionInteraction.BLOCK);
                for (var entity : nearby) {
                    if (!warded(world, center, entity.position())) applyMindDamage(world, entity, (float) Math.floor(REACH - entity.position().distanceTo(center)));
                    entity.push(entity.getEyePosition().subtract(center).normalize().scale(2));
                }
                world.playSound(null, pos, SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 2f, 0.75f);
                boolean noosphere = world.dimension().equals(NoosphereGateway.NOOSPHERE)
                    || world.dimension().equals(RiftResidueItem.DEEP_NOOSPHERE);
                Block output = noosphere ? Oneironaut.GATE.get() : HexalNative.Companion.getSLIPWAY().get();
                world.setBlockAndUpdate(pos, output.defaultBlockState());
            }
        }

        private void showParticles(Level level, BlockPos pos, boolean armed, boolean imminent) {
            var random = level.getRandom();
            var center = Vec3.atCenterOf(pos);
            int direction = armed ? imminent ? countdown < 15 ? 25 : 5 : 1 : -1;
            int count = armed ? imminent ? (int) Math.ceil(Math.pow(IMMINENT - countdown, 1.5) + 8) : 8 : 2;
            for (int index = 0; index < count; index++) {
                var vector = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
                var at = center.add(vector.multiply(
                    random.nextDouble() + (armed ? 0 : 0.5),
                    random.nextDouble() + (armed ? 0 : 0.5),
                    random.nextDouble() + (armed ? 0 : 0.5)));
                double speed = 0.025 * direction;
                int color = armed && random.nextInt(4) == 0 ? 0x3296ff : armed ? 0xae31d2 : 0x6a31d2;
                level.addParticle(new ConjureParticleOptions(color), at.x, at.y, at.z,
                    Math.signum(vector.x) * random.nextDouble() * speed,
                    Math.signum(vector.y) * random.nextDouble() * speed,
                    Math.signum(vector.z) * random.nextDouble() * speed);
            }
        }

        private static boolean warded(ServerLevel world, Vec3 start, Vec3 end) {
            var ward = BuiltInRegistries.BLOCK.getValue(Oneironaut.id("hex_resistant_block"));
            return BlockGetter.traverseBlocks(start, end, world,
                (level, pos) -> level.getBlockState(pos).is(ward) ? Boolean.TRUE : null, level -> Boolean.FALSE);
        }

        private static void applyMindDamage(ServerLevel world, LivingEntity entity, float health) {
            if (health <= 0 || !entity.isAlive()
                    || (entity instanceof Mob mob && BrainsweepData.isBrainswept(mob))
                    || (entity instanceof Player player && (player.isCreative() || player.isSpectator()))) return;
            var damage = entity.damageSources().source(HexDamageTypes.OVERCAST);
            if (entity.isInvulnerableTo(world, damage)) return;
            var type = entity.getType().builtInRegistryHolder();
            float amount = type.is(AUTOSPARE) ? Math.min(health, entity.getHealth() - 0.1f) : health;
            if (amount > 0) Mishap.trulyHurt(entity, damage, amount);
            if (entity.isAlive() && entity.getHealth() <= 1 && entity instanceof Mob mob
                    && (mob.getMaxHealth() <= 100 || type.is(FLAY_WHITELIST)) && !type.is(FLAY_BLACKLIST)) {
                BrainsweepData.setBrainswept(mob);
                world.playSound(null, mob.blockPosition(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.BLOCKS, 0.5f, 1f);
            }
        }

        @Override protected void saveModData(ValueOutput output) {
            output.putInt("countdown", countdown);
            output.store("cached_position", BlockPos.CODEC, origin);
        }

        @Override protected void loadModData(ValueInput input) {
            countdown = Math.clamp(input.getIntOr("countdown", COUNTDOWN_LENGTH), 0, COUNTDOWN_LENGTH);
            origin = input.read("cached_position", BlockPos.CODEC).orElseGet(this::getBlockPos);
        }
    }
}

package net.beholderface.oneironaut.item;

import at.petrak.hexcasting.api.casting.ParticleSpray;
import at.petrak.hexcasting.api.misc.MediaConstants;
import at.petrak.hexcasting.api.pigment.FrozenPigment;
import at.petrak.hexcasting.common.items.magic.ItemMediaHolder;
import at.petrak.hexcasting.common.lib.HexDataComponents;
import at.petrak.hexcasting.common.lib.HexSounds;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.beholderface.oneironaut.Oneironaut;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import ram.talia.hexal.HexalNative;
import ram.talia.hexal.common.entities.BaseCastingWisp;
import ram.talia.hexal.common.entities.ProjectileWisp;
import ram.talia.hexal.common.entities.TickingWisp;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.function.Consumer;

public final class WispWrangler extends ItemMediaHolder {
    private static final long TWO_THIRDS_MAX = Long.MAX_VALUE / 3 * 2;
    private static final int COOLDOWN = 20;

    public WispWrangler(Properties properties) { super(properties); }

    @Override public boolean canProvideMedia(ItemStack stack) { return false; }
    @Override public boolean canRecharge(ItemStack stack) { return true; }

    @Override
    public InteractionResult use(Level world, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        var contents = stack.get(Oneironaut.STORED_WISP.get());
        if (contents == null) {
            var target = aimedWisp(player);
            if (target == null) return InteractionResult.PASS;
            if (!(world instanceof ServerLevel level)) return InteractionResult.SUCCESS;
            return capture(level, player, stack, target);
        }
        if (player.isShiftKeyDown()) {
            if (world instanceof ServerLevel level) {
                stack.remove(Oneironaut.STORED_WISP.get());
                player.getCooldowns().addCooldown(stack, COOLDOWN / 2);
                level.playSound(null, player, HexSounds.ABACUS_SHAKE.value(), SoundSource.PLAYERS, 1, 1);
                var pigment = storedPigment(level, contents);
                ParticleSpray.burst(player.position().add(0, 0.125, 0), 1, 64).sprayParticles(level, pigment);
            }
            return InteractionResult.SUCCESS;
        }
        if (contents.kind() != Kind.PROJECTILE) return InteractionResult.PASS;
        if (!(world instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        return release(level, player, stack, contents, player.getEyePosition().add(player.getViewVector(1).scale(0.25)));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var stack = context.getItemInHand();
        var contents = stack.get(Oneironaut.STORED_WISP.get());
        var player = context.getPlayer();
        if (contents == null || player == null || player.isShiftKeyDown() || contents.kind() != Kind.TICKING) {
            return InteractionResult.PASS;
        }
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        var place = context.getClickedPos().relative(context.getClickedFace());
        return release(level, player, stack, contents, Vec3.atCenterOf(place));
    }

    private static @Nullable BaseCastingWisp aimedWisp(Player player) {
        var eye = player.getEyePosition();
        var path = player.getViewVector(1).scale(player.entityInteractionRange());
        var end = player.level().clip(new ClipContext(eye, eye.add(path), ClipContext.Block.COLLIDER,
            ClipContext.Fluid.NONE, player)).getLocation();
        var bounds = player.getBoundingBox().expandTowards(path).inflate(1);
        var hit = ProjectileUtil.getEntityHitResult(player, eye, end, bounds,
            entity -> entity.isAlive() && (entity instanceof TickingWisp || entity instanceof ProjectileWisp),
            eye.distanceToSqr(end));
        return hit == null ? null : (BaseCastingWisp) hit.getEntity();
    }

    private InteractionResult capture(ServerLevel level, Player player, ItemStack stack, BaseCastingWisp wisp) {
        if (!wisp.isAlive() || wisp.getSeon() || wisp.getMedia() <= 0) return refuse(level, player);
        long media = wisp.getMedia();
        boolean owned = player.getUUID().equals(wisp.owner());
        if (!stack.has(HexDataComponents.MEDIA_MAX.get())) {
            if (!owned) return refuse(level, player);
            long dust = MediaConstants.DUST_UNIT;
            long cap = Math.ceilDiv(media, dust) > Long.MAX_VALUE / dust ? Long.MAX_VALUE : Math.ceilDiv(media, dust) * dust;
            ItemMediaHolder.withMedia(stack, Math.max(0, media - MediaConstants.SHARD_UNIT), cap);
        } else {
            long cost = owned ? MediaConstants.SHARD_UNIT
                : media > TWO_THIRDS_MAX ? Long.MAX_VALUE : media + Math.ceilDiv(media, 2);
            if (!player.isCreative() && getMedia(stack) < cost) return refuse(level, player);
            var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            wisp.saveWithoutId(output);
            var data = output.buildResult();
            data.remove("Passengers");
            stack.set(Oneironaut.STORED_WISP.get(), new StoredWisp(wisp instanceof TickingWisp ? Kind.TICKING : Kind.PROJECTILE, data));
            pay(player, stack, cost);
        }
        wisp.discard();
        player.getCooldowns().addCooldown(stack, COOLDOWN);
        feedback(level, player, wisp);
        return InteractionResult.SUCCESS;
    }

    private InteractionResult release(ServerLevel level, Player player, ItemStack stack, StoredWisp contents, Vec3 position) {
        long cost = MediaConstants.SHARD_UNIT;
        if ((!player.isCreative() && getMedia(stack) < cost) || !stack.has(HexDataComponents.MEDIA_MAX.get())) {
            return refuse(level, player);
        }
        BaseCastingWisp wisp = contents.kind() == Kind.TICKING
            ? new TickingWisp(HexalNative.Companion.getTICKING_WISP().get(), level)
            : new ProjectileWisp(HexalNative.Companion.getPROJECTILE_WISP().get(), level);
        wisp.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), contents.data()));
        wisp.snapTo(position);
        if (contents.kind() == Kind.PROJECTILE) {
            wisp.setDeltaMovement(player.getViewVector(1).normalize().scale(wisp.getDeltaMovement().length()));
        }
        if (!level.getWorldBorder().isWithinBounds(wisp.blockPosition()) || !level.noCollision(wisp)
            || !level.addFreshEntity(wisp)) return refuse(level, player);
        stack.remove(Oneironaut.STORED_WISP.get());
        pay(player, stack, cost);
        player.getCooldowns().addCooldown(stack, COOLDOWN);
        feedback(level, player, wisp);
        return InteractionResult.SUCCESS;
    }

    private static InteractionResult refuse(ServerLevel level, Player player) {
        level.playSound(null, player, HexSounds.CAST_FAILURE.value(), SoundSource.PLAYERS, 1, 1);
        return InteractionResult.FAIL;
    }

    private void pay(Player player, ItemStack stack, long cost) {
        if (!player.isCreative()) setMedia(stack, getMedia(stack) - cost);
    }

    private static FrozenPigment storedPigment(ServerLevel level, StoredWisp contents) {
        return TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), contents.data())
            .read("pigment", FrozenPigment.CODEC).orElseGet(FrozenPigment.DEFAULT);
    }

    private static void feedback(ServerLevel level, Player player, BaseCastingWisp wisp) {
        level.playSound(null, player, HexSounds.CAST_HERMES.value(), SoundSource.PLAYERS, 1, 1);
        var start = player.getEyePosition();
        var end = wisp.position().add(0, 0.05, 0);
        int count = Math.max(1, (int) (start.distanceTo(end) * 3));
        for (int i = 0; i <= count; i++) {
            ParticleSpray.cloud(start.lerp(end, (double) i / count), 0.05, 1).sprayParticles(level, wisp.pigment());
        }
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                         Consumer<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltip, flag);
        var contents = stack.get(Oneironaut.STORED_WISP.get());
        String prefix = "oneironaut.tooltip.wispcapturedevice.";
        if (contents == null) {
            tooltip.accept(Component.translatable(prefix +
                (stack.has(HexDataComponents.MEDIA_MAX.get()) ? "nowisp" : "uninitialized")));
        } else {
            var program = contents.data().get("hex");
            long media = contents.data().getLongOr("media", 0);
            tooltip.accept(Component.translatable(prefix + "haswisp", media / MediaConstants.DUST_UNIT, signature(program)));
        }
    }

    private static String signature(@Nullable Object program) {
        if (program == null) return "?";
        try {
            var hash = MessageDigest.getInstance("SHA-256").digest(program.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash, 0, 6);
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException(error);
        }
    }

    public enum Kind implements StringRepresentable {
        TICKING("ticking"), PROJECTILE("projectile");

        private final String id;
        Kind(String id) { this.id = id; }
        @Override public String getSerializedName() { return id; }
    }

    public record StoredWisp(Kind kind, CompoundTag data) {
        private static final StringRepresentable.EnumCodec<Kind> KIND_CODEC = StringRepresentable.fromEnum(Kind::values);
        public static final Codec<StoredWisp> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            KIND_CODEC.fieldOf("kind").forGetter(StoredWisp::kind),
            CompoundTag.CODEC.fieldOf("entity").forGetter(StoredWisp::data)
        ).apply(instance, StoredWisp::new));
        public static final StreamCodec<ByteBuf, StoredWisp> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL.map(projectile -> projectile ? Kind.PROJECTILE : Kind.TICKING, kind -> kind == Kind.PROJECTILE), StoredWisp::kind,
            ByteBufCodecs.COMPOUND_TAG, StoredWisp::data, StoredWisp::new);
    }
}

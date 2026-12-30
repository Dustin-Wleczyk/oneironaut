package net.beholderface.oneironaut.casting.concept;

import at.petrak.hexcasting.common.lib.HexAttributes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.beholderface.oneironaut.Oneironaut;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

public final class ConceptModifiers extends SavedData {
    private static final Codec<List<Modifier>> MODIFIERS = Codec.withAlternative(
        Modifier.CODEC.listOf(), Modifier.CODEC.xmap(List::of, List::getFirst));
    private static final Codec<ConceptModifiers> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, MODIFIERS)
        .fieldOf("active").xmap(ConceptModifiers::new, saved -> saved.active).codec();
    private static final SavedDataType<ConceptModifiers> TYPE = new SavedDataType<>(
        Oneironaut.id("concept_erosion_protection"), ignored -> new ConceptModifiers(Map.of()), ignored -> CODEC);
    private final Map<UUID, List<Modifier>> active;

    private ConceptModifiers(Map<UUID, List<Modifier>> active) {
        this.active = new HashMap<>(active);
    }

    public static ConceptModifiers get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public static void registerPlayerLifecycle() {
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) get(player.level()).applyAttributes(player);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) get(player.level()).applyAttributes(player);
        });
    }

    public boolean protects(ServerPlayer player) {
        return find(player.getUUID(), Kind.ANTI_EROSION) != null;
    }

    public @Nullable Modifier find(UUID owner, Kind kind) {
        for (var modifier : active.getOrDefault(owner, List.of())) {
            if (modifier.kind == kind) return modifier;
        }
        return null;
    }

    public void replace(UUID owner, List<Modifier> modifiers) {
        if (modifiers.isEmpty()) {
            if (active.remove(owner) != null) setDirty();
        } else {
            active.put(owner, List.copyOf(modifiers));
            setDirty();
        }
    }

    public void applyAttributes(ServerPlayer player) {
        applyAttribute(player, Kind.GRID_SIZE, HexAttributes.GRID_ZOOM);
        applyAttribute(player, Kind.MAX_HEALTH, Attributes.MAX_HEALTH);
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
    }

    private void applyAttribute(ServerPlayer player, Kind kind, Holder<Attribute> type) {
        var attribute = player.getAttribute(type);
        if (attribute == null) return;
        var id = Oneironaut.id("concept_modifier/" + kind.id);
        var active = find(player.getUUID(), kind);
        attribute.removeModifier(id);
        if (active != null) {
            attribute.addTransientModifier(new AttributeModifier(id, active.amount, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
    }

    public void removeSource(ServerLevel level, BlockPos pos) {
        var entries = active.entrySet().iterator();
        while (entries.hasNext()) {
            var entry = entries.next();
            var owner = entry.getKey();
            var old = entry.getValue();
            var remaining = old.stream().filter(modifier -> !modifier.isFrom(level, pos)).toList();
            if (remaining.size() == old.size()) continue;
            if (remaining.isEmpty()) entries.remove();
            else entry.setValue(remaining);
            for (var dimension : level.getServer().getAllLevels()) {
                if (dimension.getEntity(owner) instanceof ServerPlayer player) {
                    applyAttributes(player);
                    break;
                }
            }
            setDirty();
        }
    }

    public enum Kind implements StringRepresentable {
        ANTI_EROSION("antierosion", 10_000),
        FALSY("falsy", 1_000),
        COMPARISON("comparison", 1_000),
        TELEPORT_DROP("gtp_drop", 1_000),
        STACK_SIZE("stack_size", 1_000),
        // The original attribute payload stores the multiplier under "attribute",
        // leaving the cost calculator's top-level "potency" at zero.
        GRID_SIZE("gridsize", -100),
        MAX_HEALTH("maxhealth", -100);

        public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);
        private final String id;
        private final int dust;

        Kind(String id, int dust) {
            this.id = id;
            this.dust = dust;
        }

        @Override public String getSerializedName() { return id; }

        public int dust() { return dust; }
    }

    public record Modifier(ResourceKey<Level> dimension, BlockPos core, BlockPos modifier, Kind kind, boolean comparison, double amount) {
        private static final Codec<Modifier> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Modifier::dimension),
            BlockPos.CODEC.fieldOf("core").forGetter(Modifier::core),
            BlockPos.CODEC.fieldOf("modifier").forGetter(Modifier::modifier),
            Kind.CODEC.optionalFieldOf("kind", Kind.ANTI_EROSION).forGetter(Modifier::kind),
            Codec.BOOL.optionalFieldOf("comparison", false).forGetter(Modifier::comparison),
            Codec.DOUBLE.optionalFieldOf("amount", 0.0).forGetter(Modifier::amount)
        ).apply(instance, Modifier::new));

        private boolean isFrom(ServerLevel level, BlockPos pos) {
            return dimension.equals(level.dimension()) && (core.equals(pos) || modifier.equals(pos));
        }
    }
}

package net.beholderface.oneironaut.casting.erosion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.beholderface.oneironaut.Oneironaut;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public final class ErosionShields extends SavedData {
    private record Shield(BlockPos min, BlockPos max, long remaining) {
        private static final Codec<Shield> CODEC = RecordCodecBuilder.create(i -> i.group(
            BlockPos.CODEC.fieldOf("min").forGetter(Shield::min),
            BlockPos.CODEC.fieldOf("max").forGetter(Shield::max),
            Codec.LONG.validate(value -> value > 0 ? com.mojang.serialization.DataResult.success(value) : com.mojang.serialization.DataResult.error(() -> "Shield durability must be positive")).fieldOf("remaining").forGetter(Shield::remaining)
        ).apply(i, Shield::new));

        boolean covers(BlockPos target) {
            return target.getX() >= min.getX() && target.getX() <= max.getX()
                && target.getY() >= min.getY() && target.getY() <= max.getY()
                && target.getZ() >= min.getZ() && target.getZ() <= max.getZ();
        }
    }

    private static final Codec<ErosionShields> CODEC =
        Shield.CODEC.listOf().xmap(ErosionShields::new, ledger -> ledger.shields);
    private static final SavedDataType<ErosionShields> TYPE =
        new SavedDataType<>(Oneironaut.id("disintegration"), ctx -> new ErosionShields(List.of()), ctx -> CODEC);
    private final List<Shield> shields;

    private ErosionShields(List<Shield> shields) { this.shields = new ArrayList<>(shields); }

    public static ErosionShields get(ServerLevel level) { return level.getDataStorage().computeIfAbsent(TYPE); }

    public void add(BlockPos min, BlockPos max, long durability) {
        shields.add(new Shield(min.immutable(), max.immutable(), durability));
        setDirty();
    }

    public boolean absorb(ServerLevel level, Vec3 point, long hits) {
        var position = BlockPos.containing(point);
        var iterator = shields.listIterator();
        while (iterator.hasNext()) {
            var shield = iterator.next();
            if (!shield.covers(position)) continue;
            long remaining = shield.remaining - hits;
            if (remaining <= 0) iterator.remove();
            else iterator.set(new Shield(shield.min, shield.max, remaining));
            setDirty();
            level.playSound(null, position, remaining <= 0 ? SoundEvents.GLASS_BREAK : SoundEvents.GLASS_HIT,
                SoundSource.BLOCKS, remaining <= 0 ? 0.5f : 1f, remaining <= 0 ? 0.2f : 0.5f);
            return true;
        }
        return false;
    }
}

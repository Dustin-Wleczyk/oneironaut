package net.beholderface.oneironaut.feature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;

public final class NoosphereDeposits {
    private NoosphereDeposits() {}

    public record Vein(Holder<Block> material, Holder<Block> host) implements Feature {
        public static final MapCodec<Vein> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BuiltInRegistries.BLOCK.holderByNameCodec().fieldOf("mainblockid").forGetter(Vein::material),
            BuiltInRegistries.BLOCK.holderByNameCodec().fieldOf("carvedblockid").forGetter(Vein::host)
        ).apply(instance, Vein::new));

        @Override
        public MapCodec<Vein> codec() { return CODEC; }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            Vec3 direction = new Vec3(random.nextDouble() - 0.5, random.nextDouble() - 0.5, random.nextDouble() - 0.5).normalize();
            int bottom = level.getMinY();
            int top = level.getMaxY();
            while (bottom <= top && !level.getBlockState(origin.atY(bottom)).is(host)) bottom++;
            if (bottom > top) return false;

            int end = bottom + 1;
            while (end <= top && level.getBlockState(origin.atY(end)).is(host)) end++;
            int y = bottom + (int) (random.nextGaussian() * (end - bottom - 1));
            int length = (int) (random.nextGaussian() * 15);
            int chunkX = SectionPos.blockToSectionCoord(origin.getX());
            int chunkZ = SectionPos.blockToSectionCoord(origin.getZ());
            Vec3 point = new Vec3(SectionPos.sectionToBlockCoord(chunkX) + 8, y, SectionPos.sectionToBlockCoord(chunkZ) + 8);
            boolean placed = false;
            for (int i = 0; i < length; i++, point = point.add(direction)) {
                BlockPos pos = BlockPos.containing(point);
                if (SectionPos.blockToSectionCoord(pos.getX()) != chunkX || SectionPos.blockToSectionCoord(pos.getZ()) != chunkZ) break;
                if (!level.isOutsideBuildHeight(pos) && level.getBlockState(pos).is(host)) {
                    placed |= level.setBlock(pos, material.value().defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
            return placed;
        }
    }

    public record Blob(Holder<Block> material, int size, int squish, int falloff, int immersion) implements Feature {
        public static final MapCodec<Blob> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BuiltInRegistries.BLOCK.holderByNameCodec().fieldOf("mainblockid").forGetter(Blob::material),
            Codec.intRange(1, 11).fieldOf("size").forGetter(Blob::size),
            Codec.intRange(1, 32).fieldOf("squish").forGetter(Blob::squish),
            Codec.intRange(1, 32).fieldOf("falloff").forGetter(Blob::falloff),
            Codec.intRange(1, 32).fieldOf("immersion").forGetter(Blob::immersion)
        ).apply(instance, Blob::new));

        @Override
        public MapCodec<Blob> codec() { return CODEC; }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            var surface = NoosphereTerrain.slurrySurface(level, origin.offset(random.nextInt(10) - 5, 0, random.nextInt(10) - 5));
            if (surface == null) return false;

            BlockPos center = surface.below(random.nextInt(immersion));
            int width = size * 2 + 1;
            int maxSpread = Math.max(1, 3 * width / falloff);
            BlockPos corner = center.offset(-size, -size / squish, -size);
            var state = material.value().defaultBlockState();
            boolean placed = false;
            for (int x = 0; x < width; x++) {
                for (int y = 0; y < width / squish; y++) {
                    for (int z = 0; z < width; z++) {
                        var stretched = corner.offset(x, y * squish, z);
                        if (stretched.distManhattan(center) >= random.nextInt(maxSpread)) continue;
                        var pos = corner.offset(x, y, z);
                        if (!level.isOutsideBuildHeight(pos)
                            && Arrays.stream(Direction.values()).anyMatch(side -> !level.isEmptyBlock(pos.relative(side)))) {
                            placed |= level.setBlock(pos, state, Block.UPDATE_CLIENTS);
                        }
                    }
                }
            }
            return placed;
        }
    }
}

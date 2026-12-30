package net.beholderface.oneironaut.feature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.beholderface.oneironaut.Oneironaut;
import net.beholderface.oneironaut.block.ThoughtSlurry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

public final class NoosphereTerrain {
    private static final DeferredRegister<MapCodec<? extends Feature>> TYPES =
        DeferredRegister.create(Registries.FEATURE_TYPE, Oneironaut.MOD_ID);

    private NoosphereTerrain() {}

    public static void register(IEventBus bus) {
        TYPES.register("noosphere_sea_island", () -> Island.CODEC);
        TYPES.register("noosphere_sea_volcano", () -> Volcano.CODEC);
        TYPES.register("block_blob", () -> NoosphereDeposits.Blob.CODEC);
        TYPES.register("block_vein", () -> NoosphereDeposits.Vein.CODEC);
        TYPES.register(bus);
    }

    public record Island(int diameter, Holder<Block> block) implements Feature {
        public static final MapCodec<Island> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.intRange(1, 25).fieldOf("size").forGetter(Island::diameter),
            BuiltInRegistries.BLOCK.holderByNameCodec().fieldOf("blockid").forGetter(Island::block)
        ).apply(instance, Island::new));

        @Override
        public MapCodec<Island> codec() {
            return CODEC;
        }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            BlockPos surface = slurrySurface(level, origin.offset(random.nextInt(10) - 5, 0, random.nextInt(10) - 5));
            if (surface == null) {
                return false;
            }
            BlockState stone = block.value().defaultBlockState();
            disk(level, surface, diameter, stone, random, 1);
            if (diameter >= 19) {
                disk(level, surface.below(), 11, stone, random, 1);
                if (random.nextInt(5) == 0) placeTreeMarkers(level, surface, stone, random, 7, 2 + random.nextInt(5));
            }
            if (diameter >= 11) {
                disk(level, surface.below(diameter >= 19 ? 2 : 1), 7, stone, random, 1);
                if (diameter == 11 && random.nextInt(5) == 0) placeTreeMarkers(level, surface, stone, random, 4, 1 + random.nextInt(3));
            }
            return true;
        }
    }

    public record Volcano(Holder<Block> rock, Holder<Block> core) implements Feature {
        public static final MapCodec<Volcano> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BuiltInRegistries.BLOCK.holderByNameCodec().fieldOf("mainblockid").forGetter(Volcano::rock),
            BuiltInRegistries.BLOCK.holderByNameCodec().fieldOf("secondaryblockid").forGetter(Volcano::core)
        ).apply(instance, Volcano::new));

        @Override
        public MapCodec<Volcano> codec() {
            return CODEC;
        }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            BlockPos center = new BlockPos((origin.getX() & ~15) + 8, origin.getY(), (origin.getZ() & ~15) + 8);
            BlockPos surface = slurrySurface(level, center);
            if (surface == null) {
                return false;
            }
            double radius = 23;
            for (int offset = -63; offset < 14 && radius > 3.75; offset++, radius -= 0.25) {
                BlockPos layer = surface.above(offset);
                int width = (int) radius * 2 + 1;
                disk(level, layer, width, rock.value().defaultBlockState(), random, 1);
                if (radius >= 4.5) {
                    disk(level, layer, width - 4, core.value().defaultBlockState(), random, 1);
                } else {
                    disk(level, layer, radius == 4.25 ? 5 : 7, Blocks.AIR.defaultBlockState(), random, 1);
                    if (radius == 4.25) {
                        disk(level, layer, 5, Oneironaut.PSEUDOAMETHYST_CLUSTER.get().defaultBlockState(), random, 0.125);
                    }
                }
            }
            level.setBlock(surface.atY(9), Oneironaut.GATE.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            int[][] rim = {{-4,0,1},{-4,0,-2},{-4,1,-2},{-3,0,-3},{-2,0,-3},{-2,1,-3},{-2,0,-4},
                {1,0,-4},{3,0,-3},{4,0,-1},{4,0,1},{2,0,3},{0,0,4},{-2,0,4}};
            for (int[] point : rim) {
                level.setBlock(surface.atY(13).offset(point[0], point[1], point[2]), rock.value().defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            return true;
        }
    }

    static @Nullable BlockPos slurrySurface(WorldGenLevel level, BlockPos origin) {
        for (int y = Math.max(origin.getY() + 1, level.getMinY()); y <= 32; y++) {
            BlockPos pos = origin.atY(y);
            if (level.getFluidState(pos).getType() == ThoughtSlurry.SOURCE.get() && level.isEmptyBlock(pos.above())) {
                return pos;
            }
        }
        return null;
    }

    private static void placeTreeMarkers(WorldGenLevel level, BlockPos surface, BlockState stone,
                                         RandomSource random, int spread, int count) {
        for (int i = 0; i < count; i++) {
            var at = surface.offset(random.nextInt(2 * spread + 1) - spread, 1, random.nextInt(2 * spread + 1) - spread);
            if (level.isEmptyBlock(at) && level.getBlockState(at.below()).is(stone.getBlock())) {
                level.setBlock(at, Oneironaut.EDIFIED_TREE_SPAWNER.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    private static void disk(WorldGenLevel level, BlockPos center, int diameter, BlockState state,
                             RandomSource random, double fill) {
        double radiusSquared = diameter * diameter / 4.0;
        for (int x = -diameter / 2; x <= diameter / 2; x++) {
            for (int z = -diameter / 2; z <= diameter / 2; z++) {
                if (x * x + z * z > radiusSquared || (fill < 1 && random.nextDouble() >= fill)) {
                    continue;
                }
                BlockPos pos = center.offset(x, 0, z);
                if (level.isOutsideBuildHeight(pos)) {
                    continue;
                }
                BlockState old = level.getBlockState(pos);
                if (old.isAir() || old.is(ThoughtSlurry.BLOCK.get()) || old.is(Oneironaut.BASALT.get())
                    || old.is(Oneironaut.INSUBSTANTIAL_PSEUDOAMETHYST.get())) {
                    level.setBlock(pos, state, Block.UPDATE_CLIENTS);
                }
            }
        }
    }
}

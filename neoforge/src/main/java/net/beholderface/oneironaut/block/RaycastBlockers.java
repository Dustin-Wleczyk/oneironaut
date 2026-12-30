package net.beholderface.oneironaut.block;

import net.beholderface.oneironaut.Oneironaut;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TintedGlassBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class RaycastBlockers {
    public static final TagKey<Block> BLOCKS_RAYCAST = TagKey.create(Registries.BLOCK, Oneironaut.id("blocksraycast"));
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Oneironaut.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Oneironaut.MOD_ID);

    static {
        var stone = BLOCKS.registerSimpleBlock("raycast_blocker", () -> BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE));
        var glass = BLOCKS.registerBlock("raycast_blocker_glass", TintedGlassBlock::new,
                () -> BlockBehaviour.Properties.ofFullCopy(Blocks.TINTED_GLASS));
        ITEMS.registerSimpleBlockItem(stone);
        ITEMS.registerSimpleBlockItem(glass);
    }

    private RaycastBlockers() {}

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
    }
}

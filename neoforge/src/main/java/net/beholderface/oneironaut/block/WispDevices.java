package net.beholderface.oneironaut.block;

import net.beholderface.oneironaut.Oneironaut;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.BlockCapability;
import at.petrak.hexcasting.api.pigment.FrozenPigment;
import java.util.function.Consumer;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import at.petrak.hexcasting.common.lib.HexBlocks;

public final class WispDevices {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Oneironaut.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Oneironaut.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Oneironaut.MOD_ID);

    public static final DeferredBlock<WispBattery> BATTERY = BLOCKS.registerBlock("wisp_battery",
        props -> new WispBattery(props, false), WispDevices::batteryProperties);
    public static final DeferredBlock<WispBattery> DECORATIVE = BLOCKS.registerBlock("decorative_wisp_battery",
        props -> new WispBattery(props, true), WispDevices::batteryProperties);
    public static final DeferredBlock<WispLantern> LANTERN = BLOCKS.registerBlock("wisp_lantern",
        props -> new WispLantern(props, false), () -> BlockBehaviour.Properties.ofFullCopy(Blocks.GLASS).lightLevel(state -> 15));
    public static final DeferredBlock<WispLantern> TINTED = BLOCKS.registerBlock("wisp_lantern_tinted",
        props -> new WispLantern(props, true), () -> BlockBehaviour.Properties.ofFullCopy(Blocks.GLASS));

    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WispBatteryEntity>> BATTERY_ENTITY =
        ENTITIES.register("wisp_battery_entity", () -> new BlockEntityType<>(
            (pos, state) -> new WispBatteryEntity(pos, state, false), BATTERY.get()));
    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WispBatteryEntity>> DECORATIVE_ENTITY =
        ENTITIES.register("decorative_wisp_battery_entity", () -> new BlockEntityType<>(
            (pos, state) -> new WispBatteryEntity(pos, state, true), DECORATIVE.get()));
    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WispLanternEntity>> LANTERN_ENTITY =
        ENTITIES.register("wisp_lantern_entity", () -> new BlockEntityType<>(
            (pos, state) -> new WispLanternEntity(pos, state, false), LANTERN.get()));
    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WispLanternEntity>> TINTED_ENTITY =
        ENTITIES.register("wisp_lantern_entity_tinted", () -> new BlockEntityType<>(
            (pos, state) -> new WispLanternEntity(pos, state, true), TINTED.get()));

    static {
        ITEMS.registerSimpleBlockItem(BATTERY);
        ITEMS.registerSimpleBlockItem(DECORATIVE);
        ITEMS.registerSimpleBlockItem(LANTERN);
        ITEMS.registerSimpleBlockItem(TINTED);
    }

    private static final BlockCapability<FrozenPigment, Void> LANTERN_PIGMENT =
        BlockCapability.createVoid(Oneironaut.id("wisp_lantern_pigment"), FrozenPigment.class);
    @SuppressWarnings("rawtypes")
    private static final BlockCapability<Consumer, Void> LANTERN_PAINT =
        BlockCapability.createVoid(Oneironaut.id("wisp_lantern_paint"), Consumer.class);

    private WispDevices() {}

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        bus.addListener((RegisterCapabilitiesEvent event) -> {
            event.registerBlockEntity(Capabilities.Item.BLOCK, BATTERY_ENTITY.get(), (battery, side) -> battery.intake());
            event.registerBlockEntity(LANTERN_PIGMENT, LANTERN_ENTITY.get(), (lantern, context) -> lantern.pigment());
            registerLanternPainting(event, LANTERN_ENTITY.get());
            registerLanternPainting(event, TINTED_ENTITY.get());
        });
    }

    private static void registerLanternPainting(RegisterCapabilitiesEvent event, BlockEntityType<WispLanternEntity> type) {
        event.registerBlockEntity(LANTERN_PAINT, type, (lantern, context) -> (Consumer<FrozenPigment>) lantern::paint);
    }

    private static BlockBehaviour.Properties batteryProperties() {
        return BlockBehaviour.Properties.ofFullCopy(HexBlocks.SLATE_BLOCK.get()).noOcclusion()
            .lightLevel(state -> state.getValue(BlockStateProperties.POWERED) ? 15 : 0);
    }
}

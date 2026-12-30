package net.beholderface.oneironaut

import net.beholderface.oneironaut.recipe.InfusionRecipe
import net.beholderface.oneironaut.block.SuperBuddingBlock
import net.beholderface.oneironaut.block.EdifiedTreeSpawner
import net.minecraft.world.level.block.entity.BlockEntityType
import at.petrak.hexcasting.api.HexAPI
import at.petrak.hexcasting.forge.cap.HexCapabilities
import at.petrak.hexcasting.forge.cap.adimpl.CapStaticMediaHolder
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.minecraft.world.item.Item
import net.minecraft.world.item.ToolMaterial
import at.petrak.hexcasting.api.HexRegistries
import at.petrak.hexcasting.api.casting.ActionRegistryEntry
import at.petrak.hexcasting.api.casting.castables.Action
import at.petrak.hexcasting.api.casting.castables.ConstMediaAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.iota.DoubleIota
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.NullIota
import at.petrak.hexcasting.api.casting.math.HexDir
import at.petrak.hexcasting.api.casting.math.HexPattern
import at.petrak.hexcasting.api.casting.mishaps.MishapDisallowedSpell
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota
import at.petrak.hexcasting.api.misc.MediaConstants
import at.petrak.hexcasting.common.lib.HexBlocks
import net.beholderface.oneironaut.block.NoosphereGateway
import net.beholderface.oneironaut.block.CollapsedSlipway
import net.beholderface.oneironaut.item.RiftResidueItem
import net.beholderface.oneironaut.casting.patterns.spells.great.OpDimTeleport
import net.beholderface.oneironaut.casting.patterns.spells.great.OpErosionShield
import net.beholderface.oneironaut.casting.erosion.DeepErosion
import net.beholderface.oneironaut.block.MediaGelBlock
import net.beholderface.oneironaut.block.InactiveSlipwayBlock
import net.beholderface.oneironaut.feature.NoosphereTerrain
import net.beholderface.oneironaut.casting.patterns.spells.great.OpInfuseMedia
import net.beholderface.oneironaut.block.SlipwaySuppressorBlock
import net.beholderface.oneironaut.block.ThoughtSlurry
import net.beholderface.oneironaut.casting.SoulprintActions
import net.beholderface.oneironaut.casting.patterns.rod.RodActions
import net.beholderface.oneironaut.item.ReverberationRod
import net.beholderface.oneironaut.casting.idea.IdeaActions
import net.beholderface.oneironaut.casting.idea.IdeaEntities
import net.beholderface.oneironaut.casting.idea.IdeaLedger
import net.beholderface.oneironaut.casting.iotatypes.DimIota
import net.beholderface.oneironaut.casting.iotatypes.SoulprintIota
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.core.registries.Registries
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.tags.TagKey
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.material.MapColor
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.AmethystClusterBlock
import net.minecraft.world.level.block.state.BlockBehaviour
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.ModContainer
import net.neoforged.fml.common.Mod
import net.neoforged.fml.config.ModConfig
import net.neoforged.neoforge.common.ModConfigSpec
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.server.ServerStartedEvent
import net.neoforged.neoforge.registries.DeferredRegister
import java.util.function.Supplier
import ram.talia.hexal.HexalNative
import net.beholderface.oneironaut.block.HoverDevices
import net.beholderface.oneironaut.block.SentinelSensor
import net.beholderface.oneironaut.block.SeerImpetus
import net.beholderface.oneironaut.block.ExtradimensionalBoundary
import net.beholderface.oneironaut.item.Monkfruit
import net.beholderface.oneironaut.item.OneironautPigments
import net.beholderface.oneironaut.block.CircleMarker
import net.beholderface.oneironaut.casting.patterns.spells.OpCircle
import net.beholderface.oneironaut.casting.patterns.spells.great.OpSwapSpace
import net.beholderface.oneironaut.casting.detection.DetectionShielding
import net.beholderface.oneironaut.casting.detection.ReadSentinel
import net.beholderface.oneironaut.casting.detection.ShiftSentinel
import net.beholderface.oneironaut.casting.detection.HeimdallsGambit
import net.beholderface.oneironaut.casting.MindRender
import net.beholderface.oneironaut.casting.InstillPsyche
import net.beholderface.oneironaut.casting.detection.UpliftingResonance
import net.beholderface.oneironaut.block.RaycastBlockers
import net.beholderface.oneironaut.block.WispDevices
import net.beholderface.oneironaut.item.EchoStaff
import net.beholderface.oneironaut.item.LibraryCard
import net.beholderface.oneironaut.item.MemoryFragment
import net.beholderface.oneironaut.item.WispWrangler
import net.minecraft.core.component.DataComponentType
import net.beholderface.oneironaut.block.FrostedMediaIceBlock
import net.beholderface.oneironaut.block.ConceptDecoratorBlock
import net.beholderface.oneironaut.block.ConceptCore
import net.beholderface.oneironaut.block.TransformingSkulls
import net.beholderface.oneironaut.block.MediaCell
import net.beholderface.oneironaut.block.SpaceBombBlock
import at.petrak.hexcasting.api.block.circle.BlockCircleComponent
import net.beholderface.oneironaut.casting.patterns.spells.OpAdvanceAutomaton
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.Rarity
import java.util.function.UnaryOperator
import net.beholderface.oneironaut.casting.patterns.spells.OpWriteBottomlessTrinket
import net.beholderface.oneironaut.item.BottomlessTrinket
import net.beholderface.oneironaut.item.EndlessPhial

@Mod(Oneironaut.MOD_ID)
class Oneironaut(bus: IEventBus, container: ModContainer) {
    init {
        val types = DeferredRegister.create(HexRegistries.IOTA_TYPE, MOD_ID)
        types.register("dim") { -> DimIota.TYPE }
        types.register("uuid") { -> SoulprintIota.TYPE }
        types.register(bus)
        blocks.register(bus)
        items.register(bus)
        blockEntities.register(bus)
        itemComponents.register(bus)
        bus.addListener { event: RegisterCapabilitiesEvent ->
            event.registerItem(HexCapabilities.Item.MEDIA, { stack, _ ->
                CapStaticMediaHolder({ MediaConstants.SHARD_UNIT * 3 / 2 }, 1500, stack)
            }, PSEUDOAMETHYST_SHARD.get())
        }
        ReverberationRod.registerLifecycle()
        SoulprintActions.register(bus)
        ThoughtSlurry.register(bus)
        WispDevices.register(bus)
        HoverDevices.register(bus)
        SentinelSensor.register(bus)
        SeerImpetus.register(bus)
        ExtradimensionalBoundary.register(bus)
        Monkfruit.register(bus)
        OneironautPigments.register(bus)
        ConceptCore.register(bus)
        RaycastBlockers.register(bus)
        TransformingSkulls.register(bus)
        NoosphereTerrain.register(bus)
        InfusionRecipe.register(bus)
        DeepErosion.register(bus)
        container.registerConfig(ModConfig.Type.SYNCED, config)
        NeoForge.EVENT_BUS.addListener { event: ServerStartedEvent ->
            val world = event.server.overworld()
            IdeaLedger.get(world).correctExpired(world.gameTime)
        }

        val actions = DeferredRegister.create(HexRegistries.ACTION, MOD_ID)
        RodActions.register(actions)
        DetectionShielding.register(bus, actions)
        ReadSentinel.register(actions)
        ShiftSentinel.register(actions)
        HeimdallsGambit.register(actions)
        MindRender.register(bus, actions)
        InstillPsyche.register(bus, actions)
        UpliftingResonance.register(bus, actions)
        fun register(id: String, angles: String, direction: HexDir, action: Action) {
            actions.register(id) { -> ActionRegistryEntry(HexPattern.fromAngleString(angles, direction), action) }
        }
        fun register(id: String, angles: String, direction: HexDir, argc: Int, price: Long = 0,
                     read: (List<Iota>, CastingEnvironment) -> List<Iota>) {
            val action = object : ConstMediaAction {
                override val argc = argc
                override val mediaCost = price
                override fun execute(args: List<Iota>, env: CastingEnvironment) = read(args, env)
            }
            register(id, angles, direction, action)
        }

        register("getdim1", "wqwqwqwqwqwaeqqe", HexDir.WEST, 0) { _, env -> listOf(DimIota(env.world)) }
        register("getdim2", "wqwqwqwqwqwaqeeq", HexDir.WEST, 0, MediaConstants.DUST_UNIT / 10) { _, env ->
            val player = env.castingEntity as? ServerPlayer
            listOf(player?.let { HexAPI.instance().getSentinel(it) }?.dimension()?.let(::DimIota) ?: NullIota())
        }
        register("getdim/overworld", "wqwqwqwqwqwawedewdwedew", HexDir.NORTH_EAST, 0, MediaConstants.DUST_UNIT / 10) { _, _ ->
            if (!allowOverworld.get()) throw MishapDisallowedSpell("disallowed", id("getdim/overworld"))
            listOf(DimIota(Level.OVERWORLD))
        }
        register("getdim/nether", "wqwqwqwqwqwaqaaqaw", HexDir.NORTH_EAST, 0, MediaConstants.DUST_UNIT / 10) { _, _ ->
            if (!allowNether.get()) throw MishapDisallowedSpell("disallowed", id("getdim/nether"))
            listOf(DimIota(Level.NETHER))
        }
        register("getdimheight", "awqqqwqwqwqwqwq", HexDir.NORTH_EAST, 1) { args, env ->
            val dim = resolve(args[0], env)
            listOf(DoubleIota(dim.minY.toDouble()), DoubleIota(dim.maxY.toDouble()))
        }
        register("getdimscale", "wawawqwqwqwqwqw", HexDir.NORTH_WEST, 1) { args, env ->
            listOf(DoubleIota(resolve(args[0], env).dimensionType().coordinateScale()))
        }
        register("getsoulprint", "qqaqwedee", HexDir.EAST, 0, MediaConstants.DUST_UNIT / 10) { _, env ->
            SoulprintActions.imprint(env)
        }
        register("signitem", "qqaqwedeea", HexDir.EAST, SoulprintActions.sign)
        register("checksignature", "qqaqwedeed", HexDir.EAST, 1, MediaConstants.DUST_UNIT / 10, SoulprintActions::compare)
        register("writeidea", "eweweweweweeewqaqwe", HexDir.EAST, IdeaActions.inscribe)
        register("readidea", "qwqwqwqwqwqqqwedewq", HexDir.WEST, 1, MediaConstants.DUST_UNIT / 8, IdeaActions::value)
        register("readideatime", "qwqwqwqwqwqqqeqaqeq", HexDir.WEST, 1, read = IdeaActions::timestamp)
        register("readideawriter", "qwqwqwqwqwqaeqedeqe", HexDir.WEST, 2, read = IdeaActions::writer)
        register("readideatype", "qwqwqqqaqqqwqwqqqaq", HexDir.WEST, 1, read = IdeaActions::type)
        register("writeidea_entity", "weweeedeeewewdqqaw", HexDir.SOUTH_EAST, IdeaEntities.inscribe)
        register("releaseidea_entity", "wqwqdqaqdqwqwaeedw", HexDir.SOUTH_WEST, IdeaEntities.release)
        register("infusemedia", "wwaqqqqqeqqqwwwqqeqqwwwqqweqadadadaqeqeqadadadaqe", HexDir.EAST, OpInfuseMedia)
        register("advanceautomaton", "qqwqwqwaqeee", HexDir.SOUTH_WEST, OpAdvanceAutomaton)
        register("circle", "wwwwwwqwwwwwwqwwwwwwqwwwwwwqwwwwwwqwwwwww", HexDir.SOUTH_EAST, OpCircle)
        register("swapspace", "wqqqwwwwwqqqwwwqdaqadwqqwdaqadweqeqqqqeqeqaqeqedeqeqa", HexDir.EAST, OpSwapSpace)
        register("craftbottomlesstrinket", "wwqeeeeewqqqqqewwaqeqwqeqqqeqwqeq", HexDir.EAST, OpWriteBottomlessTrinket)
        register("dimteleport", "qeewwwweeqeqeewwwweeqdqqdwwwdqeqdwwwdqdadwwdqdwwddadaqadaawww", HexDir.NORTH_EAST, OpDimTeleport)
        register("erosionshield", "wwqwwqwwqwwqwwqwwaeqwwqqqwwqaeadaqadaawww", HexDir.WEST, OpErosionShield)
        actions.register(bus)
    }

    private fun resolve(value: Iota, env: CastingEnvironment): ServerLevel =
        (value as? DimIota)?.toWorld(env.world.server) ?: throw MishapInvalidIota.ofType(value, 0, "oneironaut:imprint")

    companion object {
        const val MOD_ID = "oneironaut"
        @JvmStatic fun id(path: String) = Identifier.fromNamespaceAndPath(MOD_ID, path)
        @JvmField val HEX_BREAK_IMMUNE = TagKey.create(Registries.BLOCK, id("hexbreakimmune"))

        private val blocks = DeferredRegister.createBlocks(MOD_ID)
        private val items = DeferredRegister.createItems(MOD_ID)
        private fun registerDecoration(path: String) {
            val block = blocks.registerBlock(path, ::ConceptDecoratorBlock, Supplier {
                BlockBehaviour.Properties.ofFullCopy(HexBlocks.SLATE_BLOCK.get()).noOcclusion().lightLevel { 15 }
            })
            items.registerSimpleBlockItem(block)
        }

        init {
            registerDecoration("concept_modifier_empty")
            registerDecoration("concept_modifier_sus")
            DyeColor.entries.forEach { registerDecoration("concept_decorator_color/${it.serializedName}") }
        }
        private val blockEntities = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MOD_ID)
        @JvmField val CELL = blocks.registerBlock("cell", ::MediaCell, Supplier {
            BlockBehaviour.Properties.ofFullCopy(Blocks.SLIME_BLOCK).speedFactor(0.6f).jumpFactor(0.75f)
                .mapColor(MapColor.COLOR_PURPLE).sound(SoundType.SLIME_BLOCK).noOcclusion().strength(0.5f)
        })
        private val cellItem = items.registerSimpleBlockItem(CELL)
        @JvmField val CELL_ENTITY = blockEntities.register("cell_entity") { ->
            BlockEntityType({ pos, state -> MediaCell.CellEntity(pos, state) }, CELL.get())
        }
        @JvmField val SPACE_BOMB = blocks.registerBlock("spacebomb", ::SpaceBombBlock, Supplier {
            BlockBehaviour.Properties.ofFullCopy(Blocks.RESPAWN_ANCHOR)
                .lightLevel { if (it.getValue(BlockCircleComponent.ENERGIZED)) 13 else 0 }
        })
        private val spaceBombItem = items.registerSimpleBlockItem(SPACE_BOMB)
        @JvmField val SPACE_BOMB_ENTITY = blockEntities.register("spacebomb_entity") { ->
            BlockEntityType({ pos, state -> SpaceBombBlock.Charge(pos, state) }, SPACE_BOMB.get())
        }
        @JvmField val EDIFIED_TREE_SPAWNER = blocks.registerBlock("edified_tree_spawner", ::EdifiedTreeSpawner,
            Supplier { BlockBehaviour.Properties.of().noCollision().noOcclusion().noLootTable() })
        @JvmField val EDIFIED_TREE_SPAWNER_ENTITY = blockEntities.register("edified_tree_spawner_entity") { ->
            BlockEntityType({ pos, state -> EdifiedTreeSpawner.Marker(pos, state) }, EDIFIED_TREE_SPAWNER.get())
        }
        @JvmField val SUPER_BUDDING = blocks.registerBlock("super_budding", ::SuperBuddingBlock,
            Supplier { BlockBehaviour.Properties.ofFullCopy(Blocks.BUDDING_AMETHYST).randomTicks().strength(3.5f) })
        @JvmField val PSEUDO_BUD_SMALL = blocks.registerBlock("pseudoamethyst_bud_small",
            { props -> AmethystClusterBlock(3f, 4f, props) }, Supplier { BlockBehaviour.Properties.ofFullCopy(Blocks.SMALL_AMETHYST_BUD) })
        @JvmField val PSEUDO_BUD_MEDIUM = blocks.registerBlock("pseudoamethyst_bud_medium",
            { props -> AmethystClusterBlock(4f, 3f, props) }, Supplier { BlockBehaviour.Properties.ofFullCopy(Blocks.MEDIUM_AMETHYST_BUD) })
        @JvmField val PSEUDO_BUD_LARGE = blocks.registerBlock("pseudoamethyst_bud_large",
            { props -> AmethystClusterBlock(5f, 3f, props) }, Supplier { BlockBehaviour.Properties.ofFullCopy(Blocks.LARGE_AMETHYST_BUD) })
        private val superBuddingItem = items.registerSimpleBlockItem("super_budding", SUPER_BUDDING)
        private val smallPseudoBud = items.registerSimpleBlockItem("pseudoamethyst_bud_small", PSEUDO_BUD_SMALL)
        private val mediumPseudoBud = items.registerSimpleBlockItem("pseudoamethyst_bud_medium", PSEUDO_BUD_MEDIUM)
        private val largePseudoBud = items.registerSimpleBlockItem("pseudoamethyst_bud_large", PSEUDO_BUD_LARGE)
        @JvmField val ENDLESS_PHIAL = items.registerItem("endless_phial", ::EndlessPhial, Supplier { Item.Properties().stacksTo(1) })
        @JvmField val BOTTOMLESS_TRINKET = items.registerItem("bottomless_trinket", ::BottomlessTrinket, Supplier { Item.Properties().stacksTo(1) })

        @JvmField
        val ECHO_STAFF = items.registerItem("echo_staff", ::EchoStaff,
            java.util.function.UnaryOperator { it.stacksTo(1) })
        @JvmField
        val SPOON_STAFF = items.registerSimpleItem("spoon_staff",
            UnaryOperator { it.shovel(ToolMaterial.IRON, 1.5f, -3.0f).durability(1024) })
        @JvmField
        val LIBRARY_CARD = items.registerItem("library_card", ::LibraryCard,
            java.util.function.UnaryOperator { it.stacksTo(1) })
        @JvmField
        val MEMORY_FRAGMENT = items.registerItem("memory_fragment", ::MemoryFragment,
            UnaryOperator { it.stacksTo(1).rarity(Rarity.RARE) })
        private val itemComponents = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, MOD_ID)
        @JvmField
        val STORED_WISP = itemComponents.register("contained_wisp") { ->
            DataComponentType.builder<WispWrangler.StoredWisp>()
                .persistent(WispWrangler.StoredWisp.CODEC).networkSynchronized(WispWrangler.StoredWisp.STREAM_CODEC).build()
        }
        @JvmField
        val WISP_WRANGLER = items.registerItem("wisp_capture_device", ::WispWrangler,
            java.util.function.UnaryOperator { it.stacksTo(1) })
        val ROD = items.registerItem("reverberation_rod", ::ReverberationRod,
            java.util.function.UnaryOperator { it.stacksTo(1) })

        @JvmField
        val SUPPRESSOR = blocks.register("slipwaysuppressor") { key ->
            SlipwaySuppressorBlock(BlockBehaviour.Properties.ofFullCopy(HexBlocks.SLATE_BLOCK.get()).setId(ResourceKey.create(Registries.BLOCK, key)))
        }

        @JvmField
        val INACTIVE_SLIPWAY = blocks.register("inactiveslipway") { key ->
            InactiveSlipwayBlock(BlockBehaviour.Properties.ofFullCopy(HexalNative.SLIPWAY.get()).setId(ResourceKey.create(Registries.BLOCK, key)))
        }

        @JvmField val GATE = blocks.register("noosphere_gate") { key ->
            NoosphereGateway(BlockBehaviour.Properties.of().noCollision().noOcclusion()
                .strength(-1f, 3600000f).lightLevel { 15 }.setId(ResourceKey.create(Registries.BLOCK, key)))
        }
        @JvmField val BASALT = blocks.registerSimpleBlock("noosphere_basalt", Supplier {
            BlockBehaviour.Properties.ofFullCopy(Blocks.BASALT).strength(1f, 4f)
        })
        @JvmField val PSEUDOAMETHYST = blocks.registerSimpleBlock("pseudoamethyst_block", Supplier {
            BlockBehaviour.Properties.ofFullCopy(Blocks.AMETHYST_BLOCK).strength(1.5f, 5f).lightLevel { 7 }
        })
        @JvmField val INSUBSTANTIAL_PSEUDOAMETHYST = blocks.registerSimpleBlock("insubstantial_pseudoamethyst_block", Supplier {
            BlockBehaviour.Properties.ofFullCopy(Blocks.AMETHYST_BLOCK).strength(1f, 4f).lightLevel { 5 }.noOcclusion()
        })
        @JvmField val PSEUDOAMETHYST_CLUSTER = blocks.register("pseudoamethyst_cluster") { key ->
            AmethystClusterBlock(7f, 3f, BlockBehaviour.Properties.ofFullCopy(Blocks.AMETHYST_CLUSTER)
                .setId(ResourceKey.create(Registries.BLOCK, key)))
        }

        private val PSEUDOAMETHYST_SHARD = items.registerItem("pseudoamethyst_shard", ::Item)
        @JvmField val MEDIA_ICE = blocks.registerSimpleBlock("media_ice", Supplier {
            BlockBehaviour.Properties.ofFullCopy(Blocks.PACKED_ICE).friction(1.1f).mapColor(MapColor.COLOR_PURPLE)
        })
        @JvmField val FROSTED_MEDIA_ICE = blocks.registerBlock("media_ice_frosted", ::FrostedMediaIceBlock, Supplier {
            BlockBehaviour.Properties.ofFullCopy(Blocks.FROSTED_ICE).friction(1.08f).mapColor(MapColor.COLOR_PURPLE)
        })
        @JvmField val MEDIA_GEL = blocks.register("media_gel") { key ->
            MediaGelBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.SLIME_BLOCK).speedFactor(0.05f)
                .jumpFactor(0.25f).mapColor(MapColor.COLOR_PURPLE).sound(SoundType.SLIME_BLOCK)
                .noOcclusion().strength(0.5f).setId(ResourceKey.create(Registries.BLOCK, key)))
        }

        private val mediaIceItem = items.registerSimpleBlockItem("media_ice", MEDIA_ICE)
        private val mediaGelItem = items.registerSimpleBlockItem("media_gel", MEDIA_GEL)
        @JvmField val RIFT_RESIDUE = items.registerItem("rift_residue", ::RiftResidueItem)
        @JvmField val SHIFTING_PSEUDOAMETHYST = items.registerItem("shifting_pseudoamethyst", ::Item,
            java.util.function.UnaryOperator { it.rarity(net.minecraft.world.item.Rarity.UNCOMMON) })
        @JvmField val DEEP_BORDER = blocks.registerSimpleBlock("deep_border", Supplier {
            BlockBehaviour.Properties.ofFullCopy(Blocks.BEDROCK).mapColor(MapColor.COLOR_PURPLE)
        })
        private val collapsedSlipway = blocks.register("rift_residue") { key ->
            CollapsedSlipway(BlockBehaviour.Properties.of().noCollision().noOcclusion().instabreak()
                .setId(ResourceKey.create(Registries.BLOCK, key)))
        }
        private val resistantBlock = blocks.registerSimpleBlock("hex_resistant_block", Supplier {
            BlockBehaviour.Properties.ofFullCopy(Blocks.OBSIDIAN).strength(1.5f, 1200f)
        })
        private val resistantItem = items.registerSimpleBlockItem("hex_resistant_block", resistantBlock)
        private val circle = blocks.registerBlock("circle", ::CircleMarker, Supplier {
            BlockBehaviour.Properties.ofFullCopy(Blocks.CONCRETE.black()).noOcclusion().instabreak()
        })
        @JvmField val CIRCLE_ITEM = items.registerSimpleBlockItem("circle", circle,
            UnaryOperator<Item.Properties> { it.fireResistant().rarity(Rarity.EPIC) })

        private val basaltItem = items.registerSimpleBlockItem("noosphere_basalt", BASALT)
        private val pseudoamethystItem = items.registerSimpleBlockItem("pseudoamethyst_block", PSEUDOAMETHYST)
        private val insubstantialItem = items.registerSimpleBlockItem("insubstantial_pseudoamethyst_block", INSUBSTANTIAL_PSEUDOAMETHYST)
        private val clusterItem = items.registerSimpleBlockItem("pseudoamethyst_cluster", PSEUDOAMETHYST_CLUSTER)
        private val suppressorItem = items.registerSimpleBlockItem("slipwaysuppressor", SUPPRESSOR)
        private val inactiveItem = items.registerSimpleBlockItem("inactiveslipway", INACTIVE_SLIPWAY)

        private val configBuilder = ModConfigSpec.Builder()
        private val allowOverworld = configBuilder.define("allowOverworldReflection", true)
        private val allowNether = configBuilder.define("allowNetherReflection", true)
        private val lifetime = configBuilder.defineInRange("ideaLifetime", 20 * 60 * 60, 0, Int.MAX_VALUE)
        private val shiftOtherPlayers = configBuilder.define("planeShiftOtherPlayers", false)
        private val shiftNonliving = configBuilder.define("planeShiftNonliving", true)
        private val infusionEternalChorus = configBuilder.define("infusionEternalChorus", true)
        @JvmStatic fun canGrowEternalChorus() = infusionEternalChorus.get()

        internal fun allowOtherPlayerShift() = shiftOtherPlayers.get()
        internal fun allowNonlivingShift() = shiftNonliving.get()
        private val swapNoosphere = configBuilder.define("swapRequiresNoosphere", true)
        private val swapBlockEntities = configBuilder.define("swapSwapsBEs", true)
        internal fun requireNoosphereForSwap() = swapNoosphere.get()
        internal fun canSwapBlockEntities() = swapBlockEntities.get()
        private val experimentalErosionShield = configBuilder.define("enableExperimentalErosionShield", false)
        internal fun erosionShieldEnabled() = experimentalErosionShield.get()
        private val config = configBuilder.build()

        @JvmName("ideaLifetime\$oneironaut")
        internal fun ideaLifetime() = lifetime.get()
    }
}

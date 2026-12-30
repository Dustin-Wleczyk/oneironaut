package org.hexcasting.addons.acceptance;

import at.petrak.hexcasting.api.HexAPI;
import at.petrak.hexcasting.api.HexRegistries;
import at.petrak.hexcasting.api.casting.ActionRegistryEntry;
import at.petrak.hexcasting.api.casting.eval.env.StaffCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM;
import at.petrak.hexcasting.api.casting.iota.BooleanIota;
import at.petrak.hexcasting.api.casting.iota.DoubleIota;
import at.petrak.hexcasting.api.casting.iota.EntityIota;
import at.petrak.hexcasting.api.casting.iota.GarbageIota;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.ListIota;
import at.petrak.hexcasting.api.casting.iota.NullIota;
import at.petrak.hexcasting.api.casting.iota.PatternIota;
import at.petrak.hexcasting.api.casting.iota.Vec3Iota;
import at.petrak.hexcasting.api.player.Sentinel;
import at.petrak.hexcasting.api.utils.TreeList;
import at.petrak.hexcasting.common.items.magic.ItemMediaHolder;
import at.petrak.hexcasting.common.lib.HexItems;
import at.petrak.hexcasting.forge.casting.CastingPlayerData;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import net.beholderface.oneironaut.Oneironaut;
import net.beholderface.oneironaut.block.ThoughtSlurry;
import net.beholderface.oneironaut.casting.iotatypes.DimIota;
import net.beholderface.oneironaut.casting.iotatypes.SoulprintIota;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ram.talia.hexal.common.blocks.BlockSlipway;
import ram.talia.hexal.common.blocks.entity.BlockEntitySlipway;
import ram.talia.hexal.common.entities.WanderingWisp;
import ram.talia.moreiotas.api.casting.iota.StringIota;
import ram.talia.moreiotas.api.casting.iota.EntityTypeIota;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Mod("oneironaut_acceptance")
public class OneironautAcceptance {
    private static final Logger LOG = LoggerFactory.getLogger(OneironautAcceptance.class);
    private static final BlockPos SUPPRESSOR = new BlockPos(5, 82, 5);
    private static final BlockPos SLIPWAY = SUPPRESSOR.above();
    private static final BlockPos SIGNAL = SUPPRESSOR.east();
    private static final BlockPos CHEST = SUPPRESSOR.west(2);
    private static final BlockPos SLURRY = new BlockPos(12, 82, 12);
    private boolean restoring;
    private long cooldown;
    private net.minecraft.world.level.block.Block nativeSlipway;

    public OneironautAcceptance() {
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> {
            var world = event.getServer().overworld();
            world.setChunkForced(0, 0, true);
            world.getChunk(0, 0);
            restoring = Files.exists(FMLPaths.GAMEDIR.get().resolve("capture.txt"));
            nativeSlipway = BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.parse("hexal:slipway"));
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
            var server = event.getServer();
            try {
                tick(server.overworld(), server.getTickCount());
            } catch (Throwable failure) {
                LOG.error("ONEIRONAUT ACCEPTANCE FAIL", failure);
                server.halt(false);
            }
        });
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    @SuppressWarnings("unchecked")
    private static TreeList<Iota> cast(ServerPlayer caster, String action, boolean success, Iota... args) {
        var registry = (Registry<ActionRegistryEntry>) BuiltInRegistries.REGISTRY.getValue(HexRegistries.ACTION.identifier());
        var pattern = registry.getValue(Oneironaut.id(action)).prototype();
        var image = new CastingImage(TreeList.from(List.of(args)), 0, TreeList.empty(), false, false, 0, Map.of());
        var vm = new CastingVM(image, new StaffCastEnv(caster, InteractionHand.MAIN_HAND));
        var result = vm.queueExecuteAndWrapIotas(List.of(new PatternIota(pattern)), caster.level());
        check(result.getResolutionType().getSuccess() == success, "unexpected result for registered action " + action);
        return vm.getImage().getStack();
    }

    private void verifyDimensions(ServerLevel world) {
        if (!restoring) world.setBlockAndUpdate(CHEST, Blocks.CHEST.defaultBlockState());
        var player = new ServerPlayer(world.getServer(), world,
                new GameProfile(UUID.fromString("5fc4c734-7f39-4f83-b6ba-7bfbd822b18c"), "OneironautProbe"), ClientInformation.createDefault());
        player.connection = FakePlayerFactory.getMinecraft(world).connection;
        player.connection.markClientLoaded();
        player.setPos(6.5, 82, 6.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(HexItems.STAFF_OAK.get()));
        var battery = ItemMediaHolder.withMedia(new ItemStack(HexItems.BATTERY.get()), 30_000, 50_000);
        player.getInventory().setItem(10, battery);
        world.addNewPlayer(player);
        var own = (DimIota) cast(player, "getdim1", true).getLast();
        var overworld = cast(player, "getdim/overworld", true).getLast();
        var nether = (DimIota) cast(player, "getdim/nether", true).getLast();
        check(own.equals(overworld) && own.toWorld(world.getServer()) == world
                && nether.toWorld(world.getServer()) == world.getServer().getLevel(Level.NETHER),
                "actual world key and authored dimension constants resolve to the native levels");
        check(cast(player, "getdim2", true).getLast() instanceof NullIota, "missing sentinel returns null");
        CastingPlayerData.setSentinel(player, new Sentinel(false, Vec3.ZERO, Level.NETHER));
        check(cast(player, "getdim2", true).getLast().equals(nether)
                && HexAPI.instance().findMediaHolder(battery).withdrawMedia(-1, true) == 26_000,
                "base sentinel data gives its own dimension and original reflections charge exactly a tenth dust");
        check(cast(player, "getdimheight", true, own).sameElements(List.of(new DoubleIota(world.getMinY()), new DoubleIota(world.getMaxY())))
                && cast(player, "getdimscale", true, nether).getLast().equals(new DoubleIota(8)),
                "height pushes inclusive bounds and Nether reads the native scale");
        cast(player, "getdimscale", false, new DimIota("oneironaut:missing"));

        var chest = (ChestBlockEntity) world.getBlockEntity(CHEST);
        var soulprint = verifySoulprint(world, player, chest);
        verifyIdea(world, player, soulprint, own);
        verifyEntityIdeas(world, player, chest);
        var expected = new ListIota(List.of(own, nether, soulprint));
        if (restoring) {
            check(expected.equals(HexAPI.instance().findIotaHolder(chest.getItem(0)).readIota()),
                    "new JVM reads real Oneironaut typed dimensions from its native chest focus");
        } else {
            var focus = new ItemStack(HexItems.FOCUS.get());
            check(HexAPI.instance().findIotaHolder(focus).writeIota(expected, false), "native focus writes actual Oneironaut dimensions");
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), world.registryAccess());
            try {
                ItemStack.STREAM_CODEC.encode(buffer, focus);
                check(expected.equals(HexAPI.instance().findIotaHolder(ItemStack.STREAM_CODEC.decode(buffer)).readIota())
                        && buffer.readableBytes() == 0, "typed dimension values survive native item wire");
            } finally {
                buffer.release();
            }
            chest.setItem(0, focus);
        }
    }

    private SoulprintIota verifySoulprint(ServerLevel world, ServerPlayer player, ChestBlockEntity chest) {
        var battery = ItemMediaHolder.withMedia(new ItemStack(HexItems.BATTERY.get()), 40_000, 50_000);
        player.getInventory().setItem(10, battery);
        var media = HexAPI.instance().findMediaHolder(battery);
        var soulprint = (SoulprintIota) cast(player, "getsoulprint", true).getLast();
        var renamed = new SoulprintIota(player.getUUID(), "PriorName");
        var other = new SoulprintIota(new UUID(0, 1), "Different");
        check(soulprint.getEntity().equals(player.getUUID()) && soulprint.getEntityName().equals(player.getName().getString())
                && soulprint.equals(renamed) && !soulprint.equals(other)
                && soulprint.getKey().equals(player.getUUID() + "soul"),
                "actual staff soulprint preserves identity across names and has a stable idea key");
        if (restoring) {
            player.setItemInHand(InteractionHand.OFF_HAND, chest.getItem(1).copy());
            check(cast(player, "checksignature", true, soulprint).getLast().equals(new BooleanIota(true)),
                    "restored signed item matches writer");
            cast(player, "signitem", true);
            check(cast(player, "checksignature", true, soulprint).getLast().equals(new BooleanIota(false)),
                    "signing a second time toggles off the native signature");
            var legacyItem = new ItemStack(Items.PAPER);
            var data = new CompoundTag();
            data.store("soulprint_signature", UUIDUtil.CODEC, player.getUUID());
            data.putString("fixture_note", "retained");
            legacyItem.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
            player.setItemInHand(InteractionHand.OFF_HAND, legacyItem);
            check(cast(player, "checksignature", true, soulprint).getLast().equals(new BooleanIota(true)),
                    "old custom data signature still checks");
            cast(player, "signitem", true);
            check(cast(player, "checksignature", true, soulprint).getLast().equals(new BooleanIota(false))
                    && legacyItem.get(DataComponents.CUSTOM_DATA).copyTag().getString("fixture_note").orElseThrow().equals("retained"),
                    "removing legacy signature preserves unrelated data");
        } else {
            var paper = new ItemStack(Items.PAPER);
            paper.set(DataComponents.CUSTOM_NAME, Component.literal("Original signature"));
            player.setItemInHand(InteractionHand.OFF_HAND, paper);
            cast(player, "signitem", true);
            check(cast(player, "checksignature", true, renamed).getLast().equals(new BooleanIota(true))
                    && cast(player, "checksignature", true, other).getLast().equals(new BooleanIota(false))
                    && media.withdrawMedia(-1, true) == 27_000,
                    "native item signature checks both identities and charges original prices");
            var poor = ItemMediaHolder.withMedia(new ItemStack(HexItems.BATTERY.get()), 1000, 50_000);
            player.getInventory().setItem(10, poor);
            cast(player, "signitem", false);
            player.getInventory().setItem(10, battery);
            check(cast(player, "checksignature", true, renamed).getLast().equals(new BooleanIota(true)),
                    "unfunded attempt does not remove actual signature");
            chest.setItem(1, paper.copy());
        }
        return soulprint;
    }

    private void verifyIdea(ServerLevel world, ServerPlayer player, SoulprintIota key, DimIota dimension) {
        var battery = ItemMediaHolder.withMedia(new ItemStack(HexItems.BATTERY.get()), 50_000, 60_000);
        player.getInventory().setItem(10, battery);
        var media = HexAPI.instance().findMediaHolder(battery);
        var value = new ListIota(List.of(StringIota.makeUnchecked("idea data"), dimension));
        if (!restoring) {
            cast(player, "writeidea", true, key, value);
            check(cast(player, "readideatime", true, key).getLast().equals(new DoubleIota(world.getGameTime())),
                    "inscription reports the exact initial game time");
        }
        var timestamp = ((DoubleIota) cast(player, "readideatime", true, key).getLast()).getDouble();
        check(timestamp >= 0 && (restoring ? timestamp < world.getGameTime() : timestamp == world.getGameTime()),
                "metadata holds the original timestamp across saves");
        check(cast(player, "readidea", true, key).getLast().equals(value)
                && cast(player, "readideatype", true, key).getLast().equals(StringIota.makeUnchecked("IOTA"))
                && cast(player, "readideawriter", true, key, key).getLast().equals(new BooleanIota(true))
                && cast(player, "readideawriter", true, key, new SoulprintIota(new UUID(1, 2), "Other")).getLast()
                        .equals(new BooleanIota(false))
                && media.withdrawMedia(-1, true) == (restoring ? 48_750 : 46_250),
                "registered actions retrieve real foreign strings, dimension values, type and writer with original costs");
        var coordinate = new Vec3Iota(new Vec3(5.7, 90.1, 6.2));
        var sameBlock = new Vec3Iota(new Vec3(5.1, 90.8, 6.7));
        if (!restoring) {
            cast(player, "writeidea", true, coordinate, new DoubleIota(30));
        }
        check(cast(player, "readidea", true, sameBlock).getLast().equals(new DoubleIota(30)),
                "fractional vector keys address the same stored block");
        if (restoring) {
            cast(player, "writeidea", true, key, new GarbageIota());
            check(cast(player, "readidea", true, key).getLast() instanceof GarbageIota
                    && cast(player, "readideatype", true, key).getLast() instanceof NullIota
                    && cast(player, "readideatime", true, key).getLast().equals(new DoubleIota(-1))
                    && cast(player, "readidea", true, sameBlock).getLast().equals(new DoubleIota(30)),
                    "paid garbage erasure removes one idea and preserves another");
        }
    }

    private void verifyEntityIdeas(ServerLevel world, ServerPlayer player, ChestBlockEntity chest) {
        var battery = ItemMediaHolder.withMedia(new ItemStack(HexItems.BATTERY.get()), 900_000, 1_000_000);
        player.getInventory().setItem(10, battery);
        var media = HexAPI.instance().findMediaHolder(battery);
        var key = new Vec3Iota(new Vec3(7.2, 93.3, 6.4));
        if (!restoring) {
            var pig = EntityTypes.PIG.create(world, EntitySpawnReason.COMMAND);
            pig.setPos(player.position().add(2, 0, 0));
            pig.setCustomName(Component.literal("Inscribed pig"));
            pig.setHealth(6);
            check(world.addFreshEntity(pig), "spawn the real entity to inscribe");
            var note = new ItemStack(Items.PAPER);
            note.set(DataComponents.CUSTOM_NAME, Component.literal(pig.getUUID().toString()));
            chest.setItem(2, note);
            cast(player, "writeidea_entity", true, key, new EntityIota(pig));
            check(pig.isRemoved() && media.withdrawMedia(-1, true) == 500_000,
                    "stored pig disappears only after the original living-entity media charge");
        }
        check(cast(player, "readidea", true, key).getLast().equals(new EntityTypeIota(EntityTypes.PIG))
                && cast(player, "readideatype", true, key).getLast().equals(StringIota.makeUnchecked("ENTITY")),
                "original idea read publishes the real MoreIotas entity type");
        if (restoring) {
            var target = new Vec3Iota(player.position().add(3, 0, 0));
            var released = cast(player, "releaseidea_entity", true, key, target).getLast();
            check(released instanceof EntityIota identity && identity.getEntity(world) instanceof net.minecraft.world.entity.animal.pig.Pig pig
                    && pig.getUUID().equals(UUID.fromString(chest.getItem(2).getHoverName().getString()))
                    && pig.getName().getString().equals("Inscribed pig") && pig.getHealth() == 6
                    && pig.position().equals(target.getVec3()), "released real native pig retains UUID, name, health and new position");
            check(cast(player, "readideatype", true, key).getLast() instanceof NullIota,
                    "release removes the stored entity only after successful spawn");
            var decorativeTarget = new Vec3Iota(player.position().add(18, 0, 0));
            var empty = cast(player, "releaseidea_entity", true, key, decorativeTarget).getLast();
            check(empty instanceof EntityIota identity && identity.getEntity(world) instanceof WanderingWisp wisp
                    && wisp.getMedia() == at.petrak.hexcasting.api.misc.MediaConstants.SHARD_UNIT,
                    "empty release creates real Hexal decorative wisp with the original single-shard media");
        }
    }

    private static void inactive(ServerLevel world) {
        var state = world.getBlockState(SUPPRESSOR);
        check(state.is(Oneironaut.SUPPRESSOR.get()) && state.getValue(BlockStateProperties.POWERED)
                && world.getBlockState(SLIPWAY).is(Oneironaut.INACTIVE_SLIPWAY.get())
                && world.getBlockEntity(SLIPWAY) == null
                && state.getAnalogOutputSignal(world, SUPPRESSOR, Direction.NORTH) == 0,
                "real redstone swaps the provider block for the original inactive block and clears output");
    }

    private static int wisps(ServerLevel world) {
        return world.getEntitiesOfClass(WanderingWisp.class, AABB.ofSize(Vec3.atCenterOf(SLIPWAY), 16, 16, 16)).size();
    }

    private void verifySlurry(ServerLevel world, boolean flowed) {
        if (!restoring && !flowed) {
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                world.setBlockAndUpdate(SLURRY.relative(direction).below(), Blocks.STONE.defaultBlockState());
            }
            world.setBlockAndUpdate(SLURRY.below(), Blocks.STONE.defaultBlockState());
            var bucket = ThoughtSlurry.BUCKET.get();
            check(bucket.emptyContents(null, world, SLURRY, null, new ItemStack(bucket)),
                    "native bucket places thought slurry");
        }
        var source = world.getFluidState(SLURRY);
        check(source.isSource() && source.getType() == ThoughtSlurry.SOURCE.get()
                && source.is(FluidTags.WATER) && world.getBlockState(SLURRY).is(ThoughtSlurry.BLOCK.get()),
                "native original thought slurry source and water tag");
        if (restoring || flowed) {
            var flow = world.getFluidState(SLURRY.east());
            check(flow.getType() == ThoughtSlurry.FLOWING.get() && !flow.isSource() && flow.getAmount() == 7,
                    "native slurry flow, or preserved falling/level state after restart");
        }
        if (restoring) {
            var filled = ThoughtSlurry.BLOCK.get().pickupBlock(null, world, SLURRY, world.getBlockState(SLURRY));
            check(filled.is(ThoughtSlurry.BUCKET.get()) && world.getFluidState(SLURRY).isEmpty(),
                    "source pickup returns the original bucket and removes the liquid");
        }
    }

    private void tick(ServerLevel world, int tick) throws Exception {
        if (tick == 10) {
            verifyDimensions(world);
            verifySlurry(world, false);
            if (restoring) {
                inactive(world);
                world.setBlockAndUpdate(SIGNAL, Blocks.AIR.defaultBlockState());
                var slipway = (BlockEntitySlipway) world.getBlockEntity(SLIPWAY);
                cooldown = slipway.getNextSpawnTick();
                check(slipway.isActive() && cooldown == world.getGameTime() + 100
                        && world.getBlockState(SUPPRESSOR).getAnalogOutputSignal(world, SUPPRESSOR, Direction.NORTH) == 15,
                        "power loss restores the real Hexal block, comparator output and provider cooldown");
            } else {
                check(nativeSlipway instanceof BlockSlipway, "loaded the actual Hexal provider block");
                world.setBlockAndUpdate(SLIPWAY, nativeSlipway.defaultBlockState());
                world.setBlockAndUpdate(SUPPRESSOR, Oneironaut.SUPPRESSOR.get().defaultBlockState());
                check(world.getBlockState(SUPPRESSOR).getAnalogOutputSignal(world, SUPPRESSOR, Direction.NORTH) == 15,
                        "real comparator detects the live Hexal slipway");
                world.setBlockAndUpdate(SIGNAL, Blocks.REDSTONE_BLOCK.defaultBlockState());
                inactive(world);
            }
        } else if (!restoring && tick == 30) {
            verifySlurry(world, true);
            inactive(world);
            check(wisps(world) == 0, "powered suppressor prevents natural wandering wisp");
            pass(world);
        } else if (restoring && tick == 100) {
            check(world.getGameTime() < cooldown && wisps(world) == 0, "native cooldown prevents premature roaming wisp");
        } else if (restoring && tick == 120) {
            check(world.getGameTime() >= cooldown && wisps(world) > 0, "actual Hexal tick spawns a roaming wisp after cooldown");
            world.setBlockAndUpdate(SIGNAL, Blocks.REDSTONE_BLOCK.defaultBlockState());
            inactive(world);
            world.removeBlock(SUPPRESSOR, false);
            check(world.getBlockEntity(SLIPWAY) instanceof BlockEntitySlipway slipway
                    && slipway.getNextSpawnTick() == world.getGameTime() + 100, "breaking powered suppressor restores provider");
            pass(world);
        }
    }

    private void pass(ServerLevel world) throws Exception {
        Path profile = FMLPaths.GAMEDIR.get();
        if (!restoring) Files.writeString(profile.resolve("capture.txt"), "actual Hexal slipway suppressed");
        LOG.info(restoring ? "ONEIRONAUT SLIPWAY RESTART PASS" : "ONEIRONAUT SLIPWAY CAPTURE PASS");
        Files.writeString(profile.resolve("acceptance-result.txt"), "PASS " + Files.readString(profile.resolve("expected-token.txt")));
        world.getServer().halt(false);
    }
}

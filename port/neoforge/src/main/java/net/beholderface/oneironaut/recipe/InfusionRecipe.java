package net.beholderface.oneironaut.recipe;

import at.petrak.hexcasting.common.lib.HexStateIngredients;
import at.petrak.hexcasting.common.recipe.ingredient.state.StateIngredient;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.beholderface.oneironaut.Oneironaut;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public record InfusionRecipe(StateIngredient blockIn, BlockState result, long mediaCost) implements Recipe<RecipeInput> {
    private static final Codec<Long> COST = Codec.LONG.validate(cost -> cost >= 0
        ? DataResult.success(cost) : DataResult.error(() -> "Infusion media cost must be nonnegative"));
    private static final MapCodec<InfusionRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        HexStateIngredients.TYPED_CODEC.fieldOf("blockIn").forGetter(InfusionRecipe::blockIn),
        BlockState.CODEC.fieldOf("resultType").forGetter(InfusionRecipe::result),
        COST.fieldOf("mediaCost").forGetter(InfusionRecipe::mediaCost)
    ).apply(instance, InfusionRecipe::new));
    private static final StreamCodec<RegistryFriendlyByteBuf, InfusionRecipe> STREAM_CODEC = StreamCodec.composite(
        HexStateIngredients.TYPED_STREAM_CODEC, InfusionRecipe::blockIn,
        ByteBufCodecs.VAR_INT.map(Block::stateById, Block::getId), InfusionRecipe::result,
        ByteBufCodecs.VAR_LONG, InfusionRecipe::mediaCost,
        InfusionRecipe::new
    );

    private static final DeferredRegister<RecipeType<?>> TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, Oneironaut.MOD_ID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, Oneironaut.MOD_ID);
    public static final Supplier<RecipeType<InfusionRecipe>> TYPE = TYPES.register("infuse",
        () -> RecipeType.simple(Oneironaut.id("infuse")));
    private static final Supplier<RecipeSerializer<InfusionRecipe>> SERIALIZER = SERIALIZERS.register("infuse",
        () -> new RecipeSerializer<>(CODEC, STREAM_CODEC));

    public static void register(IEventBus bus) {
        TYPES.register(bus);
        SERIALIZERS.register(bus);
    }

    public boolean matches(BlockState state) { return blockIn.test(state); }
    @Override public boolean matches(RecipeInput input, Level world) { return false; }
    @Override public ItemStack assemble(RecipeInput input) { return ItemStack.EMPTY; }
    @Override public RecipeSerializer<InfusionRecipe> getSerializer() { return SERIALIZER.get(); }
    @Override public RecipeType<InfusionRecipe> getType() { return TYPE.get(); }
    @Override public boolean isSpecial() { return true; }
    @Override public boolean showNotification() { return false; }
    @Override public String group() { return ""; }
    @Override public PlacementInfo placementInfo() { return PlacementInfo.NOT_PLACEABLE; }
    @Override public RecipeBookCategory recipeBookCategory() { return RecipeBookCategories.CRAFTING_MISC; }
}

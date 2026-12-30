package net.beholderface.oneironaut.casting.patterns.spells.great

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getVec3
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapBadLocation
import net.beholderface.oneironaut.Oneironaut
import net.beholderface.oneironaut.block.NoosphereGateway
import net.beholderface.oneironaut.recipe.InfusionRecipe
import net.minecraft.core.BlockPos
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState

object OpInfuseMedia : SpellAction {
    override val argc = 1
    private val flowers = listOf(Blocks.DANDELION, Blocks.POPPY, Blocks.BLUE_ORCHID, Blocks.ALLIUM, Blocks.AZURE_BLUET,
        Blocks.RED_TULIP, Blocks.ORANGE_TULIP, Blocks.WHITE_TULIP, Blocks.PINK_TULIP, Blocks.CORNFLOWER, Blocks.LILY_OF_THE_VALLEY)

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val target = args.getVec3(0, argc)
        env.assertVecInRange(target)
        val pos = BlockPos.containing(target)
        if (!env.hasEditPermissionsAt(pos)) throw MishapBadLocation(target, "oneironaut.uninfusable")

        val state = env.world.getBlockState(pos)
        val result: BlockState
        val cost: Long
        if (state.`is`(Blocks.WITHER_ROSE)) {
            result = flowers[env.world.random.nextInt(flowers.size)].defaultBlockState()
            cost = 5
        } else {
            val recipe = env.world.recipeAccess().recipeMap().byType(InfusionRecipe.TYPE.get())
                .firstOrNull { it.value().matches(state) }?.value()
                ?: throw MishapBadLocation(target, "oneironaut.uninfusable")
            result = recipe.result()
            cost = recipe.mediaCost()
        }
        if (result.`is`(Oneironaut.GATE.get()) && env.world.server.getLevel(NoosphereGateway.NOOSPHERE) == null) {
            throw MishapBadLocation(target, "oneironaut.uninfusable")
        }
        return SpellAction.Result(Infuse(pos, state, result), cost, listOf(ParticleSpray.cloud(target, 2.0)))
    }

    private data class Infuse(val pos: BlockPos, val before: BlockState, val result: BlockState) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            if (env.hasEditPermissionsAt(pos) && env.world.getBlockState(pos) == before) env.world.setBlockAndUpdate(pos, result)
        }
    }
}

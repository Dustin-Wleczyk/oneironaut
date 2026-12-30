package net.beholderface.oneironaut.casting.patterns.rod

import at.petrak.hexcasting.api.casting.ActionRegistryEntry
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.Action
import at.petrak.hexcasting.api.casting.castables.ConstMediaAction
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getPositiveInt
import at.petrak.hexcasting.api.casting.iota.BooleanIota
import at.petrak.hexcasting.api.casting.iota.DoubleIota
import at.petrak.hexcasting.api.casting.iota.GarbageIota
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.ListIota
import at.petrak.hexcasting.api.casting.iota.Vec3Iota
import at.petrak.hexcasting.api.casting.math.HexDir
import at.petrak.hexcasting.api.casting.math.HexPattern
import at.petrak.hexcasting.api.casting.mishaps.Mishap
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota
import at.petrak.hexcasting.api.misc.MediaConstants
import at.petrak.hexcasting.api.utils.TreeList
import at.petrak.hexcasting.common.casting.actions.spells.OpMakePackagedSpell
import at.petrak.hexcasting.common.lib.hex.HexIotaTypes
import net.beholderface.oneironaut.Oneironaut
import net.beholderface.oneironaut.casting.environments.ReverbRodCastEnv
import net.beholderface.oneironaut.item.ReverberationRod
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.DyeColor
import net.neoforged.neoforge.registries.DeferredRegister

object RodActions {
    private val dictionaries = setOf(Identifier.parse("hextweaks:dictionary"), Identifier.parse("hexthings:dict"))

    fun register(actions: DeferredRegister<ActionRegistryEntry>) {
        fun register(id: String, angles: String, direction: HexDir, action: Action) {
            actions.register(id) { -> ActionRegistryEntry(HexPattern.fromAngleString(angles, direction), action) }
        }
        fun registerLocal(id: String, angles: String, direction: HexDir, count: Int = 0,
                          run: (ReverbRodCastEnv, List<Iota>) -> List<Iota>) {
            register(id, angles, direction, object : ConstMediaAction {
                override val argc = count
                override fun execute(args: List<Iota>, env: CastingEnvironment) = run(requireRod(env, false), args)
            })
        }

        actions.register("craftrod") { ->
            ActionRegistryEntry(HexPattern.fromAngleString("eqqqqqawweqqqqqawweqqqqqawwdeqewwwwweqeeeqewwwwweqe", HexDir.EAST),
                OpMakePackagedSpell(Oneironaut.ROD.get(), 10 * MediaConstants.CRYSTAL_UNIT))
        }
        register("readrodram", "qeeweeewddw", HexDir.NORTH_EAST, ReadRam(false))
        register("writerodram", "eqqwqqqwaaw", HexDir.NORTH_WEST, WriteRam(false))
        register("readrodramremote", "qwaqawewewaqawewddw", HexDir.NORTH_EAST, ReadRam(true))
        register("writerodramremote", "ewdedwqwqwdedwqwaaw", HexDir.NORTH_WEST, WriteRam(true))
        registerLocal("getrodlook", "qwqqqwqawa", HexDir.SOUTH_EAST) { rod, _ -> listOf(Vec3Iota(rod.initialLook)) }
        registerLocal("getrodpos", "qwqqqwqawaa", HexDir.SOUTH_EAST) { rod, _ -> listOf(Vec3Iota(rod.initialPosition)) }
        registerLocal("getrodstamp", "qwqqqwqawaaw", HexDir.SOUTH_EAST) { rod, _ -> listOf(DoubleIota(rod.initialTime.toDouble())) }
        registerLocal("delayrod", "qwqqqwqaqddq", HexDir.SOUTH_EAST, 1) { rod, args ->
            rod.delay = args.getPositiveInt(0, 1).coerceAtMost(ReverberationRod.MAX_USE_TICKS)
            emptyList()
        }
        registerLocal("haltrod", "aqdeeweeew", HexDir.SOUTH_WEST) { rod, _ ->
            rod.running = false
            emptyList()
        }
        registerLocal("resetrod", "deaqqwqqqw", HexDir.SOUTH_EAST, 1) { rod, args ->
            rod.cooldown = args.getPositiveInt(0, 1).coerceIn(1, 100)
            rod.running = false
            emptyList()
        }
        register("queryrod", "qwqqqwqaeaqa", HexDir.SOUTH_EAST, RodStatus(false))
        register("rodloopactive", "qwqqqwqaqded", HexDir.SOUTH_EAST, RodStatus(true))
    }

    private fun findRod(env: CastingEnvironment): ReverbRodCastEnv? {
        val player = env.castingEntity as? ServerPlayer ?: return null
        if (env.world !== player.level() || !env.isEntityInRange(player, true)) return null
        return ReverberationRod.activeEnvironment(player)?.takeIf { it.running }
    }

    private fun requireRod(env: CastingEnvironment, remote: Boolean): ReverbRodCastEnv =
        (if (remote) findRod(env) else env as? ReverbRodCastEnv) ?: throw MishapNoRod(remote)

    private class RodStatus(val remote: Boolean) : ConstMediaAction {
        override val argc = 0
        override fun execute(args: List<Iota>, env: CastingEnvironment): List<Iota> =
            listOf(BooleanIota(if (remote) findRod(env) != null else env is ReverbRodCastEnv))
    }

    private class ReadRam(val remote: Boolean) : ConstMediaAction {
        override val argc = 0
        override val mediaCost = if (remote) MediaConstants.DUST_UNIT / 100 else 0L
        override fun execute(args: List<Iota>, env: CastingEnvironment): List<Iota> =
            listOf(requireRod(env, remote).storedIota)
    }

    private class WriteRam(val remote: Boolean) : SpellAction {
        override val argc = 1
        override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
            val rod = requireRod(env, remote)
            val value = args[0]
            if (value is ListIota || HexIotaTypes.REGISTRY.getKey(value.type) in dictionaries) {
                throw MishapInvalidIota(value, 0,
                    Component.translatable("oneironaut.mishap.invalid_value.class.nolistsallowed"))
            }
            val spell = object : RenderedSpell {
                override fun cast(env: CastingEnvironment) {
                    if (!remote || findRod(env) === rod) rod.storedIota = value
                }
            }
            return SpellAction.Result(spell, if (remote) MediaConstants.DUST_UNIT / 100 else 0L, emptyList())
        }
    }

    private class MishapNoRod(val remote: Boolean) : Mishap() {
        override fun accentColor(env: CastingEnvironment, errorCtx: Context) = dyeColor(DyeColor.CYAN)
        override fun errorMessage(env: CastingEnvironment, errorCtx: Context): Component =
            error(if (remote) "oneironaut:norodremote" else "oneironaut:norod")
        override fun execute(env: CastingEnvironment, errorCtx: Context, stack: TreeList<Iota>): TreeList<Iota> {
            env.mishapEnvironment.dropHeldItems()
            return stack.appended(GarbageIota())
        }
    }
}

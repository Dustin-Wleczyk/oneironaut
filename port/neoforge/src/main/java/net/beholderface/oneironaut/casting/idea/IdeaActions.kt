package net.beholderface.oneironaut.casting.idea

import at.petrak.hexcasting.api.HexAPI
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getPlayer
import at.petrak.hexcasting.api.casting.iota.BooleanIota
import at.petrak.hexcasting.api.casting.iota.DoubleIota
import at.petrak.hexcasting.api.casting.iota.EntityIota
import at.petrak.hexcasting.api.casting.iota.GarbageIota
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.IotaType
import at.petrak.hexcasting.api.casting.iota.NullIota
import at.petrak.hexcasting.api.casting.iota.Vec3Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota
import at.petrak.hexcasting.api.casting.mishaps.MishapOthersName
import at.petrak.hexcasting.api.misc.MediaConstants
import net.beholderface.oneironaut.casting.iotatypes.SoulprintIota
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.util.Util
import net.minecraft.world.entity.npc.villager.Villager
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader
import ram.talia.moreiotas.api.casting.iota.StringIota
import ram.talia.moreiotas.api.casting.iota.EntityTypeIota

internal object IdeaActions {
    fun key(value: Iota, env: CastingEnvironment, depth: Int): String {
        val valid = when (value) {
            is IdeaKeyable -> value.getKey().takeIf { value.isValidKey(env) }
            is Vec3Iota -> {
                val pos = BlockPos.containing(value.vec3)
                val overworld = env.world.server.overworld()
                if (pos.y in -64..320 && overworld.worldBorder.isWithinBounds(pos)) pos.toString() else null
            }
            is EntityIota -> {
                val entity = value.getEntity(env.world)
                if (entity != null) env.assertEntityInRange(entity)
                val permitted = when (entity) {
                    is ServerPlayer -> {
                        val advancement = env.world.server.advancements.get(HexAPI.modLoc("enlightenment"))
                        advancement != null && entity.advancements.getOrStartProgress(advancement).isDone
                    }
                    is Villager, is WanderingTrader -> HexAPI.instance().isBrainswept(entity as net.minecraft.world.entity.Mob)
                    else -> false
                }
                entity?.stringUUID?.takeIf { permitted }
            }
            else -> null
        }
        return valid ?: throw MishapInvalidIota.ofType(value, depth, "oneironaut:invalidkey")
    }

    private fun read(args: List<Iota>, env: CastingEnvironment) =
        IdeaLedger.get(env.world).read(key(args[0], env, args.lastIndex), env.world.gameTime)

    fun value(args: List<Iota>, env: CastingEnvironment): List<Iota> = listOf(when (val payload = read(args, env)?.payload) {
        is IdeaLedger.Payload.StoredIota -> payload.value
        is IdeaLedger.Payload.StoredEntity -> EntityTypeIota(payload.type)
        null -> GarbageIota()
    })

    fun type(args: List<Iota>, env: CastingEnvironment): List<Iota> = listOf(when (read(args, env)?.payload) {
        is IdeaLedger.Payload.StoredIota -> StringIota.makeUnchecked("IOTA")
        is IdeaLedger.Payload.StoredEntity -> StringIota.makeUnchecked("ENTITY")
        null -> NullIota()
    })

    fun timestamp(args: List<Iota>, env: CastingEnvironment): List<Iota> =
        listOf(DoubleIota(read(args, env)?.timestamp?.toDouble() ?: -1.0))

    fun writer(args: List<Iota>, env: CastingEnvironment): List<Iota> {
        val entry = read(args, env)
        val suspect = (args[1] as? SoulprintIota)?.entity ?: args.getPlayer(env.world, 1, 2).uuid
        return listOf(BooleanIota(entry?.writer == suspect))
    }

    val inscribe: SpellAction = object : SpellAction {
        override val argc = 2

        override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
            val value = args[1]
            val mishap = MishapOthersName.getTrueNameMishapFromDatum(env.world, value, env.castingEntity as? ServerPlayer)
            if (mishap != null) throw mishap
            if (IotaType.isTooLargeToSerialize(listOf(value))) throw MishapInvalidIota.ofType(value, 0, "oneironaut:invalidkey")
            val entry = entry(env, IdeaLedger.Payload.StoredIota(value))
            return SpellAction.Result(Inscribe(key(args[0], env, 1), entry), MediaConstants.DUST_UNIT / 4, emptyList())
        }
    }

    fun entry(env: CastingEnvironment, payload: IdeaLedger.Payload): IdeaLedger.Entry {
        val writer = env.castingEntity
        return IdeaLedger.Entry(payload, env.world.gameTime, writer?.uuid ?: Util.NIL_UUID,
            writer?.name ?: Component.empty())
    }

    private data class Inscribe(val key: String, val entry: IdeaLedger.Entry) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            val ledger = IdeaLedger.get(env.world)
            val existing = ledger.read(key, env.world.gameTime)?.payload
            if (existing is IdeaLedger.Payload.StoredEntity
                && IdeaEntities.restore(existing, env.world, env.mishapSprayPos()) == null) return
            ledger.write(key, entry)
        }
    }
}

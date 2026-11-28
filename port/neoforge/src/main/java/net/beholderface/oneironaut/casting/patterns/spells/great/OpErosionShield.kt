package net.beholderface.oneironaut.casting.patterns.spells.great

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv
import at.petrak.hexcasting.api.casting.getVec3
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapDisallowedSpell
import at.petrak.hexcasting.api.casting.mishaps.circle.MishapNoSpellCircle
import net.beholderface.oneironaut.Oneironaut
import net.beholderface.oneironaut.casting.erosion.ErosionShields
import net.beholderface.oneironaut.item.RiftResidueItem
import net.minecraft.core.BlockPos
import net.minecraft.world.phys.Vec3
import ram.talia.hexal.api.getStrictlyPositiveLong

object OpErosionShield : SpellAction {
    override val argc = 3

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        if (!Oneironaut.erosionShieldEnabled()) throw MishapDisallowedSpell("disallowed", Oneironaut.id("erosionshield"))
        if (env !is CircleCastEnv) throw MishapNoSpellCircle()
        val first = BlockPos.containing(args.getVec3(0, argc))
        val second = BlockPos.containing(args.getVec3(1, argc))
        val min = BlockPos(minOf(first.x, second.x), minOf(first.y, second.y), minOf(first.z, second.z))
        val max = BlockPos(maxOf(first.x, second.x), maxOf(first.y, second.y), maxOf(first.z, second.z))
        val corners = buildList {
            for (x in listOf(min.x, max.x).distinct()) {
                for (y in listOf(min.y, max.y).distinct()) {
                    for (z in listOf(min.z, max.z).distinct()) {
                        val corner = Vec3(x.toDouble(), y.toDouble(), z.toDouble())
                        env.assertVecInRange(corner)
                        add(ParticleSpray.cloud(corner, 2.0))
                    }
                }
            }
        }
        val durability = args.getStrictlyPositiveLong(2, argc)
        val volume = (max.x - min.x + 1.0) * (max.y - min.y + 1.0) * (max.z - min.z + 1.0)
        val cost = (durability * volume).toLong()
        return SpellAction.Result(Shield(min, max, durability), cost, corners)
    }

    private data class Shield(val min: BlockPos, val max: BlockPos, val durability: Long) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            if (env.world.dimension() == RiftResidueItem.DEEP_NOOSPHERE) {
                ErosionShields.get(env.world).add(min, max, durability)
            }
        }
    }
}

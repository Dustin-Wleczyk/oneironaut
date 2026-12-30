package net.beholderface.oneironaut.casting.environments

import at.petrak.hexcasting.api.casting.eval.env.PackagedItemCastEnv
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.NullIota
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionHand

class ReverbRodCastEnv(caster: ServerPlayer, hand: InteractionHand) : PackagedItemCastEnv(caster, hand) {
    val initialTime = caster.level().gameTime
    val initialPosition = caster.eyePosition
    val initialLook = caster.lookAngle
    var storedIota: Iota = NullIota()
    var delay = 0
    var cooldown = 20
    var running = true

    fun resetSound() {
        sound = at.petrak.hexcasting.common.lib.hex.HexEvalSounds.NOTHING.get()
    }
}

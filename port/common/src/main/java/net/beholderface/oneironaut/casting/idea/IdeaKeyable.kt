package net.beholderface.oneironaut.casting.idea

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment

interface IdeaKeyable {
    fun getKey(): String
    fun isValidKey(env: CastingEnvironment): Boolean
}

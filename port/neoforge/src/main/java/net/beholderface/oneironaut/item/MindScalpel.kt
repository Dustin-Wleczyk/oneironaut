package net.beholderface.oneironaut.item

import net.beholderface.oneironaut.casting.MindRender
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.stats.Stats
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.SwingAnimation

class MindScalpel(properties: Properties) : Item(properties) {
    override fun interactLivingEntity(stack: ItemStack, user: Player, target: LivingEntity, hand: InteractionHand): InteractionResult {
        if (user.cooldowns.isOnCooldown(stack)) return InteractionResult.PASS
        val world = user.level() as? ServerLevel ?: return InteractionResult.SUCCESS
        if (user !is ServerPlayer || !target.isAlive) return InteractionResult.PASS
        MindRender.applyMindDamage(world, user, target, 2, true)
        target.hurtServer(world, target.damageSources().playerAttack(user), 0f)
        user.swing(hand, SwingAnimation.DEFAULT, true)
        user.cooldowns.addCooldown(stack, 15)
        user.awardStat(Stats.ITEM_USED.get(this))
        return InteractionResult.CONSUME
    }

    override fun hurtEnemy(stack: ItemStack, target: LivingEntity, attacker: LivingEntity) {
        if (attacker is Player) interactLivingEntity(stack, attacker, target, InteractionHand.MAIN_HAND)
    }
}

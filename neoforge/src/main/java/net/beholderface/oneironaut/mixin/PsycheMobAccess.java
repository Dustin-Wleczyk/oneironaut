package net.beholderface.oneironaut.mixin;

import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Mob.class)
public interface PsycheMobAccess {
    @Invoker("registerGoals")
    void oneironautRegisterGoals();
}

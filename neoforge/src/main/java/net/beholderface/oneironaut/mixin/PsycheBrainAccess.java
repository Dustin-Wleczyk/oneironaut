package net.beholderface.oneironaut.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LivingEntity.class)
public interface PsycheBrainAccess {
    @Invoker("makeBrain")
    Brain<? extends LivingEntity> oneironautMakeBrain(Brain.Packed packed);

    @Accessor("brain")
    void oneironautSetBrain(Brain<?> brain);
}

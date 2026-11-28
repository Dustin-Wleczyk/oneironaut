package net.beholderface.oneironaut.network;

import at.petrak.hexcasting.forge.casting.BrainsweepData;
import net.beholderface.oneironaut.Oneironaut;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record RestorePsychePayload(int entityId) implements CustomPacketPayload {
    public static final Type<RestorePsychePayload> TYPE = new Type<>(Oneironaut.id("unbrainsweep"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RestorePsychePayload> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(RestorePsychePayload::new, RestorePsychePayload::entityId).cast();

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, STREAM_CODEC, (message, context) -> {
            if (context.player().level().getEntity(message.entityId()) instanceof Mob mob) {
                mob.getPersistentData().remove(BrainsweepData.TAG_BRAINSWEPT);
            }
        });
    }

    @Override public Type<RestorePsychePayload> type() {
        return TYPE;
    }
}

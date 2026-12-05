package com.mistech.mistechmod.ritual;

import com.mistech.mistechmod.Mistech;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Cliente -> servidor: uma nota da flauta (clique esquerdo com a flauta na boca). */
@EventBusSubscriber(modid = Mistech.MODID)
public final class FluteNetwork {
    private FluteNetwork() {}

    public record NotePayload() implements CustomPacketPayload {
        public static final Type<NotePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Mistech.MODID, "flute_note"));
        public static final StreamCodec<RegistryFriendlyByteBuf, NotePayload> STREAM_CODEC = StreamCodec.unit(new NotePayload());

        @Override
        public Type<NotePayload> type() {
            return TYPE;
        }
    }

    @SubscribeEvent
    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(NotePayload.TYPE, NotePayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                context.enqueueWork(() -> {
                    if (player.isUsingItem() && player.getUseItem().is(Mistech.FLUTE)) {
                        FluteItem.play(player.level(), player);
                    } else if (player.isUsingItem() && player.getUseItem().getItem() instanceof InstrumentItem instrument) {
                        instrument.play(player.level(), player); // pau de chuva, chocalho, didgeridoo
                    }
                });
            }
        });
    }
}

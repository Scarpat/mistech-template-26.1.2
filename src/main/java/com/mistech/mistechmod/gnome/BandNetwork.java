package com.mistech.mistechmod.gnome;

import java.util.List;

import com.mistech.mistechmod.Mistech;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Banda de Um Gnomo Só: servidor -> cliente abre o menu (notas que a roda pede); cliente -> servidor manda tocar. */
@EventBusSubscriber(modid = Mistech.MODID)
public final class BandNetwork {
    private BandNetwork() {}

    /** mode: 0 ritual comum, 1 Grande Círculo, 2 cajado. both: quanto a Sintonia pede de tambor e de flauta. */
    public record OpenPayload(int entity, int need, int mode, int both) implements CustomPacketPayload {
        public static final Type<OpenPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Mistech.MODID, "band_open"));
        public static final StreamCodec<RegistryFriendlyByteBuf, OpenPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, OpenPayload::entity, ByteBufCodecs.VAR_INT, OpenPayload::need,
                ByteBufCodecs.VAR_INT, OpenPayload::mode, ByteBufCodecs.VAR_INT, OpenPayload::both, OpenPayload::new);

        @Override
        public Type<OpenPayload> type() {
            return TYPE;
        }
    }

    public record PlayPayload(int entity, List<Integer> counts) implements CustomPacketPayload {
        public static final Type<PlayPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Mistech.MODID, "band_play"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PlayPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, PlayPayload::entity, ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(8)), PlayPayload::counts, PlayPayload::new);

        @Override
        public Type<PlayPayload> type() {
            return TYPE;
        }
    }

    @SubscribeEvent
    static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1");
        r.playToClient(OpenPayload.TYPE, OpenPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> com.mistech.mistechmod.client.BandScreen.open(payload)));
        r.playToServer(PlayPayload.TYPE, PlayPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                context.enqueueWork(() -> {
                    if (player.level().getEntity(payload.entity()) instanceof BandGnomeEntity g && player.equals(g.owner())
                            && g.distanceToSqr(player) < 10 * 10) {
                        g.start(payload.counts());
                    }
                });
            }
        });
    }
}

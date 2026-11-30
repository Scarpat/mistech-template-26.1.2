package com.mistech.mistechmod.herb;

import com.mistech.mistechmod.Mistech;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Cliente -> servidor: uma volta de trabalho numa WorkStation (pilão, bule), feita girando o mouse (ver client.GrindClient). */
@EventBusSubscriber(modid = Mistech.MODID)
public final class MortarNetwork {
    /** Mínimo de ticks entre socadas, para ninguém moer mais rápido mexendo o mouse feito louco. */
    private static final int MIN_TICKS_BETWEEN = 3;

    private MortarNetwork() {}

    /** side: 0 nas estações de girar/arrastar; no tambor, 0 = clique esquerdo, 1 = direito. */
    public record GrindPayload(BlockPos pos, int side) implements CustomPacketPayload {
        public static final Type<GrindPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Mistech.MODID, "mortar_grind"));
        public static final StreamCodec<RegistryFriendlyByteBuf, GrindPayload> STREAM_CODEC =
                StreamCodec.composite(BlockPos.STREAM_CODEC, GrindPayload::pos, ByteBufCodecs.VAR_INT, GrindPayload::side, GrindPayload::new);

        @Override
        public Type<GrindPayload> type() {
            return TYPE;
        }
    }

    @SubscribeEvent
    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(GrindPayload.TYPE, GrindPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                context.enqueueWork(() -> grind(player, payload.pos(), Math.max(0, Math.min(payload.side(), 31))));
            }
        });
    }

    private static void grind(ServerPlayer player, BlockPos pos, int side) {
        ServerLevel level = player.level();
        if (player.distanceToSqr(pos.getCenter()) > 36 || !level.isLoaded(pos)
                || !(level.getBlockEntity(pos) instanceof WorkStation station) || !station.canHold(player.getMainHandItem()) || !station.canWork()
                || level.getGameTime() - station.getLastStroke() < MIN_TICKS_BETWEEN) {
            return;
        }
        station.work(level, player, side);
    }
}

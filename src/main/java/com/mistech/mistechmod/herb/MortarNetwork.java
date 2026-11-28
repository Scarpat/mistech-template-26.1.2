package com.mistech.mistechmod.herb;

import com.mistech.mistechmod.Mistech;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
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

/** Cliente -> servidor: uma socada no pilão, feita girando o mouse no modo de moagem (ver client.GrindClient). */
@EventBusSubscriber(modid = Mistech.MODID)
public final class MortarNetwork {
    /** Mínimo de ticks entre socadas, para ninguém moer mais rápido mexendo o mouse feito louco. */
    private static final int MIN_TICKS_BETWEEN = 3;

    private MortarNetwork() {}

    public record GrindPayload(BlockPos pos) implements CustomPacketPayload {
        public static final Type<GrindPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Mistech.MODID, "mortar_grind"));
        public static final StreamCodec<RegistryFriendlyByteBuf, GrindPayload> STREAM_CODEC =
                StreamCodec.composite(BlockPos.STREAM_CODEC, GrindPayload::pos, GrindPayload::new);

        @Override
        public Type<GrindPayload> type() {
            return TYPE;
        }
    }

    @SubscribeEvent
    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(GrindPayload.TYPE, GrindPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                context.enqueueWork(() -> grind(player, payload.pos()));
            }
        });
    }

    private static void grind(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.level();
        if (!player.getMainHandItem().isEmpty() || player.distanceToSqr(pos.getCenter()) > 36 || !level.isLoaded(pos)
                || !(level.getBlockEntity(pos) instanceof MortarBlockEntity mortar) || !mortar.hasHerbs()
                || level.getGameTime() - mortar.getLastStroke() < MIN_TICKS_BETWEEN) {
            return;
        }
        level.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.35F, 1.5F + level.getRandom().nextFloat() * 0.3F);
        level.sendParticles(ParticleTypes.COMPOSTER, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, 3, 0.15, 0.04, 0.15, 0.0);
        mortar.grind(level, player);
    }
}

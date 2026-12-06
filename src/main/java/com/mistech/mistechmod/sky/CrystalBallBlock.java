package com.mistech.mistechmod.sky;

import java.util.ArrayList;
import java.util.List;

import com.mistech.mistechmod.Mistech;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Bola de Cristal: botão direito com a mão vazia aproxima a câmera da bola e as visões aparecem dentro dela
 * (client.CrystalBallScreen): o céu desta noite e das duas seguintes, e onde fica o círculo de fadas mais perto.
 * O servidor calcula a previsão e manda (VisionPayload).
 */
@EventBusSubscriber(modid = Mistech.MODID)
public class CrystalBallBlock extends Block {
    public static final MapCodec<CrystalBallBlock> CODEC = simpleCodec(CrystalBallBlock::new);
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 12, 13);
    public static final int NIGHTS = 3, RING_SEARCH = 48;

    public CrystalBallBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<CrystalBallBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /**
     * A previsão: night = número da noite de hoje, events = SkyEvent.ordinal das próximas NIGHTS noites,
     * ring = se há círculo de fadas perto, e onde fica (relativo à bola).
     */
    public record VisionPayload(BlockPos pos, long night, List<Integer> events, boolean ring, int dx, int dz) implements CustomPacketPayload {
        public static final Type<VisionPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Mistech.MODID, "crystal_ball"));
        public static final StreamCodec<RegistryFriendlyByteBuf, VisionPayload> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, VisionPayload::pos, ByteBufCodecs.VAR_LONG, VisionPayload::night,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(8)), VisionPayload::events, ByteBufCodecs.BOOL, VisionPayload::ring,
                ByteBufCodecs.VAR_INT, VisionPayload::dx, ByteBufCodecs.VAR_INT, VisionPayload::dz, VisionPayload::new);

        @Override
        public Type<VisionPayload> type() {
            return TYPE;
        }
    }

    @SubscribeEvent
    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(VisionPayload.TYPE, VisionPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> com.mistech.mistechmod.client.CrystalBallScreen.open(payload)));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server && player instanceof ServerPlayer sp) {
            ServerLevel sky = server.getServer().overworld();
            long night = SkyEvents.day(sky);
            List<Integer> events = new ArrayList<>();
            for (int i = 0; i < NIGHTS; i++) {
                events.add(SkyEvents.forNight(sky, night + i).ordinal());
            }
            BlockPos ring = nearestRing(server, pos);
            PacketDistributor.sendToPlayer(sp, new VisionPayload(pos, night, events, ring != null,
                    ring == null ? 0 : ring.getX() - pos.getX(), ring == null ? 0 : ring.getZ() - pos.getZ()));
            server.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.0F, 0.6F);
        }
        return InteractionResult.SUCCESS;
    }

    /** O centro do círculo de fadas mais perto: um cogumelo na superfície com pelo menos 3 outros a até 5 blocos. */
    static BlockPos nearestRing(ServerLevel level, BlockPos from) {
        List<BlockPos> shrooms = new ArrayList<>();
        for (int x = -RING_SEARCH; x <= RING_SEARCH; x++) {
            for (int z = -RING_SEARCH; z <= RING_SEARCH; z++) {
                int wx = from.getX() + x, wz = from.getZ() + z;
                if (!level.hasChunkAt(new BlockPos(wx, from.getY(), wz))) {
                    continue;
                }
                BlockPos p = new BlockPos(wx, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, wx, wz), wz);
                BlockState s = level.getBlockState(p);
                if (s.is(Blocks.RED_MUSHROOM) || s.is(Blocks.BROWN_MUSHROOM)) {
                    shrooms.add(p);
                }
            }
        }
        BlockPos best = null;
        for (BlockPos p : shrooms) {
            List<BlockPos> near = shrooms.stream().filter(q -> q.distSqr(p) <= 25).toList();
            if (near.size() < 4) {
                continue;
            }
            BlockPos c = new BlockPos((int) near.stream().mapToInt(BlockPos::getX).average().orElse(0),
                    p.getY(), (int) near.stream().mapToInt(BlockPos::getZ).average().orElse(0));
            if (best == null || c.distSqr(from) < best.distSqr(from)) {
                best = c;
            }
        }
        return best;
    }
}

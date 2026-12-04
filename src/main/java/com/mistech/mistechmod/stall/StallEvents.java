package com.mistech.mistechmod.stall;

import java.util.ArrayList;
import java.util.List;

import com.mistech.mistechmod.Mistech;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Montar a Moenda (Gnomo Engarrafado na bancada) e receber os pedidos do cardapio. */
@EventBusSubscriber(modid = Mistech.MODID)
public final class StallEvents {
    private StallEvents() {}

    public record OrderPayload(BlockPos pos, int mask, int qty) implements CustomPacketPayload {
        public static final Type<OrderPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Mistech.MODID, "stall_order"));
        public static final StreamCodec<RegistryFriendlyByteBuf, OrderPayload> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, OrderPayload::pos, ByteBufCodecs.VAR_INT, OrderPayload::mask, ByteBufCodecs.VAR_INT, OrderPayload::qty, OrderPayload::new);

        @Override
        public Type<OrderPayload> type() {
            return TYPE;
        }
    }

    @SubscribeEvent
    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(OrderPayload.TYPE, OrderPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                context.enqueueWork(() -> {
                    ServerLevel level = player.level();
                    BlockPos pos = payload.pos();
                    if (player.distanceToSqr(pos.getCenter()) <= 64 && level.isLoaded(pos)
                            && level.getBlockEntity(pos) instanceof StallBlockEntity stall) {
                        if (payload.qty() < 0) { // qty negativo = cancelar o pedido de numero -qty
                            stall.cancel(-payload.qty() - 1, payload.mask());
                        } else if (stall.order(payload.mask(), payload.qty())) {
                            level.playSound(null, pos, SoundEvents.VILLAGER_YES, SoundSource.BLOCKS, 0.6F, 1.8F);
                        }
                    }
                });
            }
        });
    }

    /** A frente da Moenda com a bancada em {@code c}, se as pecas e o espaco estiverem certos; senao null. */
    private static Direction front(Level level, BlockPos c, net.minecraft.world.level.block.Block back) {
        for (Direction f : Direction.Plane.HORIZONTAL) {
            boolean ok = level.getBlockState(StallBlock.cell(c, f, 4)).is(back) && chest(level, StallBlock.cell(c, f, 0)) && chest(level, StallBlock.cell(c, f, 2));
            for (int p : new int[]{3, 5, 6, 7, 8, 9, 10, 11}) {
                BlockState s = level.getBlockState(StallBlock.cell(c, f, p));
                ok &= s.canBeReplaced() && s.getFluidState().isEmpty();
            }
            if (ok) {
                return f;
            }
        }
        return null;
    }

    private static boolean chest(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return s.is(Blocks.CHEST) && s.getValue(ChestBlock.TYPE) == ChestType.SINGLE && level.getBlockEntity(pos) instanceof Container;
    }

    @SubscribeEvent
    static void onUse(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        BlockPos c = event.getPos();
        if (!event.getItemStack().is(Mistech.BOTTLED_GNOME_ITEM) || !level.getBlockState(c).is(Blocks.CRAFTING_TABLE) || !event.getEntity().mayBuild()) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        // a peca de tras diz o que vira: moedor = Moenda, caldeirao = Bar, esteira de bolar = Tabacaria
        net.minecraft.world.level.block.Block[] backs = {Mistech.GRINDER.get(), Mistech.CAULDRON.get(), Mistech.ROLLING_MAT.get()};
        net.minecraft.world.level.block.Block[] made_ = {Mistech.STALL.get(), Mistech.BAR.get(), Mistech.ROLL_STALL.get()};
        Direction f = null;
        BlockState made = null;
        for (int k = 0; k < backs.length && f == null; k++) {
            f = front(level, c, backs[k]);
            made = made_[k].defaultBlockState();
        }
        if (f == null) {
            event.getEntity().sendOverlayMessage(Component.translatable("mistech.stall.incomplete"));
            return;
        }
        List<ItemStack> herbs = take(level, StallBlock.cell(c, f, 0)), powders = take(level, StallBlock.cell(c, f, 2));
        for (int p = 0; p < 12; p++) {
            BlockPos at = StallBlock.cell(c, f, p);
            server.setBlock(at, made.setValue(StallBlock.FACING, f).setValue(StallBlock.PART, p), 3);
            server.sendParticles(ParticleTypes.POOF, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 6, 0.4, 0.4, 0.4, 0.02);
            server.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 3, 0.4, 0.4, 0.4, 0);
        }
        if (level.getBlockEntity(c) instanceof StallBlockEntity stall) {
            for (int i = 0; i < 27; i++) {
                stall.input().setItem(i, herbs.get(i));
                stall.output().setItem(i, powders.get(i));
            }
        }
        event.getItemStack().consume(1, event.getEntity());
        server.playSound(null, c, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1F, 0.8F);
        server.playSound(null, c, SoundEvents.VILLAGER_YES, SoundSource.BLOCKS, 0.8F, 1.8F);
    }

    /** Esvazia o bau e devolve o que tinha, para ele nao derrubar nada ao virar parte da Moenda. */
    private static List<ItemStack> take(Level level, BlockPos pos) {
        List<ItemStack> out = new ArrayList<>();
        Container chest = (Container) level.getBlockEntity(pos);
        for (int i = 0; i < 27; i++) {
            out.add(chest.removeItemNoUpdate(i));
        }
        return out;
    }
}

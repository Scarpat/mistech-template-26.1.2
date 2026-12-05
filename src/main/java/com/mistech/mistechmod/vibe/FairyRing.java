package com.mistech.mistechmod.vibe;

import com.mistech.mistechmod.Mistech;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Anel de Fadas: de noite, onde a Vibe está alta (70+), um círculo de cogumelos às vezes brota na grama perto do jogador.
 * Tocar a flauta parado dentro dele dá Visão (e com ela os gnomos aparecem), sem precisar de chá nem fumo.
 */
@EventBusSubscriber(modid = Mistech.MODID)
public final class FairyRing {
    private static final int MIN_VIBE = 70;
    private static final int RING = 8;          // cogumelos no círculo
    private static final double RADIUS = 2.5;
    private static final int VISION_TICKS = 600;

    private FairyRing() {}

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (!(player.level() instanceof ServerLevel level) || player.tickCount % 1200 != 0 || level.isBrightOutside()) {
            return;
        }
        RandomSource random = level.getRandom();
        if (random.nextInt(4) != 0 || Vibe.at(level, player.blockPosition()) < MIN_VIBE
                || mushrooms(level, player.blockPosition(), 20) >= RING / 2) {
            return; // já tem um anel por perto
        }
        float angle = random.nextFloat() * Mth.TWO_PI;
        int dist = 6 + random.nextInt(7);
        ring(level, player.getBlockX() + Mth.floor(Mth.cos(angle) * dist), player.getBlockZ() + Mth.floor(Mth.sin(angle) * dist));
    }

    /** Faz nascer um anel de cogumelos em volta de (cx, cz), onde o chão é terra e está livre (Chamado da Terra também usa). */
    public static void ring(ServerLevel level, int cx, int cz) {
        for (int i = 0; i < RING; i++) {
            double a = i * Mth.TWO_PI / RING;
            int x = cx + (int) Math.round(Math.cos(a) * RADIUS), z = cz + (int) Math.round(Math.sin(a) * RADIUS);
            BlockPos pos = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            if (level.getBlockState(pos.below()).is(BlockTags.DIRT) && level.getBlockState(pos).isAir()) {
                BlockState shroom = (i % 2 == 0 ? Blocks.RED_MUSHROOM : Blocks.BROWN_MUSHROOM).defaultBlockState();
                level.setBlock(pos, shroom, Block.UPDATE_CLIENTS);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, x + 0.5, pos.getY() + 0.3, z + 0.5, 3, 0.2, 0.2, 0.2, 0);
            }
        }
    }

    /** Chamado a cada nota da flauta: dentro de um anel (6+ cogumelos em volta, nenhum no meio) ganha Visão. */
    public static void flute(ServerLevel level, Player player) {
        BlockPos at = player.blockPosition();
        if (isMushroom(level.getBlockState(at)) || mushrooms(level, at, 3) < 6) {
            return;
        }
        MobEffectInstance cur = player.getEffect(Mistech.VISION);
        if (cur == null || cur.getDuration() < VISION_TICKS / 2) {
            player.addEffect(new MobEffectInstance(Mistech.VISION, VISION_TICKS, 0));
            level.playSound(null, at, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.4F);
        }
        level.sendParticles(ParticleTypes.WITCH, player.getX(), player.getY() + 0.2, player.getZ(), 12, 1.5, 0.1, 1.5, 0);
    }

    private static int mushrooms(ServerLevel level, BlockPos at, int r) {
        return (int) BlockPos.betweenClosedStream(at.offset(-r, -1, -r), at.offset(r, 1, r))
                .filter(p -> isMushroom(level.getBlockState(p))).count();
    }

    private static boolean isMushroom(BlockState s) {
        return s.is(Blocks.RED_MUSHROOM) || s.is(Blocks.BROWN_MUSHROOM);
    }
}

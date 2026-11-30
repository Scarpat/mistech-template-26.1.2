package com.mistech.mistechmod.rune;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.ritual.RitualCircle;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Altar de Ressonância: dois Papéis Rúnicos flutuando em cima dele (botão direito; mão vazia pega de volta). Tocar
 * NOTES notas de flauta perto faz as duas runas girarem uma em volta da outra, se aproximarem e virarem um papel da
 * runa fundida (RuneType.fuse: Fogo+Terra = Lava, Água+Ar = Gelo, Fogo+Ar = Energia).
 */
public class ResonanceAltarBlock extends Block {
    public static final MapCodec<ResonanceAltarBlock> CODEC = simpleCodec(ResonanceAltarBlock::new);
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 12, 15);
    private static final int NOTES = 8, TIMEOUT = 200, SPIN = 50;
    private static final double TOP = 1.1;

    private record Key(ServerLevel level, BlockPos pos) {}

    private static final class Song {
        int notes;
        long last;
    }

    private record Fusion(ItemEntity a, ItemEntity b, RuneType result, long start) {}

    private static final Map<Key, Song> SONGS = new HashMap<>();
    private static final Map<Key, Fusion> FUSING = new HashMap<>();

    public ResonanceAltarBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<ResonanceAltarBlock> codec() {
        return CODEC;
    }

    private static AABB above(BlockPos pos) {
        return new AABB(pos.above()).inflate(0.2, 0.4, 0.2);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        RuneType rune = stack.is(Mistech.RUNE_PAPER) ? RuneType.byName(stack.getOrDefault(Mistech.RUNE.get(), "")) : null;
        if (rune == null || !rune.basic()) {
            if (level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("mistech.altar.only_basic"));
            }
            return InteractionResult.SUCCESS;
        }
        if (level instanceof ServerLevel server && !FUSING.containsKey(new Key(server, pos))) {
            int on = RitualCircle.altarItems(server, above(pos)).size();
            if (on < 2) {
                double side = on == 0 ? -0.25 : 0.25;
                RitualCircle.floatItem(server, pos.getX() + 0.5 + side, pos.getY() + TOP, pos.getZ() + 0.5, stack.copyWithCount(1));
                stack.consume(1, player);
                level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.BLOCKS, 0.7F, 1.4F);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && !FUSING.containsKey(new Key(server, pos))) {
            RitualCircle.takeFrom(server, above(pos), player);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        FUSING.remove(new Key(level, pos));
        RitualCircle.release(level, above(pos));
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    }

    /** Uma nota de flauta: conta para o altar mais perto (até 5 blocos) que tenha dois papéis em cima. */
    public static void hearFlute(ServerLevel level, BlockPos at, Player player) {
        Optional<BlockPos> found = BlockPos.findClosestMatch(at, 5, 3, p -> level.getBlockState(p).is(Mistech.RESONANCE_ALTAR));
        if (found.isEmpty()) {
            return;
        }
        BlockPos pos = found.get().immutable();
        Key key = new Key(level, pos);
        List<ItemEntity> papers = RitualCircle.altarItems(level, above(pos));
        if (FUSING.containsKey(key) || papers.size() < 2) {
            return;
        }
        Song song = SONGS.computeIfAbsent(key, k -> new Song());
        long now = level.getGameTime();
        if (now - song.last > TIMEOUT) {
            song.notes = 0;
        }
        song.last = now;
        song.notes++;
        level.sendParticles(ParticleTypes.NOTE, pos.getX() + 0.5, pos.getY() + 1.6, pos.getZ() + 0.5, 0, song.notes / 24.0, 0, 0, 1);
        if (song.notes < NOTES) {
            return;
        }
        SONGS.remove(key);
        RuneType a = RuneType.byName(papers.get(0).getItem().getOrDefault(Mistech.RUNE.get(), ""));
        RuneType b = RuneType.byName(papers.get(1).getItem().getOrDefault(Mistech.RUNE.get(), ""));
        RuneType result = a == null || b == null ? null : RuneType.fuse(a, b);
        if (result == null) {
            player.sendOverlayMessage(Component.translatable("mistech.altar.no_fusion"));
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.BLOCKS, 1F, 0.6F);
            return;
        }
        FUSING.put(key, new Fusion(papers.get(0), papers.get(1), result, now));
        level.scheduleTick(pos, Mistech.RESONANCE_ALTAR.get(), 1);
        level.playSound(null, pos, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1F, 1.6F);
    }

    /** A fusão, tick a tick: os papéis giram, sobem e se juntam; no fim viram um só. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        Key key = new Key(level, pos);
        Fusion f = FUSING.get(key);
        if (f == null) {
            return;
        }
        long t = level.getGameTime() - f.start();
        Vec3 c = Vec3.atCenterOf(pos);
        if (t < SPIN) {
            float k = t / (float) SPIN;
            double r = 0.3 * (1 - k), y = pos.getY() + TOP + 0.5 * k, ang = t * (0.15 + 0.35 * k);
            ItemEntity[] both = {f.a(), f.b()};
            for (int i = 0; i < 2; i++) {
                Vec3 to = new Vec3(c.x + Math.cos(ang + i * Math.PI) * r, y, c.z + Math.sin(ang + i * Math.PI) * r);
                both[i].setDeltaMovement(to.subtract(both[i].position())); // o cliente acompanha pela velocidade
                both[i].hurtMarked = true;
            }
            level.sendParticles(t % 2 == 0 ? ParticleTypes.END_ROD : ParticleTypes.WITCH, c.x, y + 0.15, c.z, 2, r, 0.05, r, 0.01);
            level.scheduleTick(pos, this, 1);
            return;
        }
        FUSING.remove(key);
        f.a().discard();
        f.b().discard();
        RitualCircle.floatItem(level, c.x, pos.getY() + TOP + 0.2, c.z, RunePaperItem.of(Mistech.RUNE_PAPER, f.result()));
        level.sendParticles(ParticleTypes.END_ROD, c.x, pos.getY() + TOP + 0.3, c.z, 25, 0, 0, 0, 0.15);
        level.sendParticles(ParticleTypes.ENCHANT, c.x, pos.getY() + TOP, c.z, 40, 0.4, 0.4, 0.4, 0.8);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.5F, 1.2F);
        level.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1F, 0.8F);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}

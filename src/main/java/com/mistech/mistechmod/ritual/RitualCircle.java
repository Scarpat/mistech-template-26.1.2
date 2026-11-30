package com.mistech.mistechmod.ritual;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.herb.IncenseHolderBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * A roda do ritual: Fogueira Carregada acesa, pelo menos 4 totens e 2 incensos acesos a até 6 blocos dela.
 * Pronta, os olhos dos totens brilham em roxo (TotemBlock.AWAKE). Tocar instrumentos perto conduz o ritual:
 * 16 notas no total; só tambor = Chuva, só flauta = Crescimento, os dois (4+ de cada) = Sintonia.
 * No fim a fogueira gasta a carga e volta a ser comum.
 */
public final class RitualCircle {
    public static final int RADIUS = 6;
    public static final int TOTEMS = 4, INCENSES = 2;
    private static final int NOTES = 16, BOTH = 4, TIMEOUT = 200;

    public enum Instrument { DRUM, FLUTE }

    /** Quanto já foi tocado em cada roda (só na memória: se o servidor reinicia, o ritual recomeça). */
    private record Key(ServerLevel level, BlockPos pos) {}

    private static final class Progress {
        int drum, flute;
        long last;
    }

    private static final Map<Key, Progress> PROGRESS = new HashMap<>();

    private RitualCircle() {}

    public static boolean isReady(ServerLevel level, BlockPos fire) {
        BlockState s = level.getBlockState(fire);
        if (!s.is(Mistech.CHARGED_CAMPFIRE) || !s.getValue(CampfireBlock.LIT)) {
            return false;
        }
        int totems = 0, incense = 0;
        for (BlockPos p : BlockPos.betweenClosed(fire.offset(-RADIUS, -2, -RADIUS), fire.offset(RADIUS, 3, RADIUS))) {
            BlockState b = level.getBlockState(p);
            if (b.is(Mistech.TOTEM)) {
                totems++;
            } else if (b.is(Mistech.INCENSE_HOLDER) && b.getValue(IncenseHolderBlock.LIT)) {
                incense++;
            }
        }
        return totems >= TOTEMS && incense >= INCENSES;
    }

    /** Acende os olhos dos totens em volta (eles se apagam sozinhos quando a roda desfaz: TotemBlock.tick). */
    public static void awaken(ServerLevel level, BlockPos fire) {
        for (BlockPos p : BlockPos.betweenClosed(fire.offset(-RADIUS, -2, -RADIUS), fire.offset(RADIUS, 3, RADIUS))) {
            BlockState b = level.getBlockState(p);
            if (b.is(Mistech.TOTEM) && !b.getValue(TotemBlock.AWAKE)) {
                BlockPos at = p.immutable();
                level.setBlock(at, b.setValue(TotemBlock.AWAKE, true), 3);
                level.scheduleTick(at, b.getBlock(), TotemBlock.CHECK_TICKS);
                level.sendParticles(ParticleTypes.WITCH, at.getX() + 0.5, at.getY() + 0.8, at.getZ() + 0.5, 6, 0.3, 0.2, 0.3, 0.02);
                level.playSound(null, at, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.6F, 0.8F);
            }
        }
    }

    /** Uma roda pronta perto desta posição. */
    public static Optional<BlockPos> readyNear(ServerLevel level, BlockPos pos) {
        return BlockPos.findClosestMatch(pos, RADIUS + 2, 3, p -> level.getBlockState(p).is(Mistech.CHARGED_CAMPFIRE) && isReady(level, p));
    }

    /** Uma nota (flauta) ou batida (tambor) perto de uma roda pronta. */
    public static void instrument(ServerLevel level, BlockPos at, Instrument kind, Player player) {
        Optional<BlockPos> found = readyNear(level, at);
        if (found.isEmpty()) {
            return;
        }
        BlockPos fire = found.get().immutable();
        Key key = new Key(level, fire);
        Progress pr = PROGRESS.computeIfAbsent(key, k -> new Progress());
        long now = level.getGameTime();
        if (now - pr.last > TIMEOUT) {
            pr.drum = 0;
            pr.flute = 0;
        }
        pr.last = now;
        if (kind == Instrument.DRUM) {
            pr.drum++;
        } else {
            pr.flute++;
        }
        int total = pr.drum + pr.flute;
        level.sendParticles(ParticleTypes.NOTE, fire.getX() + 0.5, fire.getY() + 1.2 + total * 0.05, fire.getZ() + 0.5,
                0, total / 24.0, 0, 0, 1);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, fire.getX() + 0.5, fire.getY() + 0.6, fire.getZ() + 0.5, 4 + total, 0.3, 0.4, 0.3, 0.05);
        if (total < NOTES) {
            return;
        }
        boolean both = pr.drum >= BOTH && pr.flute >= BOTH;
        String ritual = both ? "attune" : pr.drum >= pr.flute ? "rain" : "growth";
        if (both && !attune(level, fire)) {
            player.sendOverlayMessage(Component.translatable("mistech.ritual.attune.no_crystal"));
            return; // a roda continua tocando; jogue a ametista e toque de novo
        }
        if (ritual.equals("rain")) {
            boolean raining = level.isRaining();
            level.getServer().setWeatherParameters(raining ? 12000 : 0, raining ? 0 : 6000, !raining, false);
            level.playSound(null, fire, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 0.6F, 1.2F);
        } else if (ritual.equals("growth")) {
            grow(level, fire);
        }
        finish(level, fire, ritual);
        PROGRESS.remove(key);
    }

    /** Sintonia: fragmentos de ametista jogados na fogueira viram Cristal Sintonizado. */
    private static boolean attune(ServerLevel level, BlockPos fire) {
        List<ItemEntity> shards = level.getEntitiesOfClass(ItemEntity.class, new AABB(fire).inflate(0.6, 1, 0.6),
                e -> e.getItem().is(Items.AMETHYST_SHARD));
        for (ItemEntity e : shards) {
            e.setItem(new ItemStack(Mistech.TUNED_CRYSTAL.get(), e.getItem().getCount()));
        }
        return !shards.isEmpty();
    }

    /** Crescimento: tudo que aceita farinha de osso em volta cresce de uma vez (duas aplicações; grama não). */
    private static void grow(ServerLevel level, BlockPos fire) {
        for (BlockPos p : BlockPos.betweenClosed(fire.offset(-RADIUS, -2, -RADIUS), fire.offset(RADIUS, 3, RADIUS))) {
            for (int i = 0; i < 2; i++) {
                BlockState b = level.getBlockState(p);
                if (b.getBlock() instanceof BonemealableBlock bm && !b.is(Blocks.GRASS_BLOCK) && bm.isValidBonemealTarget(level, p, b)) {
                    bm.performBonemeal(level, level.getRandom(), p.immutable(), b);
                    level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX() + 0.5, p.getY() + 0.6, p.getZ() + 0.5, 3, 0.25, 0.25, 0.25, 0);
                }
            }
        }
    }

    /** A fogueira gasta a carga e volta a ser comum; brilho, som e o nome do ritual na tela. */
    private static void finish(ServerLevel level, BlockPos fire, String ritual) {
        BlockState s = level.getBlockState(fire);
        level.setBlock(fire, Blocks.CAMPFIRE.defaultBlockState()
                .setValue(CampfireBlock.FACING, s.getValue(CampfireBlock.FACING))
                .setValue(CampfireBlock.LIT, true), 3);
        level.sendParticles(ParticleTypes.END_ROD, fire.getX() + 0.5, fire.getY() + 1, fire.getZ() + 0.5, 50, 0.6, 1.2, 0.6, 0.1);
        level.sendParticles(ParticleTypes.WITCH, fire.getX() + 0.5, fire.getY() + 1, fire.getZ() + 0.5, 40, 2.5, 0.8, 2.5, 0.1);
        level.playSound(null, fire, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.0F, 1.3F);
        level.playSound(null, fire, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.5F, 0.9F);
        for (Player p : level.getEntitiesOfClass(Player.class, new AABB(fire).inflate(16))) {
            p.sendOverlayMessage(Component.translatable("mistech.ritual." + ritual + ".done"));
        }
    }
}

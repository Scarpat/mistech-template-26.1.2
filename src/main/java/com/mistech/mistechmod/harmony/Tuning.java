package com.mistech.mistechmod.harmony;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;

/**
 * Afinação e dissonância das máquinas da Harmonia (Fornalha-Tronco, Lamparina-Terrário, Portal de Sinos).
 * Cada uma canta uma nota; duas a até {@link #CLASH_RADIUS} blocos com notas vizinhas (segunda ou sétima) brigam.
 * O cobre oxidando também desafina. Desafinada gasta mais Vibe, rende menos, baixa a Vibe do lugar e, muito
 * desafinada no escuro, chama monstros. Conserta: afastar, Diapasão, Tigela Tibetana ou tocar numa roda pronta.
 */
public final class Tuning {
    public static final int NOTES = 7, CLASH_RADIUS = 4, VIBE_RADIUS = 6, RITUAL_RADIUS = 8;
    /** Mesma chance por segundo de oxidar que um bloco de cobre do vanilla (3 ticks aleatórios por seção de 4096). */
    public static final float OXIDIZE_PER_SECOND = 20F * 3F / 4096F * 0.0569F;
    private static final List<EntityType<? extends Monster>> MONSTERS = List.of(EntityType.ZOMBIE, EntityType.SKELETON, EntityType.SPIDER);

    private Tuning() {}

    /** A máquina neste bloco (no Portal de Sinos e na Roda d'Água, qualquer pedaço leva ao controlador). */
    public static @Nullable Tunable at(Level level, BlockPos pos) {
        net.minecraft.world.level.block.state.BlockState s = level.getBlockState(pos);
        BlockPos c = s.getBlock() instanceof BellPortalBlock ? BellPortalBlock.controller(pos, s)
                : s.getBlock() instanceof WaterWheelBlock ? WaterWheelBlock.controller(pos, s) : pos;
        return level.getBlockEntity(c) instanceof Tunable t ? t : null;
    }

    public static boolean clash(int a, int b) {
        int d = Math.floorMod(a - b, NOTES);
        return d == 1 || d == NOTES - 1;
    }

    public static Component noteName(int note) {
        return Component.translatable("mistech.tuning.note." + Math.floorMod(note, NOTES));
    }

    /** As máquinas afináveis a até r blocos (olha só as block entities dos chunks carregados por perto). */
    public static List<Tunable> near(Level level, BlockPos pos, int r) {
        List<Tunable> out = new ArrayList<>();
        AABB box = new AABB(pos).inflate(r);
        for (int cx = (pos.getX() - r) >> 4; cx <= (pos.getX() + r) >> 4; cx++) {
            for (int cz = (pos.getZ() - r) >> 4; cz <= (pos.getZ() + r) >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be instanceof Tunable t && !be.isRemoved() && box.contains(t.tunePos().getCenter())) {
                        out.add(t);
                    }
                }
            }
        }
        return out;
    }

    /** Quantas máquinas por perto brigam com a nota de t. */
    public static int clashes(Level level, Tunable t) {
        int n = 0;
        for (Tunable o : near(level, t.tunePos(), CLASH_RADIUS)) {
            if (o != t && o.note() >= 0 && t.note() >= 0 && clash(o.note(), t.note())) {
                n++;
            }
        }
        return n;
    }

    /** Desconto na Vibe do lugar: -3 por nível de desafinação de cada máquina a até 6 blocos, até -20. */
    public static int vibePenalty(Level level, BlockPos pos) {
        int p = 0;
        for (Tunable t : near(level, pos, VIBE_RADIUS)) {
            p += 3 * t.detune();
        }
        return Math.min(20, p);
    }

    /**
     * Chamado todo tick do servidor por cada máquina: sorteia a nota na primeira vez, recalcula a dissonância a cada
     * 2 s, oxida (1x por segundo, se a máquina não usa o tick aleatório) e, muito desafinada (3+), de vez em quando
     * chama um monstro no escuro.
     */
    public static void tick(ServerLevel level, Tunable t, boolean weathers) {
        if (t.note() < 0) {
            t.setNote(level.getRandom().nextInt(NOTES));
        }
        long now = level.getGameTime() + t.tunePos().hashCode();
        if (Math.floorMod(now, 40) == 0) {
            boolean d = clashes(level, t) > 0;
            if (d != t.dissonant()) {
                t.setDissonant(d);
            }
        }
        if (weathers && Math.floorMod(now, 20) == 0 && !t.waxed() && t.stage() < 3
                && level.getRandom().nextFloat() < OXIDIZE_PER_SECOND) {
            t.setStage(t.stage() + 1);
        }
        if (Math.floorMod(now, 600) == 0 && t.detune() >= 3 && level.getRandom().nextFloat() < 0.15F) {
            callMonster(level, t.tunePos());
        }
    }

    /** Um monstro num lugar válido (regras de spawn do vanilla, inclusive escuridão) a 6-12 blocos; no máximo 3 por perto. */
    static void callMonster(ServerLevel level, BlockPos at) {
        if (level.getEntitiesOfClass(Monster.class, new AABB(at).inflate(16)).size() >= 3) {
            return;
        }
        RandomSource r = level.getRandom();
        EntityType<? extends Monster> type = MONSTERS.get(r.nextInt(MONSTERS.size()));
        for (int tries = 0; tries < 10; tries++) {
            double a = r.nextDouble() * Math.PI * 2, dist = 6 + r.nextDouble() * 6;
            BlockPos col = at.offset((int) Math.round(Math.cos(a) * dist), 0, (int) Math.round(Math.sin(a) * dist));
            for (int dy = 3; dy >= -3; dy--) {
                BlockPos p = col.above(dy);
                if (SpawnPlacements.isSpawnPositionOk(type, level, p)
                        && SpawnPlacements.checkSpawnRules(type, level, EntitySpawnReason.EVENT, p, r)
                        && level.noCollision(type.getSpawnAABB(p.getX() + 0.5, p.getY(), p.getZ() + 0.5))) {
                    type.spawn(level, p, EntitySpawnReason.EVENT);
                    return;
                }
            }
        }
    }

    /** Uma nota que não briga com nenhuma das máquinas dadas (a atual, se já serve). */
    private static int consonant(int current, List<Tunable> others) {
        for (int i = 0; i < NOTES; i++) {
            int n = Math.floorMod(current + i, NOTES);
            if (others.stream().noneMatch(o -> clash(o.note(), n))) {
                return n;
            }
        }
        return current;
    }

    private static List<Tunable> neighbours(List<Tunable> all, Tunable t) {
        return all.stream().filter(o -> o != t && clashRange(o, t)).toList();
    }

    private static boolean clashRange(Tunable a, Tunable b) {
        return new AABB(a.tunePos()).inflate(CLASH_RADIUS).contains(b.tunePos().getCenter());
    }

    /** Ritual: afina todas as máquinas a até 8 blocos de uma vez (escolhe notas que não brigam, uma a uma). */
    public static void ritual(ServerLevel level, BlockPos at) {
        List<Tunable> all = near(level, at, RITUAL_RADIUS);
        List<Tunable> done = new ArrayList<>();
        boolean changed = false;
        for (Tunable t : all) {
            int n = consonant(Math.max(0, t.note()), neighbours(done, t));
            if (n != t.note()) {
                t.setNote(n);
                changed = true;
            }
            done.add(t);
        }
        if (!changed && all.stream().noneMatch(Tunable::dissonant)) {
            return;
        }
        for (Tunable t : all) {
            t.setDissonant(clashes(level, t) > 0);
            chime(level, t.tunePos(), t.note());
        }
    }

    /** Tigela Tibetana: a máquina dissonante mais perto (até 4 blocos) muda para uma nota que não briga. */
    public static void bowl(ServerLevel level, BlockPos bowl) {
        near(level, bowl, CLASH_RADIUS).stream().filter(Tunable::dissonant)
                .min(Comparator.comparingDouble(t -> t.tunePos().distSqr(bowl)))
                .ifPresent(t -> {
                    t.setNote(consonant(t.note(), neighbours(near(level, t.tunePos(), CLASH_RADIUS), t)));
                    for (Tunable o : near(level, t.tunePos(), CLASH_RADIUS * 2)) {
                        o.setDissonant(clashes(level, o) > 0);
                    }
                    chime(level, t.tunePos(), t.note());
                });
    }

    static void chime(ServerLevel level, BlockPos pos, int note) {
        level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.8F, pitch(note));
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.8F, pitch(note));
        level.sendParticles(ParticleTypes.NOTE, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 0, (note * 2 + 6) / 24.0, 0, 0, 1);
        level.sendParticles(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 12, 0.4, 0.4, 0.4, 0.3);
    }

    /** Dó maior em cima do Fá# grave do bloco de nota. */
    public static float pitch(int note) {
        int[] semis = {6, 8, 10, 11, 13, 15, 17}; // Dó Ré Mi Fá Sol Lá Si
        return (float) Math.pow(2.0, (semis[Math.floorMod(note, NOTES)] - 12) / 12.0);
    }

    /** Diapasão: mostra nota, cobre e dissonância; agachado passa para a próxima nota. */
    public static void fork(ServerLevel level, Tunable t, Player player, boolean cycle) {
        if (t.note() < 0) {
            t.setNote(level.getRandom().nextInt(NOTES));
        }
        if (cycle) {
            t.setNote((t.note() + 1) % NOTES);
            for (Tunable o : near(level, t.tunePos(), CLASH_RADIUS * 2)) {
                o.setDissonant(clashes(level, o) > 0);
            }
        }
        int n = clashes(level, t);
        level.playSound(null, t.tunePos(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 0.9F, pitch(t.note()));
        Component copper = Component.translatable("mistech.tuning.stage." + t.stage());
        Component clash = n == 0 ? Component.translatable("mistech.tuning.in_tune")
                : Component.translatable(n == 1 ? "mistech.tuning.dissonant_one" : "mistech.tuning.dissonant_many", n);
        player.sendOverlayMessage(Component.translatable("mistech.tuning.status", noteName(t.note()), copper, clash));
    }

    /**
     * Itens que mexem no cobre da máquina: favo de mel encera, machado raspa um estágio (ou tira a cera), Diapasão
     * mostra a nota. Devolve null quando o item não é nenhum desses.
     */
    public static @Nullable InteractionResult useItem(ItemStack stack, Level level, BlockPos pos, @Nullable Tunable t,
                                                      Player player, InteractionHand hand) {
        if (stack.is(Mistech.TUNING_FORK.get())) {
            if (t != null && level instanceof ServerLevel sl) {
                fork(sl, t, player, player.isSecondaryUseActive());
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Items.HONEYCOMB)) {
            if (t == null || t.waxed()) {
                return null;
            }
            if (!level.isClientSide()) {
                t.setWaxed(true);
                level.levelEvent(player, 3003, pos, 0);
                stack.consume(1, player);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(ItemTags.AXES)) {
            if (t == null || (!t.waxed() && t.stage() == 0)) {
                return null;
            }
            if (!level.isClientSide()) {
                boolean wax = t.waxed();
                if (wax) {
                    t.setWaxed(false);
                } else {
                    t.setStage(t.stage() - 1);
                }
                level.playSound(null, pos, wax ? SoundEvents.AXE_WAX_OFF : SoundEvents.AXE_SCRAPE, SoundSource.BLOCKS, 1.0F, 1.0F);
                level.levelEvent(player, wax ? 3004 : 3005, pos, 0);
                stack.hurtAndBreak(1, player, hand);
            }
            return InteractionResult.SUCCESS;
        }
        return null;
    }

    /** Cliente: uma nota torta a cada 1-2 s em média, saindo de cima da máquina dissonante. */
    public static void clientNote(Level level, double x, double y, double z) {
        if (level.getRandom().nextInt(30) == 0) {
            dissonantNote(level, x, y, z, level.getRandom());
        }
    }

    /**
     * Tremor da máquina dissonante (cliente): a cada 2 ticks sorteia um deslocamento de até 0,5 px, às vezes parado.
     * Devolve {dx, dz} em blocos.
     */
    public static float[] tremble(float time, BlockPos pos) {
        long step = (long) (time / 2F);
        RandomSource r = RandomSource.create(step * 31L + pos.asLong());
        if (r.nextInt(3) == 0) {
            return new float[] {0F, 0F};
        }
        return new float[] {(r.nextFloat() - 0.5F) / 16F, (r.nextFloat() - 0.5F) / 16F};
    }

    /** Partícula de nota vermelho-arroxeada subindo de uma máquina em dissonância (cliente). */
    public static void dissonantNote(Level level, double x, double y, double z, RandomSource r) {
        level.addParticle(ParticleTypes.NOTE, x + (r.nextDouble() - 0.5) * 0.5, y, z + (r.nextDouble() - 0.5) * 0.5,
                0.25 + r.nextDouble() * 0.15, 0, 0); // 0.25 vermelho .. 0.4 magenta
    }
}

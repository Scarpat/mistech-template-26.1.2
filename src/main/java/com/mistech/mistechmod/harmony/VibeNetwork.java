package com.mistech.mistechmod.harmony;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Leva Vibe de uma fonte até quem precisa, pelos canos. A rede é achada na hora (busca em largura pelos canos,
 * até {@link #MAX_PIPES}); as máquinas recebem primeiro, as baterias depois. Os canos por onde passou Vibe
 * acendem o fio roxo por um tempo (CopperPipeBlock.FLOWING).
 */
public final class VibeNetwork {
    public static final int MAX_PIPES = 256;
    /** Quanto tempo (ticks) o cano continua aceso depois da última passagem. */
    static final int GLOW_TICKS = 30;
    private static final Map<Level, Map<BlockPos, Long>> LAST_FLOW = new WeakHashMap<>();

    private VibeNetwork() {}

    /**
     * Manda até {@code amount} de Vibe dos blocos {@code ports} (as "saídas" da fonte) para a rede ligada a eles.
     * Devolve quanto foi entregue.
     */
    public static int push(ServerLevel level, Collection<BlockPos> ports, int amount, boolean fromBattery) {
        if (amount <= 0) {
            return 0;
        }
        Set<BlockPos> own = new HashSet<>(ports);
        Set<BlockPos> pipes = new HashSet<>();
        List<VibeHolder> machines = new ArrayList<>(), batteries = new ArrayList<>();
        Set<BlockPos> seenTargets = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        for (BlockPos port : ports) {
            for (Direction d : Direction.values()) {
                BlockPos n = port.relative(d);
                if (own.contains(n)) {
                    continue;
                }
                if (isPipe(level, n)) {
                    // o lado do cano virado para a fonte precisa aceitar Vibe entrando (normal ou só puxa)
                    if (CopperPipeBlockEntity.modeAt(level, n, d.getOpposite()).takes() && pipes.add(n)) {
                        queue.add(n);
                    }
                } else {
                    addTarget(level, n, own, seenTargets, machines, batteries);
                }
            }
        }
        while (!queue.isEmpty() && pipes.size() < MAX_PIPES) {
            BlockPos p = queue.poll();
            BlockState s = level.getBlockState(p);
            for (Direction d : Direction.values()) {
                CopperPipeBlockEntity.Mode mode = CopperPipeBlockEntity.modeAt(level, p, d);
                if (!s.getValue(CopperPipeBlock.PROPS.get(d)) || mode == CopperPipeBlockEntity.Mode.NONE) {
                    continue;
                }
                BlockPos n = p.relative(d);
                if (own.contains(n)) {
                    continue;
                }
                if (isPipe(level, n)) {
                    if (CopperPipeBlockEntity.modeAt(level, n, d.getOpposite()) != CopperPipeBlockEntity.Mode.NONE && pipes.add(n)) {
                        queue.add(n);
                    }
                } else if (mode.gives()) { // só entrega pelo lado normal ou "só põe"
                    addTarget(level, n, own, seenTargets, machines, batteries);
                }
            }
        }
        int left = amount;
        left -= share(machines, left);
        if (!fromBattery) {
            left -= share(batteries, left);
        }
        int sent = amount - left;
        if (sent > 0) {
            long now = level.getGameTime();
            Map<BlockPos, Long> flow = LAST_FLOW.computeIfAbsent(level, k -> new java.util.HashMap<>());
            for (BlockPos p : pipes) {
                flow.put(p.immutable(), now);
                BlockState s = level.getBlockState(p);
                if (!s.getValue(CopperPipeBlock.FLOWING)) {
                    level.setBlock(p, s.setValue(CopperPipeBlock.FLOWING, true), 2);
                    level.scheduleTick(p, s.getBlock(), GLOW_TICKS);
                }
            }
        }
        return sent;
    }

    /** Ainda passou Vibe por aqui há pouco? */
    static boolean stillFlowing(Level level, BlockPos pos) {
        Map<BlockPos, Long> flow = LAST_FLOW.get(level);
        Long t = flow == null ? null : flow.get(pos);
        return t != null && level.getGameTime() - t < GLOW_TICKS - 2;
    }

    static boolean isPipe(Level level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof CopperPipeBlock;
    }

    /** O dono de Vibe naquele bloco (resolve pedaços de multibloco, como o Portal de Sinos). */
    public static VibeHolder holderAt(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        BlockPos at = s.getBlock() instanceof BellPortalBlock ? BellPortalBlock.controller(pos, s) : pos;
        return level.getBlockEntity(at) instanceof VibeHolder h ? h : null;
    }

    private static void addTarget(ServerLevel level, BlockPos n, Set<BlockPos> own, Set<BlockPos> seen,
                                  List<VibeHolder> machines, List<VibeHolder> batteries) {
        BlockState s = level.getBlockState(n);
        BlockPos key = s.getBlock() instanceof BellPortalBlock ? BellPortalBlock.controller(n, s) : n;
        if (own.contains(key) || !seen.add(key.immutable())) {
            return;
        }
        VibeHolder h = holderAt(level, n);
        if (h != null && h.receiveVibe(1, true) > 0) {
            (h.isBattery() ? batteries : machines).add(h);
        }
    }

    /** Divide igual entre os alvos; o que um não aceita passa para os outros. */
    private static int share(List<VibeHolder> targets, int amount) {
        int given = 0;
        List<VibeHolder> open = new ArrayList<>(targets);
        while (amount - given > 0 && !open.isEmpty()) {
            int each = Math.max(1, (amount - given) / open.size());
            List<VibeHolder> next = new ArrayList<>();
            for (VibeHolder h : open) {
                int want = Math.min(each, amount - given);
                if (want <= 0) {
                    break;
                }
                int took = h.receiveVibe(want, false);
                given += took;
                if (took == want) {
                    next.add(h);
                }
            }
            if (next.size() == open.size() && each == 0) {
                break;
            }
            open = next;
        }
        return given;
    }
}

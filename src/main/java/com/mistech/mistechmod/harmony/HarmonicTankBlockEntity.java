package com.mistech.mistechmod.harmony;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.mistech.mistechmod.Mistech;
import com.mojang.logging.LogUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Vibe de um bloco do Tanque Harmônico. Cada bloco guarda a sua parte (por isso quebrar um bloco leva só a parte
 * dele no item); a cada meio segundo o "líder" do tanque (o bloco de menor posição) soma tudo, manda para a rede
 * e redistribui enchendo de baixo para cima, camada por camada. Assim o líquido fica contínuo no tanque inteiro.
 */
public class HarmonicTankBlockEntity extends BlockEntity implements VibeHolder {
    public static final int CAPACITY = 8000, OUTPUT = 200;
    /** ponytail: limite da busca ao formar; um grupo encostado maior que isso forma só a parte achada. */
    static final int MAX_COMPONENT = 2048;
    private int vibe;
    private BlockPos origin;
    private int[] dims = {1, 1, 1};
    /** Só na memória: depois de carregar o mundo o tanque se forma de novo. */
    private boolean formed;

    public HarmonicTankBlockEntity(BlockPos pos, BlockState state) {
        super(Mistech.HARMONIC_TANK_BE.get(), pos, state);
        origin = pos;
    }

    /** Forma os tanques do grupo encostado em {@code start}: caixas de até 3x3 de base e 32 de altura (como no Create). */
    public static void reform(ServerLevel level, BlockPos start) {
        Set<BlockPos> comp = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>(List.of(start));
        while (!queue.isEmpty() && comp.size() < MAX_COMPONENT) {
            BlockPos p = queue.poll();
            if (!(level.getBlockEntity(p) instanceof HarmonicTankBlockEntity) || !comp.add(p)) {
                continue;
            }
            for (Direction d : Direction.values()) {
                if (!comp.contains(p.relative(d))) {
                    queue.add(p.relative(d));
                }
            }
        }
        List<BlockPos> order = new ArrayList<>(comp);
        order.sort(Comparator.<BlockPos>comparingInt(p -> p.getY()).thenComparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ));
        Set<BlockPos> used = new HashSet<>();
        for (BlockPos o : order) {
            if (used.contains(o)) {
                continue;
            }
            int bw = 1, bd = 1; // maior base livre a partir deste canto (empate: a mais quadrada)
            for (int w = 1; w <= 3; w++) {
                for (int d = 1; d <= 3; d++) {
                    boolean better = w * d > bw * bd || w * d == bw * bd && Math.abs(w - d) < Math.abs(bw - bd);
                    if (better && free(comp, used, o, w, d)) {
                        bw = w;
                        bd = d;
                    }
                }
            }
            int h = 1;
            while (h < 32 && free(comp, used, o.above(h), bw, bd)) {
                h++;
            }
            for (int x = 0; x < bw; x++) {
                for (int y = 0; y < h; y++) {
                    for (int z = 0; z < bd; z++) {
                        BlockPos p = o.offset(x, y, z);
                        used.add(p);
                        if (level.getBlockEntity(p) instanceof HarmonicTankBlockEntity be) {
                            be.join(o, bw, h, bd);
                        }
                    }
                }
            }
        }
    }

    private static boolean free(Set<BlockPos> comp, Set<BlockPos> used, BlockPos o, int w, int d) {
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < d; z++) {
                BlockPos p = o.offset(x, 0, z);
                if (!comp.contains(p) || used.contains(p)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Entra no tanque com canto {@code o} e tamanho w x h x d: liga só os lados que dão para dentro dele. */
    private void join(BlockPos o, int w, int h, int d) {
        formed = true;
        origin = o.immutable();
        dims = new int[] {w, h, d};
        BlockState s = getBlockState();
        for (var e : HarmonicTankBlock.LINKS.entrySet()) {
            s = s.setValue(e.getValue(), inside(worldPosition.relative(e.getKey())));
        }
        if (level != null && s != getBlockState()) {
            level.setBlock(worldPosition, s, 2);
        }
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    private boolean inside(BlockPos p) {
        return p.getX() >= origin.getX() && p.getX() < origin.getX() + dims[0] && p.getY() >= origin.getY() && p.getY() < origin.getY() + dims[1]
                && p.getZ() >= origin.getZ() && p.getZ() < origin.getZ() + dims[2];
    }

    /** Os blocos deste tanque. */
    public List<HarmonicTankBlockEntity> members() {
        List<HarmonicTankBlockEntity> out = new ArrayList<>();
        if (level == null) {
            return out;
        }
        for (BlockPos p : BlockPos.betweenClosed(origin, origin.offset(dims[0] - 1, dims[1] - 1, dims[2] - 1))) {
            if (level.getBlockEntity(p) instanceof HarmonicTankBlockEntity be) {
                out.add(be);
            }
        }
        return out;
    }

    public boolean isLeader() {
        return origin.equals(worldPosition);
    }

    /** Largura (x), altura e fundo (z) do tanque, em blocos. */
    public int[] dims() {
        return dims;
    }

    void serverTick(ServerLevel level) {
        if (!formed) { // mundo carregado ou tanque antigo: forma uma vez
            reform(level, worldPosition);
        }
        if (level.getGameTime() % 10 != 0 || !isLeader()) {
            return;
        }
        List<HarmonicTankBlockEntity> group = members();
        int total = 0;
        for (HarmonicTankBlockEntity be : group) {
            total += be.vibe;
        }
        if (total > 0) {
            List<BlockPos> ports = group.stream().map(BlockEntity::getBlockPos).toList();
            total -= VibeNetwork.push(level, ports, Math.min(total, OUTPUT * group.size()), true);
        }
        // enche de baixo para cima; na mesma camada divide igual
        group.sort(Comparator.comparingInt(be -> be.worldPosition.getY()));
        int i = 0;
        while (i < group.size()) {
            int y = group.get(i).worldPosition.getY(), j = i;
            while (j < group.size() && group.get(j).worldPosition.getY() == y) {
                j++;
            }
            int n = j - i, layer = Math.min(total, n * CAPACITY);
            total -= layer;
            for (int k = i; k < j; k++) {
                group.get(k).setVibe(layer / n + (k - i < layer % n ? 1 : 0));
            }
            i = j;
        }
    }

    private void setVibe(int v) {
        BlockState st = getBlockState();
        if (level != null && !level.isClientSide() && st.getValue(HarmonicTankBlock.LIT) != v > 0) { // só brilha com Vibe dentro
            level.setBlock(worldPosition, st.setValue(HarmonicTankBlock.LIT, v > 0), 2);
        }
        if (v != vibe) {
            vibe = v;
            setChanged();
            if (level != null && !level.isClientSide()) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            }
        }
    }

    /** Quanto deste bloco está cheio (0..1), para o desenho do líquido. */
    public float fill() {
        return vibe / (float) CAPACITY;
    }

    @Override
    public int getVibe() {
        return vibe;
    }

    @Override
    public int getCapacity() {
        return CAPACITY;
    }

    @Override
    public int receiveVibe(int amount, boolean simulate) {
        int took = Math.max(0, Math.min(amount, CAPACITY - vibe));
        if (!simulate && took > 0) {
            setVibe(vibe + took);
        }
        return took;
    }

    @Override
    public boolean isBattery() {
        return true;
    }

    /** O item guarda a Vibe deste bloco; colocado de volta, ela volta para o tanque. */
    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        vibe = Math.min(CAPACITY, components.getOrDefault(Mistech.TANK_VIBE.get(), 0));
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (vibe > 0) {
            components.set(Mistech.TANK_VIBE.get(), vibe);
        }
    }

    /** Chamado pela Lamparina antiga ao virar tanque. */
    public void setInitialVibe(int v) {
        setVibe(Math.min(CAPACITY, v));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        vibe = input.getIntOr("Vibe", 0);
        origin = worldPosition.offset(input.getIntOr("OX", 0), input.getIntOr("OY", 0), input.getIntOr("OZ", 0));
        dims = new int[] {Math.max(1, input.getIntOr("W", 1)), Math.max(1, input.getIntOr("H", 1)), Math.max(1, input.getIntOr("D", 1))};
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("Vibe", vibe);
        output.putInt("OX", origin.getX() - worldPosition.getX());
        output.putInt("OY", origin.getY() - worldPosition.getY());
        output.putInt("OZ", origin.getZ() - worldPosition.getZ());
        output.putInt("W", dims[0]);
        output.putInt("H", dims[1]);
        output.putInt("D", dims[2]);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        try (ProblemReporter.ScopedCollector reporter = new ProblemReporter.ScopedCollector(problemPath(), LogUtils.getLogger())) {
            TagValueOutput o = TagValueOutput.createWithContext(reporter, registries);
            saveAdditional(o);
            return o.buildResult();
        }
    }
}

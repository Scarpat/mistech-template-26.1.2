package com.mistech.mistechmod.harmony;

import java.util.ArrayList;
import java.util.List;

import com.mistech.mistechmod.Mistech;
import com.mojang.logging.LogUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * O centro da Roda d'Água Cantante. A cada segundo, a primeira roda do eixo (a "líder") soma a água de todas as
 * rodas do eixo, guarda a Vibe e solta pelos Mancais de Cobre das pontas. Todas giram na mesma velocidade (a média).
 */
public class WaterWheelBlockEntity extends BlockEntity implements VibeHolder, Tunable {
    public static final int CAPACITY = 1500, MAX_RATE = 30, MAX_WHEELS = 8;
    private int vibe, rate, shaftRate, speed, note = -1, stage;
    private boolean waxed, dissonant;

    public WaterWheelBlockEntity(BlockPos pos, BlockState state) {
        super(Mistech.WATER_WHEEL_BE.get(), pos, state);
    }

    /** As rodas (em ordem) e os mancais nas pontas de um eixo. */
    record Shaft(List<WaterWheelBlockEntity> wheels, List<BlockPos> outputs) {}

    static boolean isWheel(Level level, BlockPos pos, Direction.Axis axis) {
        BlockState s = level.getBlockState(pos);
        return s.getBlock() instanceof WaterWheelBlock && s.getValue(WaterWheelBlock.PART) == WaterWheelBlock.CENTER
                && s.getValue(WaterWheelBlock.AXIS) == axis;
    }

    static boolean isBearing(Level level, BlockPos pos, Direction.Axis axis) {
        BlockState s = level.getBlockState(pos);
        return s.getBlock() instanceof WheelBearingBlock && s.getValue(WheelBearingBlock.AXIS) == axis;
    }

    static boolean onShaft(Level level, BlockPos pos, Direction.Axis axis) {
        return isWheel(level, pos, axis) || isBearing(level, pos, axis);
    }

    static Shaft shaft(Level level, BlockPos center, Direction.Axis axis) {
        Direction back = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.NEGATIVE), fwd = back.getOpposite();
        BlockPos first = center;
        for (int i = 0; i < 64 && onShaft(level, first.relative(back), axis); i++) {
            first = first.relative(back);
        }
        List<WaterWheelBlockEntity> wheels = new ArrayList<>();
        BlockPos last = first;
        for (int i = 0; i < 128 && onShaft(level, first.relative(fwd, i), axis); i++) {
            last = first.relative(fwd, i);
            if (wheels.size() < MAX_WHEELS && level.getBlockEntity(last) instanceof WaterWheelBlockEntity w) {
                wheels.add(w);
            }
        }
        List<BlockPos> outputs = new ArrayList<>();
        if (isBearing(level, first, axis)) {
            outputs.add(first);
        }
        if (!last.equals(first) && isBearing(level, last, axis)) {
            outputs.add(last);
        }
        return new Shaft(wheels, outputs);
    }

    Direction.Axis axis() {
        return getBlockState().getValue(WaterWheelBlock.AXIS);
    }

    void serverTick(ServerLevel level) {
        Tuning.tick(level, this, true); // o cobre do cubo oxida pelo tick dele
        if (level.getGameTime() % 20 != 0) {
            return;
        }
        Shaft shaft = shaft(level, worldPosition, axis());
        if (shaft.wheels().isEmpty() || shaft.wheels().get(0) != this) {
            return; // quem cuida do eixo é a primeira roda
        }
        int total = 0;
        for (WaterWheelBlockEntity w : shaft.wheels()) {
            w.rate = w.waterRate(level);
            total += w.rate;
        }
        int avg = total / shaft.wheels().size();
        boolean out = !shaft.outputs().isEmpty();
        for (WaterWheelBlockEntity w : shaft.wheels()) {
            w.shaftRate = total;
            if (w.speed != avg) {
                w.speed = avg;
                w.sync();
            }
        }
        vibe = Math.min(CAPACITY, vibe + total);
        if (out && vibe > 0) {
            vibe -= VibeNetwork.push(level, shaft.outputs(), vibe, false);
        }
        setChanged();
    }

    /**
     * Quanto esta roda rende por segundo: água correndo em volta das pás conta inteira, água parada bem pouco
     * (é a correnteza que gira a roda). Olha a linha de baixo, embaixo dela e dos lados. Chuva: x1,5.
     */
    int waterRate(ServerLevel level) {
        Direction side = WaterWheelBlock.side(axis());
        BlockPos low = worldPosition.below();
        List<BlockPos> cells = new ArrayList<>();
        for (int i = -1; i <= 1; i++) {
            cells.add(low.relative(side, i));
            cells.add(low.below().relative(side, i));
        }
        cells.add(low.relative(side, 2));
        cells.add(low.relative(side, -2));
        cells.add(worldPosition.relative(side, 2));
        cells.add(worldPosition.relative(side, -2));
        int flowing = 0, still = 0;
        for (BlockPos p : cells) {
            FluidState f = level.getFluidState(p);
            if (f.is(FluidTags.WATER)) {
                if (f.isSource()) {
                    still++;
                } else {
                    flowing++;
                }
            }
        }
        float water = Math.min(1F, flowing / 4F + still / 24F);
        float rain = level.isRainingAt(worldPosition.above(2)) ? 1.5F : 1F;
        return Math.round(MAX_RATE * water * rain * (1F - 0.15F * detune()));
    }

    /** Clique na roda: quanto ela rende, quanto o eixo rende, a Vibe guardada e se tem mancal para sair. */
    Component status(ServerLevel level) {
        Shaft shaft = shaft(level, worldPosition, axis());
        WaterWheelBlockEntity lead = shaft.wheels().isEmpty() ? this : shaft.wheels().get(0);
        Component msg = Component.translatable("mistech.water_wheel.status", rate, shaft.wheels().size(), shaftRate, lead.vibe, CAPACITY);
        return shaft.outputs().isEmpty() ? msg.copy().append(Component.translatable("mistech.water_wheel.no_bearing")) : msg;
    }

    /** Vibe por segundo de cada roda do eixo (a média): o renderer gira por ela. */
    public int speed() {
        return speed;
    }

    @Override
    public BlockPos tunePos() {
        return worldPosition;
    }

    @Override
    public int note() {
        return note;
    }

    @Override
    public void setNote(int note) {
        this.note = note;
        setChanged();
    }

    @Override
    public int stage() {
        return stage;
    }

    @Override
    public void setStage(int stage) {
        this.stage = stage;
        sync();
    }

    @Override
    public boolean waxed() {
        return waxed;
    }

    @Override
    public void setWaxed(boolean waxed) {
        this.waxed = waxed;
        sync();
    }

    @Override
    public boolean dissonant() {
        return dissonant;
    }

    @Override
    public void setDissonant(boolean dissonant) {
        this.dissonant = dissonant;
        sync();
    }

    /** Velocidade, estágio e dissonância mudam o desenho: manda para o cliente. */
    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    public int getVibe() {
        return vibe;
    }

    @Override
    public int getCapacity() {
        return CAPACITY;
    }

    /** Gerador não recebe Vibe dos canos. */
    @Override
    public int receiveVibe(int amount, boolean simulate) {
        return 0;
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        vibe = in.getIntOr("Vibe", 0);
        speed = in.getIntOr("Speed", 0);
        note = in.getIntOr("Note", -1);
        stage = in.getIntOr("Stage", 0);
        waxed = in.getBooleanOr("Waxed", false);
        dissonant = in.getBooleanOr("Dissonant", false);
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putInt("Vibe", vibe);
        out.putInt("Speed", speed);
        out.putInt("Note", note);
        out.putInt("Stage", stage);
        out.putBoolean("Waxed", waxed);
        out.putBoolean("Dissonant", dissonant);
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

package com.mistech.mistechmod.harmony;

import java.util.ArrayList;
import java.util.List;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.vibe.Vibe;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Guarda a Vibe captada pelo Portal de Sinos e manda para os canos a cada segundo. */
public class BellPortalBlockEntity extends BlockEntity implements VibeHolder, Tunable {
    public static final int CAPACITY = 2000;
    /** Vibe por segundo com Vibe 100 no lugar, tempo bom e ao ar livre. */
    public static final int BASE_RATE = 60;
    private int vibe, lastRate, note = -1, stage;
    private boolean waxed, dissonant;

    public BellPortalBlockEntity(BlockPos pos, BlockState state) {
        super(Mistech.BELL_PORTAL_BE.get(), pos, state);
    }

    void serverTick(ServerLevel level) {
        Tuning.tick(level, this, true); // o portal oxida pelo tick dele (o bloco não usa o tick aleatório)
        if (Math.floorMod(level.getGameTime() + worldPosition.hashCode(), 20) != 0) {
            return;
        }
        Direction f = getBlockState().getValue(BellPortalBlock.FACING);
        BlockPos top = BellPortalBlock.cell(worldPosition, f, 4).above();
        float wind = level.isThundering() ? 3F : level.isRaining() ? 2F : 1F;
        float open = level.canSeeSky(top) ? 1F : 0.25F;
        lastRate = Math.round(Vibe.at(level, worldPosition) / 100F * wind * open * BASE_RATE * (1F - 0.15F * detune()));
        vibe = Math.min(CAPACITY, vibe + lastRate);
        if (vibe > 0) {
            List<BlockPos> ports = new ArrayList<>();
            for (int p = 0; p < BellPortalBlock.PARTS; p++) {
                ports.add(BellPortalBlock.cell(worldPosition, f, p));
            }
            vibe -= VibeNetwork.push(level, ports, vibe, false);
        }
        setChanged();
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

    /** Estágio e dissonância mudam o desenho (BellPortalRenderer): manda para o cliente. */
    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        try (net.minecraft.util.ProblemReporter.ScopedCollector reporter = new net.minecraft.util.ProblemReporter.ScopedCollector(
                problemPath(), com.mojang.logging.LogUtils.getLogger())) {
            net.minecraft.world.level.storage.TagValueOutput o = net.minecraft.world.level.storage.TagValueOutput.createWithContext(reporter, registries);
            saveAdditional(o);
            return o.buildResult();
        }
    }

    public int lastRate() {
        return lastRate;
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
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        vibe = input.getIntOr("Vibe", 0);
        note = input.getIntOr("Note", -1);
        stage = input.getIntOr("Stage", 0);
        waxed = input.getBooleanOr("Waxed", false);
        dissonant = input.getBooleanOr("Dissonant", false);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("Vibe", vibe);
        output.putInt("Note", note);
        output.putInt("Stage", stage);
        output.putBoolean("Waxed", waxed);
        output.putBoolean("Dissonant", dissonant);
    }
}

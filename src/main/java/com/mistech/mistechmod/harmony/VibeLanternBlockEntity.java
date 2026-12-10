package com.mistech.mistechmod.harmony;

import java.util.List;

import com.mistech.mistechmod.Mistech;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Vibe guardada na Lamparina. Cada meio segundo passa até {@link #OUTPUT} para as máquinas ligadas. */
public class VibeLanternBlockEntity extends BlockEntity implements VibeHolder, Tunable {
    public static final int CAPACITY = 20000, OUTPUT = 200;
    private int vibe, note = -1;

    public VibeLanternBlockEntity(BlockPos pos, BlockState state) {
        super(Mistech.VIBE_LANTERN_BE.get(), pos, state);
    }

    void serverTick(ServerLevel level) {
        Tuning.tick(level, this, false);
        // desafinada vaza: 0,5% da Vibe guardada por nível de desafinação a cada 10 s
        if (vibe > 0 && detune() > 0 && Math.floorMod(level.getGameTime() + worldPosition.hashCode(), 200) == 0) {
            vibe -= Math.max(1, Math.round(vibe * 0.005F * detune()));
            changed();
        }
        if (vibe > 0 && Math.floorMod(level.getGameTime() + worldPosition.hashCode(), 10) == 0) {
            int sent = VibeNetwork.push(level, List.of(worldPosition), Math.min(OUTPUT, vibe), true);
            if (sent > 0) {
                vibe -= sent;
                changed();
            }
        }
    }

    private void changed() {
        setChanged();
        int charge = vibe <= 0 ? 0 : Math.min(4, 1 + vibe * 4 / (CAPACITY + 1));
        BlockState s = getBlockState();
        if (level != null && s.getValue(VibeLanternBlock.CHARGE) != charge) {
            level.setBlock(worldPosition, s.setValue(VibeLanternBlock.CHARGE, charge), 3);
        }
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
        return getBlockState().getValue(VibeLanternBlock.STAGE);
    }

    @Override
    public void setStage(int stage) {
        setProp(getBlockState().setValue(VibeLanternBlock.STAGE, stage));
    }

    @Override
    public boolean waxed() {
        return getBlockState().getValue(VibeLanternBlock.WAXED);
    }

    @Override
    public void setWaxed(boolean waxed) {
        setProp(getBlockState().setValue(VibeLanternBlock.WAXED, waxed));
    }

    @Override
    public boolean dissonant() {
        return getBlockState().getValue(VibeLanternBlock.DISSONANT);
    }

    @Override
    public void setDissonant(boolean dissonant) {
        setProp(getBlockState().setValue(VibeLanternBlock.DISSONANT, dissonant));
    }

    private void setProp(BlockState s) {
        if (level != null && s != getBlockState()) {
            level.setBlock(worldPosition, s, 3);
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

    @Override
    public int receiveVibe(int amount, boolean simulate) {
        int took = Math.max(0, Math.min(amount, CAPACITY - vibe));
        if (!simulate && took > 0) {
            vibe += took;
            changed();
        }
        return took;
    }

    @Override
    public boolean isBattery() {
        return true;
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        vibe = input.getIntOr("Vibe", 0);
        note = input.getIntOr("Note", -1);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("Vibe", vibe);
        output.putInt("Note", note);
    }
}

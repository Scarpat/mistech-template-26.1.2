package com.mistech.mistechmod.harmony;

import java.util.Locale;

import com.mistech.mistechmod.Mistech;
import com.mojang.logging.LogUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Guarda, por lado, como o cano trata o vizinho (ajustado com a Chave de Ametista). */
public class CopperPipeBlockEntity extends BlockEntity {
    public enum Mode {
        /** Puxa e põe. */
        NORMAL,
        /** Só puxa: a Vibe entra do vizinho para o cano, nunca sai para ele. */
        PULL,
        /** Só põe: a Vibe sai do cano para o vizinho, nunca entra dele. */
        PUSH,
        /** Desconectado: sem braço, nada passa. */
        NONE;

        public Mode next() {
            return values()[(ordinal() + 1) % values().length];
        }

        public boolean takes() {
            return this == NORMAL || this == PULL;
        }

        public boolean gives() {
            return this == NORMAL || this == PUSH;
        }

        public String key() {
            return "mistech.wrench.mode." + name().toLowerCase(Locale.ROOT);
        }
    }

    private final Mode[] modes = new Mode[6];

    public CopperPipeBlockEntity(BlockPos pos, BlockState state) {
        super(Mistech.COPPER_PIPE_BE.get(), pos, state);
        java.util.Arrays.fill(modes, Mode.NORMAL);
    }

    public Mode mode(Direction d) {
        return modes[d.ordinal()];
    }

    void setMode(Direction d, Mode m) {
        modes[d.ordinal()] = m;
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    /** Modo do lado {@code d} do cano em {@code pos}; NORMAL se não é cano (ou ainda não tem dados). */
    public static Mode modeAt(BlockGetter level, BlockPos pos, Direction d) {
        return level.getBlockEntity(pos) instanceof CopperPipeBlockEntity be ? be.mode(d) : Mode.NORMAL;
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        for (Direction d : Direction.values()) {
            int i = in.getIntOr("Mode" + d.getSerializedName(), 0);
            modes[d.ordinal()] = Mode.values()[Math.floorMod(i, Mode.values().length)];
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        for (Direction d : Direction.values()) {
            if (modes[d.ordinal()] != Mode.NORMAL) {
                out.putInt("Mode" + d.getSerializedName(), modes[d.ordinal()].ordinal());
            }
        }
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

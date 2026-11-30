package com.mistech.mistechmod.tuning;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.herb.WorkStation;
import com.mojang.logging.LogUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Tambor: no modo "mãos à obra" cada clique é uma batida (esquerdo = grave, direito = agudo). */
public class DrumBlockEntity extends BlockEntity implements WorkStation {
    private long lastStroke;
    private int lastSide;

    public DrumBlockEntity(BlockPos pos, BlockState state) {
        super(Mistech.DRUM_BE.get(), pos, state);
    }

    public int getLastSide() {
        return lastSide;
    }

    @Override
    public boolean canWork() {
        return true;
    }

    @Override
    public boolean clickMode() {
        return true;
    }

    @Override
    public void work(ServerLevel level, Player player) {
        work(level, player, 0);
    }

    @Override
    public void work(ServerLevel level, Player player, int side) {
        lastStroke = level.getGameTime();
        lastSide = side;
        level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.RECORDS, 1.0F, side == 0 ? 0.8F : 1.35F);
        level.sendParticles(ParticleTypes.NOTE, worldPosition.getX() + 0.5, worldPosition.getY() + 1.0, worldPosition.getZ() + 0.5,
                0, (side == 0 ? 0.3 : 0.7) + level.getRandom().nextDouble() * 0.2, 0, 0, 1);
        com.mistech.mistechmod.gnome.GnomeEntity.hearMusic(level, worldPosition);
        com.mistech.mistechmod.ritual.RitualCircle.instrument(level, worldPosition, com.mistech.mistechmod.ritual.RitualCircle.Instrument.DRUM, player);
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    public long getLastStroke() {
        return lastStroke;
    }

    @Override
    public float workSurfaceY() {
        return 10F / 16F;
    }

    /** De lado e não tão alto: dá para ver as baquetas subindo e descendo. */
    @Override
    public float cameraHeight() {
        return 0.55F;
    }

    @Override
    public float cameraBack() {
        return 0.95F;
    }

    @Override
    public float toolReach() {
        return 0F;
    }

    @Override
    public String hintKey() {
        return "mistech.drum.hint";
    }

    @Override
    public String doneKey() {
        return "mistech.drum.hint";
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        lastStroke = input.getLongOr("LastStroke", 0L);
        lastSide = input.getIntOr("LastSide", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putLong("LastStroke", lastStroke);
        output.putInt("LastSide", lastSide);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        try (ProblemReporter.ScopedCollector reporter = new ProblemReporter.ScopedCollector(problemPath(), LogUtils.getLogger())) {
            TagValueOutput output = TagValueOutput.createWithContext(reporter, registries);
            saveAdditional(output);
            return output.buildResult();
        }
    }
}

package com.mistech.mistechmod.tuning;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.herb.WorkStation;
import com.mistech.mistechmod.ritual.RitualCircle;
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

/** Tigela Tibetana: no modo "mãos à obra", cada volta do bastão pela borda é uma nota longa que ressoa. */
public class SingingBowlBlockEntity extends BlockEntity implements WorkStation {
    private long lastStroke;

    public SingingBowlBlockEntity(BlockPos pos, BlockState state) {
        super(Mistech.SINGING_BOWL_BE.get(), pos, state);
    }

    @Override
    public boolean canWork() {
        return true;
    }

    @Override
    public void work(ServerLevel level, Player player) {
        lastStroke = level.getGameTime();
        float pitch = 0.7F + level.getRandom().nextFloat() * 0.1F;
        level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.RECORDS, 0.7F, pitch);
        level.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.RECORDS, 1.0F, pitch * 0.8F);
        for (int i = 0; i < 12; i++) { // um anel de ondas saindo da borda
            double a = i * Math.PI / 6;
            level.sendParticles(ParticleTypes.ENCHANT, worldPosition.getX() + 0.5 + Math.cos(a) * 0.35, worldPosition.getY() + 0.35,
                    worldPosition.getZ() + 0.5 + Math.sin(a) * 0.35, 1, 0, 0.05, 0, 0.02);
        }
        com.mistech.mistechmod.gnome.GnomeEntity.hearMusic(level, worldPosition);
        RitualCircle.instrument(level, worldPosition, RitualCircle.Instrument.BOWL, player);
        com.mistech.mistechmod.harmony.SingingCopperBlock.hearBowl(level, worldPosition, player); // cobre encostado desperta
        com.mistech.mistechmod.harmony.Tuning.bowl(level, worldPosition); // afina a máquina dissonante mais perto
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    public long getLastStroke() {
        return lastStroke;
    }

    @Override
    public float workSurfaceY() {
        return 0.3F;
    }

    @Override
    public float toolReach() {
        return 3.4F / 16F; // o bastão corre por dentro da borda
    }

    @Override
    public float cameraHeight() {
        return 0.75F;
    }

    @Override
    public String hintKey() {
        return "mistech.bowl.hint";
    }

    @Override
    public String doneKey() {
        return "mistech.bowl.hint";
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        lastStroke = input.getLongOr("LastStroke", 0L);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putLong("LastStroke", lastStroke);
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

package com.mistech.mistechmod.ritual;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.herb.WorkStation;
import com.mojang.logging.LogUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Tora sendo entalhada. Modo "mãos à obra" de pontos (client.GrindClient): a câmera fica de frente para a face,
 * a faca segue o mouse, e clicar em cima do ponto marcado entalha até ele. Antes do primeiro golpe, a rodinha
 * do mouse troca o animal. No último ponto a tora vira o Totem desse animal.
 */
public class CarvingBlockEntity extends BlockEntity implements WorkStation {
    private TotemDesign design = TotemDesign.OWL;
    private int progress;
    private long lastStroke;

    public CarvingBlockEntity(BlockPos pos, BlockState state) {
        super(Mistech.CARVING_BE.get(), pos, state);
    }

    public TotemDesign getDesign() {
        return design;
    }

    public int getProgress() {
        return progress;
    }

    public Direction facing() {
        return getBlockState().getValue(HorizontalDirectionalBlock.FACING);
    }

    // ----- WorkStation (entalhe)

    @Override
    public boolean canWork() {
        return progress < design.points().length;
    }

    @Override
    public boolean canHold(ItemStack mainHand) {
        return mainHand.is(Mistech.KNIFE);
    }

    @Override
    public int selectorSize() {
        return TotemDesign.values().length;
    }

    @Override
    public boolean pointMode() {
        return true;
    }

    @Override
    public Direction viewSide() {
        return facing();
    }

    @Override
    public float[] target() {
        if (!canWork()) {
            return null;
        }
        int[] p = design.points()[progress];
        return new float[]{(p[0] + 0.5F) / 8F - 1F, (p[1] + 0.5F) / 8F - 1F};
    }

    @Override
    public void work(ServerLevel level, Player player) {
        work(level, player, 0);
    }

    @Override
    public void work(ServerLevel level, Player player, int side) {
        if (side >= 10) { // seletor à esquerda: escolhe o animal, só antes de começar
            if (progress == 0) {
                design = TotemDesign.values()[Math.min(side - 10, TotemDesign.values().length - 1)];
                level.playSound(null, worldPosition, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.6F, 1.3F);
                markUpdated();
            }
            return;
        }
        if (side >= 2) { // rodinha: troca o animal, só antes de começar
            if (progress == 0) {
                design = design.next(side == 2 ? 1 : -1);
                level.playSound(null, worldPosition, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.6F, 1.3F);
                markUpdated();
            }
            return;
        }
        progress++;
        lastStroke = level.getGameTime();
        level.playSound(null, worldPosition, SoundEvents.AXE_STRIP, SoundSource.BLOCKS, 0.7F, 1.1F + level.getRandom().nextFloat() * 0.3F);
        Direction f = facing();
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STRIPPED_OAK_LOG.defaultBlockState()),
                worldPosition.getX() + 0.5 + f.getStepX() * 0.55, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5 + f.getStepZ() * 0.55,
                6, 0.2, 0.2, 0.2, 0.05);
        if (progress >= design.points().length) {
            level.setBlock(worldPosition, Mistech.TOTEM.get().defaultBlockState()
                    .setValue(HorizontalDirectionalBlock.FACING, f).setValue(TotemBlock.ANIMAL, design), 3);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, worldPosition.getX() + 0.5, worldPosition.getY() + 1.0, worldPosition.getZ() + 0.5,
                    10, 0.4, 0.4, 0.4, 0);
            level.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 1.0F);
            player.getMainHandItem().hurtAndBreak(1, player, InteractionHand.MAIN_HAND);
            player.sendOverlayMessage(Component.translatable("mistech.carve.done", Component.translatable(design.key())));
            return;
        }
        markUpdated();
    }

    @Override
    public long getLastStroke() {
        return lastStroke;
    }

    @Override
    public float workSurfaceY() {
        return 0.5F;
    }

    @Override
    public float toolReach() {
        return 0.5F;
    }

    @Override
    public float cameraHeight() {
        return 0.05F;
    }

    @Override
    public float cameraBack() {
        return 1.25F;
    }

    @Override
    public String hintKey() {
        return "mistech.carve.hint";
    }

    @Override
    public Component hint() {
        if (progress == 0) {
            return Component.translatable("mistech.carve.hint.choose", Component.translatable(design.key()));
        }
        return Component.translatable("mistech.carve.hint", progress, design.points().length);
    }

    @Override
    public String doneKey() {
        return "mistech.carve.hint";
    }

    // ----- salvar e sincronizar

    private void markUpdated() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        String name = input.getStringOr("Design", "owl");
        for (TotemDesign d : TotemDesign.values()) {
            if (d.getSerializedName().equals(name)) {
                design = d;
            }
        }
        progress = input.getIntOr("Progress", 0);
        lastStroke = input.getLongOr("LastStroke", 0L);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("Design", design.getSerializedName());
        output.putInt("Progress", progress);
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

package com.mistech.mistechmod.tea;

import java.util.Arrays;
import java.util.List;

import com.mistech.mistechmod.Mistech;
import com.mojang.logging.LogUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Ervas do chá numa xícara colocada no chão (vêm do componente mistech:blend do item e voltam para ele). */
public class CupBlockEntity extends BlockEntity {
    private List<Integer> blend = List.of();

    public CupBlockEntity(BlockPos pos, BlockState state) {
        super(Mistech.CUP_BE.get(), pos, state);
    }

    public List<Integer> getBlend() {
        return blend;
    }

    /** Alguém (um gnomo) bebeu o chá: a xícara fica vazia. */
    public void clearBlend() {
        blend = List.of();
        setChanged();
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        blend = components.getOrDefault(Mistech.BLEND.get(), List.of());
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!blend.isEmpty()) {
            components.set(Mistech.BLEND.get(), blend);
        }
    }

    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        output.discard("Blend");
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        blend = input.getIntArray("Blend").map(a -> Arrays.stream(a).boxed().toList()).orElse(List.of());
        if (level != null && level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 8); // redesenha com a cor do chá
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putIntArray("Blend", blend.stream().mapToInt(Integer::intValue).toArray());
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

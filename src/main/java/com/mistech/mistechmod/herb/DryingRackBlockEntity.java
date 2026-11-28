package com.mistech.mistechmod.herb;

import org.slf4j.Logger;

import com.mistech.mistechmod.Mistech;
import com.mojang.logging.LogUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Varal de Secagem: até 4 ervas penduradas. Cada uma seca sozinha com o tempo e vira a versão seca,
 * que continua pendurada até alguém tirar.
 * Velocidade: 1 ponto por tick na sombra, +1 com sol (dia e céu aberto), +1 com vento (Y 90 ou mais).
 * Na chuva não seca.
 */
public class DryingRackBlockEntity extends BlockEntity {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final int SLOTS = 4;
    /** 2400 pontos = 2 min na sombra, 1 min ao sol, 40 s ao sol e com vento. */
    public static final int DRY_POINTS = 2400;

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    private final int[] progress = new int[SLOTS];

    public DryingRackBlockEntity(BlockPos pos, BlockState state) {
        super(Mistech.DRYING_RACK_BE.get(), pos, state);
    }

    public NonNullList<ItemStack> getItems() {
        return items;
    }

    /** Quanto seca por tick neste lugar agora. */
    static int dryingSpeed(ServerLevel level, BlockPos pos) {
        BlockPos above = pos.above();
        if (level.isRainingAt(above)) {
            return 0;
        }
        int speed = 1;
        if (level.isBrightOutside() && level.canSeeSky(above)) {
            speed++;
        }
        if (pos.getY() >= 90) {
            speed++;
        }
        return speed;
    }

    public static void serverTick(ServerLevel level, BlockPos pos, BlockState state, DryingRackBlockEntity rack) {
        int speed = dryingSpeed(level, pos);
        if (speed == 0) {
            return;
        }
        boolean changed = false;
        for (int slot = 0; slot < SLOTS; slot++) {
            Item dried = Mistech.driedOf(rack.items.get(slot));
            if (dried == null) {
                continue;
            }
            changed = true;
            rack.progress[slot] += speed;
            if (rack.progress[slot] >= DRY_POINTS) {
                rack.items.set(slot, new ItemStack(dried));
                rack.progress[slot] = 0;
                level.sendParticles(ParticleTypes.WHITE_ASH, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 6, 0.3, 0.1, 0.3, 0.0);
                rack.markUpdated();
            }
        }
        if (changed) {
            rack.setChanged();
        }
    }

    /** Pendura 1 erva fresca no primeiro gancho livre. */
    public boolean hang(ItemStack stack) {
        if (Mistech.driedOf(stack) == null) {
            return false;
        }
        for (int slot = 0; slot < SLOTS; slot++) {
            if (items.get(slot).isEmpty()) {
                items.set(slot, stack.split(1));
                progress[slot] = 0;
                markUpdated();
                return true;
            }
        }
        return false;
    }

    /** Tira uma erva: primeiro uma que já secou, senão qualquer uma. */
    public ItemStack takeOne() {
        int pick = -1;
        for (int slot = 0; slot < SLOTS; slot++) {
            ItemStack s = items.get(slot);
            if (s.isEmpty()) {
                continue;
            }
            if (Mistech.driedOf(s) == null) { // já seca
                pick = slot;
                break;
            }
            if (pick < 0) {
                pick = slot;
            }
        }
        if (pick < 0) {
            return ItemStack.EMPTY;
        }
        ItemStack taken = items.set(pick, ItemStack.EMPTY);
        progress[pick] = 0;
        markUpdated();
        return taken;
    }

    private void markUpdated() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        items.clear();
        ContainerHelper.loadAllItems(input, items);
        input.getIntArray("DryingProgress").ifPresent(p -> System.arraycopy(p, 0, progress, 0, Math.min(SLOTS, p.length)));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, items, true);
        output.putIntArray("DryingProgress", progress);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        try (ProblemReporter.ScopedCollector reporter = new ProblemReporter.ScopedCollector(problemPath(), LOGGER)) {
            TagValueOutput output = TagValueOutput.createWithContext(reporter, registries);
            ContainerHelper.saveAllItems(output, items, true);
            return output.buildResult();
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null) {
            Containers.dropContents(level, pos, items);
        }
    }
}

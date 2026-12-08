package com.mistech.mistechmod.herb;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.slf4j.Logger;

import com.mistech.mistechmod.Mistech;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Um canteiro da Espiral de Ervas: até 3 ervas (posição em Mistech.HERBS, ou -1) com a idade 0..7 de cada uma, e a
 * pedra que estava ali antes de a espiral ser montada (devolvida ao quebrar).
 * A cada segundo, cada erva que não está madura tem 25% de crescer um estágio (umas 3x o trigo em terra molhada).
 */
public class HerbSpiralBlockEntity extends BlockEntity {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final int SLOTS = 3, MAX_AGE = 7;
    private final int[] herb = {-1, -1, -1}, age = new int[SLOTS];
    private BlockState original = Blocks.COBBLESTONE.defaultBlockState();

    public HerbSpiralBlockEntity(BlockPos pos, BlockState state) {
        super(Mistech.HERB_SPIRAL_BE.get(), pos, state);
    }

    /** Posição em HERBS da erva desta semente, ou -1. */
    public static int herbOfSeed(ItemStack stack) {
        for (int i = 0; i < Mistech.HERBS.size(); i++) {
            if (stack.is(Mistech.HERBS.get(i).seeds().get())) {
                return i;
            }
        }
        return -1;
    }

    public int herb(int slot) {
        return herb[slot];
    }

    public int age(int slot) {
        return age[slot];
    }

    void setOriginal(BlockState state) {
        original = state;
        setChanged();
    }

    public boolean hasRipe() {
        for (int s = 0; s < SLOTS; s++) {
            if (herb[s] >= 0 && age[s] >= MAX_AGE) {
                return true;
            }
        }
        return false;
    }

    void serverTick(ServerLevel level) {
        if (level.getGameTime() % 20 != 0) {
            return;
        }
        boolean grew = false;
        for (int s = 0; s < SLOTS; s++) {
            if (herb[s] >= 0 && age[s] < MAX_AGE && level.getRandom().nextFloat() < 0.25F) {
                age[s]++;
                grew = true;
                sparkle(level, s, 2);
            }
        }
        if (grew) {
            markUpdated();
        }
    }

    private void sparkle(ServerLevel level, int slot, int count) {
        float[] p = HerbSpiralBlock.slotPos(getBlockState().getValue(HerbSpiralBlock.PART), slot);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, worldPosition.getX() + p[0], worldPosition.getY() + p[1] + 0.25, worldPosition.getZ() + p[2],
                count, 0.1, 0.1, 0.1, 0);
    }

    /** Planta no primeiro lugar vazio; false se o canteiro está cheio. */
    boolean plant(int herbIndex) {
        for (int s = 0; s < SLOTS; s++) {
            if (herb[s] < 0) {
                herb[s] = herbIndex;
                age[s] = 0;
                level.playSound(null, worldPosition, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 1.0F, 1.0F);
                markUpdated();
                return true;
            }
        }
        return false;
    }

    /** Farinha de osso: uma erva ainda verde, ao acaso, cresce 2 a 5 estágios (como o vanilla). */
    boolean boneMeal(ServerLevel level) {
        int[] green = java.util.stream.IntStream.range(0, SLOTS).filter(s -> herb[s] >= 0 && age[s] < MAX_AGE).toArray();
        if (green.length == 0) {
            return false;
        }
        int s = green[level.getRandom().nextInt(green.length)];
        age[s] = Math.min(MAX_AGE, age[s] + 2 + level.getRandom().nextInt(4));
        sparkle(level, s, 8);
        level.playSound(null, worldPosition, SoundEvents.BONE_MEAL_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
        markUpdated();
        return true;
    }

    /** A colheita de uma erva madura, como se ela fosse quebrada na idade máxima. */
    private List<ItemStack> drops(ServerLevel level, int slot) {
        HerbCropBlock crop = Mistech.HERBS.get(herb[slot]).crop().get();
        return new ArrayList<>(Block.getDrops(crop.getStateForAge(MAX_AGE), level, worldPosition, null));
    }

    /** Colhe todas as maduras sem arrancar: cada uma volta ao começo e fica com a semente (rebrota). */
    public List<ItemStack> harvest(ServerLevel level) {
        List<ItemStack> out = new ArrayList<>();
        for (int s = 0; s < SLOTS; s++) {
            List<ItemStack> got = harvestSlot(level, s, Integer.MAX_VALUE);
            if (got != null) {
                out.addAll(got);
            }
        }
        return out;
    }

    /**
     * Colhe a erva do lugar {@code slot} se estiver madura e a colheita couber em {@code space} itens; senão null e
     * nada muda (o cesto do jardineiro nunca passa do limite).
     */
    public @org.jspecify.annotations.Nullable List<ItemStack> harvestSlot(ServerLevel level, int slot, int space) {
        if (herb[slot] < 0 || age[slot] < MAX_AGE) {
            return null;
        }
        List<ItemStack> got = drops(level, slot);
        HerbCropBlock crop = Mistech.HERBS.get(herb[slot]).crop().get();
        for (ItemStack d : got) { // rebrota da raiz: a semente que iria para o chão fica nela
            if (d.is(crop.seedItem())) {
                d.shrink(1);
                break;
            }
        }
        got.removeIf(ItemStack::isEmpty);
        if (got.stream().mapToInt(ItemStack::getCount).sum() > space) {
            return null;
        }
        age[slot] = 0;
        sparkle(level, slot, 4);
        double x = worldPosition.getX() + 0.5, y = worldPosition.getY() + 1, z = worldPosition.getZ() + 0.5;
        level.sendParticles(ParticleTypes.COMPOSTER, x, y, z, 4, 0.3, 0.1, 0.3, 0);
        level.playSound(null, worldPosition, SoundEvents.CROP_BREAK, SoundSource.BLOCKS, 0.8F, 1.1F);
        level.playSound(null, worldPosition, SoundEvents.CAVE_VINES_PICK_BERRIES, SoundSource.BLOCKS, 0.6F, 1.2F);
        markUpdated();
        return got;
    }

    /** A espiral desmontou: devolve a pedra, uma semente por erva e a colheita das maduras. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        List<ItemStack> out = new ArrayList<>();
        out.add(new ItemStack(original.getBlock().asItem()));
        for (int s = 0; s < SLOTS; s++) {
            if (herb[s] < 0) {
                continue;
            }
            if (age[s] >= MAX_AGE) {
                out.addAll(drops(server, s)); // já vem com a semente
            } else {
                out.add(new ItemStack(Mistech.HERBS.get(herb[s]).seeds().get()));
            }
        }
        for (ItemStack s : out) {
            Block.popResource(server, pos, s);
        }
    }

    private void markUpdated() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    private void saveSlots(ValueOutput output) {
        output.putIntArray("Herbs", herb);
        output.putIntArray("Ages", age);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        Arrays.fill(herb, -1);
        Arrays.fill(age, 0);
        input.getIntArray("Herbs").ifPresent(a -> System.arraycopy(a, 0, herb, 0, Math.min(SLOTS, a.length)));
        input.getIntArray("Ages").ifPresent(a -> System.arraycopy(a, 0, age, 0, Math.min(SLOTS, a.length)));
        for (int s = 0; s < SLOTS; s++) { // erva que não existe mais vira lugar vazio
            if (herb[s] >= Mistech.HERBS.size()) {
                herb[s] = -1;
            }
        }
        input.read("Original", BlockState.CODEC).ifPresent(s -> original = s);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        saveSlots(output);
        output.store("Original", BlockState.CODEC, original);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        try (ProblemReporter.ScopedCollector reporter = new ProblemReporter.ScopedCollector(problemPath(), LOGGER)) {
            TagValueOutput output = TagValueOutput.createWithContext(reporter, registries);
            saveSlots(output);
            return output.buildResult();
        }
    }
}

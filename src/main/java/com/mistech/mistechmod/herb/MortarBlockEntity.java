package com.mistech.mistechmod.herb;

import java.util.List;
import java.util.TreeSet;

import org.slf4j.Logger;

import com.mistech.mistechmod.Mistech;
import com.mojang.logging.LogUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Conteúdo do Pilão: até 3 ervas secas e quanto já foram socadas.
 * Pronto: se todas são a mesma erva, sai a erva moída; se misturou ervas diferentes, sai Mistura de Ervas.
 * Fragmentos de ametista (sozinhos) viram Ametista Fragmentada.
 * Sai uma unidade por erva colocada.
 */
public class MortarBlockEntity extends BlockEntity implements WorkStation {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final int SLOTS = 3;
    /** Socadas até virar pó (uma a cada vaivém da mão, ~4 segundos). */
    public static final int STROKES = 8;

    private final NonNullList<ItemStack> herbs = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    private int progress;
    private long lastStroke;

    public MortarBlockEntity(BlockPos pos, BlockState state) {
        super(Mistech.MORTAR_BE.get(), pos, state);
    }

    public NonNullList<ItemStack> getHerbs() {
        return herbs;
    }

    public int getProgress() {
        return progress;
    }

    @Override
    public long getLastStroke() {
        return lastStroke;
    }

    public boolean hasHerbs() {
        return !herbs.get(0).isEmpty();
    }

    private int count() {
        int n = 0;
        while (n < SLOTS && !herbs.get(n).isEmpty()) {
            n++;
        }
        return n;
    }

    /** Pode ir para o pilão: erva seca ou fragmento de ametista (que vira Ametista Fragmentada). */
    public static boolean grindable(ItemStack stack) {
        return Mistech.herbIndexOfDried(stack) >= 0 || stack.is(Items.AMETHYST_SHARD);
    }

    /** Coloca 1 erva seca (ou ametista), se houver espaço e ainda não começou a socar. Ametista não mistura com erva. */
    public boolean insert(ItemStack stack, Player player) {
        int n = count();
        if (n >= SLOTS || progress > 0 || !grindable(stack)
                || (n > 0 && herbs.get(0).is(Items.AMETHYST_SHARD) != stack.is(Items.AMETHYST_SHARD))) {
            return false;
        }
        herbs.set(n, stack.copyWithCount(1));
        stack.consume(1, player);
        markUpdated();
        return true;
    }

    /** Tira a última erva colocada (só antes de começar a socar). */
    public ItemStack takeLast() {
        int n = count();
        if (n == 0 || progress > 0) {
            return ItemStack.EMPTY;
        }
        ItemStack taken = herbs.set(n - 1, ItemStack.EMPTY);
        markUpdated();
        return taken;
    }

    /** O que vai sair do pilão com o que está dentro agora. */
    public ItemStack result() {
        int n = count();
        if (n > 0 && herbs.get(0).is(Items.AMETHYST_SHARD)) {
            return new ItemStack(Mistech.CRUSHED_AMETHYST.get(), n);
        }
        TreeSet<Integer> kinds = new TreeSet<>();
        for (int i = 0; i < n; i++) {
            kinds.add(Mistech.herbIndexOfDried(herbs.get(i)));
        }
        if (kinds.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (kinds.size() == 1) {
            return new ItemStack(Mistech.HERBS.get(kinds.first()).ground().get(), n);
        }
        ItemStack blend = Mistech.withBlend(Mistech.HERB_BLEND, List.copyOf(kinds));
        blend.setCount(n);
        return blend;
    }

    // ----- WorkStation (modo de moagem)

    @Override
    public boolean canWork() {
        return hasHerbs();
    }

    @Override
    public void work(ServerLevel level, Player player) {
        level.playSound(null, worldPosition, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.35F, 1.5F + level.getRandom().nextFloat() * 0.3F);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.COMPOSTER, worldPosition.getX() + 0.5, worldPosition.getY() + 0.3,
                worldPosition.getZ() + 0.5, 3, 0.15, 0.04, 0.15, 0.0);
        grind(level, player);
    }

    @Override
    public float workSurfaceY() {
        return 0.15F;
    }

    @Override
    public float toolReach() {
        return 1.8F / 16F; // parede interna 3,5 px menos meia cabeça do socador (1,5 px)
    }

    @Override
    public String hintKey() {
        return "mistech.grind.hint";
    }

    @Override
    public String doneKey() {
        return "mistech.grind.done";
    }

    /** Uma socada. Devolve true quando virou pó (e o pó já saiu do pilão). */
    public boolean grind(ServerLevel level, Player player) {
        if (!hasHerbs()) {
            return false;
        }
        progress++;
        lastStroke = level.getGameTime();
        if (progress < STROKES) {
            markUpdated();
            return false;
        }
        ItemStack out = result();
        herbs.clear();
        progress = 0;
        markUpdated();
        Block.popResource(level, worldPosition.above(), out);
        level.playSound(null, worldPosition, SoundEvents.SAND_BREAK, SoundSource.BLOCKS, 0.7F, 1.3F);
        return true;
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
        herbs.clear();
        ContainerHelper.loadAllItems(input, herbs);
        progress = input.getIntOr("Progress", 0);
        lastStroke = input.getLongOr("LastStroke", 0L);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, herbs, true);
        output.putInt("Progress", progress);
        output.putLong("LastStroke", lastStroke);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        try (ProblemReporter.ScopedCollector reporter = new ProblemReporter.ScopedCollector(problemPath(), LOGGER)) {
            TagValueOutput output = TagValueOutput.createWithContext(reporter, registries);
            saveAdditional(output);
            return output.buildResult();
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null) {
            Containers.dropContents(level, pos, herbs);
        }
    }
}

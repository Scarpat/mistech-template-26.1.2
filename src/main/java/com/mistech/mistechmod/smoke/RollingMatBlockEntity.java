package com.mistech.mistechmod.smoke;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.herb.WorkStation;
import com.mistech.mistechmod.tea.TeaIngredients;
import com.mojang.logging.LogUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Esteira de Bolar: o invólucro (Papel de Cânhamo = baseado, Folha de Tabaco seca = charuto) e o recheio
 * (erva moída ou Mistura de Ervas, até 3 ervas). Bolar é o modo "mãos à obra": 3 arrastos da esquerda para a direita e sai o baseado/charuto.
 */
public class RollingMatBlockEntity extends BlockEntity implements WorkStation {
    public static final int STROKES = 3;

    private ItemStack wrapper = ItemStack.EMPTY;
    private final List<Integer> filling = new ArrayList<>();
    private int progress;
    private long lastStroke;

    public RollingMatBlockEntity(BlockPos pos, BlockState state) {
        super(Mistech.ROLLING_MAT_BE.get(), pos, state);
    }

    public ItemStack getWrapper() {
        return wrapper;
    }

    public List<Integer> getFilling() {
        return filling;
    }

    public int getProgress() {
        return progress;
    }

    public static boolean isWrapper(ItemStack stack) {
        return stack.is(Mistech.HEMP_PAPER) || stack.is(Mistech.RUNE_HEMP_PAPER) || stack.is(Mistech.TOBACCO.dried());
    }

    /** Erva moída ou Mistura de Ervas (cogumelo não vai no fumo). */
    public static List<Integer> fillingOf(ItemStack stack) {
        if (stack.is(Mistech.HERB_BLEND) || Mistech.HERBS.stream().anyMatch(h -> stack.is(h.ground()))) {
            return TeaIngredients.of(stack);
        }
        return List.of();
    }

    public boolean putWrapper(ItemStack stack, Player player) {
        if (!wrapper.isEmpty() || !isWrapper(stack)) {
            return false;
        }
        wrapper = stack.copyWithCount(1);
        stack.consume(1, player);
        markUpdated();
        return true;
    }

    public boolean putFilling(ItemStack stack, Player player) {
        List<Integer> add = fillingOf(stack).stream().filter(i -> !filling.contains(i)).toList();
        if (wrapper.isEmpty() || progress > 0 || add.isEmpty() || filling.size() + add.size() > 3) {
            return false;
        }
        filling.addAll(add);
        filling.sort(Integer::compareTo);
        stack.consume(1, player);
        markUpdated();
        return true;
    }

    /** Devolve o invólucro (o recheio já moído se perde, como tabaco derramado). */
    public void dropContents(ServerLevel level) {
        if (!wrapper.isEmpty()) {
            Block.popResource(level, worldPosition.above(), wrapper);
        }
        wrapper = ItemStack.EMPTY;
        filling.clear();
        progress = 0;
        markUpdated();
    }

    /** O que vai sair: baseado (papel) ou charuto (folha de tabaco), com as ervas do recheio. */
    public ItemStack result() {
        if (wrapper.isEmpty() || filling.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack out = Mistech.withBlend(wrapper.is(Mistech.TOBACCO.dried()) ? Mistech.CIGAR : Mistech.JOINT, List.copyOf(filling));
        String rune = wrapper.get(Mistech.RUNE.get());
        if (rune != null) { // Papel de Cânhamo Rúnico: baseado rúnico, a runa vai junto
            out.set(Mistech.RUNE.get(), rune);
        }
        return out;
    }

    // ----- WorkStation (bolar)

    @Override
    public boolean canWork() {
        return !wrapper.isEmpty() && !filling.isEmpty();
    }

    @Override
    public void work(ServerLevel level, Player player) {
        progress++;
        lastStroke = level.getGameTime();
        level.playSound(null, worldPosition, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.5F, 1.4F + level.getRandom().nextFloat() * 0.3F);
        if (progress >= STROKES) {
            ItemStack out = result();
            wrapper = ItemStack.EMPTY;
            filling.clear();
            progress = 0;
            Block.popResource(level, worldPosition.above(), out);
            level.playSound(null, worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6F, 1.2F);
        }
        markUpdated();
    }

    @Override
    public long getLastStroke() {
        return lastStroke;
    }

    @Override
    public float workSurfaceY() {
        return 1.5F / 16F;
    }

    @Override
    public float toolReach() {
        return 3F / 16F;
    }

    @Override
    public boolean dragMode() {
        return true;
    }

    @Override
    public String hintKey() {
        return "mistech.roll.hint";
    }

    @Override
    public String doneKey() {
        return "mistech.roll.done";
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !wrapper.isEmpty()) {
            net.minecraft.world.Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5, wrapper);
        }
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
        wrapper = input.read("Wrapper", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        filling.clear();
        input.getIntArray("Filling").ifPresent(a -> Arrays.stream(a).forEach(filling::add));
        progress = input.getIntOr("Progress", 0);
        lastStroke = input.getLongOr("LastStroke", 0L);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!wrapper.isEmpty()) {
            output.store("Wrapper", ItemStack.OPTIONAL_CODEC, wrapper);
        }
        output.putIntArray("Filling", filling.stream().mapToInt(Integer::intValue).toArray());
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

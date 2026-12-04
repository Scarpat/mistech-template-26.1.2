package com.mistech.mistechmod.stall;

import java.util.List;
import java.util.TreeSet;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.herb.MortarBlockEntity;
import com.mistech.mistechmod.herb.WorkStation;
import com.mojang.logging.LogUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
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

/** Moedor a mao: ate MAX ervas secas de uma vez (ate 3 tipos), girando a manivela com o mouse. Mesmas regras do Pilao. */
public class GrinderBlockEntity extends BlockEntity implements WorkStation {
    public static final int MAX = 16, STROKES = 12;
    private final NonNullList<ItemStack> herbs = NonNullList.withSize(3, ItemStack.EMPTY);
    private int progress;
    private long lastStroke;

    public GrinderBlockEntity(BlockPos pos, BlockState state) {
        super(Mistech.GRINDER_BE.get(), pos, state);
    }

    public NonNullList<ItemStack> getHerbs() {
        return herbs;
    }

    public int getProgress() {
        return progress;
    }

    public int count() {
        return herbs.stream().mapToInt(ItemStack::getCount).sum();
    }

    /** Poe o que couber da pilha. Ametista nao mistura com erva. */
    public boolean insert(ItemStack stack, Player player) {
        int n = Math.min(stack.getCount(), MAX - count());
        if (n <= 0 || progress > 0 || !MortarBlockEntity.grindable(stack)
                || count() > 0 && herbs.get(0).is(Items.AMETHYST_SHARD) != stack.is(Items.AMETHYST_SHARD)) {
            return false;
        }
        for (int i = 0; i < herbs.size(); i++) {
            ItemStack h = herbs.get(i);
            if (h.isEmpty() || ItemStack.isSameItemSameComponents(h, stack)) {
                if (h.isEmpty()) {
                    herbs.set(i, stack.copyWithCount(n));
                } else {
                    h.grow(n);
                }
                stack.consume(n, player);
                markUpdated();
                return true;
            }
        }
        return false;
    }

    /** Devolve tudo (so antes de comecar a girar). */
    public void takeAll(Player player) {
        if (progress > 0) {
            return;
        }
        for (int i = 0; i < herbs.size(); i++) {
            ItemStack s = herbs.set(i, ItemStack.EMPTY);
            if (!s.isEmpty() && !player.getInventory().add(s)) {
                player.drop(s, false);
            }
        }
        markUpdated();
    }

    public ItemStack result() {
        if (count() == 0) {
            return ItemStack.EMPTY;
        }
        if (herbs.get(0).is(Items.AMETHYST_SHARD)) {
            return new ItemStack(Mistech.CRUSHED_AMETHYST.get(), count());
        }
        TreeSet<Integer> kinds = new TreeSet<>();
        herbs.stream().filter(h -> !h.isEmpty()).forEach(h -> kinds.add(Mistech.herbIndexOfDried(h)));
        ItemStack out = kinds.size() == 1 ? new ItemStack(Mistech.HERBS.get(kinds.first()).ground().get())
                : Mistech.withBlend(Mistech.HERB_BLEND, List.copyOf(kinds));
        out.setCount(count());
        return out;
    }

    @Override
    public boolean canWork() {
        return count() > 0;
    }

    @Override
    public void work(ServerLevel level, Player player) {
        if (count() == 0) {
            return;
        }
        level.playSound(null, worldPosition, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.4F, 1.0F + level.getRandom().nextFloat() * 0.3F);
        level.sendParticles(ParticleTypes.COMPOSTER, worldPosition.getX() + 0.5, worldPosition.getY() + 0.6, worldPosition.getZ() + 0.5, 5, 0.35, 0.05, 0.35, 0);
        progress++;
        lastStroke = level.getGameTime();
        if (progress >= STROKES) {
            ItemStack out = result();
            herbs.clear();
            progress = 0;
            Block.popResource(level, worldPosition.above(), out);
            level.playSound(null, worldPosition, SoundEvents.SAND_BREAK, SoundSource.BLOCKS, 0.8F, 1.1F);
        }
        markUpdated();
    }

    @Override
    public long getLastStroke() {
        return lastStroke;
    }

    @Override
    public float workSurfaceY() {
        return 0.75F;
    }

    @Override
    public float toolReach() {
        return 0.4F;
    }

    @Override
    public float cameraHeight() {
        return 1.1F;
    }

    @Override
    public float cameraBack() {
        return 0.7F;
    }

    @Override
    public String hintKey() {
        return "mistech.grinder.hint";
    }

    @Override
    public String doneKey() {
        return "mistech.grind.done";
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null) {
            Containers.dropContents(level, pos, herbs);
        }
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
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, herbs);
        output.putInt("Progress", progress);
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

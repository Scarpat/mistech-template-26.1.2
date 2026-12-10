package com.mistech.mistechmod.harmony;

import java.util.Optional;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.rune.RuneType;
import com.mojang.logging.LogUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * O que está na boca da Fornalha-Tronco (slot 0), o que ficou pronto no degrau (slot 1) e a Vibe que ela guarda
 * para queimar. Abre uma tela com os dois slots, a barra de Vibe e a seta de progresso.
 */
public class StumpFurnaceBlockEntity extends BlockEntity implements VibeHolder, Container, MenuProvider, Tunable {
    public static final int CAPACITY = 800, COST_PER_TICK = 4, COOK_TICKS = 100;
    private ItemStack input = ItemStack.EMPTY, output = ItemStack.EMPTY;
    private int vibe, progress, note = -1;

    public StumpFurnaceBlockEntity(BlockPos pos, BlockState state) {
        super(Mistech.STUMP_FURNACE_BE.get(), pos, state);
    }

    public ItemStack getInput() {
        return input;
    }

    public ItemStack getOutput() {
        return output;
    }

    private static Optional<RecipeHolder<SmeltingRecipe>> recipe(ServerLevel level, ItemStack stack) {
        return stack.isEmpty() ? Optional.empty()
                : level.recipeAccess().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(stack), level);
    }

    /** Vibe, capacidade e progresso para a tela. */
    final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            return switch (i) {
                case 0 -> vibe;
                case 1 -> CAPACITY;
                default -> progress;
            };
        }

        @Override
        public void set(int i, int value) {
            if (i == 0) {
                vibe = value;
            } else if (i == 2) {
                progress = value;
            }
        }

        @Override
        public int getCount() {
            return 3;
        }
    };

    @Override
    public int getContainerSize() {
        return 2;
    }

    @Override
    public boolean isEmpty() {
        return input.isEmpty() && output.isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        return slot == 0 ? input : output;
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        ItemStack taken = getItem(slot).split(count);
        if (slot == 0 && input.isEmpty()) {
            progress = 0;
        }
        setChanged();
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack taken = getItem(slot);
        setItem(slot, ItemStack.EMPTY);
        return taken;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot == 0) {
            if (!ItemStack.isSameItemSameComponents(input, stack)) {
                progress = 0;
            }
            input = stack;
        } else {
            output = stack;
        }
        setChanged();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == 0;
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        input = ItemStack.EMPTY;
        output = ItemStack.EMPTY;
        setChanged();
    }

    /** Mexeu nos itens: salva e manda para o cliente (o renderer mostra a boca e o degrau). */
    @Override
    public void setChanged() {
        super.setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new StumpFurnaceMenu(id, inventory, this, data);
    }

    /** Vibe gasta por tick: 4, mais 1 por nível de desafinação. */
    public int cost() {
        return Math.round(COST_PER_TICK * (1 + 0.25F * detune()));
    }

    void serverTick(ServerLevel level) {
        Tuning.tick(level, this, false);
        BlockState state = getBlockState();
        boolean lit = false;
        if (state.getValue(StumpFurnaceBlock.RUNE) && !input.isEmpty()) {
            Optional<RecipeHolder<SmeltingRecipe>> r = recipe(level, input);
            if (r.isPresent()) {
                ItemStack result = r.get().value().assemble(new SingleRecipeInput(input));
                boolean fits = output.isEmpty() || (ItemStack.isSameItemSameComponents(output, result)
                        && output.getCount() + result.getCount() <= output.getMaxStackSize());
                if (fits && vibe >= cost()) {
                    vibe -= cost();
                    lit = true;
                    if (++progress >= COOK_TICKS) {
                        progress = 0;
                        input.shrink(1);
                        if (output.isEmpty()) {
                            output = result.copy();
                        } else {
                            output.grow(result.getCount());
                        }
                        setChanged();
                    } else {
                        super.setChanged();
                    }
                }
            }
        } else if (progress != 0) {
            progress = 0;
            super.setChanged();
        }
        if (state.getValue(StumpFurnaceBlock.LIT) != lit) {
            level.setBlock(worldPosition, state.setValue(StumpFurnaceBlock.LIT, lit), 3);
        }
    }

    @Override
    public BlockPos tunePos() {
        return worldPosition;
    }

    @Override
    public int note() {
        return note;
    }

    @Override
    public void setNote(int note) {
        this.note = note;
        super.setChanged();
    }

    @Override
    public int stage() {
        return getBlockState().getValue(StumpFurnaceBlock.STAGE);
    }

    @Override
    public void setStage(int stage) {
        setProp(getBlockState().setValue(StumpFurnaceBlock.STAGE, stage));
    }

    @Override
    public boolean waxed() {
        return getBlockState().getValue(StumpFurnaceBlock.WAXED);
    }

    @Override
    public void setWaxed(boolean waxed) {
        setProp(getBlockState().setValue(StumpFurnaceBlock.WAXED, waxed));
    }

    @Override
    public boolean dissonant() {
        return getBlockState().getValue(StumpFurnaceBlock.DISSONANT);
    }

    @Override
    public void setDissonant(boolean dissonant) {
        setProp(getBlockState().setValue(StumpFurnaceBlock.DISSONANT, dissonant));
    }

    private void setProp(BlockState s) {
        if (level != null && s != getBlockState()) {
            level.setBlock(worldPosition, s, 3);
        }
    }

    @Override
    public int getVibe() {
        return vibe;
    }

    @Override
    public int getCapacity() {
        return CAPACITY;
    }

    /** Enche pelos canos assim que a Runa do Fogo está gravada. */
    @Override
    public int receiveVibe(int amount, boolean simulate) {
        if (!getBlockState().getValue(StumpFurnaceBlock.RUNE)) {
            return 0;
        }
        int took = Math.max(0, Math.min(amount, CAPACITY - vibe));
        if (!simulate && took > 0) {
            vibe += took;
            super.setChanged();
        }
        return took;
    }

    /** Quebrou: solta o que tinha dentro e devolve a runa gravada. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), input);
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), output);
            if (state.getValue(StumpFurnaceBlock.RUNE)) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(),
                        com.mistech.mistechmod.rune.RunePaperItem.of(Mistech.RUNE_PAPER, RuneType.FIRE));
            }
        }
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        input = in.read("Input", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        output = in.read("Output", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        vibe = in.getIntOr("Vibe", 0);
        progress = in.getIntOr("Progress", 0);
        note = in.getIntOr("Note", -1);
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (!input.isEmpty()) {
            out.store("Input", ItemStack.OPTIONAL_CODEC, input);
        }
        if (!output.isEmpty()) {
            out.store("Output", ItemStack.OPTIONAL_CODEC, output);
        }
        out.putInt("Vibe", vibe);
        out.putInt("Progress", progress);
        out.putInt("Note", note);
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

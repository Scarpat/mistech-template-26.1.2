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
import net.minecraft.world.Containers;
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

/** O que está na boca da Fornalha-Tronco, o que ficou pronto no degrau e a Vibe que ela guarda para queimar. */
public class StumpFurnaceBlockEntity extends BlockEntity implements VibeHolder {
    public static final int CAPACITY = 800, COST_PER_TICK = 4, COOK_TICKS = 100;
    private ItemStack input = ItemStack.EMPTY, output = ItemStack.EMPTY;
    private int vibe, progress;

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

    boolean canSmelt(ServerLevel level, ItemStack stack) {
        return (input.isEmpty() || ItemStack.isSameItemSameComponents(input, stack)) && recipe(level, stack).isPresent();
    }

    void insert(ItemStack stack, Player player) {
        int room = stack.getMaxStackSize() - input.getCount();
        int n = Math.min(room, stack.getCount());
        if (n <= 0) {
            return;
        }
        if (input.isEmpty()) {
            input = stack.copyWithCount(n);
        } else {
            input.grow(n);
        }
        stack.consume(n, player);
        sync();
    }

    /** Pega o que ficou pronto; se não tem nada pronto, devolve o que está na boca. */
    boolean takeOut(Player player) {
        ItemStack give = !output.isEmpty() ? output : input;
        if (give.isEmpty()) {
            return false;
        }
        if (!player.getInventory().add(give.copy())) {
            player.drop(give.copy(), false);
        }
        if (give == output) {
            output = ItemStack.EMPTY;
        } else {
            input = ItemStack.EMPTY;
            progress = 0;
        }
        sync();
        return true;
    }

    void serverTick(ServerLevel level) {
        BlockState state = getBlockState();
        boolean lit = false;
        if (state.getValue(StumpFurnaceBlock.RUNE) && !input.isEmpty()) {
            Optional<RecipeHolder<SmeltingRecipe>> r = recipe(level, input);
            if (r.isPresent()) {
                ItemStack result = r.get().value().assemble(new SingleRecipeInput(input));
                boolean fits = output.isEmpty() || (ItemStack.isSameItemSameComponents(output, result)
                        && output.getCount() + result.getCount() <= output.getMaxStackSize());
                if (fits && vibe >= COST_PER_TICK) {
                    vibe -= COST_PER_TICK;
                    lit = true;
                    if (++progress >= COOK_TICKS) {
                        progress = 0;
                        input.shrink(1);
                        if (output.isEmpty()) {
                            output = result.copy();
                        } else {
                            output.grow(result.getCount());
                        }
                        sync();
                    }
                    setChanged();
                }
            }
        } else if (progress != 0) {
            progress = 0;
            setChanged();
        }
        if (state.getValue(StumpFurnaceBlock.LIT) != lit) {
            level.setBlock(worldPosition, state.setValue(StumpFurnaceBlock.LIT, lit), 3);
        }
    }

    private void sync() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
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

    /** Só puxa Vibe quando tem algo para cozinhar (senão esvaziaria a bateria à toa). */
    @Override
    public int receiveVibe(int amount, boolean simulate) {
        if (input.isEmpty() || !getBlockState().getValue(StumpFurnaceBlock.RUNE)) {
            return 0;
        }
        int took = Math.max(0, Math.min(amount, CAPACITY - vibe));
        if (!simulate && took > 0) {
            vibe += took;
            setChanged();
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

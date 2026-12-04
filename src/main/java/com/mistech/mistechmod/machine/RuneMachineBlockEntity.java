package com.mistech.mistechmod.machine;

import java.util.List;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.rune.RuneType;
import com.mistech.mistechmod.tea.TeaIngredients;
import com.mojang.logging.LogUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Máquina rúnica: trabalha sozinha gastando carga de runa (um Papel Rúnico do elemento dela dá CHARGE_PER_PAPER).
 * Moinho Rúnico (Ar): erva seca vira erva moída. Chaleira Rúnica (Água): erva + xícara de barro (ou frasco) vira chá,
 * sem água nem mexer. Slots: 0 = entrada, 1 = recipiente (só a chaleira), 2 = saída. Funil põe por cima/lados e tira por baixo.
 */
public class RuneMachineBlockEntity extends BlockEntity implements WorldlyContainer {
    public static final int CHARGE_PER_PAPER = 32, MAX_CHARGE = 256;
    private static final int[] IN = {0, 1}, OUT = {2};
    private final NonNullList<ItemStack> items = NonNullList.withSize(3, ItemStack.EMPTY);
    private int charge, progress;

    public RuneMachineBlockEntity(BlockPos pos, BlockState state) {
        super(Mistech.RUNE_MACHINE_BE.get(), pos, state);
    }

    public RuneMachineBlock.Kind kind() {
        return ((RuneMachineBlock) getBlockState().getBlock()).kind();
    }

    public int getCharge() {
        return charge;
    }

    /** Papel Rúnico do elemento certo: vira carga. */
    public boolean addRune(ItemStack stack, Player player) {
        RuneType r = stack.is(Mistech.RUNE_PAPER) ? RuneType.byName(stack.getOrDefault(Mistech.RUNE.get(), "")) : null;
        if (r != kind().rune || charge + CHARGE_PER_PAPER > MAX_CHARGE) {
            return false;
        }
        charge += CHARGE_PER_PAPER;
        stack.consume(1, player);
        markUpdated();
        return true;
    }

    /** O que o moinho faz com esta erva seca (ou vazio). */
    private static ItemStack milled(ItemStack in) {
        for (Mistech.Herb h : Mistech.HERBS) {
            if (in.is(h.dried())) {
                return new ItemStack(h.ground().get());
            }
        }
        return ItemStack.EMPTY;
    }

    private static List<Integer> brewable(ItemStack in) {
        if (in.is(Mistech.TEA) || in.is(Mistech.TEA_CUP) || in.is(Mistech.RUNE_INK)) {
            return List.of();
        }
        List<Integer> herbs = TeaIngredients.of(in);
        return herbs.contains(TeaIngredients.AMETHYST) ? List.of() : herbs;
    }

    private static boolean isVessel(ItemStack s) {
        return s.is(Mistech.CLAY_CUP) || s.is(Items.GLASS_BOTTLE);
    }

    private ItemStack result() {
        ItemStack in = items.get(0);
        if (in.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (kind() == RuneMachineBlock.Kind.MILL) {
            return milled(in);
        }
        List<Integer> herbs = brewable(in);
        ItemStack vessel = items.get(1);
        if (herbs.isEmpty() || !isVessel(vessel)) {
            return ItemStack.EMPTY;
        }
        return Mistech.withBlend(vessel.is(Mistech.CLAY_CUP) ? Mistech.TEA_CUP : Mistech.TEA, List.copyOf(herbs));
    }

    private boolean fits(ItemStack out) {
        ItemStack o = items.get(2);
        return o.isEmpty() || ItemStack.isSameItemSameComponents(o, out) && o.getCount() + out.getCount() <= o.getMaxStackSize();
    }

    public static void serverTick(ServerLevel level, BlockPos pos, BlockState state, RuneMachineBlockEntity be) {
        ItemStack out = be.charge > 0 ? be.result() : ItemStack.EMPTY;
        boolean working = !out.isEmpty() && be.fits(out);
        if (state.getValue(RuneMachineBlock.ACTIVE) != working) {
            level.setBlock(pos, state.setValue(RuneMachineBlock.ACTIVE, working), 3);
            BlockState up = level.getBlockState(pos.above());
            if (up.is(state.getBlock())) { // torre do moinho: as pás e o vento acompanham
                level.setBlock(pos.above(), up.setValue(RuneMachineBlock.ACTIVE, working), 3);
            }
        }
        if (!working) {
            be.progress = 0;
            return;
        }
        if (++be.progress < be.kind().ticks) {
            return;
        }
        be.progress = 0;
        be.charge--;
        be.items.get(0).shrink(1);
        if (be.kind() == RuneMachineBlock.Kind.KETTLE) {
            be.items.get(1).shrink(1);
        }
        if (be.items.get(2).isEmpty()) {
            be.items.set(2, out);
        } else {
            be.items.get(2).grow(out.getCount());
        }
        if (be.kind() == RuneMachineBlock.Kind.MILL) {
            level.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.4F, 1.3F);
        } else {
            level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.5F, 1.2F);
            level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 4, 0.1, 0.1, 0.1, 0.01);
        }
        be.markUpdated();
    }

    /** Botão direito com algo que a máquina usa: põe o que couber no slot certo. */
    public boolean insert(ItemStack stack, Player player) {
        int slot = canPlaceItem(0, stack) ? 0 : canPlaceItem(1, stack) ? 1 : -1;
        if (slot < 0) {
            return false;
        }
        ItemStack cur = items.get(slot);
        if (!cur.isEmpty() && !ItemStack.isSameItemSameComponents(cur, stack)) {
            return false;
        }
        int n = Math.min(stack.getCount(), stack.getMaxStackSize() - cur.getCount());
        if (n <= 0) {
            return false;
        }
        if (cur.isEmpty()) {
            items.set(slot, stack.copyWithCount(n));
        } else {
            cur.grow(n);
        }
        stack.consume(n, player);
        markUpdated();
        return true;
    }

    /** Mão vazia: pega a saída; Shift: devolve a entrada e os recipientes. */
    public void takeOut(Player player, boolean all) {
        for (int slot : all ? new int[]{0, 1, 2} : OUT) {
            ItemStack s = items.get(slot);
            if (!s.isEmpty()) {
                items.set(slot, ItemStack.EMPTY);
                if (!player.getInventory().add(s)) {
                    player.drop(s, false);
                }
            }
        }
        markUpdated();
    }

    public NonNullList<ItemStack> getItems() {
        return items;
    }

    // ----- Container (funis)

    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == Direction.DOWN ? OUT : IN;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        return side != Direction.DOWN && canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == 2;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        boolean mill = kind() == RuneMachineBlock.Kind.MILL;
        return switch (slot) {
            case 0 -> mill ? !milled(stack).isEmpty() : !brewable(stack).isEmpty();
            case 1 -> !mill && isVessel(stack);
            default -> false;
        };
    }

    @Override
    public int getContainerSize() {
        return items.size();
    }

    @Override
    public boolean isEmpty() {
        return items.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(int slot) {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack s = ContainerHelper.removeItem(items, slot, amount);
        markUpdated();
        return s;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        markUpdated();
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public void clearContent() {
        items.clear();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null) {
            net.minecraft.world.Containers.dropContents(level, pos, items);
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
        items.clear();
        ContainerHelper.loadAllItems(input, items);
        charge = input.getIntOr("Charge", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, items);
        output.putInt("Charge", charge);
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

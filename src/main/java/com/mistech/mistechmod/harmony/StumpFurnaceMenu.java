package com.mistech.mistechmod.harmony;

import com.mistech.mistechmod.Mistech;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipePropertySet;

/** Tela da Fornalha-Tronco: boca (entrada), degrau (saída), barra de Vibe e seta de progresso. */
public class StumpFurnaceMenu extends AbstractContainerMenu {
    private static final int INV_START = 2, INV_END = 29, HOTBAR_END = 38;
    private final Container container;
    private final ContainerData data;
    private final RecipePropertySet smeltable;

    public StumpFurnaceMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(2), new SimpleContainerData(3));
    }

    public StumpFurnaceMenu(int id, Inventory inventory, Container container, ContainerData data) {
        super(Mistech.STUMP_FURNACE_MENU.get(), id);
        checkContainerSize(container, 2);
        checkContainerDataCount(data, 3);
        this.container = container;
        this.data = data;
        this.smeltable = inventory.player.level().recipeAccess().propertySet(RecipePropertySet.FURNACE_INPUT);
        addSlot(new Slot(container, 0, 62, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return smeltable.test(stack);
            }
        });
        addSlot(new Slot(container, 1, 116, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });
        addStandardInventorySlots(inventory, 8, 84);
        addDataSlots(data);
    }

    public int vibe() {
        return data.get(0);
    }

    public int capacity() {
        return Math.max(1, data.get(1));
    }

    public float progress() {
        return data.get(2) / (float) StumpFurnaceBlockEntity.COOK_TICKS;
    }

    @Override
    public boolean stillValid(Player player) {
        return container.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < INV_START) { // da fornalha para o inventário
            if (!moveItemStackTo(stack, INV_START, HOTBAR_END, true)) {
                return ItemStack.EMPTY;
            }
        } else if (smeltable.test(stack)) {
            if (!moveItemStackTo(stack, 0, 1, false)) {
                return ItemStack.EMPTY;
            }
        } else if (index < INV_END) {
            if (!moveItemStackTo(stack, INV_END, HOTBAR_END, false)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, INV_START, INV_END, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == copy.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        return copy;
    }
}

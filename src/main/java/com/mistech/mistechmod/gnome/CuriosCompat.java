package com.mistech.mistechmod.gnome;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;

/** Só é carregada quando o Curios está instalado (ver GnomeClothes.CURIOS). */
final class CuriosCompat {
    private CuriosCompat() {}

    static ItemStack find(Player player, Item item) {
        return CuriosApi.getCuriosInventory(player).flatMap(inv -> inv.findFirstCurio(item)).map(r -> r.stack()).orElse(ItemStack.EMPTY);
    }
}

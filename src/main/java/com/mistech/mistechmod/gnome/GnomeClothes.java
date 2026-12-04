package com.mistech.mistechmod.gnome;

import com.mistech.mistechmod.Mistech;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Roupas de gnomo (gorro, túnica, botas): cada peça vestida deixa o jogador 1/6 menor e dá +1 de Sorte;
 * o conjunto completo fica com metade do tamanho, +1 de Sorte extra, e os gnomos devolvem o que roubaram
 * quando ele chega perto. Vale tanto nos slots de armadura quanto nos do Curios (se instalado).
 */
@EventBusSubscriber(modid = Mistech.MODID)
public final class GnomeClothes {
    private static final Identifier ID = Identifier.fromNamespaceAndPath(Mistech.MODID, "gnome_clothes");
    private static final boolean CURIOS = ModList.get().isLoaded("curios");

    private GnomeClothes() {}

    /** Quantas peças diferentes do conjunto o jogador veste (0 a 3). */
    public static int pieces(Player player) {
        return worn(player, Mistech.GNOME_HAT.get(), EquipmentSlot.HEAD)
                + worn(player, Mistech.GNOME_TUNIC.get(), EquipmentSlot.CHEST)
                + worn(player, Mistech.GNOME_BOOTS.get(), EquipmentSlot.FEET);
    }

    public static boolean fullSet(Player player) {
        return pieces(player) == 3;
    }

    private static int worn(Player player, Item item, EquipmentSlot slot) {
        return stack(player, item, slot).isEmpty() ? 0 : 1;
    }

    /** A peça vestida (slot de armadura ou do Curios), ou vazio. Usada também pra desenhar a roupa com a cor certa. */
    public static net.minecraft.world.item.ItemStack stack(Player player, Item item, EquipmentSlot slot) {
        net.minecraft.world.item.ItemStack s = player.getItemBySlot(slot);
        if (s.is(item)) {
            return s;
        }
        return CURIOS ? CuriosCompat.find(player, item) : net.minecraft.world.item.ItemStack.EMPTY;
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || player.tickCount % 10 != 0) {
            return;
        }
        int n = pieces(player);
        apply(player.getAttribute(Attributes.SCALE), n == 0 ? 0 : -n / 6.0);
        apply(player.getAttribute(Attributes.LUCK), n == 3 ? 4 : n);
    }

    private static void apply(AttributeInstance attr, double amount) {
        if (attr == null) {
            return;
        }
        AttributeModifier cur = attr.getModifier(ID);
        if (amount == 0) {
            if (cur != null) {
                attr.removeModifier(ID);
            }
        } else if (cur == null || cur.amount() != amount) {
            attr.addOrUpdateTransientModifier(new AttributeModifier(ID, amount, AttributeModifier.Operation.ADD_VALUE));
        }
    }
}

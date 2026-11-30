package com.mistech.mistechmod.guide;

import com.mistech.mistechmod.Mistech;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Livro-guia do mod: abre na tela de livro vanilla, com as páginas na língua do jogador (book.mistech.ID.N no lang).
 * O Diário do Herbalista vem na primeira entrada no mundo; o Grimório Rúnico, ao aprender a primeira runa
 * (RuneStoneBlock). Os dois também têm receita, para quem perder.
 */
@EventBusSubscriber(modid = Mistech.MODID)
public class GuideBookItem extends Item {
    private final String id;
    private final int pages;

    public GuideBookItem(String id, int pages, Properties properties) {
        super(properties);
        this.id = id;
        this.pages = pages;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            com.mistech.mistechmod.client.guide.GuideMapScreen.open(id);
        }
        return InteractionResult.SUCCESS;
    }

    /** Dá o livro uma vez só (a marca fica no jogador, mesmo depois de morrer). */
    public static void giveOnce(Player player, Item book, String flag) {
        if (player.getData(Mistech.GUIDES_GIVEN).contains(flag)) {
            return;
        }
        java.util.List<String> got = new java.util.ArrayList<>(player.getData(Mistech.GUIDES_GIVEN));
        got.add(flag);
        player.setData(Mistech.GUIDES_GIVEN, java.util.List.copyOf(got));
        ItemStack s = new ItemStack(book);
        if (!player.getInventory().add(s)) {
            player.drop(s, false);
        }
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            giveOnce(player, Mistech.HERBAL_GUIDE.get(), "herbal");
        }
    }
}

package com.mistech.mistechmod.client;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.ritual.FluteNetwork;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Flauta na boca (segurando o botão direito): cada clique esquerdo vira uma nota. Lido antes de o jogo tratar as
 * teclas, porque com um item em uso o vanilla joga fora os cliques do esquerdo.
 */
@EventBusSubscriber(modid = Mistech.MODID, value = Dist.CLIENT)
public final class FluteClient {
    private FluteClient() {}

    @SubscribeEvent
    static void onTick(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.screen != null || !p.isUsingItem()
                || !(p.getUseItem().is(Mistech.FLUTE) || p.getUseItem().getItem() instanceof com.mistech.mistechmod.ritual.InstrumentItem)) {
            return;
        }
        while (mc.options.keyAttack.consumeClick()) {
            ClientPacketDistributor.sendToServer(new FluteNetwork.NotePayload());
        }
    }
}

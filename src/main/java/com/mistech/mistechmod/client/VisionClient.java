package com.mistech.mistechmod.client;

import com.mistech.mistechmod.Mistech;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Efeito Visão na tela: enquanto o jogador está com ele, a imagem fica psicodélica
 * (cores girando, leve separação de cores e ondulação). Shader em assets/mistech/shaders/post/vision.fsh.
 */
@EventBusSubscriber(modid = Mistech.MODID, value = Dist.CLIENT)
public final class VisionClient {
    private static final Identifier POST = Identifier.fromNamespaceAndPath(Mistech.MODID, "vision");

    private VisionClient() {}

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        boolean seeing = mc.player.hasEffect(Mistech.VISION);
        boolean ours = POST.equals(mc.gameRenderer.currentPostEffect());
        if (seeing && !ours) {
            mc.gameRenderer.setPostEffect(POST);
        } else if (!seeing && ours) {
            mc.gameRenderer.clearPostEffect();
        }
    }
}

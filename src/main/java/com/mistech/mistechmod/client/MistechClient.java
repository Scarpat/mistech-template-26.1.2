package com.mistech.mistechmod.client;

import com.mistech.mistechmod.Mistech;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Só carrega no cliente. */
@EventBusSubscriber(modid = Mistech.MODID, value = Dist.CLIENT)
public final class MistechClient {
    private MistechClient() {}

    @SubscribeEvent
    static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(Mistech.DRYING_RACK_BE.get(), DryingRackRenderer::new);
    }
}

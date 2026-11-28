package com.mistech.mistechmod.client;

import com.mistech.mistechmod.Mistech;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterRangeSelectItemModelPropertyEvent;

/** Só carrega no cliente. */
@EventBusSubscriber(modid = Mistech.MODID, value = Dist.CLIENT)
public final class MistechClient {
    private MistechClient() {}

    @SubscribeEvent
    static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(Mistech.DRYING_RACK_BE.get(), DryingRackRenderer::new);
    }

    /** "mistech:vibe": usada pelo modelo do Pêndulo para trocar a cor do cristal. */
    @SubscribeEvent
    static void onRegisterRangeProperties(RegisterRangeSelectItemModelPropertyEvent event) {
        event.register(Identifier.fromNamespaceAndPath(Mistech.MODID, "vibe"), VibeProperty.MAP_CODEC);
    }
}

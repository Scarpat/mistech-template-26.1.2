package com.mistech.mistechmod.client;

import com.mistech.mistechmod.Mistech;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterRangeSelectItemModelPropertyEvent;

/** Só carrega no cliente. */
@EventBusSubscriber(modid = Mistech.MODID, value = Dist.CLIENT)
public final class MistechClient {
    private MistechClient() {}

    @SubscribeEvent
    static void onRegisterScreens(RegisterMenuScreensEvent event) {
        event.register(Mistech.STUMP_FURNACE_MENU.get(), StumpFurnaceScreen::new);
    }

    @SubscribeEvent
    static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(Mistech.DRYING_RACK_BE.get(), DryingRackRenderer::new);
        event.registerBlockEntityRenderer(Mistech.MORTAR_BE.get(), MortarRenderer::new);
        event.registerBlockEntityRenderer(Mistech.KETTLE_BE.get(), KettleRenderer::new);
        event.registerBlockEntityRenderer(Mistech.ROLLING_MAT_BE.get(), RollingMatRenderer::new);
        event.registerEntityRenderer(Mistech.GNOME.get(), GnomeRenderer::new);
        event.registerEntityRenderer(Mistech.BAND_GNOME.get(), c -> new GnomeRenderer(c, GnomeModel.BAND_LAYER, GnomeRenderer.BAND_TEXTURE));
        event.registerEntityRenderer(Mistech.GARDENER_GNOME.get(), c -> new GnomeRenderer(c, GnomeModel.GARDENER_LAYER, GnomeRenderer.GARDENER_TEXTURE));
        event.registerEntityRenderer(Mistech.METEOR.get(), c -> new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(c, 3.0F, true));
        event.registerBlockEntityRenderer(Mistech.DRUM_BE.get(), DrumRenderer::new);
        event.registerBlockEntityRenderer(Mistech.SINGING_BOWL_BE.get(), SingingBowlRenderer::new);
        event.registerBlockEntityRenderer(Mistech.CARVING_BE.get(), CarvingRenderer::new);
        event.registerBlockEntityRenderer(Mistech.RUNE_STONE_BE.get(), RuneStoneRenderer::new);
        event.registerBlockEntityRenderer(Mistech.RUNE_DESK_BE.get(), RuneDeskRenderer::new);
        event.registerBlockEntityRenderer(Mistech.GRINDER_BE.get(), GrinderRenderer::new);
        event.registerBlockEntityRenderer(Mistech.STALL_BE.get(), StallRenderer::new);
        event.registerBlockEntityRenderer(Mistech.GLASS_JAR_BE.get(), GlassJarRenderer::new);
        event.registerBlockEntityRenderer(Mistech.WIND_CHIMES_BE.get(), WindChimesRenderer::new);
        event.registerBlockEntityRenderer(Mistech.HERB_SPIRAL_BE.get(), HerbSpiralRenderer::new);
        event.registerBlockEntityRenderer(Mistech.BELL_PORTAL_BE.get(), BellPortalRenderer::new);
        event.registerBlockEntityRenderer(Mistech.WATER_WHEEL_BE.get(), WaterWheelRenderer::new);
        event.registerBlockEntityRenderer(Mistech.VIBE_LANTERN_BE.get(), VibeLanternRenderer::new);
        event.registerBlockEntityRenderer(Mistech.HARMONIC_TANK_BE.get(), HarmonicTankRenderer::new);
        event.registerBlockEntityRenderer(Mistech.STUMP_FURNACE_BE.get(), StumpFurnaceRenderer::new);
        event.registerBlockEntityRenderer(Mistech.COPPER_PIPE_BE.get(), CopperPipeRenderer::new);
    }

    @SubscribeEvent
    static void onRegisterLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(GnomeModel.LAYER, GnomeModel::createBodyLayer);
        event.registerLayerDefinition(GnomeModel.BAND_LAYER, GnomeModel::createBandLayer);
        event.registerLayerDefinition(GnomeModel.GARDENER_LAYER, GnomeModel::createGardenerLayer);
        event.registerLayerDefinition(GnomeClothesModel.HAT, GnomeClothesModel::hat);
        event.registerLayerDefinition(GnomeClothesModel.TUNIC, GnomeClothesModel::tunic);
        event.registerLayerDefinition(GnomeClothesModel.BOOTS, GnomeClothesModel::boots);
    }

    /** Roupas de gnomo desenhadas por cima do jogador (skin larga e fina). */
    @SubscribeEvent
    static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins()) {
            var renderer = event.getPlayerRenderer(skin);
            if (renderer != null) {
                renderer.addLayer(new GnomeClothesLayer(renderer, event.getEntityModels()));
            }
        }
    }

    /** Baseado e charuto: inclinados na mão e levados até a boca ao tragar. */
    @SubscribeEvent
    static void onClientExtensions(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) {
        event.registerItem(new SmokeHandExtension(), Mistech.JOINT.get(), Mistech.CIGAR.get());
        event.registerItem(new FluteHandExtension(), Mistech.FLUTE.get());
    }

    /** "mistech:vibe": usada pelo modelo do Pêndulo para trocar a cor do cristal. */
    @SubscribeEvent
    static void onRegisterRangeProperties(RegisterRangeSelectItemModelPropertyEvent event) {
        event.register(Identifier.fromNamespaceAndPath(Mistech.MODID, "vibe"), VibeProperty.MAP_CODEC);
    }

    /** "mistech:blend": cores da Mistura de Ervas e do Incenso de Mistura. */
    @SubscribeEvent
    static void onRegisterTints(RegisterColorHandlersEvent.ItemTintSources event) {
        event.register(Identifier.fromNamespaceAndPath(Mistech.MODID, "blend"), BlendTint.MAP_CODEC);
    }

    /** Vareta de mistura no Incensário pintada com as cores das ervas. */
    @SubscribeEvent
    static void onRegisterBlockTints(RegisterColorHandlersEvent.BlockTintSources event) {
        event.register(java.util.List.of(new HolderBlendTint(0), new HolderBlendTint(1), new HolderBlendTint(2)), Mistech.INCENSE_HOLDER.get());
        event.register(java.util.List.of(new KettleWaterTint()), Mistech.KETTLE.get(), Mistech.CAULDRON.get()); // água do bule com a cor do chá
        event.register(java.util.List.of(new CupTint()), Mistech.CUP.get()); // líquido da xícara colocada no chão
    }
}

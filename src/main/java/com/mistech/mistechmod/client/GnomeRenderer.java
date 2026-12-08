package com.mistech.mistechmod.client;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.gnome.GnomeEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

/** Gnomo (modelo e textura da V1). Só é desenhado para quem está com Visão: sem ela, nem sombra. */
public class GnomeRenderer extends MobRenderer<GnomeEntity, GnomeRenderState, GnomeModel> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Mistech.MODID, "textures/entity/gnome.png");
    /** Banda de Um Gnomo Só: o mesmo gnomo com os instrumentos no corpo (GnomeModel.createBandLayer) e a textura deles. */
    public static final Identifier BAND_TEXTURE = Identifier.fromNamespaceAndPath(Mistech.MODID, "textures/entity/band_gnome.png");
    /** Gnomo Jardineiro: cesto de ervas nas costas e pazinha na mão (GnomeModel.createGardenerLayer). */
    public static final Identifier GARDENER_TEXTURE = Identifier.fromNamespaceAndPath(Mistech.MODID, "textures/entity/gardener_gnome.png");
    private final Identifier texture;

    public GnomeRenderer(EntityRendererProvider.Context context) {
        this(context, GnomeModel.LAYER, TEXTURE);
    }

    public GnomeRenderer(EntityRendererProvider.Context context, net.minecraft.client.model.geom.ModelLayerLocation layer, Identifier texture) {
        super(context, new GnomeModel(context.bakeLayer(layer)), 0.3F);
        this.texture = texture;
    }

    @Override
    public boolean shouldRender(GnomeEntity entity, Frustum culler, double camX, double camY, double camZ) {
        var player = Minecraft.getInstance().player;
        return player != null && (entity instanceof com.mistech.mistechmod.gnome.BandGnomeEntity || entity instanceof com.mistech.mistechmod.gnome.GardenerGnomeEntity || com.mistech.mistechmod.gnome.GnomeSpawner.sees(player)) && super.shouldRender(entity, culler, camX, camY, camZ);
    }

    @Override
    public GnomeRenderState createRenderState() {
        return new GnomeRenderState();
    }

    @Override
    public void extractRenderState(GnomeEntity entity, GnomeRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.attackAnim = entity.getAttackAnim(partialTicks);
        state.dancing = entity.isDancing();
        state.tending = entity instanceof com.mistech.mistechmod.gnome.GardenerGnomeEntity g && g.isTending();
        state.basketHerbs = entity instanceof com.mistech.mistechmod.gnome.GardenerGnomeEntity g2 && g2.hasHarvest();
        state.worker = entity instanceof com.mistech.mistechmod.gnome.BandGnomeEntity || entity instanceof com.mistech.mistechmod.gnome.GardenerGnomeEntity; // sem cajado: as mãos são dos instrumentos
    }

    @Override
    public Identifier getTextureLocation(GnomeRenderState state) {
        return texture;
    }
}

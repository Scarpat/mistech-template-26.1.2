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

    public GnomeRenderer(EntityRendererProvider.Context context) {
        super(context, new GnomeModel(context.bakeLayer(GnomeModel.LAYER)), 0.3F);
    }

    @Override
    public boolean shouldRender(GnomeEntity entity, Frustum culler, double camX, double camY, double camZ) {
        var player = Minecraft.getInstance().player;
        return player != null && com.mistech.mistechmod.gnome.GnomeSpawner.sees(player) && super.shouldRender(entity, culler, camX, camY, camZ);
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
    }

    @Override
    public Identifier getTextureLocation(GnomeRenderState state) {
        return TEXTURE;
    }
}

package com.mistech.mistechmod.client;

import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import com.google.common.base.Suppliers;
import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.tuning.SingingBowlBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** O bastão da Tigela Tibetana: parado, deitado na borda; tocando, corre pela borda seguindo o mouse, em pé. */
public class SingingBowlRenderer implements BlockEntityRenderer<SingingBowlBlockEntity, SingingBowlRenderer.State> {
    private static final Supplier<ItemStack> MALLET = Suppliers.memoize(() -> {
        ItemStack s = new ItemStack(Items.STICK);
        s.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath(Mistech.MODID, "singing_bowl_mallet"));
        return s;
    });
    private final ItemModelResolver items;

    public SingingBowlRenderer(BlockEntityRendererProvider.Context context) {
        items = context.itemModelResolver();
    }

    public static class State extends BlockEntityRenderState {
        final ItemStackRenderState mallet = new ItemStackRenderState();
        boolean playing;
        float x, z, sinceStroke = 99;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(SingingBowlBlockEntity bowl, State state, float partial, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(bowl, state, partial, cameraPosition, breakProgress);
        items.updateForTopItem(state.mallet, MALLET.get(), ItemDisplayContext.NONE, bowl.getLevel(), null, 0);
        state.playing = GrindClient.isActiveAt(bowl.getBlockPos());
        float[] off = state.playing ? GrindClient.toolOffset(bowl.toolReach()) : new float[] {0, 0};
        state.x = off[0];
        state.z = off[1];
        state.sinceStroke = bowl.getLevel() == null ? 99 : bowl.getLevel().getGameTime() + partial - bowl.getLastStroke();
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        if (state.playing) {
            // em pé, encostado por dentro da borda, inclinado para fora
            float r = Mth.sqrt(state.x * state.x + state.z * state.z);
            pose.translate(0.5F + state.x, 3F / 16F, 0.5F + state.z);
            if (r > 0.001F) {
                pose.mulPose(Axis.of(new org.joml.Vector3f(state.z / r, 0, -state.x / r)).rotationDegrees(-15F));
            }
        } else {
            pose.translate(0.5F, 5.5F / 16F, 0.5F);
            pose.mulPose(Axis.YP.rotationDegrees(35F));
            pose.mulPose(Axis.ZP.rotationDegrees(80F)); // deitado atravessado sobre a boca da tigela
            pose.translate(0F, -0.3F, 0F);
        }
        float hum = state.sinceStroke < 10 ? Mth.sin(state.sinceStroke * 3F) * 0.004F * (10 - state.sinceStroke) : 0;
        pose.translate(hum, 0, 0);
        state.mallet.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}

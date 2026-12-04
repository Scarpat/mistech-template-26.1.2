package com.mistech.mistechmod.client;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.stall.GrinderBlockEntity;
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
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Moedor: a pedra de cima, a manivela e o cristal giram com o mouse; as ervas em volta encolhem e o po cresce no meio. */
public class GrinderRenderer implements BlockEntityRenderer<GrinderBlockEntity, GrinderRenderer.State> {
    private final ItemModelResolver items;

    public GrinderRenderer(BlockEntityRendererProvider.Context context) {
        items = context.itemModelResolver();
    }

    public static class State extends BlockEntityRenderState {
        final ItemStackRenderState top = new ItemStackRenderState(), powder = new ItemStackRenderState();
        final ItemStackRenderState[] herbs = {new ItemStackRenderState(), new ItemStackRenderState(), new ItemStackRenderState()};
        float angle, progress;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public void extractRenderState(GrinderBlockEntity be, State state, float partial, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(be, state, partial, cameraPosition, breakProgress);
        var level = be.getLevel();
        items.updateForTopItem(state.top, StallRenderer.TOP.get(), ItemDisplayContext.NONE, level, null, 0);
        for (int i = 0; i < 3; i++) {
            items.updateForTopItem(state.herbs[i], be.getHerbs().get(i), ItemDisplayContext.FIXED, level, null, 1 + i);
        }
        state.progress = be.getProgress() / (float) GrinderBlockEntity.STROKES;
        items.updateForTopItem(state.powder, state.progress > 0 ? be.result() : ItemStack.EMPTY, ItemDisplayContext.FIXED, level, null, 5);
        state.angle = 0;
        if (GrindClient.isActiveAt(be.getBlockPos())) {
            float[] o = GrindClient.toolOffset(1F);
            if (o[0] * o[0] + o[1] * o[1] > 0.01F) {
                state.angle = (float) -Mth.atan2(o[1], o[0]) * Mth.RAD_TO_DEG; // a manivela aponta para o mouse
            }
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5F, 0F, 8.5F / 16F);
        pose.mulPose(Axis.YP.rotationDegrees(state.angle));
        pose.pushPose();
        pose.translate(0F, 1F, 0F);
        pose.scale(2F, 2F, 2F);
        state.top.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
        float s = 0.3F * (1F - 0.85F * state.progress);
        for (int i = 0; i < 3; i++) {
            float a = (i + 1) * Mth.TWO_PI / 4F; // os tres lados que nao sao o da manivela
            flat(state.herbs[i], pose, collector, state.lightCoords, Mth.cos(a) * 0.24F, 12.1F / 16F + i * 0.003F, Mth.sin(a) * 0.22F, s);
        }
        flat(state.powder, pose, collector, state.lightCoords, 0F, 12.4F / 16F, 0F, 0.2F + 0.3F * state.progress);
        pose.popPose();
    }

    private static void flat(ItemStackRenderState item, PoseStack pose, SubmitNodeCollector collector, int light, float x, float y, float z, float scale) {
        if (item.isEmpty()) {
            return;
        }
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(Axis.XP.rotationDegrees(90F));
        pose.scale(scale, scale, scale);
        item.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}

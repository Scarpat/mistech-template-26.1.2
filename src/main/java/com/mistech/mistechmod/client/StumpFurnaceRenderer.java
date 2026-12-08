package com.mistech.mistechmod.client;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.harmony.StumpFurnaceBlock;
import com.mistech.mistechmod.harmony.StumpFurnaceBlockEntity;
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
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;

/** Fornalha-Tronco: o que está cozinhando aparece dentro da boca, atrás da grade; o que ficou pronto, no degrau. */
public class StumpFurnaceRenderer implements BlockEntityRenderer<StumpFurnaceBlockEntity, StumpFurnaceRenderer.State> {
    private final ItemModelResolver items;

    public StumpFurnaceRenderer(BlockEntityRendererProvider.Context context) {
        items = context.itemModelResolver();
    }

    public static class State extends BlockEntityRenderState {
        final ItemStackRenderState input = new ItemStackRenderState(), output = new ItemStackRenderState();
        float yaw;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(StumpFurnaceBlockEntity be, State state, float partial, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(be, state, partial, cameraPosition, breakProgress);
        var level = be.getLevel();
        state.yaw = be.getBlockState().getValue(StumpFurnaceBlock.FACING).toYRot();
        items.updateForTopItem(state.input, be.getInput(), ItemDisplayContext.FIXED, level, null, 0);
        items.updateForTopItem(state.output, be.getOutput(), ItemDisplayContext.FIXED, level, null, 1);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5F, 0F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(180F - state.yaw)); // modelo olha para o norte (-Z)
        pose.translate(-0.5F, 0F, -0.5F);
        if (!state.input.isEmpty()) { // em pé, dentro da boca (x 5..11, y 3..10), atrás da grade
            pose.pushPose();
            pose.translate(8F / 16F, 6F / 16F, 4.3F / 16F);
            pose.scale(0.3F, 0.3F, 0.3F);
            state.input.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        if (!state.output.isEmpty()) { // em pé no degrau de tijolo de barro, na frente da boca
            pose.pushPose();
            pose.translate(8F / 16F, 5F / 16F, 0.6F / 16F);
            pose.scale(0.25F, 0.25F, 0.25F);
            state.output.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        pose.popPose();
    }
}

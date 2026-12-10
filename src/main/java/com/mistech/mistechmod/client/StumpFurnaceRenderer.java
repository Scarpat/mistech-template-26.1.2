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

/**
 * Fornalha-Tronco: o que está cozinhando aparece dentro da boca, atrás da grade; o que ficou pronto, no degrau.
 * Em dissonância o bloco não desenha nada (blockstate aponta para stump_furnace_hidden) e a fornalha inteira é
 * desenhada aqui, tremendo.
 */
public class StumpFurnaceRenderer implements BlockEntityRenderer<StumpFurnaceBlockEntity, StumpFurnaceRenderer.State> {
    /** [estágio][0 apagada sem runa, 1 com runa, 2 com runa acesa]: modelos dissonantes (stump_furnace*_s{k}_d). */
    private static final java.util.function.Supplier<net.minecraft.world.item.ItemStack[][]> BODY = com.google.common.base.Suppliers.memoize(() -> {
        String[] base = {"stump_furnace", "stump_furnace_rune", "stump_furnace_rune_lit"};
        net.minecraft.world.item.ItemStack[][] out = new net.minecraft.world.item.ItemStack[4][3];
        for (int k = 0; k < 4; k++) {
            for (int v = 0; v < 3; v++) {
                net.minecraft.world.item.ItemStack st = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STICK);
                st.set(net.minecraft.core.component.DataComponents.ITEM_MODEL,
                        net.minecraft.resources.Identifier.fromNamespaceAndPath(com.mistech.mistechmod.Mistech.MODID, base[v] + "_s" + k + "_d"));
                out[k][v] = st;
            }
        }
        return out;
    });
    private final ItemModelResolver items;

    public StumpFurnaceRenderer(BlockEntityRendererProvider.Context context) {
        items = context.itemModelResolver();
    }

    public static class State extends BlockEntityRenderState {
        final ItemStackRenderState input = new ItemStackRenderState(), output = new ItemStackRenderState(), body = new ItemStackRenderState();
        float yaw, time;
        boolean dissonant;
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
        var bs = be.getBlockState();
        state.yaw = bs.getValue(StumpFurnaceBlock.FACING).toYRot();
        state.dissonant = bs.getValue(StumpFurnaceBlock.DISSONANT);
        state.time = level == null ? 0 : level.getGameTime() + partial;
        if (state.dissonant) {
            int v = !bs.getValue(StumpFurnaceBlock.RUNE) ? 0 : bs.getValue(StumpFurnaceBlock.LIT) ? 2 : 1;
            items.updateForTopItem(state.body, BODY.get()[bs.getValue(StumpFurnaceBlock.STAGE)][v], ItemDisplayContext.NONE, level, null, 2);
        }
        items.updateForTopItem(state.input, be.getInput(), ItemDisplayContext.FIXED, level, null, 0);
        items.updateForTopItem(state.output, be.getOutput(), ItemDisplayContext.FIXED, level, null, 1);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5F, 0F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(180F - state.yaw)); // modelo olha para o norte (-Z)
        pose.translate(-0.5F, 0F, -0.5F);
        if (state.dissonant) {
            float[] j = com.mistech.mistechmod.harmony.Tuning.tremble(state.time, state.blockPos);
            pose.translate(j[0], 0F, j[1]);
            pose.pushPose();
            pose.translate(0.5F, 0.5F, 0.5F); // o modelo de item é desenhado centrado
            state.body.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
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

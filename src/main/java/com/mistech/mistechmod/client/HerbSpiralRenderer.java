package com.mistech.mistechmod.client;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.herb.HerbSpiralBlock;
import com.mistech.mistechmod.herb.HerbSpiralBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;

/** Canteiro da Espiral de Ervas: as plantas (qualquer bloco de planta, na idade certa) em meia escala; caule maduro mostra o fruto. */
public class HerbSpiralRenderer implements BlockEntityRenderer<HerbSpiralBlockEntity, HerbSpiralRenderer.State> {
    private static final BlockDisplayContext CONTEXT = BlockDisplayContext.create();
    private final BlockModelResolver blocks;

    public HerbSpiralRenderer(BlockEntityRendererProvider.Context context) {
        blocks = context.blockModelResolver();
    }

    public static class State extends BlockEntityRenderState {
        final BlockModelRenderState[] herbs = new BlockModelRenderState[HerbSpiralBlockEntity.SLOTS];
        final BlockModelRenderState[] fruits = new BlockModelRenderState[HerbSpiralBlockEntity.SLOTS];
        final float[][] at = new float[HerbSpiralBlockEntity.SLOTS][];
        int light;

        State() {
            for (int i = 0; i < herbs.length; i++) {
                herbs[i] = new BlockModelRenderState();
                fruits[i] = new BlockModelRenderState();
            }
        }
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true; // as ervas altas passam do bloco
    }

    @Override
    public void extractRenderState(HerbSpiralBlockEntity be, State state, float partial, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(be, state, partial, cameraPosition, breakProgress);
        int part = be.getBlockState().getValue(HerbSpiralBlock.PART);
        // a luz de dentro do canteiro pode vir apagada; a de cima é a que a erva recebe
        state.light = be.getLevel() != null ? LevelRenderer.getLightCoords(be.getLevel(), be.getBlockPos().above()) : state.lightCoords;
        for (int s = 0; s < HerbSpiralBlockEntity.SLOTS; s++) {
            state.herbs[s].clear();
            state.fruits[s].clear();
            net.minecraft.world.level.block.state.BlockState plant = be.plant(s);
            if (plant != null && part < HerbSpiralBlock.CENTER) {
                blocks.update(state.herbs[s], plant, CONTEXT);
                state.at[s] = HerbSpiralBlock.slotPos(part, s);
                net.minecraft.world.item.Item fruit = be.fruitShown(s);
                if (fruit instanceof net.minecraft.world.item.BlockItem bi) { // caule maduro: o fruto ao lado, pequeno
                    blocks.update(state.fruits[s], bi.getBlock().defaultBlockState(), CONTEXT);
                }
            }
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        for (int s = 0; s < state.herbs.length; s++) {
            if (state.herbs[s].isEmpty()) {
                continue;
            }
            float[] p = state.at[s];
            pose.pushPose();
            pose.translate(p[0], p[1], p[2]);
            pose.scale(0.5F, 0.5F, 0.5F);
            pose.translate(-0.5F, 0F, -0.5F);
            state.herbs[s].submit(pose, collector, state.light, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
            if (!state.fruits[s].isEmpty()) {
                pose.pushPose();
                pose.translate(p[0] + 0.08F, p[1], p[2] + 0.08F);
                pose.scale(0.22F, 0.22F, 0.22F);
                state.fruits[s].submit(pose, collector, state.light, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
            }
        }
    }
}

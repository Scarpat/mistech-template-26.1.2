package com.mistech.mistechmod.client;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.tea.KettleBlockEntity;
import com.mistech.mistechmod.tea.TeaIngredients;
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

/**
 * Dentro do Bule: os ingredientes boiando e girando devagar na água (somem aos poucos enquanto o chá é mexido)
 * e a colher de pau, encostada na borda ou seguindo o mouse no modo de mexer. A água em si é do modelo do bloco.
 */
public class KettleRenderer implements BlockEntityRenderer<KettleBlockEntity, KettleRenderer.State> {
    /** Preguiçoso: criar ItemStack na carga da classe (durante o reload de recursos) trava o jogo na tela preta. */
    private static final java.util.function.Supplier<ItemStack> SPOON = com.google.common.base.Suppliers.memoize(() -> modelStack("kettle_spoon"));
    private final ItemModelResolver itemModelResolver;

    public KettleRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    /** Pilha que só serve para desenhar um modelo de item do mod (sem registrar item). */
    static ItemStack modelStack(String model) {
        ItemStack s = new ItemStack(Items.STICK);
        s.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath(Mistech.MODID, model));
        return s;
    }

    public static class State extends BlockEntityRenderState {
        List<ItemStackRenderState> floating = List.of();
        ItemStackRenderState spoon = new ItemStackRenderState();
        float surface, progress, time, toolX, toolZ, reach = 0.1F;
        boolean stirring, hasWater;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(KettleBlockEntity kettle, State state, float partialTicks, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(kettle, state, partialTicks, cameraPosition, breakProgress);
        int seed = (int) kettle.getBlockPos().asLong();
        state.floating = new ArrayList<>();
        if (!kettle.isBrewed()) {
            for (int i : kettle.getIngredients()) {
                ItemStackRenderState item = new ItemStackRenderState();
                itemModelResolver.updateForTopItem(item, TeaIngredients.icon(i), ItemDisplayContext.FIXED, kettle.getLevel(), null, seed + i);
                state.floating.add(item);
            }
        }
        state.hasWater = kettle.getWater() > 0;
        state.surface = kettle.workSurfaceY();
        state.progress = kettle.getProgress() / (float) KettleBlockEntity.STROKES;
        state.time = kettle.getLevel() == null ? 0 : (kettle.getLevel().getGameTime() % 24000) + partialTicks;
        state.stirring = GrindClient.isActiveAt(kettle.getBlockPos());
        state.reach = kettle.toolReach();
        float[] off = state.stirring ? GrindClient.toolOffset(state.reach) : new float[]{0, 0};
        state.toolX = off[0];
        state.toolZ = off[1];
        state.spoon = new ItemStackRenderState();
        itemModelResolver.updateForTopItem(state.spoon, SPOON.get(), ItemDisplayContext.FIXED, kettle.getLevel(), null, seed + 11);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.hasWater) {
            float scale = 0.22F * (1F - 0.8F * state.progress);
            for (int i = 0; i < state.floating.size(); i++) {
                float a = state.time * 0.02F + i * Mth.TWO_PI / state.floating.size();
                pose.pushPose();
                pose.translate(0.5F + Mth.cos(a) * 0.09F, state.surface + 0.005F + i * 0.002F, 0.5F + Mth.sin(a) * 0.09F);
                pose.mulPose(Axis.YP.rotation(-a));
                pose.mulPose(Axis.XP.rotationDegrees(90F)); // deitado na água
                pose.scale(scale, scale, scale);
                state.floating.get(i).submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
            }
        }
        if (!state.spoon.isEmpty()) {
            // colher (models/block/kettle_spoon.json): gira em torno da concha, que fica logo abaixo da água
            float bowl = 0.5F / 16F;
            pose.pushPose();
            pose.translate(0.5F + state.toolX, state.surface - 1F / 16F, 0.5F + state.toolZ);
            if (state.stirring) {
                float r = Mth.sqrt(state.toolX * state.toolX + state.toolZ * state.toolZ);
                if (r > 0.001F) {
                    pose.mulPose(Axis.of(new org.joml.Vector3f(state.toolZ / r, 0, -state.toolX / r)).rotationDegrees(r / state.reach * 16F));
                }
            } else {
                pose.mulPose(Axis.XP.rotationDegrees(18F));
            }
            pose.translate(0F, 0.5F - bowl, 0F);
            state.spoon.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }
}

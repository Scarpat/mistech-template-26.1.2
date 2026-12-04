package com.mistech.mistechmod.client;

import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.vibe.WindChimesBlock;
import com.mistech.mistechmod.vibe.WindChimesBlockEntity;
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

/** Sinos de Vento: os 4 tubos e o badalo balançam pendurados, cada um no seu ritmo; muito mais com chuva e trovoada. */
public class WindChimesRenderer implements BlockEntityRenderer<WindChimesBlockEntity, WindChimesRenderer.State> {
    /** Pontos de onde cada peça pende (em 1/16 de bloco): 4 tubos nos cantos e o badalo no meio. */
    private static final float[][] PIVOTS = {{5.5F, 5.5F}, {10.5F, 5.5F}, {5.5F, 10.5F}, {10.5F, 10.5F}, {8F, 8F}};
    private static final Supplier<ItemStack[]> PARTS = com.google.common.base.Suppliers.memoize(() -> new ItemStack[] {
            part("wind_chime_tube_0"), part("wind_chime_tube_1"), part("wind_chime_tube_2"), part("wind_chime_tube_3"),
            part("wind_chime_clapper")});

    private final ItemModelResolver items;

    public WindChimesRenderer(BlockEntityRendererProvider.Context context) {
        items = context.itemModelResolver();
    }

    private static ItemStack part(String model) {
        ItemStack s = new ItemStack(Items.STICK);
        s.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath(Mistech.MODID, model));
        return s;
    }

    public static class State extends BlockEntityRenderState {
        final ItemStackRenderState[] parts = new ItemStackRenderState[PIVOTS.length];
        float time, amp;

        State() {
            for (int i = 0; i < parts.length; i++) {
                parts[i] = new ItemStackRenderState();
            }
        }
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(WindChimesBlockEntity be, State state, float partial, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(be, state, partial, cameraPosition, breakProgress);
        var level = be.getLevel();
        ItemStack[] parts = PARTS.get();
        for (int i = 0; i < parts.length; i++) {
            items.updateForTopItem(state.parts[i], parts[i], ItemDisplayContext.NONE, level, null, i);
        }
        state.time = level == null ? 0 : level.getGameTime() + partial;
        state.amp = level == null ? 0 : WindChimesBlock.swing(level, be.getBlockPos());
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        for (int i = 0; i < PIVOTS.length; i++) {
            float t = state.time * 0.11F + i * 1.9F; // cada peça com sua fase, pra não balançarem juntas
            pose.pushPose();
            pose.translate(PIVOTS[i][0] / 16F, 14F / 16F, PIVOTS[i][1] / 16F);
            pose.mulPose(Axis.XP.rotationDegrees(state.amp * Mth.sin(t)));
            pose.mulPose(Axis.ZP.rotationDegrees(state.amp * 0.7F * Mth.cos(t * 0.8F + 1.3F)));
            state.parts[i].submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }
}

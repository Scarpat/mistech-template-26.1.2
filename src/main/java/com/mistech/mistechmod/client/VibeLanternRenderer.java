package com.mistech.mistechmod.client;

import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.harmony.VibeLanternBlock;
import com.mistech.mistechmod.harmony.VibeLanternBlockEntity;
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

/** Cristal da Lamparina: flutua e gira dentro da redoma; brilha e gira mais rápido quanto mais carga. */
public class VibeLanternRenderer implements BlockEntityRenderer<VibeLanternBlockEntity, VibeLanternRenderer.State> {
    /** Cristal por estágio do cobre (mais apagado) e dissonância (vermelho, falhando). */
    private static final Supplier<ItemStack[][]> CRYSTALS = com.google.common.base.Suppliers.memoize(() -> {
        ItemStack[][] out = new ItemStack[4][2];
        for (int k = 0; k < 4; k++) {
            for (int d = 0; d < 2; d++) {
                ItemStack s = new ItemStack(Items.STICK);
                String model = k == 0 && d == 0 ? "vibe_lantern_crystal" : "vibe_lantern_crystal_s" + k + (d == 1 ? "_d" : "");
                s.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath(Mistech.MODID, model));
                out[k][d] = s;
            }
        }
        return out;
    });
    private final ItemModelResolver items;

    public VibeLanternRenderer(BlockEntityRendererProvider.Context context) {
        items = context.itemModelResolver();
    }

    public static class State extends BlockEntityRenderState {
        final ItemStackRenderState crystal = new ItemStackRenderState();
        float time;
        int charge;
        boolean dissonant;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(VibeLanternBlockEntity be, State state, float partial, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(be, state, partial, cameraPosition, breakProgress);
        var level = be.getLevel();
        var bs = be.getBlockState();
        state.dissonant = bs.getValue(VibeLanternBlock.DISSONANT);
        items.updateForTopItem(state.crystal, CRYSTALS.get()[bs.getValue(VibeLanternBlock.STAGE)][state.dissonant ? 1 : 0],
                ItemDisplayContext.NONE, level, null, 0);
        state.time = level == null ? 0 : level.getGameTime() + partial;
        state.charge = be.getBlockState().getValue(VibeLanternBlock.CHARGE);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        float speed = 0.5F + state.charge * 1.2F;
        pose.pushPose();
        pose.translate(0.5F, 0.5F + 0.03F * Mth.sin(state.time * 0.08F), 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(state.time * speed % 360F));
        if (state.dissonant) { // bamboleia torto
            pose.mulPose(Axis.ZP.rotationDegrees(7F * Mth.sin(state.time * 0.9F) + 3F * Mth.sin(state.time * 2.3F)));
            pose.mulPose(Axis.XP.rotationDegrees(5F * Mth.cos(state.time * 1.3F)));
        }
        // sem carga o cristal fica apagado (luz do lugar); com carga ele acende por dentro
        int light = state.lightCoords;
        if (state.charge > 0) {
            int block = Math.max((light >> 4) & 0xF, 3 + state.charge * 3);
            light = (light & 0xFFF00000) | (block << 4);
        }
        state.crystal.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}

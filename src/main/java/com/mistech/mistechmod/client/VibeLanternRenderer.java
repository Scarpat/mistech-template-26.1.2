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
    private static final Supplier<ItemStack> CRYSTAL = com.google.common.base.Suppliers.memoize(() -> {
        ItemStack s = new ItemStack(Items.STICK);
        s.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath(Mistech.MODID, "vibe_lantern_crystal"));
        return s;
    });
    private final ItemModelResolver items;

    public VibeLanternRenderer(BlockEntityRendererProvider.Context context) {
        items = context.itemModelResolver();
    }

    public static class State extends BlockEntityRenderState {
        final ItemStackRenderState crystal = new ItemStackRenderState();
        float time;
        int charge;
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
        items.updateForTopItem(state.crystal, CRYSTAL.get(), ItemDisplayContext.NONE, level, null, 0);
        state.time = level == null ? 0 : level.getGameTime() + partial;
        state.charge = be.getBlockState().getValue(VibeLanternBlock.CHARGE);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        float speed = 0.5F + state.charge * 1.2F;
        pose.pushPose();
        pose.translate(0.5F, 0.5F + 0.03F * Mth.sin(state.time * 0.08F), 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(state.time * speed % 360F));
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

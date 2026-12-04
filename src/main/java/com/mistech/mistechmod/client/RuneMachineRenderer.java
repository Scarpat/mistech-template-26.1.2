package com.mistech.mistechmod.client;

import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.machine.RuneMachineBlock;
import com.mistech.mistechmod.machine.RuneMachineBlockEntity;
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
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Chaleira Rúnica: ervas flutuam sobre a tampa, xícaras do lado, chás prontos na frente e 4 pontinhos de carga.
 */
public class RuneMachineRenderer implements BlockEntityRenderer<RuneMachineBlockEntity, RuneMachineRenderer.State> {
    private static final Supplier<ItemStack> PIP_WATER = marker("rune_pip_water");
    private final ItemModelResolver itemModelResolver;

    private static Supplier<ItemStack> marker(String name) {
        return com.google.common.base.Suppliers.memoize(() -> {
            ItemStack s = new ItemStack(net.minecraft.world.item.Items.STICK);
            s.set(net.minecraft.core.component.DataComponents.ITEM_MODEL, net.minecraft.resources.Identifier.fromNamespaceAndPath(Mistech.MODID, name));
            return s;
        });
    }

    public RuneMachineRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    public static class State extends BlockEntityRenderState {
        boolean active;
        float time, yaw;
        int charge, inCount, vesselCount, outCount;
        ItemStackRenderState pip = new ItemStackRenderState();
        ItemStackRenderState in = new ItemStackRenderState();
        ItemStackRenderState vessel = new ItemStackRenderState();
        ItemStackRenderState out = new ItemStackRenderState();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true; // as pás passam do bloco
    }

    @Override
    public void extractRenderState(RuneMachineBlockEntity be, State state, float partialTicks, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTicks, cameraPosition, breakProgress);
        var level = be.getLevel();
        state.active = be.getBlockState().getValue(RuneMachineBlock.ACTIVE);
        state.yaw = be.getBlockState().getValue(RuneMachineBlock.FACING).toYRot();
        state.time = level == null ? 0 : level.getGameTime() + partialTicks;
        state.charge = be.getCharge();
        var items = be.getItems();
        state.inCount = items.get(0).getCount();
        state.vesselCount = items.get(1).getCount();
        state.outCount = items.get(2).getCount();
        itemModelResolver.updateForTopItem(state.in, items.get(0), ItemDisplayContext.FIXED, level, null, 1);
        itemModelResolver.updateForTopItem(state.vessel, items.get(1), ItemDisplayContext.FIXED, level, null, 2);
        itemModelResolver.updateForTopItem(state.out, items.get(2), ItemDisplayContext.FIXED, level, null, 3);
        itemModelResolver.updateForTopItem(state.pip, PIP_WATER.get(), ItemDisplayContext.NONE, level, null, 4);
    }

    private static int copies(int count) {
        return count <= 0 ? 0 : count < 8 ? 1 : count < 32 ? 2 : 3;
    }

    private void item(ItemStackRenderState item, PoseStack pose, SubmitNodeCollector collector, int light,
                      float x, float y, float z, float scale, float spin) {
        if (item.isEmpty()) {
            return;
        }
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(Axis.YP.rotationDegrees(spin));
        pose.scale(scale, scale, scale);
        item.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5F, 0F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(-state.yaw)); // +Z = frente da máquina
        int light = state.lightCoords;
            // ervas flutuando sobre a tampa, girando devagar
            int n = copies(state.inCount);
            for (int i = 0; i < n; i++) {
                float a = state.time * 0.04F + i * Mth.TWO_PI / n;
                item(state.in, pose, collector, light, Mth.cos(a) * 0.22F, 1.0F + 0.04F * Mth.sin(state.time * 0.1F + i), Mth.sin(a) * 0.22F,
                        0.28F, -a * Mth.RAD_TO_DEG);
            }
            // xícaras ou frascos ao lado, chás prontos na frente
            for (int i = 0; i < copies(state.vesselCount); i++) {
                item(state.vessel, pose, collector, light, -0.4F + i * 0.012F, 0.15F + i * 0.05F, -0.05F + i * 0.06F, 0.3F, 90F);
            }
            for (int i = 0; i < Math.min(3, state.outCount); i++) {
                item(state.out, pose, collector, light, -0.16F + i * 0.16F, 0.15F, 0.42F, 0.3F, 0F);
            }
            pips(state, pose, collector, 0F, 0.27F, 0.33F, false);
        pose.popPose();
    }

    /** 4 pontinhos de cristal na frente: acesos conforme a carga (cada um = 64 de 256). */
    private void pips(State state, PoseStack pose, SubmitNodeCollector collector, float x, float y, float z, boolean vertical) {
        for (int i = 0; i < 4; i++) {
            boolean lit = state.charge > i * 64;
            float px = vertical ? x : x - 0.12F + i * 0.08F, py = vertical ? y + i * 0.065F : y;
            pose.pushPose();
            pose.translate(px, py, z);
            pose.scale(lit ? 0.5F : 0.4F, lit ? 0.5F : 0.4F, 0.5F);
            state.pip.submit(pose, collector, lit ? LightCoordsUtil.FULL_BRIGHT : LightCoordsUtil.pack(1, 1), OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }
}

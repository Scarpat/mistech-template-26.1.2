package com.mistech.mistechmod.client;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.ritual.CarvingBlockEntity;
import com.mistech.mistechmod.ritual.TotemDesign;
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
 * Na face da tora em entalhe: os sulcos já feitos (escuros, ligando os pontos do mesmo traço), o desenho que falta
 * em pontinhos claros, o alvo verde no próximo ponto e, entalhando, a faca seguindo o mouse.
 */
public class CarvingRenderer implements BlockEntityRenderer<CarvingBlockEntity, CarvingRenderer.State> {
    private static final java.util.function.Supplier<ItemStack> DOT = marker("carve_dot");
    private static final java.util.function.Supplier<ItemStack> SKETCH = marker("carve_sketch");
    private static final java.util.function.Supplier<ItemStack> TARGET = marker("roll_target");
    private static final java.util.function.Supplier<ItemStack> POINT = marker("roll_cursor");
    private static final java.util.function.Supplier<ItemStack> KNIFE = com.google.common.base.Suppliers.memoize(() -> new ItemStack(Mistech.KNIFE.get()));
    private static final float PX = 1F / 16F;
    private final ItemModelResolver itemModelResolver;

    private static java.util.function.Supplier<ItemStack> marker(String name) {
        return com.google.common.base.Suppliers.memoize(() -> {
            ItemStack s = new ItemStack(net.minecraft.world.item.Items.STICK);
            s.set(net.minecraft.core.component.DataComponents.ITEM_MODEL, net.minecraft.resources.Identifier.fromNamespaceAndPath(Mistech.MODID, name));
            return s;
        });
    }

    public CarvingRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    public static class State extends BlockEntityRenderState {
        float yaw;
        int faceLight;                      // luz do lado de fora da face (o bloco em si é escuro por dentro)
        List<float[]> carved = List.of();   // posições (em pixels da face) dos sulcos
        List<float[]> sketch = List.of();   // pontos que faltam
        float @Nullable [] next;
        boolean active;
        float cursorX, cursorY, time;
        ItemStackRenderState dot = new ItemStackRenderState();
        ItemStackRenderState light = new ItemStackRenderState();
        ItemStackRenderState target = new ItemStackRenderState();
        ItemStackRenderState knife = new ItemStackRenderState();
        ItemStackRenderState point = new ItemStackRenderState();
        List<ItemStackRenderState> animals = new ArrayList<>();
        int selected;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CarvingBlockEntity be, State state, float partialTicks, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTicks, cameraPosition, breakProgress);
        state.yaw = be.facing().toYRot();
        state.faceLight = be.getLevel() == null ? state.lightCoords
                : net.minecraft.client.renderer.LevelRenderer.getLightCoords(be.getLevel(), be.getBlockPos().relative(be.facing()));
        TotemDesign d = be.getDesign();
        int[][] pts = d.points();
        int done = Math.min(be.getProgress(), pts.length);
        List<float[]> carved = new ArrayList<>();
        for (int i = 0; i < done; i++) {
            carved.add(new float[]{pts[i][0], pts[i][1]});
            if (d.joinedToPrevious(i)) { // sulco do ponto anterior até este, de meio em meio pixel
                float dx = pts[i][0] - pts[i - 1][0], dy = pts[i][1] - pts[i - 1][1];
                int steps = (int) Math.ceil(Math.max(Math.abs(dx), Math.abs(dy)) * 2);
                for (int s = 1; s < steps; s++) {
                    carved.add(new float[]{pts[i - 1][0] + dx * s / steps, pts[i - 1][1] + dy * s / steps});
                }
            }
        }
        state.carved = carved;
        List<float[]> sketch = new ArrayList<>();
        for (int i = done + 1; i < pts.length; i++) {
            sketch.add(new float[]{pts[i][0], pts[i][1]});
        }
        state.sketch = sketch;
        state.next = done < pts.length ? new float[]{pts[done][0], pts[done][1]} : null;
        state.active = GrindClient.isActiveAt(be.getBlockPos());
        state.cursorX = GrindClient.cursorX();
        state.cursorY = GrindClient.cursorY();
        state.time = be.getLevel() == null ? 0 : be.getLevel().getGameTime() + partialTicks;
        itemModelResolver.updateForTopItem(state.dot, DOT.get(), ItemDisplayContext.FIXED, be.getLevel(), null, 0);
        itemModelResolver.updateForTopItem(state.light, SKETCH.get(), ItemDisplayContext.FIXED, be.getLevel(), null, 1);
        itemModelResolver.updateForTopItem(state.target, TARGET.get(), ItemDisplayContext.FIXED, be.getLevel(), null, 2);
        itemModelResolver.updateForTopItem(state.knife, KNIFE.get(), ItemDisplayContext.FIXED, be.getLevel(), null, 3);
        itemModelResolver.updateForTopItem(state.point, POINT.get(), ItemDisplayContext.FIXED, be.getLevel(), null, 4);
        state.selected = d.ordinal();
        state.animals = new ArrayList<>();
        if (state.active) {
            for (TotemDesign t : TotemDesign.values()) {
                ItemStack icon = new ItemStack(Mistech.TOTEM_ITEM.get());
                icon.set(net.minecraft.core.component.DataComponents.BLOCK_STATE,
                        net.minecraft.world.item.component.BlockItemStateProperties.EMPTY.with(com.mistech.mistechmod.ritual.TotemBlock.ANIMAL, t));
                ItemStackRenderState r = new ItemStackRenderState();
                itemModelResolver.updateForTopItem(r, icon, ItemDisplayContext.FIXED, be.getLevel(), null, 30 + t.ordinal());
                state.animals.add(r);
            }
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5F, 0F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(-state.yaw)); // a face entalhada fica em +Z
        for (float[] p : state.carved) {
            onFace(state.dot, pose, collector, state.faceLight, (p[0] + 0.5F) * PX, (p[1] + 0.5F) * PX, 1.4F * PX, 0.004F);
        }
        for (float[] p : state.sketch) {
            onFace(state.light, pose, collector, state.faceLight, (p[0] + 0.5F) * PX, (p[1] + 0.5F) * PX, 0.8F * PX, 0.003F);
        }
        if (state.next != null) {
            float pulse = 1F + 0.15F * Mth.sin(state.time * 0.35F);
            onFace(state.target, pose, collector, LightCoordsUtil.FULL_BRIGHT, (state.next[0] + 0.5F) * PX, (state.next[1] + 0.5F) * PX,
                    4F * PX * pulse, 0.005F);
        }
        if (state.active) {
            // seletor de animais à esquerda da tora: o escolhido com o alvo em volta
            int n = state.animals.size();
            for (int i = 0; i < n; i++) {
                float su = (GrindClient.SELECTOR_X + 1F) / 2F, sv = (GrindClient.selectorY(i, n) + 1F) / 2F;
                onFace(state.animals.get(i), pose, collector, state.faceLight, su, sv, 0.16F, 0.05F);
                if (i == state.selected) {
                    onFace(state.target, pose, collector, LightCoordsUtil.FULL_BRIGHT, su, sv, 0.24F, 0.02F);
                }
            }
            // a bolinha amarela é a ponta da faca: exatamente onde o clique conta; a faca fica logo abaixo dela
            float u = (state.cursorX + 1F) / 2F, v = (state.cursorY + 1F) / 2F;
            // o ícone da faca aparece espelhado na face: a ponta da lâmina fica no canto de cima à esquerda,
            // a 6,5 px do centro em x e y do ícone (tamanho 0,3) -> centro da faca 0,122 à direita e abaixo do cursor
            float tip = 6.5F / 16F * 0.3F;
            onFace(state.knife, pose, collector, state.faceLight, u + tip, v + tip, 0.3F, 0.03F);
            onFace(state.point, pose, collector, LightCoordsUtil.FULL_BRIGHT, u, v, 1.6F * PX, 0.07F); // por cima de tudo
        }
        pose.popPose();
    }

    /** Um ícone 2D colado na face (+Z), centrado no ponto (u, v) da face: u para a direita, v para baixo, 0..1. */
    private static void onFace(ItemStackRenderState item, PoseStack pose, SubmitNodeCollector collector, int light,
                               float u, float v, float size, float lift) {
        if (item.isEmpty()) {
            return;
        }
        pose.pushPose();
        pose.translate(u - 0.5F, 1F - v, 0.5F + lift);
        pose.scale(size, size, size);
        item.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}

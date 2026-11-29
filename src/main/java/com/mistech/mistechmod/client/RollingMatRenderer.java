package com.mistech.mistechmod.client;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.smoke.RollingMatBlockEntity;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.Vec3;

/**
 * Em cima da Esteira de Bolar: o invólucro estendido, o recheio em montinhos sobre ele e, enrolando,
 * o rolinho (o ícone 2D do baseado/charuto deitado). Segurando a ponta, o rolinho acompanha o mouse da ponta
 * da esquerda até a da direita e o papel atrás dele some (está enrolado). Tudo virado de frente para quem bola.
 */
public class RollingMatRenderer implements BlockEntityRenderer<RollingMatBlockEntity, RollingMatRenderer.State> {
    private static final float SHEET = 0.62F;      // tamanho do invólucro estendido
    private static final float HALF = SHEET / 2F;
    private static final float TOP = 1F / 16F;     // superfície da esteira
    /** Guias do modo de bolar (só modelos de item, sem item registrado): a mão, o alvo e as setas. */
    private static final java.util.function.Supplier<ItemStack> HAND = marker("roll_cursor");
    private static final java.util.function.Supplier<ItemStack> TARGET = marker("roll_target");
    private static final java.util.function.Supplier<ItemStack> ARROW = marker("roll_arrow");
    private final ItemModelResolver itemModelResolver;

    private static java.util.function.Supplier<ItemStack> marker(String name) {
        return com.google.common.base.Suppliers.memoize(() -> {
            ItemStack s = new ItemStack(net.minecraft.world.item.Items.STICK);
            s.set(net.minecraft.core.component.DataComponents.ITEM_MODEL, net.minecraft.resources.Identifier.fromNamespaceAndPath(Mistech.MODID, name));
            return s;
        });
    }

    public RollingMatRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    public static class State extends BlockEntityRenderState {
        ItemStackRenderState wrapper = new ItemStackRenderState();
        List<ItemStackRenderState> filling = List.of();
        ItemStackRenderState result = new ItemStackRenderState();
        float progress;
        float yaw;
        float rollZ = -HALF;                        // onde está o rolinho: -HALF (esquerda) .. HALF (direita)
        boolean showRoll;
        boolean active, dragging, onSpot;
        float handX, handZ, time;
        ItemStackRenderState hand = new ItemStackRenderState();
        ItemStackRenderState target = new ItemStackRenderState();
        ItemStackRenderState arrow = new ItemStackRenderState();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(RollingMatBlockEntity mat, State state, float partialTicks, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(mat, state, partialTicks, cameraPosition, breakProgress);
        int seed = (int) mat.getBlockPos().asLong();
        state.wrapper = new ItemStackRenderState();
        itemModelResolver.updateForTopItem(state.wrapper, mat.getWrapper(), ItemDisplayContext.FIXED, mat.getLevel(), null, seed);
        state.filling = new ArrayList<>();
        for (int i : mat.getFilling()) {
            ItemStackRenderState pile = new ItemStackRenderState();
            if (i >= 0 && i < Mistech.HERBS.size()) {
                itemModelResolver.updateForTopItem(pile, new ItemStack(Mistech.HERBS.get(i).ground().get()), ItemDisplayContext.FIXED,
                        mat.getLevel(), null, seed + 1 + i);
            }
            state.filling.add(pile);
        }
        state.progress = mat.getProgress() / (float) RollingMatBlockEntity.STROKES;
        boolean active = GrindClient.isActiveAt(mat.getBlockPos());
        // bolando: exatamente de frente para a câmera, para a mão seguir o mouse na tela
        state.yaw = active ? GrindClient.anchorYaw() : mat.getBlockState().getValue(HorizontalDirectionalBlock.FACING).toYRot();
        float rest = -HALF + SHEET * 0.85F * state.progress;
        boolean dragging = active && GrindClient.isDragging();
        state.active = active;
        state.dragging = dragging;
        state.onSpot = active && GrindClient.onGrabSpot();
        // no quadro local (ver submit): +Z = direita da tela (para onde se enrola), +X = longe (para cima na tela)
        state.handZ = active ? GrindClient.cursorX() * HALF * 1.2F : 0F;
        state.handX = active ? -GrindClient.cursorY() * HALF * 1.2F : 0F;
        state.rollZ = dragging ? Mth.clamp(state.handZ, rest, HALF) : rest;
        state.time = mat.getLevel() == null ? 0 : mat.getLevel().getGameTime() + partialTicks;
        if (active) {
            itemModelResolver.updateForTopItem(state.hand, HAND.get(), ItemDisplayContext.FIXED, mat.getLevel(), null, seed + 20);
            itemModelResolver.updateForTopItem(state.target, TARGET.get(), ItemDisplayContext.FIXED, mat.getLevel(), null, seed + 21);
            itemModelResolver.updateForTopItem(state.arrow, ARROW.get(), ItemDisplayContext.FIXED, mat.getLevel(), null, seed + 22);
        }
        state.showRoll = !mat.getFilling().isEmpty() && (dragging || state.progress > 0);
        state.result = new ItemStackRenderState();
        if (state.showRoll) {
            itemModelResolver.updateForTopItem(state.result, mat.result(), ItemDisplayContext.FIXED, mat.getLevel(), null, seed + 9);
        }
    }

    /**
     * Sem segurar: um alvo pulsando na ponta da esquerda do papel (fica maior com a mão em cima) e uma seta para frente.
     * Segurando: setas correndo à frente do rolinho e o alvo na ponta da direita. A mão (o cursor) aparece sempre.
     */
    private static void submitGuides(State state, PoseStack pose, SubmitNodeCollector collector) {
        int light = LightCoordsUtil.FULL_BRIGHT;
        float pulse = 1F + 0.12F * Mth.sin(state.time * 0.35F);
        float y = TOP + SHEET / 16F + 0.03F;
        if (!state.dragging) {
            flat(state.target, pose, collector, light, 0F, y, -HALF + 0.05F, (state.onSpot ? 0.3F : 0.22F) * pulse); // ponta da esquerda
            flat(state.arrow, pose, collector, light, 0F, y, -HALF + 0.2F + 0.03F * Mth.sin(state.time * 0.35F), 0.16F);
        } else {
            flat(state.target, pose, collector, light, 0F, y, HALF - 0.04F, 0.22F * pulse);
            float phase = (state.time * 0.04F) % 0.12F;
            for (float z = state.rollZ + 0.08F + phase; z < HALF - 0.1F; z += 0.12F) {
                flat(state.arrow, pose, collector, light, 0F, y, z, 0.14F);
            }
        }
        flat(state.hand, pose, collector, light, state.handX, y + 0.01F, state.handZ, state.dragging ? 0.2F : 0.24F);
    }

    /** Desenha um ícone 2D deitado na esteira, com o topo do ícone apontando para longe. */
    private static void flat(ItemStackRenderState item, PoseStack pose, SubmitNodeCollector collector, int light,
                             float x, float y, float z, float scale) {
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

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5F, 0F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(-state.yaw)); // +Z = para longe de quem bola
        pose.mulPose(Axis.YP.rotationDegrees(-90F));       // agora +Z = direita da tela: enrola da esquerda para a direita
        float len = HALF - state.rollZ;                     // o que ainda está estendido
        if (!state.wrapper.isEmpty() && len > 0.01F) {
            pose.pushPose();
            pose.translate(0F, TOP + SHEET / 32F + 0.001F, (state.rollZ + HALF) / 2F);
            pose.mulPose(Axis.XP.rotationDegrees(90F));
            pose.scale(SHEET, SHEET * len / SHEET, SHEET);
            state.wrapper.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        // recheio: uma fileira de montinhos atravessada no meio do papel (some quando o rolinho passa por cima)
        float pile = 0.26F;
        int n = state.filling.size();
        for (int i = 0; i < n; i++) {
            ItemStackRenderState p = state.filling.get(i);
            if (p.isEmpty() || state.rollZ > -0.02F) {
                continue;
            }
            pose.pushPose();
            pose.translate((i - (n - 1) / 2F) * 0.15F, TOP + SHEET / 16F + pile / 32F + 0.002F + i * 0.001F, 0.02F);
            pose.mulPose(Axis.YP.rotationDegrees(i * 70F + 15F));
            pose.mulPose(Axis.XP.rotationDegrees(90F));
            pose.scale(pile, pile, pile);
            p.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        if (state.showRoll && !state.result.isEmpty()) {
            float s = 0.45F + 0.25F * state.progress;
            pose.pushPose();
            pose.translate(0F, TOP + s / 32F + 0.02F, state.rollZ);
            pose.mulPose(Axis.XP.rotationDegrees(90F));
            pose.mulPose(Axis.ZP.rotationDegrees(45F)); // o ícone é diagonal: deita paralelo ao papel (para longe)
            pose.scale(s, s, s);
            state.result.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        if (state.active) {
            submitGuides(state, pose, collector);
        }
        pose.popPose();
    }
}

package com.mistech.mistechmod.client;

import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.harmony.BellPortalBlock;
import com.mistech.mistechmod.harmony.BellPortalBlockEntity;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Portal de Sinos: a estrutura (modelo bell_portal_frame, guardado pela metade do tamanho) e os 7 cristais
 * pendurados na viga, cada um balançando no seu ritmo; mais com chuva e trovoada.
 */
public class BellPortalRenderer implements BlockEntityRenderer<BellPortalBlockEntity, BellPortalRenderer.State> {
    /** Onde cada cristal pende, em pixels a partir do canto do pedaço 0 (x para o lado da outra coluna). */
    private static final float[] CHIME_X = {8.5F, 10.5F, 12.5F, 15.5F, 18.5F, 20.5F, 22.5F};
    private static final float CHIME_Y = 44F, CHIME_Z = 8F;
    /** Estrutura por estágio do cobre (0..3) e dissonância (frame_s{k}_d = visor vermelho falhando). */
    private static final Supplier<ItemStack[][]> FRAMES = com.google.common.base.Suppliers.memoize(() -> {
        ItemStack[][] s = new ItemStack[4][2];
        for (int k = 0; k < 4; k++) {
            for (int d = 0; d < 2; d++) {
                s[k][d] = part(k == 0 && d == 0 ? "bell_portal_frame" : "bell_portal_frame_s" + k + (d == 1 ? "_d" : "")).get();
            }
        }
        return s;
    });
    private static final Supplier<ItemStack[]> CHIMES = com.google.common.base.Suppliers.memoize(() -> {
        ItemStack[] s = new ItemStack[CHIME_X.length];
        for (int i = 0; i < s.length; i++) {
            s[i] = part("bell_portal_chime_" + i).get();
        }
        return s;
    });

    private final ItemModelResolver items;

    public BellPortalRenderer(BlockEntityRendererProvider.Context context) {
        items = context.itemModelResolver();
    }

    private static Supplier<ItemStack> part(String model) {
        return com.google.common.base.Suppliers.memoize(() -> {
            ItemStack s = new ItemStack(Items.STICK);
            s.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath(Mistech.MODID, model));
            return s;
        });
    }

    public static class State extends BlockEntityRenderState {
        final ItemStackRenderState frame = new ItemStackRenderState();
        final ItemStackRenderState[] chimes = new ItemStackRenderState[CHIME_X.length];
        float yaw, time, amp;
        boolean dissonant;

        State() {
            for (int i = 0; i < chimes.length; i++) {
                chimes[i] = new ItemStackRenderState();
            }
        }
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(BellPortalBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(2).expandTowards(0, 2, 0);
    }

    @Override
    public void extractRenderState(BellPortalBlockEntity be, State state, float partial, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(be, state, partial, cameraPosition, breakProgress);
        var level = be.getLevel();
        state.yaw = be.getBlockState().getValue(BellPortalBlock.FACING).toYRot();
        state.dissonant = be.dissonant();
        items.updateForTopItem(state.frame, FRAMES.get()[be.stage()][state.dissonant ? 1 : 0], ItemDisplayContext.NONE, level, null, 0);
        ItemStack[] chimes = CHIMES.get();
        for (int i = 0; i < chimes.length; i++) {
            items.updateForTopItem(state.chimes[i], chimes[i], ItemDisplayContext.NONE, level, null, i + 1);
        }
        state.time = level == null ? 0 : level.getGameTime() + partial;
        state.amp = level == null ? 0 : level.isThundering() ? 20F : level.isRaining() ? 11F : 4F;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        int light = state.lightCoords, none = OverlayTexture.NO_OVERLAY;
        pose.pushPose();
        // gira em volta do pedaço 0 para o +X do modelo apontar para FACING.getClockWise()
        pose.translate(0.5F, 0F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(180F - state.yaw));
        pose.translate(-0.5F, 0F, -0.5F);
        if (state.dissonant) { // tremendo: tranquinhos de até 0,5 px, sem ritmo certo
            float[] j = com.mistech.mistechmod.harmony.Tuning.tremble(state.time, state.blockPos);
            pose.translate(j[0], 0F, j[1]);
        }
        pose.pushPose();
        pose.translate(1F, 1F, 1F); // o modelo de item é desenhado centrado; dobrado, o canto volta para a origem
        pose.scale(2F, 2F, 2F);
        state.frame.submit(pose, collector, light, none, 0);
        pose.popPose();
        for (int i = 0; i < CHIME_X.length; i++) {
            float t = state.time * 0.09F + i * 1.7F;
            pose.pushPose();
            pose.translate(CHIME_X[i] / 16F, CHIME_Y / 16F, CHIME_Z / 16F);
            pose.mulPose(Axis.XP.rotationDegrees(state.amp * Mth.sin(t)));
            pose.mulPose(Axis.ZP.rotationDegrees(state.amp * 0.6F * Mth.cos(t * 0.8F + 1.1F)));
            pose.translate(0F, -0.5F, 0F); // ponto de pendurar do modelo (8,16,8) fica no pivô
            state.chimes[i].submit(pose, collector, light, none, 0);
            pose.popPose();
        }
        pose.popPose();
    }
}

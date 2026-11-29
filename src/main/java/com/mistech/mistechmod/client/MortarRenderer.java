package com.mistech.mistechmod.client;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.herb.MortarBlockEntity;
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
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Dentro do Pilão: as ervas deitadas no fundo encolhem a cada socada enquanto o pó (o resultado) cresce no meio.
 * Logo depois de cada socada as ervas dão um pulinho.
 */
public class MortarRenderer implements BlockEntityRenderer<MortarBlockEntity, MortarRenderer.State> {
    /** O socador é desenhado com o modelo de item "mistech:mortar_pestle" (sem item registrado: só o componente de modelo). */
    private static final java.util.function.Supplier<ItemStack> PESTLE_MODEL = com.google.common.base.Suppliers.memoize(() -> {
        ItemStack s = new ItemStack(net.minecraft.world.item.Items.STICK);
        s.set(net.minecraft.core.component.DataComponents.ITEM_MODEL, net.minecraft.resources.Identifier.fromNamespaceAndPath(Mistech.MODID, "mortar_pestle"));
        return s;
    });
    private static final float[][] SPOTS = {{-0.09F, -0.07F}, {0.1F, -0.04F}, {0.0F, 0.1F}};
    private final ItemModelResolver itemModelResolver;

    public MortarRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    public static class State extends BlockEntityRenderState {
        List<ItemStackRenderState> herbs = List.of();
        ItemStackRenderState powder = new ItemStackRenderState();
        float progress;
        float sinceStroke = 99;
        ItemStackRenderState pestle = new ItemStackRenderState();
        boolean grinding;
        float pestleX, pestleZ, reach = 0.1F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(MortarBlockEntity mortar, State state, float partialTicks, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(mortar, state, partialTicks, cameraPosition, breakProgress);
        int seed = (int) mortar.getBlockPos().asLong();
        state.herbs = new ArrayList<>();
        for (int i = 0; i < mortar.getHerbs().size(); i++) {
            ItemStackRenderState item = new ItemStackRenderState();
            itemModelResolver.updateForTopItem(item, mortar.getHerbs().get(i), ItemDisplayContext.FIXED, mortar.getLevel(), null, seed + i);
            state.herbs.add(item);
        }
        state.progress = mortar.getProgress() / (float) MortarBlockEntity.STROKES;
        ItemStack result = state.progress > 0 ? mortar.result() : ItemStack.EMPTY;
        state.powder = new ItemStackRenderState();
        itemModelResolver.updateForTopItem(state.powder, result, ItemDisplayContext.FIXED, mortar.getLevel(), null, seed + 7);
        state.grinding = GrindClient.isActiveAt(mortar.getBlockPos());
        float[] off = state.grinding ? GrindClient.toolOffset(mortar.toolReach()) : new float[]{0, 0};
        state.reach = mortar.toolReach();
        state.pestleX = off[0];
        state.pestleZ = off[1];
        state.pestle = new ItemStackRenderState();
        itemModelResolver.updateForTopItem(state.pestle, PESTLE_MODEL.get(), ItemDisplayContext.FIXED, mortar.getLevel(), null, seed + 9);
        state.sinceStroke = mortar.getLevel() == null ? 99 : mortar.getLevel().getGameTime() + partialTicks - mortar.getLastStroke();
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        float hop = state.sinceStroke < 5 ? Mth.sin(state.sinceStroke / 5F * Mth.PI) * 0.03F : 0F;
        float herbScale = 0.34F * (1F - 0.85F * state.progress);
        for (int i = 0; i < state.herbs.size(); i++) {
            ItemStackRenderState herb = state.herbs.get(i);
            if (herb.isEmpty()) {
                continue;
            }
            pose.pushPose();
            pose.translate(0.5F + SPOTS[i][0], 1.4F / 16F + i * 0.004F + hop * (i % 2 == 0 ? 1F : 0.6F), 0.5F + SPOTS[i][1]);
            pose.mulPose(Axis.YP.rotationDegrees(i * 120F + 25F));
            pose.mulPose(Axis.XP.rotationDegrees(90F)); // deitada no fundo
            pose.scale(herbScale, herbScale, herbScale);
            herb.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        if (!state.pestle.isEmpty()) {
            // socador 3D (models/block/mortar_pestle.json). Gira em torno do centro da cabeça de pedra, que fica
            // no fundo da tigela: assim a cabeça nunca atravessa a parede, só o cabo inclina para fora.
            // Parado, encosta na borda; moendo, a cabeça segue o mouse (raio limitado em GrindClient).
            float headCenter = 1.5F / 16F;
            pose.pushPose();
            pose.translate(0.5F + state.pestleX, 1F / 16F + headCenter, 0.5F + state.pestleZ);
            if (state.grinding) {
                float r = Mth.sqrt(state.pestleX * state.pestleX + state.pestleZ * state.pestleZ);
                if (r > 0.001F) {
                    float tilt = r / state.reach * 18F;
                    pose.mulPose(Axis.of(new org.joml.Vector3f(state.pestleZ / r, 0, -state.pestleX / r)).rotationDegrees(tilt));
                }
            } else {
                pose.mulPose(Axis.ZP.rotationDegrees(-20F));
            }
            pose.translate(0F, 0.5F - headCenter, 0F); // o modelo vem centrado: põe o centro da cabeça na origem
            state.pestle.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        if (!state.powder.isEmpty()) {
            float s = 0.12F + 0.3F * state.progress;
            pose.pushPose();
            pose.translate(0.5F, 1.15F / 16F, 0.5F);
            pose.mulPose(Axis.XP.rotationDegrees(90F));
            pose.scale(s, s, s);
            state.powder.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }
}

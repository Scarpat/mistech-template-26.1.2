package com.mistech.mistechmod.client;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.tuning.DrumBlockEntity;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * As duas baquetas do Tambor (o graveto do vanilla). Paradas, ficam cruzadas em cima do couro.
 * Tocando, ficam em V na frente de quem toca, com as pontas erguidas; a do lado batido desce até o couro.
 */
public class DrumRenderer implements BlockEntityRenderer<DrumBlockEntity, DrumRenderer.State> {
    private static final java.util.function.Supplier<ItemStack> STICK = com.google.common.base.Suppliers.memoize(() -> new ItemStack(Items.STICK));
    private static final float TOP = 10F / 16F;
    private final ItemModelResolver itemModelResolver;

    public DrumRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    public static class State extends BlockEntityRenderState {
        ItemStackRenderState stick = new ItemStackRenderState();
        boolean playing;
        float yaw;
        int side;
        float since = 99;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(DrumBlockEntity drum, State state, float partialTicks, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(drum, state, partialTicks, cameraPosition, breakProgress);
        state.stick = new ItemStackRenderState();
        itemModelResolver.updateForTopItem(state.stick, STICK.get(), ItemDisplayContext.FIXED, drum.getLevel(), null, 0);
        state.playing = GrindClient.isActiveAt(drum.getBlockPos());
        state.yaw = state.playing ? GrindClient.anchorYaw() : 0F;
        long now = drum.getLevel() == null ? 0 : drum.getLevel().getGameTime();
        if (state.playing) {
            state.side = GrindClient.lastHitSide();
            state.since = now + partialTicks - GrindClient.lastHitTime();
        } else {
            state.side = drum.getLastSide();
            state.since = now + partialTicks - drum.getLastStroke(); // outros jogadores tocando
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.stick.isEmpty()) {
            return;
        }
        pose.pushPose();
        pose.translate(0.5F, TOP, 0.5F);
        if (!state.playing && state.since > 20) {
            // descansando: cruzadas em cima do couro
            for (int i = 0; i < 2; i++) {
                pose.pushPose();
                pose.translate(0F, 0.03F + i * 0.01F, 0F);
                pose.mulPose(Axis.YP.rotationDegrees(i == 0 ? 30F : -40F));
                pose.mulPose(Axis.XP.rotationDegrees(90F));
                pose.scale(0.55F, 0.55F, 0.55F);
                state.stick.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
            }
            pose.popPose();
            return;
        }
        pose.mulPose(Axis.YP.rotationDegrees(-state.yaw)); // +Z = para longe de quem toca, -X = direita da tela
        for (int i = 0; i < 2; i++) {
            float side = i == 0 ? 1F : -1F; // 0 = baqueta da esquerda da tela (clique esquerdo), 1 = da direita
            float raise = 1F;               // 1 = ponta erguida, 0 = ponta no couro
            if (i == state.side && state.since < 6) {
                float t = state.since / 6F;
                raise = t < 0.3F ? 1F - t / 0.3F : (t - 0.3F) / 0.7F; // desce rápido, sobe devagar
            }
            pose.pushPose();
            // o cabo fica na borda de perto (lado de quem toca); a baqueta aponta para o meio do couro, em V
            pose.translate(side * 0.2F, 0.06F, -0.36F);
            pose.mulPose(Axis.YP.rotationDegrees(side * 18F));
            pose.mulPose(Axis.XP.rotationDegrees(-4F - raise * 28F)); // gira no cabo: a ponta sobe
            pose.translate(0F, 0F, 0.2F);                              // centro da baqueta
            pose.mulPose(Axis.XP.rotationDegrees(90F));                // deita o ícone ao longo de +Z
            pose.mulPose(Axis.ZP.rotationDegrees(-45F));               // o graveto do ícone é diagonal
            pose.scale(0.6F, 0.6F, 0.6F);
            state.stick.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        pose.popPose();
    }
}

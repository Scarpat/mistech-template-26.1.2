package com.mistech.mistechmod.client;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.herb.DryingRackBlock;
import com.mistech.mistechmod.herb.DryingRackBlockEntity;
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
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;

/** Desenha as ervas penduradas de cabeça para baixo ao longo da corda do varal. */
public class DryingRackRenderer implements BlockEntityRenderer<DryingRackBlockEntity, DryingRackRenderer.State> {
    private final ItemModelResolver itemModelResolver;

    public DryingRackRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    public static class State extends BlockEntityRenderState {
        List<ItemStackRenderState> items = List.of();
        Direction facing = Direction.NORTH;
        boolean wall;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(DryingRackBlockEntity rack, State state, float partialTicks, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(rack, state, partialTicks, cameraPosition, breakProgress);
        state.facing = rack.getBlockState().getValue(DryingRackBlock.FACING);
        state.wall = rack.getBlockState().getValue(DryingRackBlock.WALL);
        int seed = (int) rack.getBlockPos().asLong();
        state.items = new ArrayList<>();
        for (int slot = 0; slot < rack.getItems().size(); slot++) {
            ItemStackRenderState item = new ItemStackRenderState();
            itemModelResolver.updateForTopItem(item, rack.getItems().get(slot), ItemDisplayContext.FIXED, rack.getLevel(), null, seed + slot);
            state.items.add(item);
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        for (int slot = 0; slot < state.items.size(); slot++) {
            ItemStackRenderState item = state.items.get(slot);
            if (item.isEmpty()) {
                continue;
            }
            pose.pushPose();
            pose.translate(0.5F, 0.0F, 0.5F);
            if (state.wall) { // corda de parede fica 1/4 de bloco mais perto da parede
                Direction back = state.facing.getOpposite();
                pose.translate(back.getStepX() * 0.25F, 0.0F, back.getStepZ() * 0.25F);
            }
            pose.mulPose(Axis.YP.rotationDegrees(-state.facing.toYRot()));
            // ganchos ao longo da corda (eixo X local), pendurados logo abaixo dela
            // cada erva um pouco à frente/atrás da outra para não piscarem (z-fighting) onde se sobrepõem
            pose.translate(-0.28F + slot * 0.1867F, 0.62F, (slot % 2 == 0 ? -0.035F : 0.035F) + slot * 0.004F);
            pose.mulPose(Axis.ZP.rotationDegrees(180.0F)); // de cabeça para baixo, como erva secando
            pose.scale(0.4F, 0.4F, 0.4F);
            item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }
}

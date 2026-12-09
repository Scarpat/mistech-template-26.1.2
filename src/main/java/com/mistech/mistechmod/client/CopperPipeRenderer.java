package com.mistech.mistechmod.client;

import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.harmony.CopperPipeBlock;
import com.mistech.mistechmod.harmony.CopperPipeBlockEntity;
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
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * Marcas da Chave de Ametista nos braços do cano: anel de ametista com setinha de cobre para dentro (só puxa),
 * anel de cobre com setinha de ametista para fora (só põe). Os modelos olham para o norte (-Z); aqui giram para o lado.
 */
public class CopperPipeRenderer implements BlockEntityRenderer<CopperPipeBlockEntity, CopperPipeRenderer.State> {
    private static Supplier<ItemStack> part(String model) {
        return com.google.common.base.Suppliers.memoize(() -> {
            ItemStack s = new ItemStack(Items.STICK);
            s.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath(Mistech.MODID, model));
            return s;
        });
    }

    private static final Supplier<ItemStack> PULL_COLLAR = part("pipe_collar_pull"), PULL_ARROW = part("pipe_arrow_pull");
    private static final Supplier<ItemStack> PUSH_COLLAR = part("pipe_collar_push"), PUSH_ARROW = part("pipe_arrow_push");
    private final ItemModelResolver items;

    public CopperPipeRenderer(BlockEntityRendererProvider.Context context) {
        items = context.itemModelResolver();
    }

    public static class State extends BlockEntityRenderState {
        final CopperPipeBlockEntity.Mode[] modes = new CopperPipeBlockEntity.Mode[6];
        final ItemStackRenderState pullCollar = new ItemStackRenderState(), pullArrow = new ItemStackRenderState();
        final ItemStackRenderState pushCollar = new ItemStackRenderState(), pushArrow = new ItemStackRenderState();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CopperPipeBlockEntity be, State state, float partial, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(be, state, partial, cameraPosition, breakProgress);
        var bs = be.getBlockState();
        boolean any = false;
        for (Direction d : Direction.values()) {
            CopperPipeBlockEntity.Mode m = be.mode(d);
            // só marca braço que existe de verdade
            state.modes[d.ordinal()] = bs.getValue(CopperPipeBlock.PROPS.get(d)) ? m : CopperPipeBlockEntity.Mode.NORMAL;
            any |= state.modes[d.ordinal()] == CopperPipeBlockEntity.Mode.PULL || state.modes[d.ordinal()] == CopperPipeBlockEntity.Mode.PUSH;
        }
        if (any) {
            var level = be.getLevel();
            items.updateForTopItem(state.pullCollar, PULL_COLLAR.get(), ItemDisplayContext.NONE, level, null, 0);
            items.updateForTopItem(state.pullArrow, PULL_ARROW.get(), ItemDisplayContext.NONE, level, null, 1);
            items.updateForTopItem(state.pushCollar, PUSH_COLLAR.get(), ItemDisplayContext.NONE, level, null, 2);
            items.updateForTopItem(state.pushArrow, PUSH_ARROW.get(), ItemDisplayContext.NONE, level, null, 3);
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        for (Direction d : Direction.values()) {
            CopperPipeBlockEntity.Mode m = state.modes[d.ordinal()];
            if (m != CopperPipeBlockEntity.Mode.PULL && m != CopperPipeBlockEntity.Mode.PUSH) {
                continue;
            }
            boolean pull = m == CopperPipeBlockEntity.Mode.PULL;
            pose.pushPose();
            pose.translate(0.5F, 0.5F, 0.5F);
            switch (d) { // leva o -Z do modelo para o lado d
                case UP -> pose.mulPose(Axis.XP.rotationDegrees(90F));
                case DOWN -> pose.mulPose(Axis.XP.rotationDegrees(-90F));
                case SOUTH -> pose.mulPose(Axis.YP.rotationDegrees(180F));
                case EAST -> pose.mulPose(Axis.YP.rotationDegrees(-90F));
                case WEST -> pose.mulPose(Axis.YP.rotationDegrees(90F));
                default -> { }
            }
            (pull ? state.pullCollar : state.pushCollar).submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            ItemStackRenderState arrow = pull ? state.pullArrow : state.pushArrow;
            for (int i = 0; i < 4; i++) { // setinha nos quatro lados do anel
                pose.mulPose(Axis.ZP.rotationDegrees(90F));
                arrow.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            }
            pose.popPose();
        }
    }
}

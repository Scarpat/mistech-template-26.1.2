package com.mistech.mistechmod.client;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.rune.RuneStoneBlock;
import com.mistech.mistechmod.rune.RuneStoneBlockEntity;
import com.mistech.mistechmod.rune.RuneType;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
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
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Com Visão, a runa da Pedra Rúnica brilha nas quatro faces. Sóbrio, só se veem os riscos gastos da textura. */
public class RuneStoneRenderer implements BlockEntityRenderer<RuneStoneBlockEntity, RuneStoneRenderer.State> {
    private static final Map<RuneType, Supplier<ItemStack>> GLYPHS = new EnumMap<>(RuneType.class);

    static {
        for (RuneType r : RuneType.values()) {
            GLYPHS.put(r, com.google.common.base.Suppliers.memoize(() -> {
                ItemStack s = new ItemStack(net.minecraft.world.item.Items.STICK);
                s.set(net.minecraft.core.component.DataComponents.ITEM_MODEL,
                        net.minecraft.resources.Identifier.fromNamespaceAndPath(Mistech.MODID, "rune_glyph_" + r.getSerializedName()));
                return s;
            }));
        }
    }

    private final ItemModelResolver itemModelResolver;

    public RuneStoneRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    public static class State extends BlockEntityRenderState {
        boolean visible;
        ItemStackRenderState glyph = new ItemStackRenderState();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(RuneStoneBlockEntity be, State state, float partialTicks, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTicks, cameraPosition, breakProgress);
        var player = Minecraft.getInstance().player;
        state.visible = player != null && player.hasEffect(Mistech.VISION);
        if (state.visible) {
            RuneType rune = be.getBlockState().getValue(RuneStoneBlock.RUNE);
            itemModelResolver.updateForTopItem(state.glyph, GLYPHS.get(rune).get(), ItemDisplayContext.FIXED, be.getLevel(), null, 0);
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.visible || state.glyph.isEmpty()) {
            return;
        }
        for (int i = 0; i < 4; i++) {
            pose.pushPose();
            // em cima exatamente do sulco da textura: face de 12 x 14 px (2..14 de largura, 0..14 de altura)
            pose.translate(0.5F, 7F / 16F, 0.5F);
            pose.mulPose(Axis.YP.rotationDegrees(i * 90F));
            pose.translate(0F, 0F, 6F / 16F + 0.012F);
            pose.scale(12F / 16F, 14F / 16F, 0.2F);
            state.glyph.submit(pose, collector, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }
}

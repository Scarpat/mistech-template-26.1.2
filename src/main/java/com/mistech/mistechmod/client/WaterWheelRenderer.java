package com.mistech.mistechmod.client;

import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.harmony.Tuning;
import com.mistech.mistechmod.harmony.WaterWheelBlock;
import com.mistech.mistechmod.harmony.WaterWheelBlockEntity;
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
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Roda d'Água Cantante: a roda de madeira e o cobre do estágio (modelos do tamanho de verdade, 3x3, centrados no
 * bloco do meio) giram em volta do eixo; os 4 sininhos ficam presos nos pinos dos raios mas sempre pendurados para
 * baixo, balançando um pouco. Velocidade = Vibe por segundo de cada roda do eixo (todas do eixo giram iguais).
 */
public class WaterWheelRenderer implements BlockEntityRenderer<WaterWheelBlockEntity, WaterWheelRenderer.State> {
    /** Graus por tick para cada Vibe/s: 30 Vibe/s dá uma volta a cada 6 segundos. */
    private static final float DEG_PER_RATE = 0.1F;
    /** Pinos dos sininhos: raio e frente da roda, em pixels a partir do centro do bloco. */
    private static final float PIN_R = 9F, PIN_Z = -9F;
    private static final Supplier<ItemStack> WOOD = part("water_wheel_wood"), CHIME = part("water_wheel_chime");
    private static final Supplier<ItemStack[]> COPPER = com.google.common.base.Suppliers.memoize(() -> new ItemStack[] {
            part("water_wheel_copper").get(), part("water_wheel_copper_s1").get(), part("water_wheel_copper_s2").get(),
            part("water_wheel_copper_s3").get()});

    private final ItemModelResolver items;

    public WaterWheelRenderer(BlockEntityRendererProvider.Context context) {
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
        final ItemStackRenderState wood = new ItemStackRenderState(), copper = new ItemStackRenderState(), chime = new ItemStackRenderState();
        float angle, time, sway;
        boolean alongX, dissonant;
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
    public AABB getRenderBoundingBox(WaterWheelBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(1.6);
    }

    @Override
    public void extractRenderState(WaterWheelBlockEntity be, State state, float partial, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(be, state, partial, cameraPosition, breakProgress);
        var level = be.getLevel();
        state.alongX = be.getBlockState().getValue(WaterWheelBlock.AXIS) == Direction.Axis.X;
        state.dissonant = be.dissonant();
        state.time = level == null ? 0 : level.getGameTime() + partial;
        // ângulo pelo relógio do mundo: rodas do mesmo eixo (mesma velocidade) ficam sempre alinhadas
        state.angle = (state.time * be.speed() * DEG_PER_RATE) % 360F;
        state.sway = Math.min(8F, be.speed() * 0.2F);
        items.updateForTopItem(state.wood, WOOD.get(), ItemDisplayContext.NONE, level, null, 0);
        items.updateForTopItem(state.copper, COPPER.get()[Math.min(3, be.stage())], ItemDisplayContext.NONE, level, null, 1);
        items.updateForTopItem(state.chime, CHIME.get(), ItemDisplayContext.NONE, level, null, 2);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        int light = state.lightCoords, none = OverlayTexture.NO_OVERLAY;
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F); // modelos de item são desenhados centrados: o centro do bloco do meio
        if (state.alongX) {
            pose.mulPose(Axis.YP.rotationDegrees(90F));
        }
        if (state.dissonant) { // tremendo: tranquinhos de até 0,5 px, sem ritmo certo
            float[] j = Tuning.tremble(state.time, state.blockPos);
            pose.translate(j[0], j[1] * 0.5F, 0F);
        }
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(state.angle));
        state.wood.submit(pose, collector, light, none, 0);
        state.copper.submit(pose, collector, light, none, 0);
        pose.popPose();
        for (int k = 0; k < 4; k++) {
            float a = (state.angle + k * 90F) * Mth.DEG_TO_RAD, t = state.time * 0.15F + k * 1.9F;
            pose.pushPose();
            pose.translate(-PIN_R * Mth.sin(a) / 16F, PIN_R * Mth.cos(a) / 16F, PIN_Z / 16F);
            pose.mulPose(Axis.ZP.rotationDegrees(state.sway * Mth.sin(t)));
            pose.mulPose(Axis.XP.rotationDegrees(state.sway * 0.5F * Mth.cos(t * 0.7F)));
            pose.translate(0F, -0.5F, 0F); // o ponto de pendurar do sininho (8,16,8) fica no pino
            state.chime.submit(pose, collector, light, none, 0);
            pose.popPose();
        }
        pose.popPose();
    }
}

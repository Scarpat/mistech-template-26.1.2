package com.mistech.mistechmod.client;

import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.stall.StallBlock;
import com.mistech.mistechmod.stall.StallBlockEntity;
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
 * A Moenda inteira (modelo gnome_mill, guardado pela metade do tamanho porque um modelo nao pode passar de 48 pixels),
 * os dois bauzinhos e o gnomo indo e vindo conforme a etapa do trabalho. O gnomo aparece mesmo sem Visao.
 */
public class StallRenderer implements BlockEntityRenderer<StallBlockEntity, StallRenderer.State> {
    private static final Identifier GNOME = Identifier.fromNamespaceAndPath(Mistech.MODID, "textures/entity/gnome.png");
    private static Supplier<ItemStack> marker(String name) {
        return com.google.common.base.Suppliers.memoize(() -> {
            ItemStack s = new ItemStack(Items.STICK);
            s.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath(Mistech.MODID, name));
            return s;
        });
    }

    private static final Supplier<ItemStack> BAR = marker("gnome_bar"), SPOON = marker("gnome_bar_spoon"),
            ROLL = marker("gnome_roll"), ROLLER = marker("gnome_roll_roller");
    private static final Supplier<ItemStack> MILL = com.google.common.base.Suppliers.memoize(() -> {
        ItemStack s = new ItemStack(Items.STICK);
        s.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath(Mistech.MODID, "gnome_mill"));
        return s;
    });
    static final Supplier<ItemStack> TOP = com.google.common.base.Suppliers.memoize(() -> {
        ItemStack s = new ItemStack(Items.STICK);
        s.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath(Mistech.MODID, "gnome_mill_top"));
        return s;
    });
    /** Onde o gnomo para, em pixels na largura: bau das ervas, moedor, bau dos pos; parado, espera no balcao. */
    private static final float IN_X = -10F, OUT_X = 26F, REST_X = 2F, GNOME_Y = 9.5F, GNOME_Z = 16.6F;
    /** Banquinho ao lado do moedor, mais baixo que a passarela: o gnomo desce nele para girar a manivela. */
    private static final float GRIND_X = -3.5F, GRIND_Y = 6.5F, GRIND_Z = 8.5F;
    private final ItemModelResolver items;
    private final GnomeModel gnome;

    public StallRenderer(BlockEntityRendererProvider.Context context) {
        items = context.itemModelResolver();
        gnome = new GnomeModel(context.bakeLayer(GnomeModel.LAYER));
    }

    public static class State extends BlockEntityRenderState {
        float yaw, gnomeX, gnomeY, gnomeZ, gnomeYaw, spin;
        boolean roll;
        final ItemStackRenderState mill = new ItemStackRenderState(), top = new ItemStackRenderState(), chest = new ItemStackRenderState(), carry = new ItemStackRenderState();
        GnomeRenderState gnome = new GnomeRenderState();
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
    public AABB getRenderBoundingBox(StallBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(3);
    }

    @Override
    public void extractRenderState(StallBlockEntity be, State state, float partial, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(be, state, partial, cameraPosition, breakProgress);
        var level = be.getLevel();
        double now = level == null ? 0 : level.getGameTime() + partial;
        state.yaw = be.getBlockState().getValue(StallBlock.FACING).toYRot();
        int phase = be.getPhase();
        float time = phase == StallBlockEntity.IDLE ? 1F : StallBlockEntity.TICKS[phase];
        float t = Mth.clamp((float) (now - be.getPhaseStart()) / time, 0, 1);
        float[] path = switch (phase) {
            case StallBlockEntity.TO_IN -> new float[]{REST_X, IN_X};
            case StallBlockEntity.PICK -> new float[]{IN_X, IN_X};
            case StallBlockEntity.TO_GRIND -> new float[]{IN_X, GRIND_X};
            case StallBlockEntity.GRIND -> new float[]{GRIND_X, GRIND_X};
            case StallBlockEntity.TO_OUT -> new float[]{GRIND_X, OUT_X};
            case StallBlockEntity.DROP -> new float[]{OUT_X, OUT_X};
            case StallBlockEntity.BACK -> new float[]{OUT_X, REST_X};
            case StallBlockEntity.BACK_IN -> new float[]{IN_X, REST_X};
            default -> new float[]{REST_X, REST_X};
        };
        // indo: anda e depois desce no banquinho (hop 0 -> 1); voltando: sobe primeiro e depois anda
        float walk = t, hop = 0;
        if (phase == StallBlockEntity.TO_GRIND) {
            walk = Mth.clamp(t / 0.5F, 0, 1);
            hop = Mth.clamp((t - 0.5F) / 0.5F, 0, 1);
        } else if (phase == StallBlockEntity.GRIND) {
            hop = 1;
        } else if (phase == StallBlockEntity.TO_OUT) {
            hop = 1 - Mth.clamp(t / 0.3F, 0, 1);
            walk = Mth.clamp((t - 0.3F) / 0.7F, 0, 1);
        }
        boolean hopping = hop > 0 && hop < 1;
        boolean walking = path[0] != path[1] && walk > 0 && walk < 1;
        state.gnomeX = Mth.lerp(walk, path[0], path[1]);
        state.gnomeY = Mth.lerp(hop, GNOME_Y, GRIND_Y) + (hopping ? 4F * hop * (1 - hop) * 3F : 0F);
        state.gnomeZ = Mth.lerp(hop, GNOME_Z, GRIND_Z);
        state.gnomeYaw = walking ? (path[1] > path[0] ? -90F : 90F) : hopping ? (phase == StallBlockEntity.TO_GRIND ? 180F : 0F)
                : phase == StallBlockEntity.GRIND ? -90F : 0F;
        state.spin = phase == StallBlockEntity.GRIND ? -1440F * t * t * (3 - 2 * t) : 0F; // 4 voltas, parando no mesmo lugar
        boolean busy = phase == StallBlockEntity.PICK || phase == StallBlockEntity.DROP;
        boolean carrying = phase == StallBlockEntity.TO_GRIND || phase == StallBlockEntity.TO_OUT;
        GnomeRenderState g = new GnomeRenderState();
        g.ageInTicks = (float) (now % 24000);
        g.walkAnimationPos = (float) (now % 24000) * 0.8F;
        g.walkAnimationSpeed = walking ? 0.9F : 0F;
        g.attackAnim = busy ? (float) (now % 12) / 12F : 0F;
        g.worker = true;
        g.crank = phase == StallBlockEntity.GRIND ? state.spin * Mth.DEG_TO_RAD : Float.NaN;
        state.gnome = g;
        boolean bar = be.bar();
        state.roll = be.roll();
        items.updateForTopItem(state.mill, (bar ? BAR : state.roll ? ROLL : MILL).get(), ItemDisplayContext.NONE, level, null, 0);
        items.updateForTopItem(state.top, (bar ? SPOON : state.roll ? ROLLER : TOP).get(), ItemDisplayContext.NONE, level, null, 3);
        items.updateForTopItem(state.chest, new ItemStack(Items.CHEST), ItemDisplayContext.NONE, level, null, 1);
        items.updateForTopItem(state.carry, carrying ? be.getCarry() : ItemStack.EMPTY, ItemDisplayContext.FIXED, level, null, 2);
    }

    /** Pixels da estrutura (0..16 = bloco do meio da frente; z 16..32 = fileira da frente) para o espaco do bloco. */
    private static void at(PoseStack pose, float x, float y, float z) {
        pose.translate((x - 8F) / 16F, y / 16F, (z - 24F) / 16F);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        int light = state.lightCoords, none = OverlayTexture.NO_OVERLAY;
        pose.pushPose();
        pose.translate(0.5F, 0F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(-state.yaw)); // +Z = frente
        pose.pushPose();
        pose.translate(0F, 1F, 0F);
        pose.scale(2F, 2F, 2F);
        state.mill.submit(pose, collector, light, none, 0);
        pose.popPose();
        pose.pushPose(); // pedra de cima, manivela e cristal giram no eixo do moedor
        if (state.roll) { // rolinho: vai e volta na esteira, girando
            at(pose, 8F, 10.5F, 11.7F - 3F * Mth.sin(state.spin * Mth.DEG_TO_RAD / 2F));
            pose.mulPose(Axis.XP.rotationDegrees(state.spin * 2F));
            pose.translate(0F, 1F - 10.5F / 16F, 0F);
        } else {
            at(pose, 8F, 0F, 8.5F);
            pose.translate(0F, 1F, 0F);
            pose.mulPose(Axis.YP.rotationDegrees(state.spin));
        }
        pose.scale(2F, 2F, 2F);
        state.top.submit(pose, collector, light, none, 0);
        pose.popPose();
        for (float x : new float[]{-11.5F, 27.5F}) {
            pose.pushPose();
            at(pose, x, 9.4F, 26.3F);
            pose.translate(0F, 0.286F, 0F);
            pose.scale(0.571F, 0.571F, 0.571F);
            state.chest.submit(pose, collector, light, none, 0);
            pose.popPose();
        }
        pose.pushPose();
        at(pose, state.gnomeX, state.gnomeY, state.gnomeZ);
        pose.mulPose(Axis.YP.rotationDegrees(-state.gnomeYaw));
        if (!state.carry.isEmpty()) {
            pose.pushPose();
            pose.translate(0F, 0.22F, 0.3F);
            pose.scale(0.3F, 0.3F, 0.3F);
            state.carry.submit(pose, collector, light, none, 0);
            pose.popPose();
        }
        pose.mulPose(Axis.YP.rotationDegrees(180F));
        pose.scale(-1F, -1F, 1F);
        pose.translate(0F, -1.501F, 0F);
        collector.submitModel(gnome, state.gnome, pose, GNOME, light, none, 0, null);
        pose.popPose();
        pose.popPose();
    }
}

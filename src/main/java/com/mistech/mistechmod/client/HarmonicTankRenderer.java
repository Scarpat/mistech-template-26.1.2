package com.mistech.mistechmod.client;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.harmony.HarmonicTankBlock;
import com.mistech.mistechmod.harmony.HarmonicTankBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.component.DataComponents;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import com.mojang.math.Axis;
import java.util.function.Supplier;

/**
 * A Vibe dentro do Tanque Harmônico: um líquido roxo que brilha. Cada bloco desenha a sua parte; os lados que
 * encostam em outro tanque não têm parede, então o líquido fica um volume só. Mais escuro quanto mais fundo,
 * superfície clara balançando de leve e o brilho da textura subindo devagar.
 */
public class HarmonicTankRenderer implements BlockEntityRenderer<HarmonicTankBlockEntity, HarmonicTankRenderer.State> {
    private static final RenderType LIQUID = RenderTypes.entityCutout( // opaco de verdade: o translúcido deixava ver através
            Identifier.fromNamespaceAndPath(Mistech.MODID, "textures/block/harmonic_tank_vibe.png"));
    private static final int FULL_BRIGHT = 0xF000F0;

    /** Peças da tampa por estágio do cobre: alça, cubo, ametista. */
    private static final Supplier<ItemStack[][]> CAP = com.google.common.base.Suppliers.memoize(() -> {
        ItemStack[][] out = new ItemStack[4][3];
        String[] names = {"harmonic_tank_cap_strap", "harmonic_tank_cap_hub", "harmonic_tank_cap_nub"};
        for (int k = 0; k < 4; k++) {
            for (int i = 0; i < 3; i++) {
                ItemStack s = new ItemStack(Items.STICK);
                s.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath(Mistech.MODID, names[i] + (k > 0 && i < 2 ? "_s" + k : "")));
                out[k][i] = s;
            }
        }
        return out;
    });
    private final ItemModelResolver items;

    public HarmonicTankRenderer(BlockEntityRendererProvider.Context context) {
        items = context.itemModelResolver();
    }

    public static class State extends BlockEntityRenderState {
        float fill, time;
        int depthAbove, w0, h0, d0, stage;
        boolean n, s, e, w, up, down, liquidAbove, leader, glow;
        final ItemStackRenderState strap = new ItemStackRenderState(), hub = new ItemStackRenderState(), nub = new ItemStackRenderState();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(HarmonicTankBlockEntity be, State state, float partial, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(be, state, partial, cameraPosition, breakProgress);
        var bs = be.getBlockState();
        var level = be.getLevel();
        state.fill = Mth.clamp(be.fill(), 0F, 1F);
        state.time = level == null ? 0 : level.getGameTime() + partial;
        state.n = bs.getValue(HarmonicTankBlock.LINKS.get(Direction.NORTH));
        state.s = bs.getValue(HarmonicTankBlock.LINKS.get(Direction.SOUTH));
        state.e = bs.getValue(HarmonicTankBlock.LINKS.get(Direction.EAST));
        state.w = bs.getValue(HarmonicTankBlock.LINKS.get(Direction.WEST));
        state.up = bs.getValue(HarmonicTankBlock.LINKS.get(Direction.UP));
        state.down = bs.getValue(HarmonicTankBlock.LINKS.get(Direction.DOWN));
        // quantos blocos com Vibe há em cima: dá a profundidade para o degradê
        int d = 0;
        BlockPos p = be.getBlockPos();
        while (level != null && d < 32 && level.getBlockState(p).getBlock() instanceof HarmonicTankBlock
                && level.getBlockState(p).getValue(HarmonicTankBlock.LINKS.get(Direction.UP))
                && level.getBlockEntity(p.above()) instanceof HarmonicTankBlockEntity t && t.getVibe() > 0) {
            d++;
            p = p.above();
        }
        state.depthAbove = d;
        state.liquidAbove = d > 0;
        // a tampa (alças em cruz, cubo e ametista) é uma só para o tanque inteiro: quem desenha é o canto de baixo
        state.leader = be.isLeader();
        state.glow = be.getVibe() > 0; // o canto de baixo enche primeiro: sem Vibe nele, o tanque está vazio
        if (state.leader) {
            int[] dm = be.dims();
            state.w0 = dm[0];
            state.h0 = dm[1];
            state.d0 = dm[2];
            int k = be.getBlockState().getValue(HarmonicTankBlock.STAGE);
            items.updateForTopItem(state.strap, CAP.get()[k][0], ItemDisplayContext.NONE, level, null, 0);
            items.updateForTopItem(state.hub, CAP.get()[k][1], ItemDisplayContext.NONE, level, null, 1);
            items.updateForTopItem(state.nub, CAP.get()[k][2], ItemDisplayContext.NONE, level, null, 2);
        }
    }

    @Override
    public AABB getRenderBoundingBox(HarmonicTankBlockEntity be) {
        int[] dm = be.dims();
        BlockPos p = be.getBlockPos();
        return new AABB(p.getX(), p.getY(), p.getZ(), p.getX() + dm[0], p.getY() + dm[1] + 0.5, p.getZ() + dm[2]);
    }

    private void cap(State st, PoseStack pose, SubmitNodeCollector collector) {
        float W = st.w0 * 16, H = st.h0 * 16, D = st.d0 * 16, k = Math.min(st.w0, st.d0);
        int light = st.lightCoords, none = OverlayTexture.NO_OVERLAY;
        // alças: barra de 16 px esticada até a borda de dentro do aro (2 px de cada lado)
        pose.pushPose();
        pose.translate(W / 32, (H - 0.8F) / 16, D / 32);
        pose.pushPose();
        pose.scale((W - 4) / 16, 1, 1);
        st.strap.submit(pose, collector, light, none, 0);
        pose.popPose();
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(90));
        pose.scale((D - 4) / 16, 1, 1);
        st.strap.submit(pose, collector, light, none, 0);
        pose.popPose();
        pose.popPose();
        // cubo e ametista crescem com a largura
        pose.pushPose();
        pose.translate(W / 32, (H - 0.7F) / 16, D / 32);
        pose.scale(k, 1, k);
        st.hub.submit(pose, collector, light, none, 0);
        pose.popPose();
        pose.pushPose();
        pose.translate(W / 32, (H + 0.8F * k) / 16, D / 32);
        pose.scale(k, k, k);
        st.nub.submit(pose, collector, st.glow ? FULL_BRIGHT : light, none, 0);
        pose.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public void submit(State st, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (st.leader) {
            cap(st, pose, collector);
        }
        if (st.fill <= 0.001F) {
            return;
        }
        float x0 = st.w ? 0 : 0.9F, x1 = st.e ? 16 : 15.1F, z0 = st.n ? 0 : 0.9F, z1 = st.s ? 16 : 15.1F;
        float lo = st.down ? 0 : 3, hi = st.up ? 16 : 14;
        float top = lo + (hi - lo) * st.fill;
        boolean surface = !st.liquidAbove && (st.fill < 0.999F || !st.up);
        float scroll = st.time * 0.012F; // o brilho sobe devagar
        float flicker = 1F;
        collector.submitCustomGeometry(pose, LIQUID, (p, buf) -> {
            if (!st.n) {
                side(p, buf, st, x1, z0, x0, z0, lo, top, scroll, flicker, 0, 0, -1, surface);
            }
            if (!st.s) {
                side(p, buf, st, x0, z1, x1, z1, lo, top, scroll, flicker, 0, 0, 1, surface);
            }
            if (!st.w) {
                side(p, buf, st, x0, z0, x0, z1, lo, top, scroll, flicker, -1, 0, 0, surface);
            }
            if (!st.e) {
                side(p, buf, st, x1, z1, x1, z0, lo, top, scroll, flicker, 1, 0, 0, surface);
            }
            if (surface) {
                float wave = st.fill < 0.999F ? 0.25F : 0F;
                int c = color(0.98F, flicker);
                float t = st.time * 0.08F;
                vertex(p, buf, x0, top + wave * Mth.sin(t), z0, x0 / 16, z0 / 16 + scroll, c, 0, 1, 0);
                vertex(p, buf, x0, top + wave * Mth.sin(t + 1.7F), z1, x0 / 16, z1 / 16 + scroll, c, 0, 1, 0);
                vertex(p, buf, x1, top + wave * Mth.sin(t + 3.1F), z1, x1 / 16, z1 / 16 + scroll, c, 0, 1, 0);
                vertex(p, buf, x1, top + wave * Mth.sin(t + 4.6F), z0, x1 / 16, z0 / 16 + scroll, c, 0, 1, 0);
            }
        });
    }

    /** Um lado: degradê por profundidade e, na superfície, uma linha clara de 1 px. */
    private static void side(PoseStack.Pose p, VertexConsumer buf, State st, float ax, float az, float bx, float bz, float lo, float top,
                             float scroll, float flicker, float nx, float ny, float nz, boolean surface) {
        float line = surface ? Math.max(lo, top - 1) : top;
        float ua = (ax + az) / 16, ub = (bx + bz) / 16;
        int cTop = color(shade(st, line, top), flicker), cLo = color(shade(st, lo, top), flicker);
        quad(p, buf, ax, az, bx, bz, lo, line, ua, ub, scroll, cLo, cTop, nx, ny, nz);
        if (surface && line < top) {
            int c = color(0.9F, flicker);
            quad(p, buf, ax, az, bx, bz, line, top, ua, ub, scroll, c, c, nx, ny, nz);
        }
    }

    /** 1 na superfície, até 0,5 lá no fundo (em pixels abaixo da superfície do tanque). */
    private static float shade(State st, float y, float top) {
        float depth = st.depthAbove * 16 + (top - y);
        return Math.max(0.5F, 0.82F - depth / 64F * 0.3F);
    }

    private static int color(float k, float flicker) {
        int r = (int) (190 * k), g = (int) (128 * k), b = (int) (255 * Math.min(1F, k + 0.1F));
        int a = 255;
        return a << 24 | Math.min(255, r) << 16 | Math.min(255, g) << 8 | Math.min(255, b);
    }

    private static void quad(PoseStack.Pose p, VertexConsumer buf, float ax, float az, float bx, float bz, float y0, float y1, float ua, float ub,
                             float scroll, int c0, int c1, float nx, float ny, float nz) {
        vertex(p, buf, ax, y1, az, ua, (16 - y1) / 16 + scroll, c1, nx, ny, nz);
        vertex(p, buf, ax, y0, az, ua, (16 - y0) / 16 + scroll, c0, nx, ny, nz);
        vertex(p, buf, bx, y0, bz, ub, (16 - y0) / 16 + scroll, c0, nx, ny, nz);
        vertex(p, buf, bx, y1, bz, ub, (16 - y1) / 16 + scroll, c1, nx, ny, nz);
    }

    private static void vertex(PoseStack.Pose p, VertexConsumer buf, float x, float y, float z, float u, float v, int color,
                               float nx, float ny, float nz) {
        buf.addVertex(p, x / 16, y / 16, z / 16).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT)
                .setNormal(p, nx, ny, nz);
    }
}

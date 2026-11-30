package com.mistech.mistechmod.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.rune.RuneDeskBlockEntity;
import com.mistech.mistechmod.rune.RuneType;
import com.mistech.mistechmod.rune.StrokeSet;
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
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.Vec3;

/**
 * Em cima da Escrivaninha: o papel, a runa sendo escrita (tinta nos traços feitos, pontinhos no que falta), o alvo,
 * o seletor de runas à esquerda (acesas as aprendidas) e, escrevendo, a pena com a ponta (bolinha) no mouse.
 * Traçada a runa, os materiais que ela pede flutuam em cima do papel até serem entregues.
 */
public class RuneDeskRenderer implements BlockEntityRenderer<RuneDeskBlockEntity, RuneDeskRenderer.State> {
    private static final float TOP = 15F / 16F, SIZE = 0.45F, PAPER = 0.95F, PX = SIZE / 16F, ON_PAPER = 0.012F;
    private static final Supplier<ItemStack> INK = marker("ink_dot");
    private static final Supplier<ItemStack> SKETCH = marker("ink_sketch");
    private static final Supplier<ItemStack> TARGET = marker("roll_target");
    private static final Supplier<ItemStack> POINT = marker("roll_cursor");
    private static final Supplier<ItemStack> SLOT = marker("rune_slot");
    private static final Supplier<ItemStack> SLOT_SELECTED = marker("rune_slot_selected");
    private static final Supplier<ItemStack> QUILL = com.google.common.base.Suppliers.memoize(() -> new ItemStack(Mistech.QUILL.get()));
    private static final List<Supplier<ItemStack>> GLYPHS = new ArrayList<>();

    static {
        for (RuneType r : RuneType.values()) {
            GLYPHS.add(marker("rune_glyph_" + r.getSerializedName()));
        }
    }

    private final ItemModelResolver itemModelResolver;

    private static Supplier<ItemStack> marker(String name) {
        return com.google.common.base.Suppliers.memoize(() -> {
            ItemStack s = new ItemStack(net.minecraft.world.item.Items.STICK);
            s.set(net.minecraft.core.component.DataComponents.ITEM_MODEL, net.minecraft.resources.Identifier.fromNamespaceAndPath(Mistech.MODID, name));
            return s;
        });
    }

    public RuneDeskRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    public static class State extends BlockEntityRenderState {
        float yaw;
        boolean hasPaper, active;
        List<float[]> inked = List.of();
        List<float[]> sketch = List.of();
        float @Nullable [] next;
        float cursorX, cursorY, time;
        int selected;
        float selectorX;
        boolean[] known = new boolean[RuneType.values().length];
        ItemStackRenderState paper = new ItemStackRenderState();
        ItemStackRenderState ink = new ItemStackRenderState();
        ItemStackRenderState light = new ItemStackRenderState();
        ItemStackRenderState target = new ItemStackRenderState();
        ItemStackRenderState point = new ItemStackRenderState();
        ItemStackRenderState quill = new ItemStackRenderState();
        ItemStackRenderState slot = new ItemStackRenderState();
        ItemStackRenderState slotSelected = new ItemStackRenderState();
        List<ItemStackRenderState> glyphs = new ArrayList<>();
        List<ItemStackRenderState> materials = new ArrayList<>();
        boolean[] given = new boolean[4];
        float infuse = -1F; // 0..1 enquanto os itens entram no papel
        ItemStackRenderState result = new ItemStackRenderState();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(RuneDeskBlockEntity desk, State state, float partialTicks, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(desk, state, partialTicks, cameraPosition, breakProgress);
        var level = desk.getLevel();
        state.active = GrindClient.isActiveAt(desk.getBlockPos());
        state.yaw = state.active ? GrindClient.anchorYaw()
                : desk.getBlockState().getValue(HorizontalDirectionalBlock.FACING).getOpposite().toYRot();
        state.hasPaper = !desk.getPaper().isEmpty();
        state.cursorX = GrindClient.cursorX();
        state.cursorY = GrindClient.cursorY();
        state.time = level == null ? 0 : level.getGameTime() + partialTicks;
        state.selected = desk.getRune().ordinal();
        state.selectorX = desk.selectorX();
        StrokeSet s = desk.getRune().strokes();
        int[][] pts = s.points();
        int done = Math.min(desk.getProgress(), pts.length);
        List<float[]> inked = new ArrayList<>();
        for (int i = 0; i < done; i++) {
            inked.add(new float[]{pts[i][0], pts[i][1]});
            if (s.joinedToPrevious(i)) {
                float dx = pts[i][0] - pts[i - 1][0], dy = pts[i][1] - pts[i - 1][1];
                int steps = (int) Math.ceil(Math.max(Math.abs(dx), Math.abs(dy)) * 2);
                for (int k = 1; k < steps; k++) {
                    inked.add(new float[]{pts[i - 1][0] + dx * k / steps, pts[i - 1][1] + dy * k / steps});
                }
            }
        }
        state.inked = inked;
        List<float[]> sketch = new ArrayList<>();
        for (int i = done + 1; i < pts.length; i++) {
            sketch.add(new float[]{pts[i][0], pts[i][1]});
        }
        state.sketch = sketch;
        state.next = state.active && done < pts.length ? new float[]{pts[done][0], pts[done][1]} : null;
        itemModelResolver.updateForTopItem(state.paper, desk.getPaper(), ItemDisplayContext.FIXED, level, null, 0);
        itemModelResolver.updateForTopItem(state.ink, INK.get(), ItemDisplayContext.FIXED, level, null, 1);
        itemModelResolver.updateForTopItem(state.light, SKETCH.get(), ItemDisplayContext.FIXED, level, null, 2);
        itemModelResolver.updateForTopItem(state.target, TARGET.get(), ItemDisplayContext.FIXED, level, null, 3);
        itemModelResolver.updateForTopItem(state.point, POINT.get(), ItemDisplayContext.FIXED, level, null, 4);
        itemModelResolver.updateForTopItem(state.quill, QUILL.get(), ItemDisplayContext.FIXED, level, null, 5);
        itemModelResolver.updateForTopItem(state.slot, SLOT.get(), ItemDisplayContext.FIXED, level, null, 6);
        itemModelResolver.updateForTopItem(state.slotSelected, SLOT_SELECTED.get(), ItemDisplayContext.FIXED, level, null, 7);
        var player = Minecraft.getInstance().player;
        List<String> known = player == null ? List.of() : player.getData(Mistech.KNOWN_RUNES);
        state.glyphs = new ArrayList<>();
        for (RuneType r : RuneType.values()) {
            state.known[r.ordinal()] = known.contains(r.getSerializedName());
            ItemStackRenderState g = new ItemStackRenderState();
            itemModelResolver.updateForTopItem(g, GLYPHS.get(r.ordinal()).get(), ItemDisplayContext.FIXED, level, null, 10 + r.ordinal());
            state.glyphs.add(g);
        }
        state.materials = new ArrayList<>();
        if (desk.isTraced()) {
            net.minecraft.world.item.Item[] need = desk.getRune().materials();
            for (int i = 0; i < need.length; i++) {
                ItemStackRenderState m = new ItemStackRenderState();
                itemModelResolver.updateForTopItem(m, new ItemStack(need[i]), ItemDisplayContext.FIXED, level, null, 20 + i);
                state.materials.add(m);
                state.given[i] = desk.isGiven(i);
            }
        }
        state.infuse = desk.isInfusing() ? Mth.clamp((state.time - desk.getInfuseStart()) / RuneDeskBlockEntity.INFUSE_TICKS, 0F, 1F) : -1F;
        itemModelResolver.updateForTopItem(state.result, desk.getResult(), ItemDisplayContext.GROUND, level, null, 30);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5F, TOP, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(-state.yaw)); // +Z = longe de quem escreve, direita da tela = -X
        if (state.hasPaper) {
            flat(state.paper, pose, collector, state.lightCoords, 0F, 0F, PAPER, 0.002F, 0.02F);
            for (float[] p : state.inked) {
                flat(state.ink, pose, collector, state.lightCoords, px(p[0]), px(p[1]), 1.5F * PX, ON_PAPER, 0.1F);
            }
            if (state.active) {
                for (float[] p : state.sketch) {
                    flat(state.light, pose, collector, state.lightCoords, px(p[0]), px(p[1]), 1.0F * PX, ON_PAPER, 0.1F);
                }
            }
            if (state.next != null) {
                float pulse = 1F + 0.15F * Mth.sin(state.time * 0.35F);
                flat(state.target, pose, collector, LightCoordsUtil.FULL_BRIGHT, px(state.next[0]), px(state.next[1]), 4F * PX * pulse,
                        ON_PAPER + 0.002F, 0.1F);
            }
            int n = state.materials.size();
            for (int i = 0; i < n; i++) {
                float side = (i - (n - 1) / 2F) * -0.62F; // um de cada lado do papel
                if (state.infuse >= 0F) {
                    // fundindo: sobem do canto, giram em volta do papel e entram nele encolhendo
                    float t = state.infuse, e = t * t * (3F - 2F * t);
                    float ang = (float) Math.PI * (i + 2F * e), r = Mth.abs(side) * (1F - e);
                    pose.pushPose();
                    pose.translate(Mth.cos(ang) * r * Math.signum(side == 0 ? 1 : side), 0.03F + 0.3F * Mth.sin(t * (float) Math.PI), Mth.sin(ang) * r * 0.6F + (-0.22F + 0.12F * i) * (1F - e));
                    pose.mulPose(Axis.YP.rotationDegrees(state.time * 12F));
                    float sc = 0.28F * (1F - e * e);
                    pose.scale(sc, sc, sc);
                    state.materials.get(i).submit(pose, collector, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
                    pose.popPose();
                } else if (state.given[i]) {
                    // entregue: deitado na mesa, ao lado do papel
                    flat(state.materials.get(i), pose, collector, state.lightCoords, side, -0.22F + 0.12F * i, 0.26F, 0.02F, 0.6F);
                } else {
                    // ainda falta: flutua sobre o lugar dele, girando devagar (é o que pedir)
                    pose.pushPose();
                    pose.translate(side, 0.25F + 0.03F * Mth.sin(state.time * 0.1F + i), -0.22F + 0.12F * i);
                    pose.mulPose(Axis.YP.rotationDegrees(state.time * 3F));
                    pose.scale(0.3F, 0.3F, 0.3F);
                    state.materials.get(i).submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                    pose.popPose();
                }
            }
        }
        if (!state.result.isEmpty()) {
            // o Papel Rúnico pronto flutua sobre a mesa até alguém pegar (botão direito)
            pose.pushPose();
            pose.translate(0F, 0.35F + 0.04F * Mth.sin(state.time * 0.1F), 0F);
            pose.mulPose(Axis.YP.rotationDegrees(state.time * 2F));
            pose.scale(0.6F, 0.6F, 0.6F);
            state.result.submit(pose, collector, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        if (state.active) {
            // seletor de runas: espaços de hotbar flutuando ao lado da mesa; só as aprendidas aparecem, moldura na escolhida
            int n = state.glyphs.size();
            float slot = cursorZ(GrindClient.selectorY(0, n)) - cursorZ(GrindClient.selectorY(1, n));
            for (int i = 0; i < n; i++) {
                float x = cursorX(state.selectorX), z = cursorZ(GrindClient.selectorY(i, n));
                float lift = 0.1F + 0.006F * Mth.sin(state.time * 0.08F);
                flat(state.slot, pose, collector, LightCoordsUtil.FULL_BRIGHT, x, z, slot, lift, 0.1F);
                if (state.known[i]) {
                    flat(state.glyphs.get(i), pose, collector, LightCoordsUtil.FULL_BRIGHT, x, z, slot * 0.8F, lift + 0.003F, 0.1F);
                    if (i == state.selected) {
                        flat(state.slotSelected, pose, collector, LightCoordsUtil.FULL_BRIGHT, x, z, slot * 1.15F, lift + 0.006F, 0.1F);
                    }
                }
            }
            // a ponta da pena (canto de baixo à esquerda do ícone) fica na bolinha, onde o clique conta
            float x = cursorX(state.cursorX), z = cursorZ(state.cursorY);
            flat(state.quill, pose, collector, state.lightCoords, x - 0.093F, z + 0.1F, 0.3F, 0.035F, 0.1F);
            flat(state.point, pose, collector, LightCoordsUtil.FULL_BRIGHT, x, z, 1.6F * PX, 0.06F, 0.1F);
        }
        pose.popPose();
    }

    /** Coordenada local de uma coluna/linha da runa (0..15) no papel: direita da tela = -X, baixo da tela = -Z. */
    private static float px(float p) {
        return -((p + 0.5F) / 16F - 0.5F) * SIZE;
    }

    private static float cursorX(float c) {
        return px((c + 1F) / 2F * 16F - 0.5F);
    }

    private static float cursorZ(float c) {
        return px((c + 1F) / 2F * 16F - 0.5F);
    }

    /** Ícone deitado no papel, centrado em (x, z) locais; thin = espessura relativa (o papel quase sem espessura). */
    private static void flat(ItemStackRenderState item, PoseStack pose, SubmitNodeCollector collector, int light,
                             float x, float z, float size, float lift, float thin) {
        if (item.isEmpty()) {
            return;
        }
        pose.pushPose();
        pose.translate(x, lift, z);
        pose.mulPose(Axis.XP.rotationDegrees(90F));
        pose.scale(size, size, size * thin);
        item.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}

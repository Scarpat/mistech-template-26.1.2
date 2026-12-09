package com.mistech.mistechmod.client;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.harmony.StumpFurnaceMenu;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

/**
 * Tela da Fornalha-Tronco. Textura em textures/gui/stump_furnace.png (gerada por tools/harmonia/furnace_gui.py):
 * painel 176x166 em (0,0); seta cheia 24x16 em (176,0); barra de Vibe cheia 10x52 em (176,16).
 */
public class StumpFurnaceScreen extends AbstractContainerScreen<StumpFurnaceMenu> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Mistech.MODID, "textures/gui/stump_furnace.png");
    static final int BAR_X = 26, BAR_Y = 17, BAR_W = 10, BAR_H = 52;
    static final int ARROW_X = 84, ARROW_Y = 35;

    public StumpFurnaceScreen(StumpFurnaceMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected void init() {
        super.init();
        titleLabelX = (imageWidth - font.width(title)) / 2;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        int x = leftPos, y = topPos;
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, 0F, 0F, imageWidth, imageHeight, 256, 256);
        int arrow = Mth.ceil(menu.progress() * 24F);
        if (arrow > 0) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + ARROW_X, y + ARROW_Y, 176F, 0F, arrow, 16, 256, 256);
        }
        int fill = Mth.ceil(menu.vibe() / (float) menu.capacity() * BAR_H);
        if (fill > 0) { // enche de baixo para cima
            int off = BAR_H - fill;
            graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + BAR_X, y + BAR_Y + off, 176F, 16F + off, BAR_W, fill, 256, 256);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        int rx = mouseX - leftPos, ry = mouseY - topPos;
        if (rx >= BAR_X && rx < BAR_X + BAR_W && ry >= BAR_Y && ry < BAR_Y + BAR_H) {
            graphics.setTooltipForNextFrame(Component.translatable("mistech.stump_furnace.vibe_tooltip", menu.vibe(), menu.capacity()), mouseX, mouseY);
        }
    }
}

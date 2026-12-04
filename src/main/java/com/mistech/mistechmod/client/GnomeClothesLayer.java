package com.mistech.mistechmod.client;

import com.mistech.mistechmod.Mistech;
import com.mistech.mistechmod.gnome.GnomeClothes;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;

/** Desenha as roupas de gnomo no jogador, vestidas na armadura ou no Curios, com a cor do item (tingível). */
public class GnomeClothesLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    /** Cores de fábrica (quando não tingidas): gorro vermelho, túnica verde-musgo, botas marrons. */
    public static final int HAT_COLOR = 0xFFC42C28, TUNIC_COLOR = 0xFF5C783A, BOOTS_COLOR = 0xFF6E4828;

    private final GnomeClothesModel hat, tunic, boots;

    public GnomeClothesLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, EntityModelSet models) {
        super(parent);
        hat = new GnomeClothesModel(models.bakeLayer(GnomeClothesModel.HAT));
        tunic = new GnomeClothesModel(models.bakeLayer(GnomeClothesModel.TUNIC));
        boots = new GnomeClothesModel(models.bakeLayer(GnomeClothesModel.BOOTS));
    }

    private static Identifier tex(String name) {
        return Identifier.fromNamespaceAndPath(Mistech.MODID, "textures/entity/gnome_clothes/" + name + ".png");
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        var level = Minecraft.getInstance().level;
        if (state.isInvisible || level == null || !(level.getEntity(state.id) instanceof Player player)) {
            return;
        }
        draw(player, Mistech.GNOME_HAT.get(), EquipmentSlot.HEAD, hat, "hat", HAT_COLOR, pose, collector, light, state);
        draw(player, Mistech.GNOME_TUNIC.get(), EquipmentSlot.CHEST, tunic, "tunic", TUNIC_COLOR, pose, collector, light, state);
        draw(player, Mistech.GNOME_BOOTS.get(), EquipmentSlot.FEET, boots, "boots", BOOTS_COLOR, pose, collector, light, state);
    }

    private static boolean draw(Player player, Item item, EquipmentSlot slot, GnomeClothesModel model, String name, int color,
                                PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state) {
        ItemStack stack = GnomeClothes.stack(player, item, slot);
        if (stack.isEmpty()) {
            return false;
        }
        renderColoredCutoutModel(model, tex(name), pose, collector, light, state, DyedItemColor.getOrDefault(stack, color), 1);
        renderColoredCutoutModel(model, tex(name + "_overlay"), pose, collector, light, state, -1, 2); // detalhes sem tinta
        return true;
    }
}

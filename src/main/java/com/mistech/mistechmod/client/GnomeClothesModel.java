package com.mistech.mistechmod.client;

import com.mistech.mistechmod.Mistech;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;

/**
 * Modelos das roupas de gnomo, presos nas partes do jogador (seguem cabeça, corpo, braços e pernas).
 * Gorro: cone em degraus que cai pra trás. Túnica: corpo largo com saia e meia-manga. Botas: cano dobrado e bico curvo.
 * Texturas em tons de cinza (assets/mistech/textures/entity/gnome_clothes/), pintadas pela cor do item (tingível).
 */
public class GnomeClothesModel extends HumanoidModel<AvatarRenderState> {
    public static final ModelLayerLocation HAT = layer("gnome_hat");
    public static final ModelLayerLocation TUNIC = layer("gnome_tunic");
    public static final ModelLayerLocation BOOTS = layer("gnome_boots");

    public GnomeClothesModel(ModelPart root) {
        super(root);
    }

    private static ModelLayerLocation layer(String name) {
        return new ModelLayerLocation(Identifier.fromNamespaceAndPath(Mistech.MODID, name), "main");
    }

    private static MeshDefinition empty() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
        mesh.getRoot().clearRecursively();
        return mesh;
    }

    public static LayerDefinition hat() {
        MeshDefinition mesh = empty();
        // gorro de gnomo: a base veste a cabeça e desce até a testa; cada gomo de cima afina e tomba mais pra trás,
        // até a ponta cair nas costas (como o chapéu dos gnomos, mas na escala do jogador, sem esticar os pixels)
        PartDefinition seg = mesh.getRoot().getChild("head").addOrReplaceChild("gnome_hat", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-5.0F, -5.0F, -5.0F, 10, 5, 10)
                .texOffs(0, 40).addBox(-6.0F, -0.5F, -6.0F, 12, 1, 12),    // aba em volta
                PartPose.offset(0.0F, -5.0F, 0.0F));
        int[][] tiers = {{0, 15, 8, 4}, {32, 15, 6, 4}, {0, 27, 4, 4}, {16, 27, 3, 3}, {28, 27, 2, 3}};
        float[] bend = {-0.22F, -0.32F, -0.45F, -0.6F, -0.8F};
        // cada gomo gira pela borda da FRENTE: a frente fica colada no gomo de baixo (sem buraco)
        // e a traseira afunda dentro dele
        float up = 5.0F, frontZ = -5.0F, parentW = 10.0F;
        for (int i = 0; i < tiers.length; i++) {
            int[] t = tiers[i];
            float half = t[2] / 2.0F;
            seg = seg.addOrReplaceChild("tier" + i, CubeListBuilder.create().texOffs(t[0], t[1]).addBox(-half, -t[3], 0.0F, t[2], t[3], t[2]),
                    PartPose.offsetAndRotation(0.0F, -up, frontZ + (parentW - t[2]) / 2.0F, bend[i], 0.0F, 0.0F));
            up = t[3] - 0.5F;
            frontZ = 0.0F;
            parentW = t[2];
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition tunic() {
        MeshDefinition mesh = empty();
        PartDefinition root = mesh.getRoot();
        root.getChild("body").addOrReplaceChild("gnome_tunic", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4.5F, -0.5F, -2.5F, 9, 11, 5)
                .texOffs(28, 0).addBox(-5.0F, 10.5F, -3.0F, 10, 3, 6),     // saia abrindo
                PartPose.ZERO);
        root.getChild("right_arm").addOrReplaceChild("gnome_sleeve", CubeListBuilder.create()
                .texOffs(0, 16).addBox(-3.5F, -2.5F, -2.5F, 5, 7, 5), PartPose.ZERO);
        root.getChild("left_arm").addOrReplaceChild("gnome_sleeve", CubeListBuilder.create()
                .texOffs(0, 16).mirror().addBox(-1.5F, -2.5F, -2.5F, 5, 7, 5), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32);
    }

    public static LayerDefinition boots() {
        MeshDefinition mesh = empty();
        PartDefinition root = mesh.getRoot();
        for (String leg : new String[] {"right_leg", "left_leg"}) {
            root.getChild(leg).addOrReplaceChild("gnome_boot", CubeListBuilder.create()
                    .texOffs(0, 0).addBox(-2.5F, 7.5F, -2.5F, 5, 5, 5)      // cano
                    .texOffs(0, 16).addBox(-3.0F, 6.5F, -3.0F, 6, 2, 6)     // dobra do cano
                    .texOffs(0, 10).addBox(-1.5F, 10.5F, -5.5F, 3, 2, 3)    // bico
                    .texOffs(12, 10).addBox(-1.0F, 8.5F, -6.5F, 2, 3, 1),   // bico virado pra cima
                    PartPose.ZERO);
        }
        return LayerDefinition.create(mesh, 32, 32);
    }
}

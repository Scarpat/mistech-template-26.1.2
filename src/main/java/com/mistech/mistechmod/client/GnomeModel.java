package com.mistech.mistechmod.client;

import com.mistech.mistechmod.Mistech;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Modelo do Gnomo (feito no Blockbench, adaptado para o 26.1): rosto com barba e nariz, pés, chapéu e mãos (a direita segura o cajado). */
public class GnomeModel extends EntityModel<GnomeRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(Mistech.MODID, "gnome"), "main");

    private final ModelPart face;
    private final ModelPart leftFoot;
    private final ModelPart rightFoot;
    private final ModelPart hat;
    private final ModelPart staffHand;
    private final ModelPart otherHand;

    public GnomeModel(ModelPart root) {
        super(root);
        this.face = root.getChild("Face");
        this.leftFoot = root.getChild("bone");
        this.rightFoot = root.getChild("bone2");
        this.hat = root.getChild("Hat");
        this.staffHand = root.getChild("Hand");
        this.otherHand = root.getChild("Hand2");
        this.herbs = face.hasChild("garden_herbs") ? face.getChild("garden_herbs") : null;
        this.trowel = staffHand.hasChild("garden_trowel") ? staffHand.getChild("garden_trowel") : null;
    }

    /** Raminhos saindo do cesto do jardineiro (só nele); aparecem quando o cesto tem colheita. */
    private final @org.jspecify.annotations.Nullable ModelPart herbs;
    /** A pazinha do jardineiro; cavando, vira com a lâmina para baixo. */
    private final @org.jspecify.annotations.Nullable ModelPart trowel;

    public static final ModelLayerLocation BAND_LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(Mistech.MODID, "band_gnome"), "main");

    /**
     * Banda de Um Gnomo Só: o gnomo com bumbo nas costas (prato em cima e pau de chuva cruzado atrás), didgeridoo
     * e tigela pendurados dos lados, flauta numa mão e chocalho na outra. Textura: entity/band_gnome.png (v >= 40).
     */
    public static LayerDefinition createBandLayer() {
        MeshDefinition mesh = createMesh();
        PartDefinition root = mesh.getRoot();
        PartDefinition face = root.getChild("Face");
        face.addOrReplaceChild("band_drum", CubeListBuilder.create().texOffs(0, 40).addBox(-3.0F, -6.0F, 4.0F, 6.0F, 6.0F, 3.0F)
                .texOffs(20, 40).addBox(-2.0F, -8.0F, 3.5F, 4.0F, 1.0F, 4.0F)
                .texOffs(40, 40).addBox(-0.5F, -7.0F, 5.0F, 1.0F, 1.0F, 1.0F), PartPose.ZERO);
        face.addOrReplaceChild("band_rain_stick", CubeListBuilder.create().texOffs(0, 50).addBox(-0.5F, -6.0F, 0.0F, 1.0F, 12.0F, 1.0F),
                PartPose.offsetAndRotation(0.0F, -3.0F, 7.0F, 0.0F, 0.0F, 0.785F));
        face.addOrReplaceChild("band_didgeridoo", CubeListBuilder.create().texOffs(6, 50).addBox(-0.5F, -7.0F, -0.5F, 1.0F, 10.0F, 1.0F),
                PartPose.offsetAndRotation(-2.5F, -1.0F, 3.0F, 0.25F, 0.0F, 0.0F));
        face.addOrReplaceChild("band_bowl", CubeListBuilder.create().texOffs(12, 50).addBox(0.0F, -1.0F, -1.5F, 2.0F, 2.0F, 3.0F),
                PartPose.offset(2.0F, -0.5F, 2.0F));
        root.getChild("Hand").addOrReplaceChild("band_flute", CubeListBuilder.create().texOffs(24, 50).addBox(-0.5F, -7.0F, -0.5F, 1.0F, 7.0F, 1.0F),
                PartPose.offsetAndRotation(0.0F, -1.0F, -0.5F, -0.5F, 0.0F, 0.35F));
        root.getChild("Hand2").addOrReplaceChild("band_rattle", CubeListBuilder.create().texOffs(30, 50).addBox(-0.5F, -3.0F, -0.5F, 1.0F, 3.0F, 1.0F)
                .texOffs(36, 50).addBox(-1.5F, -6.0F, -1.5F, 3.0F, 3.0F, 3.0F), PartPose.offset(0.0F, -1.0F, -0.5F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    public static final ModelLayerLocation GARDENER_LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(Mistech.MODID, "gardener_gnome"), "main");

    /**
     * Gnomo Jardineiro: cesto de vime nas costas com um maço de ervas saindo (sálvia, lavanda, camomila) e uma pazinha
     * de jardim na mão do cajado. Textura: entity/gardener_gnome.png (v >= 40).
     */
    public static LayerDefinition createGardenerLayer() {
        MeshDefinition mesh = createMesh();
        PartDefinition root = mesh.getRoot();
        PartDefinition face = root.getChild("Face");
        face.addOrReplaceChild("garden_basket", CubeListBuilder.create().texOffs(0, 40).addBox(-2.5F, -5.0F, 4.0F, 5.0F, 4.0F, 3.0F), PartPose.ZERO);
        // 3 raminhos finos dentro do cesto (topo em y = -5), saindo só 1 px pela boca: longe do chapéu
        PartDefinition herbs = face.addOrReplaceChild("garden_herbs", CubeListBuilder.create(), PartPose.ZERO);
        herbs.addOrReplaceChild("sprig_sage", CubeListBuilder.create().texOffs(16, 40).addBox(-0.5F, -2.0F, -0.5F, 1.0F, 2.0F, 1.0F),
                PartPose.offsetAndRotation(-1.3F, -4.0F, 5.0F, 0.0F, 0.0F, -0.2F));
        herbs.addOrReplaceChild("sprig_lavender", CubeListBuilder.create().texOffs(20, 40).addBox(-0.5F, -2.0F, -0.5F, 1.0F, 2.0F, 1.0F),
                PartPose.offsetAndRotation(0.2F, -4.0F, 5.6F, 0.15F, 0.0F, 0.05F));
        herbs.addOrReplaceChild("sprig_chamomile", CubeListBuilder.create().texOffs(24, 40).addBox(-0.5F, -2.0F, -0.5F, 1.0F, 2.0F, 1.0F),
                PartPose.offsetAndRotation(1.4F, -4.0F, 5.0F, 0.0F, 0.0F, 0.25F));
        root.getChild("Hand").addOrReplaceChild("garden_trowel", CubeListBuilder.create().texOffs(0, 50).addBox(-0.5F, -3.0F, -0.5F, 1.0F, 3.0F, 1.0F)
                .texOffs(6, 50).addBox(-1.0F, -6.0F, -0.5F, 2.0F, 3.0F, 1.0F), PartPose.offsetAndRotation(0.0F, -1.0F, -0.5F, -0.6F, 0.0F, 0.0F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition createBodyLayer() {
        return LayerDefinition.create(createMesh(), 64, 64);
    }

    /** A malha do gnomo, para as variantes (Mercador, Corrompido) acrescentarem peças. */
    public static MeshDefinition createMesh() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        partdefinition.addOrReplaceChild("Face", CubeListBuilder.create().texOffs(0, 7).addBox(-2.0F, -4.0F, 0.0F, 4.0F, 5.0F, 4.0F, new CubeDeformation(0.0F))
                .texOffs(10, 25).addBox(-2.0F, -1.0F, -1.0F, 4.0F, 3.0F, 2.0F, new CubeDeformation(0.0F))
                .texOffs(26, 25).addBox(-1.0F, -2.0F, -2.0F, 2.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 22.0F, -3.0F));

        PartDefinition bone = partdefinition.addOrReplaceChild("bone", CubeListBuilder.create(), PartPose.offset(-2.0F, 24.0F, -3.0F));
        bone.addOrReplaceChild("cube_r1", CubeListBuilder.create().texOffs(16, 7).addBox(-1.0F, -2.0F, -1.0F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.3054F, 0.0F));

        PartDefinition bone2 = partdefinition.addOrReplaceChild("bone2", CubeListBuilder.create(), PartPose.offset(2.0F, 24.0F, -3.0F));
        bone2.addOrReplaceChild("cube_r2", CubeListBuilder.create().texOffs(16, 13).addBox(-1.0F, -2.0F, -1.0F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, -0.3054F, 0.0F));

        PartDefinition hat = partdefinition.addOrReplaceChild("Hat", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, 4.0F, -5.0F, 6.0F, 1.0F, 6.0F, new CubeDeformation(0.0F)),
                PartPose.offset(1.0F, 14.0F, 1.0F));
        hat.addOrReplaceChild("cube_r3", CubeListBuilder.create().texOffs(28, 18).addBox(-2.0F, -2.0F, -2.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -2.618F, 0.0F, 0.0F));
        hat.addOrReplaceChild("cube_r4", CubeListBuilder.create().texOffs(28, 5).addBox(-2.0F, -3.0F, -3.0F, 2.0F, 3.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 1.0F, -1.0F, -1.5708F, 0.0F, 0.0F));
        hat.addOrReplaceChild("cube_r5", CubeListBuilder.create().texOffs(0, 23).addBox(-2.0F, -4.0F, -3.0F, 2.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 3.0F, -1.0F, -0.48F, 0.0F, 0.0F));
        hat.addOrReplaceChild("cube_r6", CubeListBuilder.create().texOffs(24, 0).addBox(-2.0F, -3.0F, -2.0F, 4.0F, 3.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-1.0F, 3.0F, -1.0F, -0.0873F, 0.0F, 0.0F));
        hat.addOrReplaceChild("cube_r7", CubeListBuilder.create().texOffs(0, 16).addBox(-2.0F, -3.0F, -3.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-1.0F, 5.0F, -1.0F, -0.0873F, 0.0F, 0.0F));

        PartDefinition hand = partdefinition.addOrReplaceChild("Hand", CubeListBuilder.create().texOffs(28, 10).addBox(-1.0F, -2.0F, -1.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offset(-3.0F, 22.0F, -1.0F));
        hand.addOrReplaceChild("cube_r8", CubeListBuilder.create().texOffs(22, 25).addBox(0.0F, -11.0F, 0.0F, 1.0F, 11.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-1.0F, 2.0F, 0.0F, 0.3054F, 0.0F, 0.0F));
        hand.addOrReplaceChild("cube_r9", CubeListBuilder.create().texOffs(16, 19).addBox(-2.0F, -2.0F, -2.0F, 3.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, -8.0F, -2.0F, 0.3927F, 0.0F, 0.0F));

        partdefinition.addOrReplaceChild("Hand2", CubeListBuilder.create().texOffs(28, 14).addBox(-1.0F, -2.0F, -1.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offset(3.0F, 22.0F, -1.0F));

        return meshdefinition;
    }

    @Override
    public void setupAnim(GnomeRenderState state) {
        super.setupAnim(state);
        this.staffHand.getChild("cube_r8").visible = !state.worker;
        this.staffHand.getChild("cube_r9").visible = !state.worker;
        float walk = state.walkAnimationPos * 0.9F;
        float speed = Math.min(1.0F, state.walkAnimationSpeed);

        // passinhos
        this.leftFoot.xRot = Mth.cos(walk) * 1.2F * speed;
        this.rightFoot.xRot = Mth.cos(walk + Mth.PI) * 1.2F * speed;

        // pulinho ao andar + respiração parado
        float bob = Math.abs(Mth.sin(walk)) * 1.2F * speed + Mth.sin(state.ageInTicks * 0.08F) * 0.2F;
        this.face.y -= bob;
        this.hat.y -= bob;
        this.staffHand.y -= bob;
        this.otherHand.y -= bob;

        // mãos balançando; a do cajado golpeia ao atacar
        this.staffHand.xRot = Mth.cos(walk + Mth.PI) * 0.35F * speed - Mth.sin(state.attackAnim * Mth.PI) * 1.4F;
        this.otherHand.zRot = -Mth.cos(walk) * 0.25F * speed;

        // ponta do chapéu balança
        this.hat.zRot = Mth.sin(state.ageInTicks * 0.1F) * 0.04F + Mth.sin(walk) * 0.05F * speed;

        if (!Float.isNaN(state.crank)) {
            // maos para o alto acompanhando a manivela, e o corpo indo junto
            float a = Mth.cos(state.crank), b = Mth.sin(state.crank);
            this.staffHand.y -= 5F;
            this.otherHand.y -= 5F;
            this.staffHand.z += -2.5F + b * 1.2F;
            this.otherHand.z += -2.5F + b * 1.2F;
            this.staffHand.x += 1F + a * 1.2F;
            this.otherHand.x += -1F + a * 1.2F;
            this.face.x += a * 0.5F;
            this.hat.x += a * 0.5F;
        }

        if (this.herbs != null) {
            this.herbs.visible = state.basketHerbs;
        }

        if (state.tending) {
            // mexendo na terra: corpo abaixa e inclina para a frente, a pazinha cava num vaivém e a outra mão apoia
            // o corpo todo inclina junto (girando o root em volta do chão, y = 24), assim o chapéu não sai da cabeça
            float t = state.ageInTicks;
            // uma pazada a cada 12 ticks, no ritmo das partículas de terra do servidor (GardenGoal.dig)
            float dig = Mth.sin(t * Mth.TWO_PI / 12F);
            float lean = 0.4F;
            this.root().xRot = lean;
            this.root().y += 24F * (1F - Mth.cos(lean));
            this.root().z -= 24F * Mth.sin(lean);
            // estocada: a mão desce e vai à frente enterrando a lâmina, depois puxa de volta
            float stab = Math.max(0F, dig);
            this.staffHand.xRot = -0.35F - stab * 0.45F;
            this.staffHand.y += stab * 1.2F;
            if (this.trowel != null) {
                this.trowel.xRot = 2.6F + stab * 0.25F; // lâmina para baixo e para a frente
            }
            this.otherHand.xRot = -0.5F;
            this.otherHand.zRot = 0F;
            this.hat.zRot = 0F;
            this.leftFoot.xRot = 0F;
            this.rightFoot.xRot = 0F;
        }

        if (state.dancing) {
            // dança: sobe e desce no ritmo, gira devagar, braços para o alto balançando e pezinhos batendo
            float t = state.ageInTicks;
            float hop = Math.abs(Mth.sin(t * 0.45F)) * 2.2F;
            this.face.y -= hop;
            this.hat.y -= hop;
            this.staffHand.y -= hop + 3.5F; // a mão do cajado sobe sem virar: o cajado continua apontando para cima
            this.otherHand.y -= hop + 1.5F;
            this.staffHand.zRot = Mth.sin(t * 0.45F) * 0.35F;
            this.otherHand.zRot = -2.6F - Mth.sin(t * 0.45F + Mth.PI) * 0.5F;
            this.staffHand.xRot = Mth.sin(t * 0.3F) * 0.3F;
            this.leftFoot.xRot = Mth.sin(t * 0.9F) * 0.6F;
            this.rightFoot.xRot = -Mth.sin(t * 0.9F) * 0.6F;
            this.hat.zRot = Mth.sin(t * 0.45F) * 0.25F;
            this.root().yRot = t * 0.15F;
        }
    }
}

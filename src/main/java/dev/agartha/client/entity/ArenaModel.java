package dev.agartha.client.entity;

import dev.agartha.boss.BossPose;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.world.entity.Mob;

/** The Gale and the Sunwarden. 26.1 animates from a render state; 1.21.1 from the entity. */
final class ArenaModel<T extends Mob> extends HierarchicalModel<T> {
    private static int boxes;
    private static final int DARK = 0, PLATE = 1, EDGE = 2, LIGHT = 3, CLOTH = 4, TRIM = 5, WHITE = 6, GEM = 7;
    // Raise overlapping details by a tenth of a model pixel without changing their atlas UVs.
    private static final CubeDeformation RAISED = new CubeDeformation(0.1F);
    private final boolean gale;
    private final ModelPart root, body;

    ArenaModel(boolean gale) {
        this.root = mesh(gale);
        this.gale = gale;
        body = root.getChild("body");
    }

    private static ModelPart mesh(boolean gale) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition body = joint(mesh.getRoot(), "body", 0, gale ? 17 : 8, 0);
        if (gale) buildGale(body);
        else buildWarden(body);
        return LayerDefinition.create(mesh, 128, 128).bakeRoot();
    }

    private static PartDefinition joint(PartDefinition parent, String name, float x, float y, float z) {
        return parent.addOrReplaceChild(name, CubeListBuilder.create(), PartPose.offset(x, y, z));
    }

    // Each material occupies a 64 by 32 swatch in the boss's own atlas.
    private static void box(PartDefinition part, int material, float x, float y, float z, int w, int h, int d) {
        box(part, material, x, y, z, w, h, d, CubeDeformation.NONE);
    }

    private static void box(PartDefinition part, int material, float x, float y, float z, int w, int h, int d,
                            CubeDeformation deformation) {
        part.addOrReplaceChild("box" + boxes++, CubeListBuilder.create()
                .texOffs(material % 2 * 64, material / 2 * 32).addBox(x, y, z, w, h, d, deformation), PartPose.ZERO);
    }

    private static void buildGale(PartDefinition body) {
        box(body, DARK, -6,-3,-9,12,7,18);
        box(body, PLATE, -5,-4,-7,10,2,15);
        box(body, EDGE, -1,-5,-9,2,2,18);
        box(body, LIGHT, -2,4,-6,4,1,10);
        var head = joint(body,"head",0,0,-8);
        box(head, PLATE,-5,-4,-8,10,8,8);
        box(head, DARK,-4,-2,-9,8,4,2);
        box(head, TRIM,-2,0,-13,4,3,5);
        box(head, EDGE,-1,2,-13,2,2,2, RAISED);
        box(head, WHITE,-1,-5,-9,2,5,2, RAISED);
        for (int s : new int[]{-1,1}) {
            box(head, LIGHT,3*s-1,-1,-9.5F,2,1,1, RAISED);
            box(head, EDGE,5*s-1,-5,-5,2,3,10);
            box(head, WHITE,6*s-1,-7,1,2,2,8);
            var wing = joint(body,"wing"+s,5*s,0,0);
            box(wing, PLATE, s<0?-14:0,-2,-7,14,4,13);
            box(wing, TRIM, s<0?-14:0,-2.5F,-8,14,5,2, RAISED);
            var tip = joint(wing,"tip",14*s,0,-5);
            box(tip, EDGE,s<0?-13:0,-1.5F,-3,13,3,6, RAISED);
            for (int i=0; i<5; i++) {
                int length = 17-i*2;
                float x = s*(2+4*i);
                box(tip, i%2==0?PLATE:CLOTH,x-2,-1,i,4,2,length);
                box(tip, i%2==0?WHITE:EDGE,x-1.5F,-1,i+length,3,2,4);
                box(tip, LIGHT,x-.5F,-1.25F,i+2,1,3,3);
            }
            for (int i=0; i<3; i++)
                box(wing, CLOTH,s*(3+4*i)-2,-1,6,4,2,9-i*2);
        }
        var tail = joint(body,"tail",0,0,8);
        box(tail, PLATE,-3,-2,0,6,5,11);
        box(tail, TRIM,-3.5F,-2.5F,7,7,6,2);
        var streamers = joint(tail,"streamers",0,0,11);
        for (int s : new int[]{-1,1}) {
            box(streamers, EDGE,s*2-1,-1,0,2,2,15);
            box(streamers, LIGHT,s*2-1.5F,-1.5F,14,3,3,4);
        }
    }

    private static void buildWarden(PartDefinition body) {
        box(body,DARK,-5,-3,-3,10,9,6);
        box(body,PLATE,-6,-3,-4,12,4,8, RAISED);
        box(body,TRIM,-5,4,-3.5F,10,2,7, RAISED);
        var heart = joint(body,"heart",0,0,-4);
        box(heart,EDGE,-3,-3,-1,6,6,2);
        box(heart,GEM,-2,-2,-1.5F,4,4,1);
        box(heart,WHITE,-1,-1,-2,2,2,1);
        var head = joint(body,"head",0,-3,0);
        box(head,DARK,-4,-8,-4,8,8,8);
        box(head,PLATE,-4.5F,-8,-4.5F,9,3,9, RAISED);
        box(head,LIGHT,-3,-4.5F,-4.2F,6,1,1);
        box(head,EDGE,-1,-9,-5,2,8,1);
        var halo = joint(body,"halo",0,-6,6);
        for (int i=0; i<12; i++) {
            var ray = joint(halo,"ray"+i,0,0,0);
            box(ray,TRIM,-2,-9,-1,4,2,2);
            box(ray,EDGE,-1,-12,-.5F,2,3,1);
            if (i%2==0) box(ray,WHITE,-.5F,-14,-.5F,1,2,1);
        }
        for (int s : new int[]{-1,1}) {
            box(head,TRIM,s*3-1,-3,-5,2,4,2, RAISED);
            var arm = joint(body,"arm"+s,8*s,-2,0);
            box(arm,PLATE,-3,-2,-4,6,5,8);
            box(arm,EDGE,-3.5F,-2.5F,-4.5F,7,2,9);
            box(arm,LIGHT,-1,3,-1,2,3,2);
            box(arm,DARK,-2,6,-2,4,6,4);
            box(arm,TRIM,-2.5F,6,-2.5F,5,2,5, RAISED);
            box(arm,EDGE,-2.5F,10,-2.5F,5,1,5);
        }
        var mantle = joint(body,"mantle",0,6,0);
        for (int i=0; i<8; i++) {
            var panel = joint(mantle,"panel"+i,0,0,0);
            int length = i%2==0?8:6;
            box(panel,CLOTH,-1.5F,0,-5,3,length,1);
            box(panel,TRIM,-1.5F,length,-5,3,1,1);
            box(panel,LIGHT,-.5F,1,-5.2F,1,3,1);
        }
    }

    private static float wave(float angle) { return (float)Math.sin(angle); }

    @Override public ModelPart root() { return root; }

    @Override public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
                                    float headPitch) {
        var state = gale ? new ArenaRenderers.GaleState() : new ArenaRenderers.WardenState();
        state.poseId = BossPose.of(entity);
        state.ageInTicks = ageInTicks;
        setupAnim(state);
    }

    void setupAnim(ArenaRenderers.PoseState state) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float t = state.ageInTicks;
        BossPose pose = state.poseId;
        boolean down = pose == BossPose.DOWN, charge = pose == BossPose.CHARGE;
        body.y += down ? 2 : wave(t*.12F)*.65F;
        body.getChild("head").xRot = down ? .55F : charge ? -.28F : .06F*wave(t*.14F);
        if (gale) {
            boolean dive = pose == BossPose.DIVE;
            body.xRot = dive ? -.45F : charge ? .18F : .05F*wave(t*.18F);
            for (int s : new int[]{-1,1}) {
                var wing = body.getChild("wing"+s);
                wing.zRot = s*(down?.27F:dive?-.12F:charge?-.85F:.41F*wave(t*.28F));
                wing.yRot = -s*(dive?.82F:down?.55F:.09F);
                wing.getChild("tip").zRot = s*(down?-.25F:dive?.18F:.36F*wave(t*.28F-.95F));
                wing.getChild("tip").yRot = -s*(dive?.55F:.2F);
            }
            var tail = body.getChild("tail");
            tail.yRot = .19F*wave(t*.16F);
            tail.getChild("streamers").yRot = .28F*wave(t*.16F-1);
            tail.xRot = .14F*wave(t*.22F);
        } else {
            var halo = body.getChild("halo");
            halo.zRot = t*.018F;
            halo.y += down ? 4 : 0;
            for (int i=0; i<12; i++) {
                var ray = halo.getChild("ray"+i);
                ray.zRot = i*(float)Math.PI/6;
                ray.yScale = down?.67F:charge?1.15F+.08F*wave(t*.65F):1;
            }
            var heart = body.getChild("heart");
            heart.zRot = .7854F;
            heart.xScale = heart.yScale = 1 + (charge?.2F:.06F)*wave(t*.42F);
            for (int s : new int[]{-1,1}) {
                var arm = body.getChild("arm"+s);
                arm.zRot = -s*(down?.08F:charge?1.23F:.28F+.08F*wave(t*.13F));
                arm.xRot = down?0:charge?-1.9F:-.35F+.13F*wave(t*.13F+s);
            }
            var mantle = body.getChild("mantle");
            mantle.yRot = -t*.025F;
            for (int i=0; i<8; i++) {
                var panel = mantle.getChild("panel"+i);
                panel.yRot = i*(float)Math.PI/4;
                panel.xRot = charge?-.56F:-.15F+.08F*wave(t*.18F+i);
            }
        }
    }
}

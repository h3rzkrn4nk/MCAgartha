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
        setupAnim(ArenaRenderers.state(entity, gale, ageInTicks));
    }

    void setupAnim(ArenaRenderers.PoseState state) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float t = state.ageInTicks;
        if (gale) {
            // Shares of each pose, which run into one another when the pose changes.
            float[] weights = state instanceof ArenaRenderers.GaleState g ? g.weights() : null;
            float w = weights == null ? 0 : weights[BossPose.CHARGE.ordinal()], v = weights == null ? 0 : weights[BossPose.DIVE.ordinal()],
                    d = weights == null ? 0 : weights[BossPose.DOWN.ordinal()], i = 1 - w - v - d;
            float beat = wave(t*.28F), late = wave(t*.28F-.95F);
            body.y += d*2 + (1-d)*wave(t*.12F)*.65F;
            // A positive turn is downwards: nose up while it gathers itself, nose down into the dive.
            body.getChild("head").xRot = d*(.55F+.04F*wave(t*.1F)) - w*.28F + (i+v)*.06F*wave(t*.14F);
            body.xRot = v*.32F - w*.18F + i*.05F*wave(t*.18F);
            for (int s : new int[]{-1,1}) {
                var wing = body.getChild("wing"+s);
                // It beats hard while it gathers itself, and its wings tremble in the wind of the dive.
                wing.zRot = s*(d*(.27F+.03F*wave(t*.1F)) + v*(-.12F+.05F*wave(t*1.3F)) + w*(-.55F+.3F*wave(t*.5F)) + i*.41F*beat);
                wing.yRot = -s*(v*.82F + d*.55F + (w+i)*.09F);
                wing.getChild("tip").zRot = s*(-d*.25F + v*(.18F+.06F*wave(t*1.3F-.8F)) + (w+i)*.36F*late);
                wing.getChild("tip").yRot = -s*(v*.55F + (1-v)*.2F);
            }
            var tail = body.getChild("tail");
            tail.yRot = .19F*wave(t*.16F);
            tail.getChild("streamers").yRot = .28F*wave(t*.16F-1);
            tail.xRot = .14F*wave(t*.22F);
        } else {
            // Shares of lying stunned and of gathering itself, which run into one another.
            float[] motion = state instanceof ArenaRenderers.WardenState w ? w.motion() : new float[2];
            float d = motion[0], c = motion[1], i0 = 1 - d - c;
            body.y += d*(2 + .25F*wave(t*.09F)) + (1-d)*wave(t*.12F)*.65F;
            body.getChild("head").xRot = d*(.55F + .04F*wave(t*.09F)) - c*.28F + i0*.06F*wave(t*.14F);
            var halo = body.getChild("halo");
            halo.zRot = t*.018F;
            halo.y += d*4;
            for (int i=0; i<12; i++) {
                var ray = halo.getChild("ray"+i);
                ray.zRot = i*(float)Math.PI/6;
                ray.yScale = d*.67F + c*(1.15F+.08F*wave(t*.65F)) + i0;
            }
            var heart = body.getChild("heart");
            heart.zRot = .7854F;
            heart.xScale = heart.yScale = 1 + (.06F + .14F*c)*wave(t*.42F);
            for (int s : new int[]{-1,1}) {
                var arm = body.getChild("arm"+s);
                arm.zRot = -s*(d*(.08F+.03F*wave(t*.09F)) + c*1.23F + i0*(.28F+.08F*wave(t*.13F)));
                arm.xRot = c*(-1.9F+.05F*wave(t*.5F+s)) + i0*(-.35F+.13F*wave(t*.13F+s));
            }
            var mantle = body.getChild("mantle");
            mantle.yRot = -t*.025F;
            for (int i=0; i<8; i++) {
                var panel = mantle.getChild("panel"+i);
                panel.yRot = i*(float)Math.PI/4;
                panel.xRot = c*(-.56F+.05F*wave(t*.35F+i)) + (1-c)*(-.15F+.08F*wave(t*.18F+i));
            }
        }
    }
}

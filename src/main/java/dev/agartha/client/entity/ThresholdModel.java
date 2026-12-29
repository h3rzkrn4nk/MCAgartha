package dev.agartha.client.entity;

import dev.agartha.boss.BossPose;
import dev.agartha.client.entity.GuardianIronGolemRenderer.State;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;

/** Floating stone sentinel. The heart and its shutters pivot independently of the shoulders. */
final class ThresholdModel extends HierarchicalModel<IronGolem> {
    // Cell order and dimensions match generate_threshold_atlas.py.
    private enum Piece {
        CHEST(16,8,8), MASK(8,8,7), SHOULDER(9,5,9), ARM(5,8,5),
        FIST(7,8,7), LEG(6,9,6), BOOT(7,5,9), SHUTTER(5,8,2),
        HEART(5,5,3), SPIRE(2,9,2), STAR(3,3,3), WAIST(10,5,6),
        HORN(2,6,2), SEAL(4,7,1), CUFF(6,3,6), FINGER(3,5,3);

        final int w, h, d;
        Piece(int w, int h, int d) { this.w = w; this.h = h; this.d = d; }

        PartDefinition add(PartDefinition parent, String name, float x, float y, float z) {
            var cube = CubeListBuilder.create().texOffs(ordinal()%2*64, ordinal()/2*16)
                    .addBox(-w/2F, -h/2F, -d/2F, w, h, d);
            return parent.addOrReplaceChild(name, cube, PartPose.offset(x,y,z));
        }
    }

    private final PoseEase ease = new PoseEase();
    private final ModelPart root, torso, heart, mask;
    private final ModelPart[] arms = new ModelPart[2], shutters = new ModelPart[2], spires = new ModelPart[6];

    ThresholdModel() {
        root = bake();
        torso = root.getChild("torso");
        heart = torso.getChild("heart");
        mask = torso.getChild("mask");
        for (int i=0; i<2; i++) {
            arms[i] = torso.getChild("arm"+i);
            shutters[i] = torso.getChild("shutter"+i);
        }
        for (int i=0; i<6; i++) spires[i] = torso.getChild("spire"+i);
    }

    private static PartDefinition joint(PartDefinition parent, String name, float x, float y, float z) {
        return parent.addOrReplaceChild(name, CubeListBuilder.create(), PartPose.offset(x,y,z));
    }

    private static ModelPart bake() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var torso = Piece.CHEST.add(root,"torso",0,-1,0);
        Piece.WAIST.add(torso,"waist",0,6,0);
        Piece.SEAL.add(torso,"tabard",0,9,-3.6F);
        Piece.HEART.add(torso,"heart",0,0,-5);
        var mask = Piece.MASK.add(torso,"mask",0,-9,-.5F);
        for (int i=0; i<2; i++) {
            int s = 2*i-1;
            Piece.HORN.add(mask,"horn"+i,4*s,-4,0);
            Piece.SHUTTER.add(torso,"shutter"+i,3.8F*s,0,-7.6F);
            var arm = joint(torso,"arm"+i,11*s,-2,0);
            Piece.SHOULDER.add(arm,"pauldron",0,0,0);
            Piece.ARM.add(arm,"upper",0,5,0);
            var elbow = joint(arm,"elbow",0,9,0);
            Piece.CUFF.add(elbow,"band",0,1,0);
            Piece.FIST.add(elbow,"gauntlet",0,7,0);
            Piece.SEAL.add(elbow,"rune",0,7,-4);
            Piece.FINGER.add(elbow,"thumb",-3*s,10,-1);
            Piece.STAR.add(elbow,"joint",0,3,0);
            var leg = Piece.LEG.add(root,"leg"+i,4*s,13,0);
            Piece.BOOT.add(leg,"boot",0,8.5F,-1);
            Piece.CUFF.add(leg,"knee",0,2,-.6F);
        }
        for (int i=0; i<6; i++) {
            var spire = joint(torso,"spire"+i,0,-2,6);
            Piece.SPIRE.add(spire,"stone",0,-13,0);
            Piece.STAR.add(spire,"tip",0,-19,0);
        }
        return LayerDefinition.create(mesh,128,128).bakeRoot();
    }

    private static float sin(float t) { return (float)Math.sin(t); }

    @Override public ModelPart root() { return root; }

    /** 26.1 animates from a render state; 1.21.1 fills one from the golem. */
    @Override public void setupAnim(IronGolem golem, float limbSwing, float limbSwingAmount, float ageInTicks,
                                    float netHeadYaw, float headPitch) {
        var state = new State();
        state.ageInTicks = ageInTicks;
        state.poseId = BossPose.of(golem);
        state.guardianPhase = GuardianIronGolemRenderer.guardianPhase(golem);
        float partial = ageInTicks - golem.tickCount;
        state.attackTicksRemaining = golem.getAttackAnimationTick() > 0 ? golem.getAttackAnimationTick() - partial : 0;
        state.motion = ease.follow(golem, state.poseId.ordinal() * 8 + state.guardianPhase, ageInTicks, motion(state));
        setupAnim(state);
    }

    /** What the pose asks of it now: the lift and slam of its arms, and how far its chest stands open. */
    static float[] motion(State state) {
        boolean charging = state.poseId == BossPose.CHARGE;
        boolean open = state.poseId == BossPose.DOWN;
        // The server starts a ten-tick attack event at both windup and release.
        float remaining = Math.clamp(state.attackTicksRemaining / 10F, 0F, 1F);
        float lift = charging ? 1 - remaining*remaining : remaining*remaining;
        float slam = charging ? 0 : sin((1-remaining)*3.1415927F);
        return new float[]{lift, slam, open ? 1 - remaining*remaining*remaining : 0};
    }

    void setupAnim(State state) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float t = state.ageInTicks;
        float[] m = state.motion != null ? state.motion : motion(state);
        float lift = m[0], slam = m[1], opening = m[2];
        float breath = sin(t*.12F);
        torso.y += .48F*breath + slam - .75F*lift + opening;
        torso.yRot = state.guardianPhase == 3 ? -.38F*lift : .045F*sin(t*.09F);
        mask.xRot = .42F*opening + (1-opening)*(.06F*breath - .25F*lift + .3F*slam);
        mask.y += .35F*sin(t*.12F-.8F);
        heart.zRot = .7854F + (.08F*breath + opening*(.6F + .45F*sin(t*.17F)));
        heart.xScale = heart.yScale = (.88F + .4F*opening) + .09F*sin(t*.38F);
        heart.z -= 3*opening;
        for (int i=0; i<2; i++) {
            int s = 2*i-1;
            var arm = arms[i];
            var elbow = arm.getChild("elbow");
            float wave = sin(t*.18F+s);
            float reach = switch (state.guardianPhase) {
                case 2 -> 2.85F;
                case 3 -> i == 0 ? 2.2F : .65F;
                case 4 -> 1.5F + .44F*wave;
                default -> 1.95F;
            };
            arm.xRot = opening*.18F + (1-opening)*(.06F*wave - reach*lift - .82F*slam);
            arm.zRot = -s*(.12F + .33F*opening + (1-opening)*(state.guardianPhase == 4 ? .93F : .36F)*lift);
            elbow.xRot = -.14F*opening + (1-opening)*(-.32F - .13F*wave - .48F*lift + .29F*slam);
            elbow.y += .4F*wave;
            elbow.getChild("gauntlet").yRot = s*.15F*lift;
            mask.getChild("horn"+i).zRot = s*(.33F+.25F*lift);
            shutters[i].x += s*(2.7F*opening + .2F*breath);
            shutters[i].yRot = -s*(.12F + .74F*opening);
            shutters[i].zRot = s*(.08F + .3F*opening);
        }
        for (int i=0; i<6; i++) {
            float angle = (i-2.5F)*.56F;
            var spire = spires[i];
            spire.zRot = angle*(1 + .52F*opening - .22F*lift) + .05F*sin(t*.1F+i);
            spire.yScale = (.93F - .25F*opening) + .16F*lift + .05F*sin(t*.14F+i);
        }
    }
}

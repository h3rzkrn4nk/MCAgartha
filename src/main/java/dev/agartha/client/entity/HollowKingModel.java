package dev.agartha.client.entity;

import dev.agartha.entity.HollowKing;
import dev.agartha.entity.HollowKing.Action;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;

/** Both hands travel with the hilt, but for the left while he sits: it rests on his knee. Shoulder-to-wrist links follow it throughout the cut. */
final class HollowKingModel extends HierarchicalModel<HollowKing> {
    // Each piece has a separate UV island in generate_king_atlas.py.
    private enum Piece {
        HELM(7,8,7), CHEST(12,9,7), MANTLE(8,5,8), ARM(4,10,4),
        GAUNTLET(4,4,4), GREAVE(5,10,5), SABATON(5,4,7), CAPE(4,14,1),
        SPIKE(1,6,1), BAND(8,2,8), GEM(3,3,2), GUARD(11,2,2),
        BLADE(5,12,2), EDGE(3,7,2), HILT(1,10,1), BELT(10,4,6);

        final int w,h,d;
        Piece(int w,int h,int d) { this.w=w; this.h=h; this.d=d; }

        PartDefinition add(PartDefinition parent,String name,float x,float y,float z) {
            return parent.addOrReplaceChild(name,CubeListBuilder.create().texOffs(ordinal()%2*64,ordinal()/2*16)
                    .addBox(-w/2F,-h/2F,-d/2F,w,h,d),PartPose.offset(x,y,z));
        }
    }

    private final PoseEase ease = new PoseEase();
    private final ModelPart root, chest, head, weapon, sword;
    private final ModelPart[] arms = new ModelPart[2], cloak = new ModelPart[5];

    HollowKingModel() {
        root = bake();
        chest = root.getChild("chest");
        head = chest.getChild("head");
        weapon = chest.getChild("weapon");
        sword = weapon.getChild("sword");
        for (int i=0;i<2;i++) arms[i] = chest.getChild("arm"+i);
        for (int i=0;i<5;i++) cloak[i] = chest.getChild("cloak"+i);
    }

    private static PartDefinition pivot(PartDefinition parent,String name,float x,float y,float z) {
        return parent.addOrReplaceChild(name,CubeListBuilder.create(),PartPose.offset(x,y,z));
    }

    private static ModelPart bake() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var chest = Piece.CHEST.add(root,"chest",0,4,0);
        Piece.BELT.add(chest,"belt",0,6,0);
        Piece.GEM.add(chest,"eclipse",0,-1,-4);
        var head = Piece.HELM.add(chest,"head",0,-8.5F,0);
        Piece.BAND.add(head,"diadem",0,-3,0);
        Piece.GEM.add(head,"brow",0,-3,-4);
        for (int i=0;i<7;i++) {
            double a = i*Math.PI*2/7;
            Piece.SPIKE.add(head,"thorn"+i,(float)Math.sin(a)*3.5F,-5-(i%3),-(float)Math.cos(a)*3.5F);
        }
        var weapon = pivot(chest,"weapon",0,5,-10);
        // Turns about the blade's own length, so the edge can lead whichever way it cuts.
        var sword = pivot(weapon,"sword",0,0,0);
        Piece.HILT.add(sword,"grip",0,0,0);
        Piece.GUARD.add(sword,"guard",0,-5,0);
        Piece.GEM.add(sword,"pommel",0,6,0);
        Piece.BLADE.add(sword,"blade",0,-12,0);
        Piece.EDGE.add(sword,"point",0,-21.5F,0);
        for (int i=0;i<2;i++) {
            int s=2*i-1;
            var shoulder = Piece.MANTLE.add(chest,"shoulder"+i,8*s,-2,0);
            Piece.SPIKE.add(shoulder,"barb",2*s,-4,0);
            Piece.SPIKE.add(shoulder,"spur",3*s,-3,2);
            Piece.GEM.add(shoulder,"seal",0,0,-4);
            var arm = pivot(chest,"arm"+i,8*s,0,0);
            Piece.ARM.add(arm,"link",0,5,0);
            Piece.GAUNTLET.add(weapon,"hand"+i,0,2*s,0);
            Piece.SPIKE.add(sword,"quillon"+i,5*s,-7,0);
            var leg = pivot(root,"leg"+i,s*3,11,0);
            Piece.GREAVE.add(leg,"shin",0,5,0);
            Piece.SABATON.add(leg,"boot",0,11,-1);
            // Only a seated King bends his knees: his thighs shrink away as he stands.
            Piece.GREAVE.add(pivot(root,"thigh"+i,s*3,11,0),"plate",0,5,0);
        }
        for (int i=0;i<5;i++) {
            var strip = pivot(chest,"cloak"+i,(i-2)*3.8F,-3,4);
            Piece.CAPE.add(strip,"velvet",0,7,0);
            Piece.CAPE.add(strip,"hem",0,15-(i%2)*2,1);
        }
        return LayerDefinition.create(mesh,128,128).bakeRoot();
    }

    /** How far the hips sink for the thighs to rest on the block the King stands on, and how far the knees reach. */
    private static final float SINK = 10.5F, KNEE = 9;

    private static float mix(float a,float b,float t) { return a+(b-a)*t; }
    private static float sin(float a) { return (float)Math.sin(a); }
    private static float smooth(float t) {
        t = Math.clamp(t,0F,1F);
        return t*t*(3-2*t);
    }

    @Override public ModelPart root() { return root; }

    // 26.1 reads the action from a render state; 1.21.1 reads it from the King, and the partial
    // tick is what ageInTicks carries beyond the King's tick count.
    @Override public void setupAnim(HollowKing king, float limbSwing, float limbSwingAmount, float ageInTicks,
                                    float netHeadYaw, float headPitch) {
        var state = new HollowKingRenderer.State();
        state.action = king.action();
        state.elapsed = Math.max(0, king.actionAge() + (ageInTicks - king.tickCount));
        state.ageInTicks = ageInTicks;
        state.motion = ease.follow(king, state.action.ordinal(), ageInTicks, motion(state));
        setupAnim(state);
    }

    /** What the action asks of him now: how far he sits, and the swing, thrust, lift and flare of the blade, and its quarter turn. */
    static float[] motion(HollowKingRenderer.State state) {
        float t=state.ageInTicks, age=state.elapsed;
        // 1 while seated, 0 once he stands.
        float rise=state.action==Action.SIT ? 1 : state.action==Action.RISE ? 1-smooth(age/55) : 0;
        float wind=smooth(age/22), recover=1-smooth(age/12);
        float arc=0, thrust=0, lift=0, flare=0;
        switch (state.action) {
            case BOLT, FORK -> {
                lift=wind;
                flare=state.action==Action.FORK ? wind : .5F*wind;
            }
            case STRIKE -> {
                lift=1-smooth(age/3);
                thrust=smooth(age/3)*recover;
                flare=recover;
            }
            case CLEAVE -> { arc=-wind; flare=wind; }
            case SWEEP -> { arc=(2*smooth(age/5)-1)*recover; flare=recover; }
            case SUMMON, QUAKE -> { lift=smooth(age/14); flare=lift; }
            case SIPHON -> { lift=.52F+.12F*sin(t*.17F); flare=.75F; }
            default -> {}
        }
        // Chopping and thrusting the edge faces forward; in the sideways cut it faces along the cut, and
        // the planted sword shows its flat.
        float edge = switch (state.action) {
            case CLEAVE, SWEEP -> 0;
            default -> 1-rise;
        };
        return new float[]{rise,arc,thrust,lift,flare,edge};
    }

    void setupAnim(HollowKingRenderer.State state) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float t=state.ageInTicks;
        float[] m = state.motion != null ? state.motion : motion(state);
        float rise=m[0]<.001F ? 0 : m[0], arc=m[1], thrust=m[2], lift=m[3], flare=m[4];
        root().y += SINK*rise;
        chest.y += .26F*sin(t*.11F)+rise*1.5F-lift+thrust;
        chest.yRot = .48F*arc;
        head.yRot = -.34F*arc;
        head.xRot = .06F*sin(t*.1F)+rise*.2F-.24F*lift+.33F*thrust;
        chest.getChild("eclipse").zRot = .7854F + .15F*sin(t*.19F);
        sword.yRot = (float)Math.PI/2*m[5];
        weapon.x = -4+arc*5;
        weapon.y += 1.5F*rise-7*lift-2*flare;
        weapon.z -= 3*thrust;
        weapon.xRot = .54F-.64F*lift+1.12F*thrust+.94F*flare;
        weapon.yRot = -.88F*arc;
        weapon.zRot = -.42F*(1-rise)+.38F*lift;
        // Seated, he holds the sword out to his right, its point on the step, clear of his body.
        weapon.x = mix(weapon.x,-13,rise);
        weapon.y = mix(weapon.y,-2.5F-(chest.y-5.5F),rise);
        weapon.z = mix(weapon.z,-12,rise);
        weapon.xRot = mix(weapon.xRot,(float)Math.PI,rise);
        for (int i=0;i<2;i++) {
            int s=2*i-1;
            var leg = root().getChild("leg"+i);
            var thigh = root().getChild("thigh"+i);
            thigh.visible = rise > 0;
            thigh.yScale = rise;
            thigh.xRot = -(float)Math.PI/2*rise;
            thigh.yRot = -s*.17F*rise;
            leg.xRot = s*.08F*flare;
            leg.x += s*1.5F*rise;
            leg.y += KNEE*rise*(float)Math.cos(thigh.xRot);
            leg.z += KNEE*rise*(float)Math.sin(thigh.xRot);
            chest.getChild("shoulder"+i).zRot = -s*(.12F+.22F*flare);
            sword.getChild("quillon"+i).zRot = s*.34F;
            // Transform the local hand offset with the same ZYX rotation as the weapon.
            var wrist = new org.joml.Vector3f(0,2*s,0).rotateX(weapon.xRot).rotateY(weapon.yRot)
                    .rotateZ(weapon.zRot).add(weapon.x,weapon.y,weapon.z);
            if (i==1 && rise>0) {
                wrist.lerp(new org.joml.Vector3f(5.5F,1.5F,-8),rise);
                var grip = new org.joml.Vector3f(wrist).sub(weapon.x,weapon.y,weapon.z)
                        .rotateZ(-weapon.zRot).rotateY(-weapon.yRot).rotateX(-weapon.xRot);
                weapon.getChild("hand"+i).setPos(grip.x,grip.y,grip.z);
            }
            var arm = arms[i];
            wrist.sub(arm.x,arm.y,arm.z);
            arm.yScale = wrist.length()/10;
            arm.zRot = (float)Math.atan2(-wrist.x,wrist.y);
            arm.xRot = (float)Math.atan2(wrist.z,Math.hypot(wrist.x,wrist.y));
        }
        for (int i=0;i<5;i++) {
            // Seated, the velvet hangs before the throne's back and spreads over its arms.
            cloak[i].xRot=(.18F+.065F*sin(t*.14F+i))*(1-rise)+.45F*flare;
            cloak[i].zRot=(2-i)*(.064F+.08F*flare+.1F*rise);
        }
    }
}

package dev.agartha.client.entity;

import dev.agartha.boss.BossPose;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/**
 * The Black Sun's Avatar: a skeletal sovereign in a tattered violet robe, crowned in tarnished gold, with the
 * black sun and its corona burning behind its head, three regalia shards circling it, and no legs: it floats.
 * Its poses (set by {@link dev.agartha.boss.AvatarFight}) blend into one another over a few ticks:
 * <ul>
 *   <li>IDLE (Corona): a slow, regal float; the halo turns, the robe breathes.</li>
 *   <li>CHARGE (a cast): arms raised to the sky, rays flaring, shards gathered overhead.</li>
 *   <li>DIVE (the corona pulse winding up): hunched and drawn in, robe flaring, shards pulled close.</li>
 *   <li>SHROUD (Eclipse, shielded): arms wrapped round itself, robe closed, the black disc swollen.</li>
 *   <li>DOWN (staggered on the lens): slumped, crown bowed, halo guttering, shards fallen.</li>
 *   <li>ENRAGED (Black Noon): arms flung wide, everything faster, the corona flickering.</li>
 * </ul>
 */
final class AvatarModel extends EntityModel<LivingEntityRenderState> {
    static final int BONE = 0, ROBE = 1, GOLD = 2, VOID = 3, CORONA = 4, EMBER = 5, EYE = 6, HEM = 7;
    static final int RAYS = 16, PANELS = 12, SHARDS = 3;
    private final ModelPart body, head, halo, robe;
    private final ModelPart[] arms = new ModelPart[2], shards = new ModelPart[SHARDS];

    AvatarModel() {
        super(mesh());
        body = root().getChild("body");
        head = body.getChild("head");
        halo = body.getChild("halo");
        robe = body.getChild("robe");
        arms[0] = body.getChild("arm0");
        arms[1] = body.getChild("arm1");
        for (int i = 0; i < SHARDS; i++) shards[i] = root().getChild("shard" + i);
    }

    // ---- Mesh ----

    private static ModelPart mesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = joint(root, "body", 0, 4, 0);
        box(body, ROBE, -5, 0, -3, 10, 10, 6);
        box(body, BONE, -4, 1, -3.5F, 8, 7, 1);
        box(body, GOLD, -6, -1, -4, 12, 2, 8);
        box(body, EYE, -1.5F, 3, -4.1F, 3, 3, 1);

        PartDefinition head = joint(body, "head", 0, -1, 0);
        box(head, BONE, -4, -8, -4, 8, 8, 8);
        box(head, BONE, -3, -1.5F, -4.6F, 6, 2, 2);
        box(head, VOID, -3, -5, -4.2F, 2, 2, 1);
        box(head, VOID, 1, -5, -4.2F, 2, 2, 1);
        box(head, EYE, -2.5F, -4.5F, -4.4F, 1, 1, 1);
        box(head, EYE, 1.5F, -4.5F, -4.4F, 1, 1, 1);
        box(head, GOLD, -4.5F, -8.6F, -4.5F, 9, 2, 9);
        int[] spikes = {2, 3, 4, 3, 2};
        for (int i = 0; i < spikes.length; i++) box(head, GOLD, -4.5F + i * 2, -8.6F - spikes[i], -4.6F, 1, spikes[i], 1);
        box(head, EMBER, -.5F, -12.2F, -4.7F, 1, 1, 1);
        box(head, GOLD, -3.5F, -10.6F, 3.6F, 1, 2, 1);
        box(head, GOLD, 2.5F, -10.6F, 3.6F, 1, 2, 1);

        PartDefinition halo = joint(body, "halo", 0, -6, 5);
        // A stepped disc, so the black sun reads round; each step a hair deeper so no faces share a plane.
        int[][] disc = {{12, 6}, {10, 10}, {8, 12}, {6, 13}};
        for (int i = 0; i < disc.length; i++) {
            int w = disc[i][0], hgt = disc[i][1];
            box(halo, VOID, -w / 2F, -hgt / 2F, -.03F * i, w, hgt, 1);
            box(halo, VOID, -hgt / 2F, -w / 2F, -.03F * i - .015F, hgt, w, 1);
        }
        int[][] ring = {{16, 8}, {14, 12}, {12, 14}, {8, 16}};
        for (int i = 0; i < ring.length; i++) {
            int w = ring[i][0], hgt = ring[i][1];
            box(halo, CORONA, -w / 2F, -hgt / 2F, 1 + .03F * i, w, hgt, 1);
        }
        for (int i = 0; i < RAYS; i++) {
            PartDefinition ray = joint(halo, "ray" + i, 0, 0, 0);
            box(ray, CORONA, -1, -12, .5F, 2, 5, 1);
            if (i % 2 == 0) box(ray, EMBER, -.5F, -14, .5F, 1, 2, 1);
        }

        for (int a = 0; a < 2; a++) {
            int s = a == 0 ? -1 : 1;
            PartDefinition arm = joint(body, "arm" + a, 6.5F * s, 0, 0);
            box(arm, GOLD, -3, -2.5F, -3, 6, 3, 6);
            box(arm, BONE, -1.5F, 0, -1.5F, 3, 8, 3);
            box(arm, ROBE, -2.5F, .5F, -2.5F, 5, 4, 5);
            PartDefinition fore = joint(arm, "fore", 0, 8, 0);
            box(fore, BONE, -1.5F, 0, -1.5F, 3, 7, 3);
            box(fore, GOLD, -2, 1, -2, 4, 2, 4);
            PartDefinition hand = joint(fore, "hand", 0, 7, 0);
            box(hand, BONE, -1.5F, 0, -1.5F, 1, 4, 1);
            box(hand, BONE, .5F, 0, -1.5F, 1, 4, 1);
            box(hand, BONE, -.5F, 0, .5F, 1, 3, 1);
            box(hand, EMBER, -1, .5F, -1, 2, 2, 2);
        }

        PartDefinition robe = joint(body, "robe", 0, 10, 0);
        box(robe, VOID, -4, 0, -4, 8, 10, 8);
        int[] lengths = {13, 11, 14, 12};
        for (int i = 0; i < PANELS; i++) {
            PartDefinition panel = joint(robe, "panel" + i, 0, 0, 0);
            int length = lengths[i % lengths.length];
            box(panel, ROBE, -2, 0, -5.5F, 4, length, 1);
            box(panel, HEM, -2, length, -5.6F, 4, 1, 1);
        }

        for (int i = 0; i < SHARDS; i++) {
            PartDefinition shard = joint(root, "shard" + i, 0, 8, 0);
            box(shard, GOLD, -1, -2, -1, 2, 4, 2);
            box(shard, VOID, -.5F, -3, -.5F, 1, 6, 1);
        }
        return LayerDefinition.create(mesh, 128, 128).bakeRoot();
    }

    private static PartDefinition joint(PartDefinition parent, String name, float x, float y, float z) {
        return parent.addOrReplaceChild(name, CubeListBuilder.create(), PartPose.offset(x, y, z));
    }

    /** Each material is a 64 x 32 swatch of black_sun_avatar.png (generate_avatar_texture.py). */
    private static void box(PartDefinition part, int material, float x, float y, float z, int w, int h, int d) {
        part.addOrReplaceChild("box" + part.getChildren().size(), CubeListBuilder.create()
                .texOffs(material % 2 * 64, material / 2 * 32).addBox(x, y, z, w, h, d), PartPose.ZERO);
    }

    // ---- Animation ----

    /** One pose's target: where every joint wants to be. Blended by weight across poses. */
    record Target(float bodyY, float lean, float headX, float armZ, float armX, float fore, float halo, float rays,
                  float flare, float shardRadius, float shardY, float haloSpin, float shardSpin) {
        static Target of(BossPose pose, float t) {
            float s = (float) Math.sin(t * .1);
            return switch (pose) {
                case CHARGE -> new Target(-1 + .4F * s, -.12F, -.35F, .5F, -2.6F, -.3F, 1.15F,
                        1.35F + .15F * wave(t * .8F), .3F, 11, -14, .04F, .09F);
                case DIVE -> new Target(3, .35F, .4F, -.2F, -1.1F, -1.5F, .8F, .7F, .55F, 6, 0, -.06F, .2F);
                case SHROUD -> new Target(.5F * s, .05F, .2F, -.5F, -.9F, -1.9F, 1.6F, .45F, -.05F, 22, -6, .005F, .06F);
                case DOWN -> new Target(6, .38F, .62F, .75F, .15F, .1F, .65F, .4F, .05F, 9, 14, 0, 0);
                case ENRAGED -> new Target(1.5F * wave(t * .25F), -.08F, -.15F + .05F * wave(t * 1.7F), 1.1F,
                        -.6F + .2F * wave(t * .4F), -.8F, 1.25F, 1.2F + .25F * wave(t * 1.3F), .35F + .1F * wave(t * .5F),
                        14 + 2 * wave(t * .2F), -6, .08F, .12F);
                default -> new Target(s, .05F * wave(t * .07F), .1F * wave(t * .09F), .35F, -.2F + .1F * s, -.4F, 1,
                        1 + .05F * wave(t * .3F), .12F + .06F * wave(t * .12F), 16, -4, .01F, .03F);
            };
        }
    }

    private static float wave(float a) { return (float) Math.sin(a); }

    /** The blended state the renderer hands over (weights per pose, accumulated spins). */
    interface Animated {
        float[] weights();
        float haloAngle();
        float shardAngle();
    }

    @Override public void setupAnim(LivingEntityRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float[] w = state instanceof Animated a ? a.weights() : null;
        BossPose[] poses = BossPose.values();
        float bodyY = 0, lean = 0, headX = 0, armZ = 0, armX = 0, fore = 0, haloScale = 0, rays = 0, flare = 0, shardR = 0, shardY = 0;
        for (int i = 0; i < poses.length; i++) {
            float weight = w == null ? (poses[i] == ArenaRenderers.pose(state) ? 1 : 0) : w[i];
            if (weight <= 0) continue;
            Target p = Target.of(poses[i], t);
            bodyY += weight * p.bodyY(); lean += weight * p.lean(); headX += weight * p.headX();
            armZ += weight * p.armZ(); armX += weight * p.armX(); fore += weight * p.fore();
            haloScale += weight * p.halo(); rays += weight * p.rays(); flare += weight * p.flare();
            shardR += weight * p.shardRadius(); shardY += weight * p.shardY();
        }
        body.y += bodyY;
        body.xRot = lean;
        head.xRot = headX;
        head.yRot = .08F * wave(t * .05F);

        halo.zRot = state instanceof Animated a ? a.haloAngle() : t * .01F;
        halo.xScale = halo.yScale = Math.max(.3F, haloScale);
        for (int i = 0; i < RAYS; i++) {
            ModelPart ray = halo.getChild("ray" + i);
            ray.zRot = i * (float) (Math.PI * 2 / RAYS);
            ray.yScale = Math.max(.2F, rays * (i % 2 == 0 ? 1 : .8F) + .06F * wave(t * .5F + i));
        }

        for (int a = 0; a < 2; a++) {
            int s = a == 0 ? -1 : 1;
            ModelPart arm = arms[a];
            arm.zRot = -s * armZ;
            arm.xRot = armX + .06F * wave(t * .13F + a * 2);
            ModelPart foreArm = arm.getChild("fore");
            foreArm.xRot = fore;
            foreArm.getChild("hand").xRot = -.3F + .15F * wave(t * .2F + a);
        }

        robe.yRot = -t * .012F;
        for (int i = 0; i < PANELS; i++) {
            ModelPart panel = robe.getChild("panel" + i);
            panel.yRot = i * (float) (Math.PI * 2 / PANELS);
            panel.xRot = -flare - .05F * wave(t * .18F + i * .9F);
        }

        float spin = state instanceof Animated a ? a.shardAngle() : t * .03F;
        for (int i = 0; i < SHARDS; i++) {
            ModelPart shard = shards[i];
            double angle = spin + i * Math.PI * 2 / SHARDS;
            shard.x = (float) Math.cos(angle) * shardR;
            shard.z = (float) Math.sin(angle) * shardR;
            shard.y += shardY + 1.2F * wave(t * .15F + i * 2);
            shard.yRot = (float) -angle;
            shard.zRot = .785F;
        }
    }
}

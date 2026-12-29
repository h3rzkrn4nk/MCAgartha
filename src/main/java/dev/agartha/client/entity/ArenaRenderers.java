package dev.agartha.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.agartha.Agartha;
import dev.agartha.boss.BossPose;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.PhantomRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.skeleton.WitherSkeleton;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

final class ArenaRenderers {
    static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(EntityType.PHANTOM, Gale::new);
        event.registerEntityRenderer(EntityType.BLAZE, Warden::new);
        event.registerEntityRenderer(EntityType.WITHER_SKELETON, Avatar::new);
    }

    /** A wither skeleton in the Avatar's poses, with its blended animation (see AvatarModel). */
    static class AvatarState extends net.minecraft.client.renderer.entity.state.SkeletonRenderState implements AvatarModel.Animated {
        BossPose poseId = BossPose.NONE;
        float[] weights = new float[BossPose.values().length];
        float haloAngle, shardAngle;
        @Override public float[] weights() { return weights; }
        @Override public float haloAngle() { return haloAngle; }
        @Override public float shardAngle() { return shardAngle; }
    }

    static class GaleState extends PhantomRenderState {
        BossPose poseId = BossPose.NONE;
        /** The share of each pose while one runs into the next; null for the plain pose. */
        float[] blend;
        float[] weights() {
            if (blend != null) return blend;
            float[] plain = new float[BossPose.values().length];
            plain[poseId.ordinal()] = 1;
            return plain;
        }
    }

    static class WardenState extends LivingEntityRenderState {
        BossPose poseId = BossPose.NONE;
        /** How far it is down, and how far it gathers itself; null for the plain pose. */
        float[] motion;
        float[] motion() { return motion != null ? motion : plain(); }
        float[] plain() { return new float[] {poseId == BossPose.DOWN ? 1 : 0, poseId == BossPose.CHARGE ? 1 : 0}; }
    }

    static BossPose pose(LivingEntityRenderState state) {
        if (state instanceof GaleState gale) return gale.poseId;
        if (state instanceof AvatarState avatar) return avatar.poseId;
        return state instanceof WardenState warden ? warden.poseId : BossPose.NONE;
    }

    // Submit through a separate renderer so vanilla layers (especially phantom eyes)
    // and vanilla size transforms never run on the arena mesh.
    private static class Arena<T extends Mob> extends MobRenderer<T, LivingEntityRenderState, ArenaModel> {
        private final Identifier texture;

        Arena(EntityRendererProvider.Context context, boolean gale) {
            super(context, new ArenaModel(gale), gale ? 1F : .6F);
            texture = Identifier.fromNamespaceAndPath(Agartha.MOD_ID,
                    "textures/entity/" + (gale ? "unsung_gale" : "sunwarden") + ".png");
        }

        @Override public LivingEntityRenderState createRenderState() { return new WardenState(); }
        @Override public Identifier getTextureLocation(LivingEntityRenderState state) { return texture; }
    }

    private static class Gale extends PhantomRenderer {
        /** How fast one pose runs into the next: nine tenths of the way in about five ticks. */
        private static final float BLEND_RATE = .45F;
        /** Each Gale's shares of its poses and its age when last drawn, kept from frame to frame. */
        private static final java.util.Map<Phantom, float[]> BLEND = new java.util.WeakHashMap<>();
        private final Arena<Phantom> arena;

        Gale(EntityRendererProvider.Context context) {
            super(context);
            arena = new Arena<>(context, true);
        }

        @Override public PhantomRenderState createRenderState() { return new GaleState(); }

        @Override public void extractRenderState(Phantom mob, PhantomRenderState state, float partial) {
            super.extractRenderState(mob, state, partial);
            var gale = (GaleState) state;
            gale.poseId = BossPose.of(mob);
            gale.blend = null;
            if (gale.poseId == BossPose.NONE) return;
            PoseEase.turnWhole(mob, state);
            int n = BossPose.values().length;
            float age = mob.tickCount + partial;
            float[] kept = BLEND.computeIfAbsent(mob, m -> {
                float[] first = new float[n + 1];
                first[gale.poseId.ordinal()] = 1;
                first[n] = age;
                return first;
            });
            float rate = 1 - (float) Math.exp(-BLEND_RATE * Math.clamp(age - kept[n], 0F, 5F));
            kept[n] = age;
            for (int i = 0; i < n; i++) kept[i] += ((i == gale.poseId.ordinal() ? 1 : 0) - kept[i]) * rate;
            gale.blend = java.util.Arrays.copyOf(kept, n);
        }

        @Override public void submit(PhantomRenderState state, PoseStack stack, SubmitNodeCollector nodes, CameraRenderState camera) {
            if (pose(state) == BossPose.NONE) super.submit(state, stack, nodes, camera);
            else arena.submit(state, stack, nodes, camera);
        }
    }

    private static class Warden extends BlazeRenderer {
        private final Arena<Blaze> arena;
        private final PoseEase ease = new PoseEase();

        Warden(EntityRendererProvider.Context context) {
            super(context);
            arena = new Arena<>(context, false);
        }

        @Override public LivingEntityRenderState createRenderState() { return new WardenState(); }

        @Override public void extractRenderState(Blaze mob, LivingEntityRenderState state, float partial) {
            super.extractRenderState(mob, state, partial);
            var warden = (WardenState) state;
            warden.poseId = BossPose.of(mob);
            if (warden.poseId != BossPose.NONE) PoseEase.turnWhole(mob, state);
            warden.motion = warden.poseId == BossPose.NONE ? null
                    : ease.follow(mob, warden.poseId.ordinal(), mob.tickCount + partial, warden.plain());
        }

        @Override public void submit(LivingEntityRenderState state, PoseStack stack, SubmitNodeCollector nodes, CameraRenderState camera) {
            if (pose(state) == BossPose.NONE) super.submit(state, stack, nodes, camera);
            else arena.submit(state, stack, nodes, camera);
        }
    }

    /** The Black Sun's Avatar: its own model and texture, with the corona, embers and eyes burning full bright. */
    private static class Avatar extends WitherSkeletonRenderer {
        private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "textures/entity/boss/black_sun_avatar.png");
        private static final Identifier GLOW = Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "textures/entity/boss/black_sun_avatar_glow.png");
        /** Each Avatar's blend between poses, kept from frame to frame. */
        private static final java.util.Map<net.minecraft.world.entity.Entity, float[]> BLEND = new java.util.WeakHashMap<>();
        private final MobRenderer<WitherSkeleton, LivingEntityRenderState, AvatarModel> arena;

        Avatar(EntityRendererProvider.Context context) {
            super(context);
            arena = new MobRenderer<>(context, new AvatarModel(), 1.2F) {
                {
                    addLayer(new net.minecraft.client.renderer.entity.layers.RenderLayer<LivingEntityRenderState, AvatarModel>(this) {
                        @Override public void submit(PoseStack stack, SubmitNodeCollector nodes, int light, LivingEntityRenderState state, float yaw, float pitch) {
                            if (!state.isInvisible) nodes.order(1).submitModel(getParentModel(), state, stack,
                                    net.minecraft.client.renderer.rendertype.RenderTypes.eyes(GLOW), 0xF000F0,
                                    LivingEntityRenderer.getOverlayCoords(state, 0F), -1, null, state.outlineColor, null);
                        }
                    });
                }
                @Override public LivingEntityRenderState createRenderState() { return new AvatarState(); }
                @Override public Identifier getTextureLocation(LivingEntityRenderState state) { return TEXTURE; }
            };
        }

        @Override public net.minecraft.client.renderer.entity.state.SkeletonRenderState createRenderState() { return new AvatarState(); }

        @Override public void extractRenderState(WitherSkeleton mob, net.minecraft.client.renderer.entity.state.SkeletonRenderState state, float partial) {
            super.extractRenderState(mob, state, partial);
            AvatarState avatar = (AvatarState) state;
            avatar.poseId = BossPose.of(mob);
            if (avatar.poseId == BossPose.NONE) return;
            PoseEase.turnWhole(mob, state);
            // [weights..., halo angle, shard angle, last age]
            int n = BossPose.values().length;
            float[] blend = BLEND.computeIfAbsent(mob, m -> {
                float[] b = new float[n + 3];
                b[avatar.poseId.ordinal()] = 1;
                b[n + 2] = m.tickCount + partial;
                return b;
            });
            float age = mob.tickCount + partial, dt = Math.clamp(age - blend[n + 2], 0F, 5F);
            blend[n + 2] = age;
            float rate = 1F - (float) Math.exp(-dt * .18F), halo = 0, shard = 0;
            for (int i = 0; i < n; i++) {
                float target = i == avatar.poseId.ordinal() ? 1 : 0;
                blend[i] += (target - blend[i]) * rate;
                avatar.weights[i] = blend[i];
                if (blend[i] > .001F) {
                    var t = AvatarModel.Target.of(BossPose.values()[i], age);
                    halo += blend[i] * t.haloSpin();
                    shard += blend[i] * t.shardSpin();
                }
            }
            blend[n] += halo * dt;
            blend[n + 1] += shard * dt;
            avatar.haloAngle = blend[n];
            avatar.shardAngle = blend[n + 1];
        }

        @Override public void submit(net.minecraft.client.renderer.entity.state.SkeletonRenderState state, PoseStack stack, SubmitNodeCollector nodes, CameraRenderState camera) {
            if (pose(state) == BossPose.NONE) super.submit(state, stack, nodes, camera);
            else arena.submit(state, stack, nodes, camera);
        }
    }
}

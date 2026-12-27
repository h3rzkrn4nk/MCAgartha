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
    }

    static class WardenState extends LivingEntityRenderState {
        BossPose poseId = BossPose.NONE;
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
        private final Arena<Phantom> arena;

        Gale(EntityRendererProvider.Context context) {
            super(context);
            arena = new Arena<>(context, true);
        }

        @Override public PhantomRenderState createRenderState() { return new GaleState(); }

        @Override public void extractRenderState(Phantom mob, PhantomRenderState state, float partial) {
            super.extractRenderState(mob, state, partial);
            ((GaleState) state).poseId = BossPose.of(mob);
        }

        @Override public void submit(PhantomRenderState state, PoseStack stack, SubmitNodeCollector nodes, CameraRenderState camera) {
            if (pose(state) == BossPose.NONE) super.submit(state, stack, nodes, camera);
            else arena.submit(state, stack, nodes, camera);
        }
    }

    private static class Warden extends BlazeRenderer {
        private final Arena<Blaze> arena;

        Warden(EntityRendererProvider.Context context) {
            super(context);
            arena = new Arena<>(context, false);
        }

        @Override public LivingEntityRenderState createRenderState() { return new WardenState(); }

        @Override public void extractRenderState(Blaze mob, LivingEntityRenderState state, float partial) {
            super.extractRenderState(mob, state, partial);
            ((WardenState) state).poseId = BossPose.of(mob);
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

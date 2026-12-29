package dev.agartha.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.agartha.Agartha;
import dev.agartha.boss.BossPose;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.BlazeRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.PhantomRenderer;
import net.minecraft.client.renderer.entity.WitherSkeletonRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.WitherSkeleton;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** The Gale (a phantom), the Sunwarden (a blaze) and the Avatar (a wither skeleton) draw their arena mesh while a fight poses them. */
final class ArenaRenderers {
    static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(EntityType.PHANTOM, Gale::new);
        event.registerEntityRenderer(EntityType.BLAZE, Warden::new);
        event.registerEntityRenderer(EntityType.WITHER_SKELETON, Avatar::new);
    }

    /** The Avatar's blended animation (see AvatarModel): a weight per pose, and the spins so far. */
    static final class AvatarState {
        final float[] weights = new float[BossPose.values().length];
        float haloAngle, shardAngle, age;
    }

    /** What the arena mesh animates from (26.1's render state). */
    static class PoseState {
        BossPose poseId = BossPose.NONE;
        float ageInTicks;
    }

    static final class GaleState extends PoseState {
        /** The share of each pose while one runs into the next; null for the plain pose. */
        float[] blend;
        float[] weights() {
            if (blend != null) return blend;
            float[] plain = new float[BossPose.values().length];
            plain[poseId.ordinal()] = 1;
            return plain;
        }
    }

    static final class WardenState extends PoseState {
        /** How far it is down, and how far it gathers itself; null for the plain pose. */
        float[] motion;
        float[] motion() { return motion != null ? motion : plain(); }
        float[] plain() { return new float[] {poseId == BossPose.DOWN ? 1 : 0, poseId == BossPose.CHARGE ? 1 : 0}; }
    }

    private static final PoseEase WARDEN = new PoseEase();
    /** How fast one of the Gale's poses runs into the next: nine tenths of the way in about five ticks. */
    private static final float BLEND_RATE = .45F;
    /** Each Gale's shares of its poses and its age when last drawn, kept from frame to frame. */
    private static final Map<Mob, float[]> BLEND = new WeakHashMap<>();

    /** The Gale's or the Sunwarden's state for this frame, one pose run into the next. */
    static PoseState state(Mob mob, boolean gale, float age) {
        BossPose pose = BossPose.of(mob);
        if (!gale) {
            var warden = new WardenState();
            warden.poseId = pose;
            warden.ageInTicks = age;
            warden.motion = WARDEN.follow(mob, pose.ordinal(), age, warden.plain());
            return warden;
        }
        int n = BossPose.values().length;
        float[] kept = BLEND.computeIfAbsent(mob, m -> {
            float[] first = new float[n + 1];
            first[pose.ordinal()] = 1;
            first[n] = age;
            return first;
        });
        float rate = 1 - (float) Math.exp(-BLEND_RATE * Math.clamp(age - kept[n], 0F, 5F));
        kept[n] = age;
        for (int i = 0; i < n; i++) kept[i] += ((i == pose.ordinal() ? 1 : 0) - kept[i]) * rate;
        var state = new GaleState();
        state.poseId = pose;
        state.ageInTicks = age;
        state.blend = java.util.Arrays.copyOf(kept, n);
        return state;
    }

    // Rendered through a separate renderer so vanilla layers (especially phantom eyes)
    // and vanilla size transforms never run on the arena mesh.
    private static class Arena<T extends Mob> extends MobRenderer<T, ArenaModel<T>> {
        private final ResourceLocation texture;

        Arena(EntityRendererProvider.Context context, boolean gale) {
            super(context, new ArenaModel<>(gale), gale ? 1F : .6F);
            texture = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID,
                    "textures/entity/" + (gale ? "unsung_gale" : "sunwarden") + ".png");
        }

        @Override public ResourceLocation getTextureLocation(T entity) { return texture; }

        @Override protected void setupRotations(T mob, PoseStack stack, float bob, float bodyRot, float partial, float scale) {
            super.setupRotations(mob, stack, bob, PoseEase.turnWhole(mob, partial), partial, scale);
        }
    }

    private static class Gale extends PhantomRenderer {
        private final Arena<Phantom> arena;

        Gale(EntityRendererProvider.Context context) {
            super(context);
            arena = new Arena<>(context, true);
        }

        @Override public void render(Phantom mob, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
            if (BossPose.of(mob) == BossPose.NONE) super.render(mob, yaw, partial, stack, buffers, light);
            else arena.render(mob, yaw, partial, stack, buffers, light);
        }
    }

    private static class Warden extends BlazeRenderer {
        private final Arena<Blaze> arena;

        Warden(EntityRendererProvider.Context context) {
            super(context);
            arena = new Arena<>(context, false);
        }

        @Override public void render(Blaze mob, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
            if (BossPose.of(mob) == BossPose.NONE) super.render(mob, yaw, partial, stack, buffers, light);
            else arena.render(mob, yaw, partial, stack, buffers, light);
        }
    }

    /** The Black Sun's Avatar: its own model and texture, with the corona, embers and eyes burning full bright. */
    private static class Avatar extends WitherSkeletonRenderer {
        private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "textures/entity/boss/black_sun_avatar.png");
        private static final ResourceLocation GLOW = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "textures/entity/boss/black_sun_avatar_glow.png");
        /** Each Avatar's blend between poses, kept from frame to frame. */
        private static final Map<WitherSkeleton, AvatarState> BLEND = new WeakHashMap<>();
        private final MobRenderer<WitherSkeleton, AvatarModel> arena;

        Avatar(EntityRendererProvider.Context context) {
            super(context);
            arena = new MobRenderer<>(context, new AvatarModel(), 1.2F) {
                {
                    addLayer(new RenderLayer<>(this) {
                        @Override public void render(PoseStack stack, MultiBufferSource buffers, int light, WitherSkeleton mob,
                                float limbSwing, float limbSwingAmount, float partial, float age, float yaw, float pitch) {
                            if (!mob.isInvisible()) getParentModel().renderToBuffer(stack, buffers.getBuffer(RenderType.eyes(GLOW)),
                                    LightTexture.FULL_BRIGHT, LivingEntityRenderer.getOverlayCoords(mob, 0F));
                        }
                    });
                }
                @Override public ResourceLocation getTextureLocation(WitherSkeleton mob) { return TEXTURE; }
                @Override protected void setupRotations(WitherSkeleton mob, PoseStack stack, float bob, float bodyRot, float partial, float scale) {
                    super.setupRotations(mob, stack, bob, PoseEase.turnWhole(mob, partial), partial, scale);
                }
            };
        }

        /** Moves the blend on to this frame. */
        private static AvatarState blend(WitherSkeleton mob, BossPose pose, float age) {
            AvatarState state = BLEND.computeIfAbsent(mob, m -> {
                AvatarState fresh = new AvatarState();
                fresh.weights[pose.ordinal()] = 1;
                fresh.age = age;
                return fresh;
            });
            float dt = Math.clamp(age - state.age, 0F, 5F);
            state.age = age;
            float rate = 1F - (float) Math.exp(-dt * .18F), halo = 0, shard = 0;
            for (int i = 0; i < state.weights.length; i++) {
                state.weights[i] += ((i == pose.ordinal() ? 1 : 0) - state.weights[i]) * rate;
                if (state.weights[i] > .001F) {
                    var target = AvatarModel.Target.of(BossPose.values()[i], age);
                    halo += state.weights[i] * target.haloSpin();
                    shard += state.weights[i] * target.shardSpin();
                }
            }
            state.haloAngle += halo * dt;
            state.shardAngle += shard * dt;
            return state;
        }

        @Override public void render(WitherSkeleton mob, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
            BossPose pose = BossPose.of(mob);
            if (pose == BossPose.NONE) {
                super.render(mob, yaw, partial, stack, buffers, light);
                return;
            }
            arena.getModel().state = blend(mob, pose, mob.tickCount + partial);
            arena.render(mob, yaw, partial, stack, buffers, light);
        }
    }
}

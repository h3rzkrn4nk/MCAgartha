package dev.agartha.client.entity;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * Runs one pose into the next. When a boss changes its pose, whatever its joints were doing is carried
 * over and fades out, so nothing snaps; within a pose the motion is exactly the model's own.
 */
final class PoseEase {
    /** Nine tenths of the old pose are gone in about five ticks. */
    private static final float RATE = .45F;

    static final class Track {
        private int key;
        private float age;
        private float[] shown, carry;

        /** The motion to draw at {@code age}: {@code target}, plus what is left of the pose before it. */
        float[] follow(int key, float age, float[] target) {
            if (shown == null) {
                shown = target.clone();
                carry = new float[target.length];
            } else {
                float fade = (float) Math.exp(-RATE * Math.clamp(age - this.age, 0F, 5F));
                for (int i = 0; i < target.length; i++) {
                    if (key != this.key) carry[i] = shown[i] - target[i];
                    carry[i] *= fade;
                    shown[i] = target[i] + carry[i];
                }
            }
            this.key = key;
            this.age = age;
            return shown.clone();
        }
    }

    /**
     * The heading of a boss that turns as one piece. The server sends it every few ticks and in coarse
     * steps, which looks jerky on a big model, so the drawn one speeds up and slows down behind it.
     */
    static final class Heading {
        private static final float RATE = .5F;
        private float age, follow, shown;
        private boolean set;

        float turn(float age, float target, boolean unseen) {
            if (!set || unseen) {
                follow = shown = target;
                set = true;
            } else {
                // Two eases, one behind the other: the first alone would still start with a jerk.
                // Small steps, so the turn is the same at any frame rate.
                float left = Math.clamp(age - this.age, 0F, 10F);
                int steps = Math.max(1, (int) Math.ceil(left * 4));
                float rate = 1 - (float) Math.exp(-RATE * left / steps);
                for (int i = 0; i < steps; i++) {
                    follow += Mth.wrapDegrees(target - follow) * rate;
                    shown += Mth.wrapDegrees(follow - shown) * rate;
                }
            }
            this.age = age;
            return shown;
        }
    }

    private static final Map<Entity, Heading> HEADINGS = new WeakHashMap<>();

    /** The heading to draw body and head at as one piece, smoothly. Left alone, the client lets the body trail up to 75
     *  degrees behind. A renderer passes it on as the body's turn from {@code setupRotations}. */
    static float turnWhole(LivingEntity entity, float partial) {
        return HEADINGS.computeIfAbsent(entity, e -> new Heading()).turn(entity.tickCount + partial,
                Mth.rotLerp(partial, entity.yHeadRotO, entity.yHeadRot), entity.isInvisible());
    }

    private final Map<Entity, Track> tracks = new WeakHashMap<>();

    float[] follow(Entity entity, int key, float age, float[] target) {
        return tracks.computeIfAbsent(entity, e -> new Track()).follow(key, age, target);
    }
}

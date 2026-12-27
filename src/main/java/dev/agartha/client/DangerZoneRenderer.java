package dev.agartha.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.agartha.boss.DangerZone;
import dev.agartha.boss.DangerZone.Kind;
import dev.agartha.boss.DangerZone.Shape;
import dev.agartha.client.compat.IrisSkyPipelines;
import dev.agartha.client.hollow.HollowCurve;
import dev.agartha.config.AgarthaConfig;
import dev.agartha.network.DangerZonePayload;
import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Paints the ground a boss is about to strike ({@link DangerZone}): a bright outline on the true edge of
 * the blow and a fill that runs from its origin to that edge, arriving as the blow lands. It glows in the
 * dark, follows steps in the floor, and does not depend on the particle setting. Cells are an eighth of a
 * block at the edges, so the outline sits on Minecraft's own pixel grid.
 */
public final class DangerZoneRenderer {
    /** Height above the floor, and the widths of the dark rim outside and the bright line inside the edge. */
    private static final float LIFT = .035F, RIM = .125F, LINE = .19F;
    /** Steps up and down from the zone's level the marking follows; anything taller is a wall. */
    private static final int UP = 3, DOWN = 4;
    /** Beyond this reach whole blocks are filled at once. */
    private static final double LARGE = 14;
    private static final int FADE = 6, GLIDE = 4;
    private static final byte DARK = 0, BRIGHT = 1, FILL = 2;

    private static final Map<Long, Live> ZONES = new HashMap<>();
    private static ClientLevel level;
    private static int now;

    private DangerZoneRenderer() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(RegisterClientPayloadHandlersEvent.class,
                event -> event.register(DangerZonePayload.TYPE, (payload, context) -> receive(payload)));
        NeoForge.EVENT_BUS.addListener(DangerZoneRenderer::tick);
        NeoForge.EVENT_BUS.addListener(DangerZoneRenderer::submit);
    }

    /** A marking on screen, and the mesh it was last drawn with. */
    private static final class Live {
        DangerZone zone;
        int start;
        double fromX, fromZ;
        Mesh mesh;
        final Long2FloatOpenHashMap heights = new Long2FloatOpenHashMap();
    }

    private static long key(int owner, int slot) { return (long) owner << 32 | slot & 0xFFFFFFFFL; }

    private static void receive(DangerZonePayload payload) {
        if (payload.zone() == null) {
            if (payload.slot() == DangerZonePayload.ALL) ZONES.keySet().removeIf(key -> (int) (key >> 32) == payload.owner());
            else ZONES.remove(key(payload.owner(), payload.slot()));
            return;
        }
        Live old = ZONES.get(key(payload.owner(), payload.slot())), live = old == null ? new Live() : old;
        DangerZone zone = payload.zone();
        Vec3 from = old == null ? new Vec3(zone.x(), 0, zone.z()) : at(old, now);
        if (old != null && old.zone.y() != zone.y()) live.heights.clear();
        live.fromX = from.x;
        live.fromZ = from.z;
        live.zone = zone;
        live.start = now;
        live.mesh = null;
        ZONES.put(key(payload.owner(), payload.slot()), live);
    }

    private static Vec3 at(Live live, double time) {
        double t = Math.clamp((time - live.start) / GLIDE, 0, 1);
        return new Vec3(live.fromX + (live.zone.x() - live.fromX) * t, 0, live.fromZ + (live.zone.z() - live.fromZ) * t);
    }

    private static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != level) {
            ZONES.clear();
            level = minecraft.level;
        }
        if (level == null || minecraft.isPaused()) return;
        now++;
        for (Iterator<Live> it = ZONES.values().iterator(); it.hasNext(); ) {
            Live live = it.next();
            if (now - live.start > live.zone.ticks() + live.zone.hold() + FADE) it.remove();
        }
    }

    private static void submit(SubmitCustomGeometryEvent event) {
        if (ZONES.isEmpty() || level == null || !AgarthaConfig.BOSS_MARKERS.get()) return;
        bend = HollowCurve.active() && !IrisSkyPipelines.shaderPackInUse();
        Minecraft minecraft = Minecraft.getInstance();
        double time = now + (minecraft.isPaused() ? 0 : minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false));
        Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack poses = event.getPoseStack();
        // Plain colours: no texture, and neither light nor fog changes them.
        event.getSubmitNodeCollector().submitCustomGeometry(poses, RenderTypes.debugQuads(), (pose, consumer) -> {
            for (Live live : ZONES.values()) draw(pose, consumer, camera, live, time, shelters(live));
        });
    }

    private static void draw(PoseStack.Pose pose, VertexConsumer out, Vec3 camera, Live live, double time, List<DangerZone> shelters) {
        DangerZone zone = live.zone;
        double age = time - live.start, over = age - zone.ticks(), fade = Math.clamp((over - zone.hold()) / FADE, 0, 1);
        if (fade >= 1) return;
        Look look = new Look(zone, age, fade);
        if (zone.shape() == Shape.BALL) {
            ball(pose, out, camera, zone, look);
            return;
        }
        Vec3 at = at(live, time);
        boolean gliding = at.x != zone.x() || at.z != zone.z(), rolling = zone.grow() != 0;
        DangerZone shown = gliding ? zone.movedTo(at.x, at.z) : rolling ? zone.grown(Math.min(over, zone.hold())) : zone;
        if (gliding || rolling || live.mesh == null || live.mesh.moving) {
            live.mesh = build(shown, live.heights);
            live.mesh.moving = gliding || rolling;
        }
        Mesh mesh = live.mesh;
        float ox = (float) -camera.x, oy = (float) -camera.y, oz = (float) -camera.z;
        for (int i = 0; i < mesh.size; i += Mesh.STRIDE) {
            float[] q = mesh.data;
            if (sheltered(shelters, shown.x() + (q[i] + q[i + 2]) * .5, shown.z() + (q[i + 1] + q[i + 3]) * .5)) continue;
            byte part = (byte) q[i + 5];
            // Positions are kept relative to the zone, so far-out worlds lose no precision.
            float x0 = (float) (shown.x() + ox) + q[i], z0 = (float) (shown.z() + oz) + q[i + 1];
            float x1 = (float) (shown.x() + ox) + q[i + 2], z1 = (float) (shown.z() + oz) + q[i + 3], y = q[i + 4] + oy + LIFT;
            vertex(pose, out, x0, y, z0, look.colour(part, q[i + 6]));
            vertex(pose, out, x0, y, z1, look.colour(part, q[i + 7]));
            vertex(pose, out, x1, y, z1, look.colour(part, q[i + 8]));
            vertex(pose, out, x1, y, z0, look.colour(part, q[i + 9]));
        }
    }

    /** The shelters from this very blow, marked in the same moment. Shelters from anything else don't stop it. */
    private static List<DangerZone> shelters(Live blow) {
        if (blow.zone.kind() == Kind.SAFE) return List.of();
        List<DangerZone> found = new ArrayList<>();
        for (Live live : ZONES.values()) if (live.zone.kind() == Kind.SAFE && live.zone.ticks() == blow.zone.ticks()
                && Math.abs(live.start - blow.start) <= 1) found.add(live.zone);
        return found;
    }

    /** Whether a shelter covers the point: it shows its own colour only, never the blow's underneath. */
    private static boolean sheltered(List<DangerZone> shelters, double x, double z) {
        for (DangerZone shelter : shelters) if (shelter.contains(x, z)) return true;
        return false;
    }

    // ---- Colours ----

    /** A zone's colours at one moment. */
    private static final class Look {
        private final Kind kind;
        private final double progress, soft, fade, beat;
        private final boolean struck;

        Look(DangerZone zone, double age, double fade) {
            this.kind = zone.kind();
            this.fade = fade;
            this.struck = age >= zone.ticks();
            this.progress = struck ? 1 : age / Math.max(1, zone.ticks());
            double length = zone.shape() == Shape.LANE ? zone.inner() : zone.outer() - zone.inner();
            this.soft = Math.max(.08, .8 / Math.max(1, length));
            this.beat = .5 + .5 * Math.sin(age * (struck || zone.ticks() - age < 6 ? 1.6 : .35));
        }

        /** ARGB for a part of the mesh whose point the fill reaches at {@code front}. */
        int colour(byte part, double front) {
            if (part == DARK) return argb(.6 * (1 - fade), 0x140606);
            boolean safe = kind == Kind.SAFE;
            if (part == BRIGHT) return argb(.95 * (1 - fade), mix(line(), 0xFFFFFF, safe ? 0 : .5 * (struck ? 1 : progress * beat)));
            if (safe) return argb((.3 + .12 * beat) * (1 - fade), fill());
            if (struck) return argb((fade > 0 ? .75 * (1 - fade) : .55 + .15 * beat), mix(fill(), 0xFFFFFF, fade > 0 ? .5 : .15 * beat));
            // Everything is tinted at once, so the whole zone reads immediately; the fill then runs outward.
            double passed = Math.clamp((progress * (1 + soft) - front) / soft, 0, 1);
            double crest = passed > 0 && passed < 1 ? .25 * Math.sin(passed * Math.PI) : 0;
            return argb(.24 + .34 * passed + crest, mix(fill(), 0xFFFFFF, crest));
        }

        private int fill() {
            return switch (kind) { case DANGER -> 0xFF3A1E; case SAFE -> 0x35E6C4; case JUMP -> 0xFFD02E; case SUMMON -> 0x9A5CFF; };
        }

        private int line() {
            return switch (kind) { case DANGER -> 0xFF8A5C; case SAFE -> 0xC8FFF2; case JUMP -> 0xFFF3A8; case SUMMON -> 0xD9BEFF; };
        }

        private static int mix(int from, int to, double t) {
            int out = 0;
            for (int shift = 0; shift <= 16; shift += 8) {
                int a = from >> shift & 255, b = to >> shift & 255;
                out |= (int) Math.round(a + (b - a) * Math.clamp(t, 0, 1)) << shift;
            }
            return out;
        }

        private static int argb(double alpha, int rgb) { return (int) Math.round(Math.clamp(alpha, 0, 1) * 255) << 24 | rgb; }
    }

    /** Whether the points must follow the hollow world's curve here: plain colours use a shader that stays flat,
     *  except under a shader pack, where every shader is bent. */
    private static boolean bend;

    /** Raises a point, given relative to the camera, as far as the floor under it is drawn raised. */
    private static void vertex(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, int colour) {
        out.addVertex(pose, x, bend ? y + HollowCurve.lift(Math.sqrt(x * x + z * z)) : y, z).setColor(colour);
    }

    // ---- The marking on the floor ----

    /** Quads of {@code x0, z0, x1, z1, y, part} and where the fill reaches each corner. */
    private static final class Mesh {
        static final int STRIDE = 10;
        float[] data = new float[STRIDE * 256];
        int size;
        boolean moving;

        void quad(DangerZone zone, double x0, double z0, double x1, double z1, float y, byte part) {
            if (size + STRIDE > data.length) data = java.util.Arrays.copyOf(data, data.length * 2);
            data[size++] = (float) (x0 - zone.x());
            data[size++] = (float) (z0 - zone.z());
            data[size++] = (float) (x1 - zone.x());
            data[size++] = (float) (z1 - zone.z());
            data[size++] = y;
            data[size++] = part;
            data[size++] = (float) zone.front(x0, z0);
            data[size++] = (float) zone.front(x0, z1);
            data[size++] = (float) zone.front(x1, z1);
            data[size++] = (float) zone.front(x1, z0);
        }
    }

    private static Mesh build(DangerZone zone, Long2FloatOpenHashMap heights) {
        Mesh mesh = new Mesh();
        boolean lane = zone.shape() == Shape.LANE, large = zone.reach() > LARGE;
        double ex = lane ? zone.x() + Math.cos(zone.yaw()) * zone.inner() : zone.x(), ez = lane ? zone.z() + Math.sin(zone.yaw()) * zone.inner() : zone.z();
        double margin = zone.outer() + RIM;
        int x0 = (int) Math.floor(Math.min(zone.x(), ex) - margin), x1 = (int) Math.floor(Math.max(zone.x(), ex) + margin);
        int z0 = (int) Math.floor(Math.min(zone.z(), ez) - margin), z1 = (int) Math.floor(Math.max(zone.z(), ez) + margin);
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            double depth = zone.depth(x + .5, z + .5);
            if (depth < -.75 - RIM) continue;
            if (large && depth > .75 + LINE) {
                float y = height(zone, heights, x * 2, z * 2);
                if (!Float.isNaN(y)) mesh.quad(zone, x, z, x + 1, z + 1, y, FILL);
                continue;
            }
            for (int half = 0; half < 4; half++) cell(mesh, zone, heights, x * 2 + (half & 1), z * 2 + (half >> 1));
        }
        return mesh;
    }

    /** One half-block cell: a single quad inside the zone, eighths of a block along its edge. */
    private static void cell(Mesh mesh, DangerZone zone, Long2FloatOpenHashMap heights, int hx, int hz) {
        double x = hx * .5, z = hz * .5, depth = zone.depth(x + .25, z + .25);
        if (depth < -.4 - RIM) return;
        float y = height(zone, heights, hx, hz);
        if (Float.isNaN(y)) return;
        if (depth > .4 + LINE) {
            mesh.quad(zone, x, z, x + .5, z + .5, y, FILL);
            return;
        }
        for (int row = 0; row < 4; row++) {
            double az = z + row * .125;
            int from = 0;
            byte run = part(zone, x + .0625, az + .0625);
            for (int i = 1; i <= 4; i++) {
                byte next = i == 4 ? -2 : part(zone, x + i * .125 + .0625, az + .0625);
                if (next == run) continue;
                if (run >= 0) mesh.quad(zone, x + from * .125, az, x + i * .125, az + .125, y, run);
                from = i;
                run = next;
            }
        }
    }

    private static byte part(DangerZone zone, double x, double z) {
        double depth = zone.depth(x, z);
        if (depth < -RIM) return -1;
        if (depth < 0) return DARK;
        if (depth > LINE) return FILL;
        // A jump's outline is dashed, so it differs by more than its colour.
        if (zone.kind() == Kind.JUMP) {
            double dx = x - zone.x(), dz = z - zone.z();
            int dashes = Math.max(6, (int) Math.round(zone.outer() * 1.5));
            if (Math.floorMod((int) Math.floor(Math.atan2(dz, dx) / Math.PI * dashes), 2) == 1) return FILL;
        }
        return BRIGHT;
    }

    /** The floor's height in a half-block cell, or NaN where there is none to paint: a wall, or a drop. */
    private static float height(DangerZone zone, Long2FloatOpenHashMap heights, int hx, int hz) {
        long key = (long) hx << 32 | hz & 0xFFFFFFFFL;
        if (heights.containsKey(key)) return heights.get(key);
        float found = Float.NaN;
        int base = (int) Math.floor(zone.y() + .01);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = base + UP; y >= base - DOWN; y--) {
            pos.set(hx >> 1, y, hz >> 1);
            var shape = level.getBlockState(pos).getCollisionShape(level, pos);
            if (shape.isEmpty()) continue;
            double top = shape.max(Direction.Axis.Y, (hz & 1) * .5 + .25, (hx & 1) * .5 + .25);
            if (top < 0) continue;
            if (y < base + UP) found = (float) (y + top);
            break;
        }
        heights.put(key, found);
        return found;
    }

    // ---- A burst in open water ----

    private static void ball(PoseStack.Pose pose, VertexConsumer out, Vec3 camera, DangerZone zone, Look look) {
        float x = (float) (zone.x() - camera.x), y = (float) (zone.y() - camera.y), z = (float) (zone.z() - camera.z), r = zone.outer();
        sphere(pose, out, x, y, z, r, 24, 12, look.colour(FILL, 1));
        if (!look.struck) sphere(pose, out, x, y, z, (float) (r * look.progress), 16, 8, look.colour(FILL, 0));
        int line = look.colour(BRIGHT, 0);
        for (int axis = 0; axis < 3; axis++) hoop(pose, out, x, y, z, r, axis, line);
    }

    private static void sphere(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, float r, int around, int up, int colour) {
        for (int i = 0; i < around; i++) for (int j = 0; j < up; j++) {
            double a0 = i * Math.PI * 2 / around, a1 = (i + 1) * Math.PI * 2 / around, b0 = j * Math.PI / up, b1 = (j + 1) * Math.PI / up;
            point(pose, out, x, y, z, r, a0, b0, colour);
            point(pose, out, x, y, z, r, a0, b1, colour);
            point(pose, out, x, y, z, r, a1, b1, colour);
            point(pose, out, x, y, z, r, a1, b0, colour);
        }
    }

    private static void point(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, float r, double a, double b, int colour) {
        vertex(pose, out, x + (float) (r * Math.sin(b) * Math.cos(a)), y + (float) (r * Math.cos(b)), z + (float) (r * Math.sin(b) * Math.sin(a)), colour);
    }

    /** A flat band around the ball, across the given axis. */
    private static void hoop(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, float r, int axis, int colour) {
        int steps = 48;
        float w = .06F;
        for (int i = 0; i < steps; i++) {
            float c0 = (float) Math.cos(i * Math.PI * 2 / steps) * r, s0 = (float) Math.sin(i * Math.PI * 2 / steps) * r;
            float c1 = (float) Math.cos((i + 1) * Math.PI * 2 / steps) * r, s1 = (float) Math.sin((i + 1) * Math.PI * 2 / steps) * r;
            float[][] corners = {{c0, s0, -w}, {c0, s0, w}, {c1, s1, w}, {c1, s1, -w}};
            for (float[] c : corners) {
                float px = axis == 0 ? c[2] : c[0], py = axis == 0 ? c[0] : axis == 1 ? c[2] : c[1], pz = axis == 2 ? c[2] : c[1];
                vertex(pose, out, x + px, y + py, z + pz, colour);
            }
        }
    }
}

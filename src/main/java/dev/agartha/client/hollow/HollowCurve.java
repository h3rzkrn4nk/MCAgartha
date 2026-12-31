package dev.agartha.client.hollow;

import dev.agartha.Agartha;
import dev.agartha.config.AgarthaConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The hollow world's inward curve: in Agartha everything beyond {@link #FLAT_RADIUS} blocks is drawn
 * higher the farther away it is, so the land climbs toward the horizon and meets the far shore of
 * the sky instead of ending flat. Only the picture bends. Blocks, collisions and aim are
 * untouched, and within reach nothing is displaced.
 *
 * <p>The lift is {@code curvature * (distance - FLAT_RADIUS)^2}. Its strength follows the render
 * distance so the edge of the loaded land always stands at the same angle ({@link #RIM_DEGREES}),
 * the height the sky's shore is painted to take over at. The vertex shaders read it from
 * {@link HollowCurveUniform}; culling reads the same numbers from here.
 */
public final class HollowCurve {
    /** Blocks around the camera that are drawn exactly where they are. */
    public static final float FLAT_RADIUS = 24.0F;
    /** How far above eye level the edge of the loaded land stands at the default strength. */
    public static final float RIM_DEGREES = 8.0F;
    /** Allowance for boxes whose contents move or stick out a little. */
    private static final float CULL_MARGIN = 1.5F;
    private static final ResourceKey<Level> AGARTHA = ResourceKey.create(
            Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "agartha"));

    // Read by the chunk culling threads as well as the render thread.
    private static volatile float curvature;
    private static volatile double cameraX, cameraZ;

    /** Points sampled around the edge of the loaded land to find how high it lies. */
    private static final int RIM_SAMPLES = 16;
    /** How far down through a tree the search for the land goes. */
    private static final int CANOPY = 32;
    /** How far flat distant terrain reaches, more or less: its rim is the plain horizon. */
    private static final float FLAT_LOD_REACH = 2048.0F;
    /** The sky ignores smaller changes, so jumps and steps don't move it. */
    private static final float RIM_SLACK = (float) Math.toRadians(0.8), RIM_SETTLED = (float) Math.toRadians(0.05);
    private static float rim, rimHeight, rimRise;
    private static boolean rimMoving;
    private static net.minecraft.world.phys.Vec3 rimSeenFrom;
    private static long rimNanos;

    private HollowCurve() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(HollowCurve::beginFrame);
    }

    private static void beginFrame(RenderFrameEvent.Pre event) {
        Minecraft client = Minecraft.getInstance();
        float next = 0.0F;
        if (client.level != null && client.level.dimension().equals(AGARTHA) && !flatLods()) {
            float reach = client.options.getEffectiveRenderDistance() * 16.0F;
            next = curvature(reach, (float) AgarthaConfig.hollowCurvature());
        }
        if (next != curvature) {
            curvature = next;
            // Chunks culled for the old shape may be in view with the new one.
            if (client.level != null) client.levelRenderer.needsUpdate();
        }
        HollowCurveUniform.upload(next, FLAT_RADIUS);
        if (client.level != null && client.level.dimension().equals(AGARTHA)) followRim(client);
        else rimSeenFrom = null;
    }

    /** Finds where the visible land ends from wherever the camera is, on the ground or in the air. */
    private static void followRim(Minecraft client) {
        var camera = client.gameRenderer.getMainCamera().getPosition();
        float distance = client.options.getEffectiveRenderDistance() * 16.0F;
        int[] heights = new int[RIM_SAMPLES];
        int found = 0;
        for (int i = 0; i < RIM_SAMPLES; i++) {
            double angle = Math.PI * 2.0 * i / RIM_SAMPLES;
            int x = (int) Math.floor(camera.x + Math.sin(angle) * distance * 0.85);
            int z = (int) Math.floor(camera.z + Math.cos(angle) * distance * 0.85);
            if (client.level.hasChunk(x >> 4, z >> 4)) {
                heights[found++] = land(client.level, x, z);
            }
        }
        long now = System.nanoTime();
        boolean jumped = rimSeenFrom == null || rimSeenFrom.distanceToSqr(camera) > 48.0 * 48.0;
        if (found >= RIM_SAMPLES / 2) {
            java.util.Arrays.sort(heights, 0, found);
            // The low ground counts: haze belongs under the shore, not in the gaps between peaks.
            int land = heights[found / 5];
            if (flatLods()) distance = FLAT_LOD_REACH;
            rimRise = lift(distance) / distance;
            // Never quite down at the land: it would be edge-on, or upside down from a hollow.
            float height = (float) Math.max(2.0, camera.y - land);
            float off = Math.abs(rim(rimRise, height, distance) - rim);
            if (off > RIM_SLACK) rimMoving = true;
            else if (off < RIM_SETTLED) rimMoving = false;
            if (jumped) rimHeight = height;
            else if (rimMoving) rimHeight += (height - rimHeight) * (1.0F - (float) Math.exp((rimNanos - now) * 4.0E-9));
            rim = rim(rimRise, rimHeight, distance);
            rimSeenFrom = camera;
        }
        rimNanos = now;
    }

    /** Height of the land below any leaves. 1.21.1 doesn't send clients the MOTION_BLOCKING_NO_LEAVES
     *  height map (it reads as the bottom of the world there), so this starts from the one it sends. */
    private static int land(Level level, int x, int z) {
        var pos = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1, z);
        for (int i = 0; i < CANOPY; i++, pos.move(Direction.DOWN)) {
            var state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof LeavesBlock) && (state.blocksMotion() || !state.getFluidState().isEmpty())) break;
        }
        return pos.getY() + 1;
    }

    /** Elevation in radians of land {@code height} below the camera at {@code distance}, raised at the slope {@code rise}. */
    static float rim(float rise, float height, float distance) {
        return (float) Math.atan(rise - height / distance);
    }

    /** Camera height in blocks above the land at the rim, and the slope the curve has reached there. */
    public static float heightAboveRim() { return rimHeight; }
    public static float riseAtRim() { return rimRise; }

    /** Called with the camera of the frame before anything is culled for it. */
    public static void setCamera(double x, double z) {
        cameraX = x;
        cameraZ = z;
    }

    /** Distant-terrain mods draw flat land beyond the curved chunks; keep both flat. */
    private static boolean flatLods() {
        return FlatLods.LOADED;
    }

    private static final class FlatLods {
        static final boolean LOADED = ModList.get().isLoaded("voxy") || ModList.get().isLoaded("distanthorizons");
    }

    static float curvature(float reach, float strength) {
        if (reach <= FLAT_RADIUS * 2.0F || strength <= 0.0F) return 0.0F;
        float span = reach - FLAT_RADIUS;
        return strength * (float) Math.tan(Math.toRadians(RIM_DEGREES)) * reach / (span * span);
    }

    public static boolean active() {
        return curvature > 0.0F;
    }

    /** Elevation in radians at which the visible land ends; below the horizon when seen from high up. */
    public static float rimElevation() {
        return rim;
    }

    /** Blocks a point is raised by at this horizontal distance from the camera. */
    public static float lift(double distance) {
        return lift(curvature, distance);
    }

    static float lift(float curvature, double distance) {
        double beyond = distance - FLAT_RADIUS;
        return beyond <= 0.0 ? 0.0F : (float) (curvature * beyond * beyond);
    }

    /** Lowest lift inside a box given relative to the camera, a little less for safety. */
    public static float lowestLift(float minX, float minZ, float maxX, float maxZ) {
        return lowestLift(curvature, minX, minZ, maxX, maxZ);
    }

    static float lowestLift(float curvature, float minX, float minZ, float maxX, float maxZ) {
        double x = Math.max(0.0, Math.max(minX, -maxX)), z = Math.max(0.0, Math.max(minZ, -maxZ));
        return lift(curvature, Math.sqrt(x * x + z * z)) - CULL_MARGIN;
    }

    /** Highest lift inside a box given relative to the camera, a little more for safety. */
    public static float highestLift(float minX, float minZ, float maxX, float maxZ) {
        return highestLift(curvature, minX, minZ, maxX, maxZ);
    }

    static float highestLift(float curvature, float minX, float minZ, float maxX, float maxZ) {
        double x = Math.max(Math.abs(minX), Math.abs(maxX)), z = Math.max(Math.abs(minZ), Math.abs(maxZ));
        return lift(curvature, Math.sqrt(x * x + z * z)) + CULL_MARGIN;
    }

    public static double cameraX() { return cameraX; }
    public static double cameraZ() { return cameraZ; }

    /**
     * Whether chunk culling may step down after having stepped up. A straight view over a hill
     * comes down again behind it once the land there is raised into it.
     */
    public static boolean seesOverHills(double x, double z) {
        double dx = x - cameraX, dz = z - cameraZ;
        return active() && dx * dx + dz * dz > FLAT_RADIUS * FLAT_RADIUS;
    }

    /**
     * How much higher than the straight line to the camera the line of sight runs through the
     * unbent world, at {@code distance} on the way to a point {@code target} away.
     */
    public static double sightRise(double distance, double target) {
        if (!active() || target <= 0.0 || distance >= target) return 0.0;
        return lift(target) * distance / target - lift(distance);
    }
}

package dev.agartha.client.seam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.agartha.client.sky.AgarthaSkyboxRenderer;
import dev.agartha.world.PolarMawFeature;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import javax.imageio.ImageIO;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.util.FastColor;
import org.joml.Vector3d;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

/**
 * The seam panoramas, end to end: the face PNGs are loaded by SeamCubeMap.readFaces (the
 * face order and row flip of the GL upload), sampled the way the GPU samples a cubemap (OpenGL's face
 * selection rules), along the direction the portal shader looks up for a view ray. What
 * that shows is checked against things the panorama generator did not produce: continuity
 * across the cube's edges, the far shore texture itself, and where the suns are.
 */
class SeamPanoramaTest {
    private static final Path RESOURCES = Path.of(System.getProperty("agartha.resources"));
    private static final Path SHADERS = RESOURCES.resolve("assets/agartha/shaders/core");
    private static final Map<String, Cube> CUBES = new ConcurrentHashMap<>();

    /** A cubemap as uploaded: GL layer (+X, -X, +Y, -Y, +Z, -Z) rows in upload order. */
    record Cube(int size, int[][] layers) {
        int texel(int layer, int s, int t) {
            return layers[layer][t * size + s];
        }

        /** Nearest-texel sample along cube direction c, by the OpenGL cubemap rules. */
        int sample(Vector3d c) {
            double ax = Math.abs(c.x), ay = Math.abs(c.y), az = Math.abs(c.z);
            int layer;
            double ma, sc, tc;
            if (ax >= ay && ax >= az) {
                layer = c.x > 0 ? 0 : 1; ma = ax; sc = c.x > 0 ? -c.z : c.z; tc = -c.y;
            } else if (ay >= az) {
                layer = c.y > 0 ? 2 : 3; ma = ay; sc = c.x; tc = c.y > 0 ? c.z : -c.z;
            } else {
                layer = c.z > 0 ? 4 : 5; ma = az; sc = c.z > 0 ? c.x : -c.x; tc = -c.y;
            }
            double s = (sc / ma + 1) / 2, t = (tc / ma + 1) / 2;
            int i = Math.min(size - 1, (int) Math.floor(s * size));
            int j = Math.min(size - 1, (int) Math.floor(t * size));
            return texel(layer, i, j);
        }
    }

    static Cube cube(String name) {
        return CUBES.computeIfAbsent(name, SeamPanoramaTest::loadCube);
    }

    private static Cube loadCube(String name) {
        var pack = new PathPackResources(
                new PackLocationInfo("agartha_test", Component.literal("Agartha"), PackSource.BUILT_IN, Optional.empty()), RESOURCES);
        try (var manager = new MultiPackResourceManager(PackType.CLIENT_RESOURCES, List.of(pack))) {
            SeamCubeMap.Faces faces = SeamCubeMap.readFaces(manager,
                    ResourceLocation.fromNamespaceAndPath("agartha", "textures/environment/seam/" + name));
            int size = faces.size();
            int[][] layers = new int[6][size * size];
            // As ARGB, for the colour checks below.
            for (int layer = 0; layer < 6; layer++)
                for (int i = 0; i < size * size; i++) layers[layer][i] = FastColor.ABGR32.fromArgb32(faces.layers()[layer][i]);
            return new Cube(size, layers);
        } catch (IOException e) {
            throw new AssertionError("Could not load seam panorama " + name, e);
        }
    }

    /** The portal shader's lookup for a camera-to-seam ray (seam_portal.fsh). */
    static Vector3d lookup(Vector3d viewRay) {
        Vector3d farSide = new Vector3d(viewRay.x, -viewRay.y, viewRay.z);
        return new Vector3d(farSide.x, -farSide.y, -farSide.z);
    }

    /** What a viewer sees along a world direction on the far side (the inverse of the
     *  seam crossing applied to the ray). */
    static int farSide(String panorama, Vector3d direction) {
        Vector3d viewRay = new Vector3d(direction.x, -direction.y, direction.z);
        return cube(panorama).sample(lookup(viewRay));
    }

    static double luma(int argb) {
        return 0.2126 * FastColor.ARGB32.red(argb) + 0.7152 * FastColor.ARGB32.green(argb) + 0.0722 * FastColor.ARGB32.blue(argb);
    }

    static Vector3d direction(double azimuthDegrees, double elevationDegrees) {
        double a = Math.toRadians(azimuthDegrees), e = Math.toRadians(elevationDegrees);
        // Azimuth 0 = north (-Z), 90 = east (+X).
        return new Vector3d(Math.sin(a) * Math.cos(e), Math.sin(e), -Math.cos(a) * Math.cos(e));
    }

    @Test void shaderLooksUpTheDirectionThisTestSamples() throws IOException {
        String fragment = Files.readString(SHADERS.resolve("seam_portal.fsh"));
        assertTrue(fragment.contains("vec3 dir = normalize(viewRay);"), "view direction");
        assertTrue(fragment.contains("vec3 farSide = vec3(dir.x, -dir.y, dir.z);"), "seam flip");
        assertTrue(fragment.contains("vec3 lensed = normalize(vec3(farSide.x * spread, farSide.y, farSide.z * spread));"), "sky lens");
        assertTrue(fragment.contains("float spread = ShaftParams[2].z;"), "sky spread from the renderer");
        assertTrue(fragment.contains("vec3 lookup = vec3(lensed.x, -lensed.y, -lensed.z);"), "cubemap layout");
        assertTrue(fragment.contains("uniform samplerCube PanoramaDay;") && fragment.contains("uniform samplerCube PanoramaNight;"));
        assertTrue(fragment.contains("texture(PanoramaDay, lookup)") && fragment.contains("texture(PanoramaNight, lookup)"));
        assertTrue(fragment.contains("if (viewRay.y >= 0.0)"), "one-sided like the painted tile");
    }

    /** Every uniform the shaders declare is set up in seam_portal.json (1.21.1 only binds
     *  uniforms the program JSON lists), and the fog functions come from vanilla's include. */
    @Test void shadersUseOnlyDeclaredUniforms() throws IOException {
        try (var in = Thread.currentThread().getContextClassLoader().getResourceAsStream("assets/minecraft/shaders/include/fog.glsl")) {
            assertTrue(in != null, "vanilla include fog");
            String fog = new String(in.readAllBytes());
            for (String function : List.of("linear_fog", "fog_distance")) assertTrue(fog.contains(function), function);
        }
        JsonObject program = JsonParser.parseString(Files.readString(SHADERS.resolve("seam_portal.json"))).getAsJsonObject();
        Set<String> uniforms = new HashSet<>();
        program.getAsJsonArray("uniforms").forEach(u -> uniforms.add(u.getAsJsonObject().get("name").getAsString()));
        Set<String> samplers = new HashSet<>();
        program.getAsJsonArray("samplers").forEach(u -> samplers.add(u.getAsJsonObject().get("name").getAsString()));
        for (String stage : List.of("seam_portal.vsh", "seam_portal.fsh")) {
            String source = Files.readString(SHADERS.resolve(stage));
            var declared = Pattern.compile("^uniform (\\w+) (\\w+);", Pattern.MULTILINE).matcher(source);
            while (declared.find()) {
                String type = declared.group(1), name = declared.group(2);
                // The cubemaps are bound by SeamPortalRenderer itself (1.21.1 binds listed samplers as 2D).
                if (type.equals("samplerCube")) assertTrue(source.contains("texture(" + name), name + " is sampled");
                else if (type.startsWith("sampler")) assertTrue(samplers.contains(name), stage + ": sampler " + name + " is listed");
                else assertTrue(uniforms.contains(name), stage + ": uniform " + name + " is listed");
            }
        }
        assertTrue(Files.readString(SHADERS.resolve("seam_portal.fsh")).contains("#moj_import <fog.glsl>"));
    }

    @ParameterizedTest @ValueSource(strings = {"agartha_day", "agartha_night", "overworld_day", "overworld_night"})
    void loadsAsSquareCubemap(String name) {
        Cube cube = cube(name);
        assertEquals(512, cube.size(), name);
        for (int face = 0; face < 6; face++) {
            try {
                BufferedImage image = ImageIO.read(RESOURCES.resolve("assets/agartha/textures/environment/seam/" + name + "_" + face + ".png").toFile());
                assertEquals(cube.size(), image.getWidth(), name + "_" + face);
                assertEquals(cube.size(), image.getHeight(), name + "_" + face);
            } catch (IOException e) {
                throw new AssertionError(e);
            }
        }
    }

    /**
     * Across a cube edge, neighbouring directions must show neighbouring colours. A face that
     * is rotated, mirrored or swapped breaks this at its edges; within a face it holds anyway,
     * so the within-face difference is the baseline.
     */
    @ParameterizedTest @ValueSource(strings = {"agartha_day", "agartha_night", "overworld_day", "overworld_night"})
    void facesMeetSeamlesslyAtEveryCubeEdge(String name) {
        Cube cube = cube(name);
        Random random = new Random(41);
        double step = 3.0 / cube.size();
        double[] sum = new double[2];
        int[] count = new int[2];
        int[][] edgePairs = new int[6][6];
        for (int i = 0; i < 400_000; i++) {
            Vector3d a = new Vector3d(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
            if (a.y > 0.05) continue; // cube +y is the far side's lower hemisphere: never seen through a seam
            Vector3d b = new Vector3d(a).add(random.nextGaussian() * step, random.nextGaussian() * step, random.nextGaussian() * step).normalize();
            int faceA = face(a), faceB = face(b);
            int k = faceA == faceB ? 0 : 1;
            sum[k] += colourDistance(cube.sample(a), cube.sample(b));
            count[k]++;
            if (k == 1) edgePairs[faceA][faceB]++;
        }
        int edges = 0;
        for (int f = 0; f < 6; f++) for (int g = 0; g < 6; g++) if (edgePairs[f][g] > 0) edges++;
        // The 8 edges that reach the visible hemisphere (all but the bottom face's), both ways.
        assertEquals(16, edges, name + ": every visible cube edge sampled both ways");
        double within = sum[0] / count[0], across = sum[1] / count[1];
        assertTrue(across <= within * 1.6 + 1.0,
                name + ": colours jump at cube edges (" + across + " across vs " + within + " within a face)");
    }

    private static int face(Vector3d c) {
        double ax = Math.abs(c.x), ay = Math.abs(c.y), az = Math.abs(c.z);
        if (ax >= ay && ax >= az) return c.x > 0 ? 0 : 1;
        if (ay >= az) return c.y > 0 ? 2 : 3;
        return c.z > 0 ? 4 : 5;
    }

    private static double colourDistance(int a, int b) {
        return Math.abs(FastColor.ARGB32.red(a) - FastColor.ARGB32.red(b)) + Math.abs(FastColor.ARGB32.green(a) - FastColor.ARGB32.green(b)) + Math.abs(FastColor.ARGB32.blue(a) - FastColor.ARGB32.blue(b));
    }

    /** The shader's sky lookup with its wide-angle lens, for a camera-to-seam ray. */
    static Vector3d lensedLookup(Vector3d viewRay) {
        Vector3d dir = new Vector3d(viewRay).normalize();
        double spread = SeamPortalRenderer.SKY_SPREAD;
        Vector3d lensed = new Vector3d(dir.x * spread, -dir.y, dir.z * spread).normalize();
        return new Vector3d(lensed.x, -lensed.y, -lensed.z);
    }

    /** From the near return pad (45 blocks above the seam) a small seam spans about 3
     *  degrees either side of straight down; through the lens that reaches the Black Sun,
     *  18 degrees east of the far zenith, and the brighter sky beyond it. */
    @ParameterizedTest @ValueSource(strings = {"agartha_day", "agartha_night"})
    void lensShowsTheBlackSunFromTheReturnPad(String name) {
        double edge = Math.atan2(PolarMawFeature.SMALL_OPENING_RADIUS + 0.5, SeamPortalRenderer.VIEW_HEIGHT);
        Vector3d towardsSun = new Vector3d(Math.sin(edge), -Math.cos(edge), 0);
        assertTrue(luma(cube(name).sample(lensedLookup(towardsSun))) < 25,
                name + ": the seam's east edge should show the Black Sun");
        Vector3d west = new Vector3d(-Math.sin(edge), -Math.cos(edge), 0);
        assertTrue(luma(cube(name).sample(lensedLookup(west))) > 25,
                name + ": the west edge should show the sky away from the sun");
    }

    @ParameterizedTest @ValueSource(strings = {"agartha_day", "agartha_night"})
    void straightDownShowsSkyAndTheBlackSunIsOffset(String name) {
        double tilt = Math.toRadians(AgarthaSkyboxRenderer.SUN_TILT_DEGREES);
        double sun = luma(farSide(name, new Vector3d(Math.sin(tilt), Math.cos(tilt), 0)));
        double overhead = luma(cube(name).sample(lookup(new Vector3d(0, -1, 0))));
        assertTrue(sun < 25, name + ": Black Sun should be east of the zenith, got luma " + sun);
        assertTrue(overhead > sun + 25, name + ": straight down should show the sky, got luma " + overhead);
    }

    /**
     * Headings line up with Agartha's real sky: near the horizon the panorama is the far
     * shore texture, mapped onto the sky dome as AgarthaSkyboxRenderer maps it. Clouds and
     * islands lie over it, so compare by correlation; a panorama turned by 90 degrees (or
     * mirrored) would correlate far worse.
     */
    @Test void agarthaHeadingsMatchTheFarShore() throws IOException {
        BufferedImage shore = ImageIO.read(RESOURCES.resolve("assets/agartha/textures/environment/far_shore.png").toFile());
        Random random = new Random(7);
        int n = 4000;
        double[] seen = new double[n], expected = new double[n], turned = new double[n], mirrored = new double[n];
        for (int i = 0; i < n; i++) {
            Vector3d d = direction(random.nextDouble() * 360, 4 + random.nextDouble() * 40);
            seen[i] = luma(farSide("agartha_day", d));
            expected[i] = luma(domeTexel(shore, d.x, d.y, d.z));
            turned[i] = luma(domeTexel(shore, d.z, d.y, -d.x));
            mirrored[i] = luma(domeTexel(shore, -d.x, d.y, d.z));
        }
        double right = correlation(seen, expected);
        assertTrue(right > 0.75, "panorama follows the far shore (r = " + right + ")");
        assertTrue(right > correlation(seen, turned) + 0.3, "not turned by 90 degrees");
        assertTrue(right > correlation(seen, mirrored) + 0.3, "not mirrored east-west");
    }

    /** Far shore texel for a direction: u = atan2(x, z) / 2pi, v = acos(y) / pi. */
    private static int domeTexel(BufferedImage shore, double x, double y, double z) {
        double u = Math.floorMod((long) Math.floor(Math.atan2(x, z) / (2 * Math.PI) * shore.getWidth()), shore.getWidth());
        double v = Math.acos(Math.clamp(y / Math.sqrt(x * x + y * y + z * z), -1, 1)) / Math.PI * shore.getHeight();
        return shore.getRGB((int) u, Math.min(shore.getHeight() - 1, (int) v));
    }

    private static double correlation(double[] a, double[] b) {
        double ma = 0, mb = 0;
        for (int i = 0; i < a.length; i++) { ma += a[i]; mb += b[i]; }
        ma /= a.length; mb /= b.length;
        double cov = 0, va = 0, vb = 0;
        for (int i = 0; i < a.length; i++) {
            cov += (a[i] - ma) * (b[i] - mb);
            va += (a[i] - ma) * (a[i] - ma);
            vb += (b[i] - mb) * (b[i] - mb);
        }
        return cov / Math.sqrt(va * vb);
    }

    /** The overworld day sky has its sun in the east, high up (where a mid-morning sun is),
     *  and the night sky its moon in the west: both visible through a seam, and the right
     *  way round. */
    @Test void overworldSunRisesInTheEast() {
        Vector3d sun = brightest("overworld_day");
        assertTrue(sun.x > 0.4, "sun in the east: " + sun);
        assertTrue(sun.y > 0.6, "sun high in the sky: " + sun);
        Vector3d moon = brightest("overworld_night");
        assertTrue(moon.x < -0.4, "moon in the west: " + moon);
        assertTrue(moon.y > 0.4, "moon above the horizon: " + moon);
        assertTrue(luma(farSide("overworld_day", direction(0, 60))) > 3 * luma(farSide("overworld_night", direction(0, 60))),
                "day is brighter than night");
    }

    /** Far-side direction of the brightest disc about 2 degrees across, over upward
     *  directions: averaging over a ring of neighbours ignores single bright stars. */
    private static Vector3d brightest(String name) {
        Random random = new Random(3);
        Vector3d best = null;
        double bestLuma = -1;
        for (int i = 0; i < 100_000; i++) {
            Vector3d d = new Vector3d(random.nextGaussian(), Math.abs(random.nextGaussian()), random.nextGaussian()).normalize();
            Vector3d e1 = new Vector3d(d).cross(Math.abs(d.y) < 0.9 ? new Vector3d(0, 1, 0) : new Vector3d(1, 0, 0)).normalize();
            Vector3d e2 = new Vector3d(d).cross(e1);
            double l = luma(farSide(name, d));
            for (int k = 0; k < 8; k++) {
                double a = k * Math.PI / 4;
                Vector3d n = new Vector3d(d).fma(0.017 * Math.cos(a), e1).fma(0.017 * Math.sin(a), e2).normalize();
                l += luma(farSide(name, n));
            }
            if (l > bestLuma) { bestLuma = l; best = d; }
        }
        return best;
    }
}

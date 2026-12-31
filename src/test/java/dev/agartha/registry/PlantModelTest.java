package dev.agartha.registry;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.imageio.ImageIO;
import org.joml.Matrix3d;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** The small plants and fruits are made of many boxes and sheets (plant_kit.py, generate_fruits.py). */
class PlantModelTest {
    private static final Path ASSETS = Path.of(System.getProperty("agartha.resources", "src/main/resources")).resolve("assets/agartha");
    private static final Set<String> PLANT_TEXTURES = Set.of("plant", "rind", "bunch", "crown");
    /** Closer than this, in sixteenths of a block, two faces count as lying in one plane. */
    private static final double APART = 0.02;
    private static final int SAMPLES = 16;

    /** Three corners in turn from the picture's upper left, the way it faces, and its part of the picture. */
    private record Face(Vector3d corner, Vector3d right, Vector3d down, Vector3d normal, double[] uv, BufferedImage picture) {
        /** The colour at a point of the face's plane, or 0 outside the face and where it is clear. */
        int colour(Vector3d point) {
            Vector3d way = new Vector3d(point).sub(corner);
            double u = way.dot(right) / right.lengthSquared(), v = way.dot(down) / down.lengthSquared();
            if (u <= 0 || u >= 1 || v <= 0 || v >= 1) return 0;
            int size = picture.getWidth();
            int x = (int) ((uv[0] + (uv[2] - uv[0]) * u) * size / 16), y = (int) ((uv[1] + (uv[3] - uv[1]) * v) * size / 16);
            int colour = picture.getRGB(Math.min(size - 1, x), Math.min(size - 1, y));
            return colour >>> 24 > 100 ? colour : 0;
        }
    }

    /** Where two faces of different colours lie in one plane, the game draws now one and now the other: they flicker. */
    @Test void noTwoFacesFlicker() throws IOException {
        List<String> problems = new ArrayList<>();
        int models = 0;
        Map<String, BufferedImage> pictures = new HashMap<>();
        try (var files = Files.newDirectoryStream(ASSETS.resolve("models/block"), "*.json")) {
            for (Path file : files) {
                JsonObject model = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                if (!model.has("elements") && !model.has("parts") || !model.has("textures")
                        || model.getAsJsonObject("textures").keySet().stream().noneMatch(PLANT_TEXTURES::contains)) continue;
                models++;
                List<Face> faces = faces(model, pictures);
                int flickering = 0;
                for (int i = 0; i < faces.size(); i++) for (int j = 0; j < i; j++) if (flicker(faces.get(i), faces.get(j))) flickering++;
                if (flickering > 0) problems.add(file.getFileName() + ": " + flickering);
            }
        }
        assertTrue(models > 150, "only " + models + " plant models found");
        assertEquals(List.of(), problems.stream().sorted().toList());
    }

    private static boolean flicker(Face a, Face b) {
        if (a.normal.dot(b.normal) < 0.9999 || Math.abs(new Vector3d(b.corner).sub(a.corner).dot(a.normal)) > APART) return false;
        double shared = 0;
        for (int i = 0; i < SAMPLES; i++) for (int j = 0; j < SAMPLES; j++) {
            Vector3d point = new Vector3d(a.right).mul((i + 0.5) / SAMPLES).add(new Vector3d(a.down).mul((j + 0.5) / SAMPLES)).add(a.corner);
            int one = a.colour(point), other = b.colour(point);
            if (one != 0 && other != 0 && differ(one, other)) shared++;
        }
        return shared / (SAMPLES * SAMPLES) * a.right.length() * a.down.length() > 0.05;
    }

    private static boolean differ(int one, int other) {
        for (int shift = 0; shift < 24; shift += 8) if (Math.abs((one >> shift & 255) - (other >> shift & 255)) > 10) return true;
        return false;
    }

    private static List<Face> faces(JsonObject model, Map<String, BufferedImage> pictures) throws IOException {
        List<Face> out = new ArrayList<>();
        JsonObject textures = model.getAsJsonObject("textures");
        for (JsonElement e : model.getAsJsonArray(model.has("parts") ? "parts" : "elements")) {
            JsonObject element = e.getAsJsonObject();
            Vector3d low = vector(element.getAsJsonArray("from")), high = vector(element.getAsJsonArray("to")), origin = new Vector3d();
            Matrix3d turn = new Matrix3d();
            // Parts that turn about more than one axis (client/FreeParts.java) call it "turn".
            if (element.has("rotation") || element.has("turn")) {
                JsonObject rotation = element.getAsJsonObject(element.has("turn") ? "turn" : "rotation");
                origin = vector(rotation.getAsJsonArray("origin"));
                double[] angles = new double[3];
                for (int i = 0; i < 3; i++) {
                    String axis = "xyz".substring(i, i + 1);
                    if (rotation.has(axis)) angles[i] = Math.toRadians(rotation.get(axis).getAsDouble());
                    else if (rotation.has("axis") && rotation.get("axis").getAsString().equals(axis)) angles[i] = Math.toRadians(rotation.get("angle").getAsDouble());
                }
                turn.rotationZYX(angles[2], angles[1], angles[0]);
            }
            for (Map.Entry<String, JsonElement> side : element.getAsJsonObject("faces").entrySet()) {
                JsonObject face = side.getValue().getAsJsonObject();
                String texture = textures.get(face.get("texture").getAsString().substring(1)).getAsString();
                if (!texture.startsWith("agartha:") || !face.has("uv")) continue;
                BufferedImage picture = pictures.get(texture);
                if (picture == null) pictures.put(texture, picture = ImageIO.read(ASSETS.resolve("textures/" + texture.substring(8) + ".png").toFile()));
                Vector3d[] corners = corners(side.getKey(), low, high);
                for (Vector3d corner : corners) turn.transform(corner.sub(origin)).add(origin);
                Vector3d right = new Vector3d(corners[1]).sub(corners[0]), down = new Vector3d(corners[2]).sub(corners[1]);
                Vector3d normal = new Vector3d(down).cross(right);
                if (normal.length() < 1e-6) continue;
                JsonArray uv = face.getAsJsonArray("uv");
                out.add(new Face(corners[0], right, down, normal.normalize(),
                        new double[] {uv.get(0).getAsDouble(), uv.get(1).getAsDouble(), uv.get(2).getAsDouble(), uv.get(3).getAsDouble()}, picture));
            }
        }
        return out;
    }

    private static Vector3d[] corners(String side, Vector3d a, Vector3d b) {
        return switch (side) {
            case "north" -> new Vector3d[] {new Vector3d(b.x, b.y, a.z), new Vector3d(a.x, b.y, a.z), new Vector3d(a.x, a.y, a.z)};
            case "south" -> new Vector3d[] {new Vector3d(a.x, b.y, b.z), new Vector3d(b.x, b.y, b.z), new Vector3d(b.x, a.y, b.z)};
            case "west" -> new Vector3d[] {new Vector3d(a.x, b.y, a.z), new Vector3d(a.x, b.y, b.z), new Vector3d(a.x, a.y, b.z)};
            case "east" -> new Vector3d[] {new Vector3d(b.x, b.y, b.z), new Vector3d(b.x, b.y, a.z), new Vector3d(b.x, a.y, a.z)};
            case "up" -> new Vector3d[] {new Vector3d(a.x, b.y, a.z), new Vector3d(b.x, b.y, a.z), new Vector3d(b.x, b.y, b.z)};
            default -> new Vector3d[] {new Vector3d(a.x, a.y, b.z), new Vector3d(b.x, a.y, b.z), new Vector3d(b.x, a.y, a.z)};
        };
    }

    private static Vector3d vector(JsonArray values) {
        return new Vector3d(values.get(0).getAsDouble(), values.get(1).getAsDouble(), values.get(2).getAsDouble());
    }
}

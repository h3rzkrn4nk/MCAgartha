package dev.agartha.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.math.Transformation;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.renderer.block.model.BlockElement;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.Direction;
import net.minecraft.util.GsonHelper;
import net.neoforged.neoforge.client.model.IModelBuilder;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.SimpleUnbakedGeometry;
import net.neoforged.neoforge.client.model.geometry.UnbakedGeometryHelper;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * {@code "loader": "agartha:free_parts"}: a block model whose {@code parts} are written as elements are, but may turn about all three
 * axes by any angle, x first and z last. Minecraft 26.1 allows that in every model; 1.21.1 knows one axis and five angles.
 */
final class FreeParts extends SimpleUnbakedGeometry<FreeParts> {
    private record Part(BlockElement element, Matrix4f turn) {}

    private final List<Part> parts;

    private FreeParts(List<Part> parts) {
        this.parts = parts;
    }

    static FreeParts read(JsonObject json, JsonDeserializationContext context) {
        var parts = new ArrayList<Part>();
        for (JsonElement entry : GsonHelper.getAsJsonArray(json, "parts")) {
            JsonObject part = entry.getAsJsonObject();
            var turn = new Matrix4f();
            if (part.has("turn")) {
                JsonObject angles = part.getAsJsonObject("turn");
                var origin = angles.getAsJsonArray("origin");
                // A model state turns about the middle of the block.
                Vector3f from = new Vector3f(origin.get(0).getAsFloat(), origin.get(1).getAsFloat(), origin.get(2).getAsFloat()).div(16).sub(.5F, .5F, .5F);
                turn.translate(from).rotateZYX(angle(angles, "z"), angle(angles, "y"), angle(angles, "x")).translate(from.negate());
            }
            parts.add(new Part(context.deserialize(part, BlockElement.class), turn));
        }
        return new FreeParts(List.copyOf(parts));
    }

    private static float angle(JsonObject angles, String axis) {
        return (float) Math.toRadians(GsonHelper.getAsFloat(angles, axis, 0));
    }

    @Override
    protected void addQuads(IGeometryBakingContext context, IModelBuilder<?> builder, ModelBaker baker,
            Function<Material, TextureAtlasSprite> sprites, ModelState state) {
        for (Part part : parts) {
            var turned = new Turned(new Transformation(new Matrix4f(state.getRotation().getMatrix()).mul(part.turn)));
            part.element.faces.forEach((side, face) -> {
                var quad = UnbakedGeometryHelper.bakeElementFace(part.element, face, sprites.apply(context.getMaterial(face.texture())), side, turned);
                if (face.cullForDirection() == null) builder.addUnculledFace(quad);
                else builder.addCulledFace(Direction.rotate(state.getRotation().getMatrix(), face.cullForDirection()), quad);
            });
        }
    }

    private record Turned(Transformation rotation) implements ModelState {
        @Override
        public Transformation getRotation() {
            return rotation;
        }

        @Override
        public boolean mayApplyArbitraryRotation() {
            return true;
        }
    }

    static final IGeometryLoader<FreeParts> LOADER = FreeParts::read;
}

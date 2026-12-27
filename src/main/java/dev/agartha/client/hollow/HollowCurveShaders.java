package dev.agartha.client.hollow;

import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Bends vertex shaders at the one place where every renderer still has the vertex as an offset from
 * the camera in world axes, before its own code uses it. Under a shader pack that puts the
 * shadow map, the depth buffer and everything reconstructed from it in the same bent world.
 *
 * <p>Sources are edited as text when they are loaded, so resource packs that replace a vanilla
 * shader keep working. A source without the expected expression is returned as it was: that draw
 * then stays flat.
 */
public final class HollowCurveShaders {
    private static final String FUNCTIONS = """
            layout(std140) uniform AgarthaHollow {
                vec4 agartha_hollow;
            };
            vec3 agartha_bend(vec3 position) {
                float beyond = max(length(position.xz) - agartha_hollow.y, 0.0);
                return vec3(position.x, position.y + agartha_hollow.x * beyond * beyond, position.z);
            }
            """;
    /** Interface and item icons share these shaders but use a flat projection: never bend those. */
    private static final String VANILLA_FUNCTION = """
            vec3 agartha_bend_world(vec3 position) {
                return ProjMat[3][3] == 0.0 ? agartha_bend(position) : position;
            }
            """;

    /** Vanilla's shaders for things standing in the world. The sky and screen shaders are left out. */
    private static final Set<String> WORLD_SHADERS = Set.of(
            "terrain", "block", "entity", "item", "glint", "particle", "rendertype_beacon_beam", "rendertype_clouds",
            "rendertype_crumbling", "rendertype_end_portal", "rendertype_entity_shadow", "rendertype_leash",
            "rendertype_lightning", "rendertype_lines", "rendertype_outline", "rendertype_text",
            "rendertype_text_background", "rendertype_text_background_see_through", "rendertype_text_intensity",
            "rendertype_text_intensity_see_through", "rendertype_text_see_through", "rendertype_water_mask");

    private static final Pattern VANILLA_POSITION = Pattern.compile("(ModelViewMat\\s*\\*\\s*vec4\\()([^;]*?)(,\\s*1\\.0\\s*\\))");
    private static final Pattern SODIUM_POSITION = Pattern.compile("(u_ModelViewMatrix\\s*\\*\\s*vec4\\()(position)(,\\s*1\\.0\\s*\\))");
    private static final Pattern IRIS_POSITION = Pattern.compile("(vec4\\(\\s*)(iris_Position(?:\\s*\\+\\s*[\\w.]+)?|iris_cloudPos|"
            + "_vert_position\\s*\\+\\s*u_RegionOffset\\s*\\+\\s*_get_draw_translation\\(\\s*_draw_id\\s*\\))(\\s*,\\s*1\\.0f?\\s*\\))");
    /** Where declarations can go: right before the first function that is not an import's. */
    private static final Pattern MAIN = Pattern.compile("(?m)^[ \\t]*void\\s+main\\s*\\(");
    private static final Pattern DIRECTIVES = Pattern.compile("\\A(?:\\s*(?:#(?:version|extension)[^\\n]*|//[^\\n]*)?\\n)+");

    private HollowCurveShaders() {}

    public static String vanilla(String namespace, String path, String source) {
        String name = path.substring(path.lastIndexOf('/') + 1);
        if (!namespace.equals("minecraft") || !WORLD_SHADERS.contains(name) || !source.contains("ProjMat")) return source;
        String bent = wrap(VANILLA_POSITION, source, "agartha_bend_world");
        if (bent.equals(source)) return source;
        Matcher main = MAIN.matcher(bent);
        if (!main.find()) return source;
        return bent.substring(0, main.start()) + FUNCTIONS + VANILLA_FUNCTION + bent.substring(main.start());
    }

    public static String sodium(String source) {
        String bent = wrap(SODIUM_POSITION, source, "agartha_bend");
        Matcher main = MAIN.matcher(bent);
        if (bent.equals(source) || !main.find()) return source;
        return bent.substring(0, main.start()) + FUNCTIONS + bent.substring(main.start());
    }

    /** A pack's vertex shader as Iris hands it to the driver. */
    public static String iris(String source) {
        String bent = wrap(IRIS_POSITION, source, "agartha_bend");
        if (bent.equals(source)) return source;
        Matcher head = DIRECTIVES.matcher(bent);
        int at = head.find() ? head.end() : 0;
        return bent.substring(0, at) + FUNCTIONS + bent.substring(at);
    }

    private static String wrap(Pattern pattern, String source, String function) {
        return pattern.matcher(source).replaceAll(m -> Matcher.quoteReplacement(m.group(1) + function + "(" + m.group(2) + ")" + m.group(3)));
    }
}

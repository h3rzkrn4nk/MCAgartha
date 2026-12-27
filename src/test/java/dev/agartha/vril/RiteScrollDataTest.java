package dev.agartha.vril;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Every rite can be learned without performing it, every scroll names a real rite, and unknown rites have a hint. */
class RiteScrollDataTest {
    private static final Path RES = Path.of(System.getProperty("agartha.resources", "src/main/resources"));
    private static final Pattern SCROLL = Pattern.compile("\"ritual\"\\s*:\\s*\"agartha:([a-z_]+)\"");

    private static Set<String> rituals() throws IOException {
        Set<String> ids = new HashSet<>();
        try (Stream<Path> files = Files.list(RES.resolve("data/agartha/agartha/ritual"))) {
            files.forEach(f -> ids.add(f.getFileName().toString().replace(".json", "")));
        }
        return ids;
    }

    private static Set<String> scrolls(Path dir) throws IOException {
        Set<String> found = new HashSet<>();
        try (Stream<Path> files = Files.walk(dir)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                String text = Files.readString(f);
                if (!text.contains("agartha:rite_scroll")) continue;
                Matcher m = SCROLL.matcher(text);
                while (m.find()) found.add(m.group(1));
            }
        }
        return found;
    }

    @Test void everyRiteButTheStartersHasAScrollSoldAndAHint() throws IOException {
        Set<String> sold = scrolls(RES.resolve("data/agartha/agartha/npc_trades"));
        var lang = JsonParser.parseString(Files.readString(RES.resolve("assets/agartha/lang/en_us.json"))).getAsJsonObject();
        for (String id : rituals()) {
            if (id.equals("kindling") || id.equals("binding")) continue;
            assertTrue(sold.contains(id), "no NPC sells the scroll for " + id);
            assertTrue(lang.has("ritual.agartha." + id + ".learn"), "no unknown-rite hint for " + id);
        }
    }

    @Test void everyScrollNamesARealRite() throws IOException {
        Set<String> all = new HashSet<>(scrolls(RES.resolve("data/agartha/agartha/npc_trades")));
        all.addAll(scrolls(RES.resolve("data/agartha/loot_table")));
        Set<String> rituals = rituals();
        for (String id : all) assertTrue(rituals.contains(id), "a scroll names no ritual: " + id);
        assertTrue(Files.exists(RES.resolve("assets/agartha/textures/item/rite_scroll.png")));
    }
}

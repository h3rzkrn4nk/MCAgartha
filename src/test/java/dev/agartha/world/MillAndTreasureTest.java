package dev.agartha.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The working line in the intact mill, and the sunken treasure templates. */
class MillAndTreasureTest {
    private static final Path DATA = Path.of(System.getProperty("agartha.resources", "src/main/resources"), "data/agartha");

    private record Cell(String block, CompoundTag state, CompoundTag nbt) {
    }

    private static Map<BlockPos, Cell> template(String name) throws IOException {
        CompoundTag root = NbtIo.readCompressed(DATA.resolve("structure/" + name + ".nbt"), NbtAccounter.unlimitedHeap());
        ListTag palette = root.getList("palette", Tag.TAG_COMPOUND);
        Map<BlockPos, Cell> cells = new HashMap<>();
        for (int i = 0; i < root.getList("blocks", Tag.TAG_COMPOUND).size(); i++) {
            CompoundTag block = root.getList("blocks", Tag.TAG_COMPOUND).getCompound(i);
            CompoundTag state = palette.getCompound(block.getInt("state"));
            ListTag at = block.getList("pos", Tag.TAG_INT);
            cells.put(new BlockPos(at.getInt(0), at.getInt(1), at.getInt(2)),
                    new Cell(state.getString("Name"), state.getCompound("Properties"), block.getCompound("nbt")));
        }
        return cells;
    }

    /** With Curios, players have a slot for every piece of diving gear, and it takes the piece. */
    @Test
    void divingGearFitsItsCuriosSlots() throws IOException {
        String slots = Files.readString(DATA.resolve("curios/entities/diving_gear.json"));
        for (var piece : Map.of("head", "diving_hood", "body", "diving_vest", "legs", "diving_leggings", "feet", "diving_fins").entrySet()) {
            assertTrue(slots.contains("\"" + piece.getKey() + "\""), piece.getKey());
            String tag = Files.readString(DATA.resolveSibling("curios/tags/item/" + piece.getKey() + ".json"));
            assertTrue(tag.contains("\"agartha:" + piece.getValue() + "\""), piece.getValue());
        }
        // Curios brings the other two itself: on 1.21.1 it has no slot for the feet either.
        assertTrue(Files.exists(DATA.resolve("curios/slots/legs.json")));
        assertTrue(Files.exists(DATA.resolve("curios/slots/feet.json")));
    }

    /** One line along x: grindstone, saw and wheel with nothing but shafts between, all of it turning. */
    @Test
    void theIntactMillsWheelDrivesItsGrindstone() throws IOException {
        Map<BlockPos, Cell> mill = template("vael_mill_intact/vael_mill_intact");
        for (int x = 8; x <= 22; x++) {
            Cell part = mill.get(new BlockPos(x, 4, 15));
            String expected = switch (x) {
                case 8 -> "agartha:mill_grindstone";
                case 10 -> "minecraft:stonecutter";
                case 19 -> "agartha:mill_wheel";
                default -> "agartha:mill_shaft";
            };
            assertEquals(expected, part.block(), "x " + x);
            if (x == 10) continue;
            assertEquals("true", part.state().getString("turning"), "x " + x);
            if (x != 19) assertEquals("x", part.state().getString("axis"), "x " + x);
        }
        assertTrue(mill.values().stream().noneMatch(c -> c.block().equals("minecraft:grindstone")), "no unpowered grindstone is left");
    }

    @ParameterizedTest @ValueSource(strings = {"broken_keel", "drowned_shrine", "lost_cargo"})
    void everyTreasureSiteHasOneMarkedChest(String name) throws IOException {
        Map<BlockPos, Cell> site = template("sunken_treasure/" + name);
        List<BlockPos> chests = new ArrayList<>(), markers = new ArrayList<>();
        site.forEach((pos, cell) -> {
            if (cell.block().equals("minecraft:chest")) chests.add(pos);
            if (cell.block().equals("minecraft:structure_block")) {
                assertEquals("treasure_chest", cell.nbt().getString("metadata"));
                markers.add(pos);
            }
        });
        assertEquals(1, chests.size());
        assertEquals(List.of(chests.getFirst().above()), markers);
        assertEquals("true", site.get(chests.getFirst()).state().getString("waterlogged"));
        assertTrue(site.values().stream().noneMatch(c -> c.block().equals("minecraft:air")), "air would leave a bubble in the sea");
    }

    @Test
    void theTreasureStructureNamesRealTemplatesAndLoot() throws IOException {
        JsonObject structure = read("worldgen/structure/sunken_treasure.json");
        for (JsonElement template : structure.getAsJsonArray("templates")) {
            assertTrue(Files.exists(DATA.resolve("structure/" + template.getAsString().substring("agartha:".length()) + ".nbt")), template.toString());
        }
        structure.getAsJsonObject("loot").entrySet().forEach(e -> assertTrue(
                Files.exists(DATA.resolve("loot_table/" + e.getValue().getAsString().substring("agartha:".length()) + ".json")), e.toString()));
        // Quests and the Drowned Warden go by the wrecks tag.
        for (JsonElement wreck : read("tags/worldgen/structure/wrecks.json").getAsJsonArray("values")) {
            assertTrue(!wreck.getAsString().contains("sunken_treasure"));
        }
    }

    private static JsonObject read(String path) throws IOException {
        return JsonParser.parseString(Files.readString(DATA.resolve(path))).getAsJsonObject();
    }
}

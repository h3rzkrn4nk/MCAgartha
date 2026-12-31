package dev.agartha.boss;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class SkyArchiveTest {
    private static CompoundTag read(String name) throws java.io.IOException {
        try (var in = SkyArchiveTest.class.getResourceAsStream("/data/agartha/structure/castle_in_the_sky/" + name + ".nbt")) {
            assertNotNull(in, name + ".nbt is missing");
            return net.minecraft.nbt.NbtIo.readCompressed(in, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
        }
    }

    /** A template's cells as text, by position from {@code corner}. */
    private static Map<BlockPos, String> template(String name, BlockPos corner) throws java.io.IOException {
        var tag = read(name);
        var palette = tag.getList("palette", net.minecraft.nbt.Tag.TAG_COMPOUND);
        var states = new java.util.ArrayList<String>();
        for (int i = 0; i < palette.size(); i++) {
            var entry = palette.getCompound(i);
            var properties = entry.getCompound("Properties");
            states.add(entry.getString("Name") + properties.getAllKeys().stream().sorted()
                    .map(k -> k + "=" + properties.getString(k)).collect(Collectors.joining(",", "[", "]")));
        }
        var out = new HashMap<BlockPos, String>();
        for (var entry : tag.getList("blocks", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            var block = (CompoundTag) entry;
            var pos = block.getList("pos", net.minecraft.nbt.Tag.TAG_INT);
            out.put(new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2)).offset(corner), states.get(block.getInt("state")));
        }
        return out;
    }

    private static Map<BlockPos, String> archive() throws java.io.IOException { return template("sky_archive", SkyArchive.CORNER); }

    @Test void markersAndTabletsStandWhereTheCodeLooks() throws Exception {
        var archive = archive();
        for (var marker : SkyArchive.MARKERS) {
            String state = archive.get(marker.offset());
            assertNotNull(state, marker.toString());
            assertTrue(state.startsWith("agartha:sighting_marker[heading="), state);
            assertNotEquals("agartha:sighting_marker[heading=" + marker.answer() + "]", state, "starts out solved");
        }
        assertEquals("agartha:survey_tablet[facing=north,page=" + SurveyTabletBlock.COURT + "]", archive.get(SkyArchive.COURT_TABLET));
        assertEquals("agartha:survey_tablet[facing=south,page=" + SurveyTabletBlock.SONG + "]", archive.get(SkyArchive.SONG_TABLET));
    }

    /** The tablet names what each marker looks at: its answer has to be the eighth nearest to the way there. */
    @Test void answersPointAtTheirLandmarks() {
        for (var marker : SkyArchive.MARKERS) {
            double dx = marker.landmark().getX() - marker.offset().getX(), dz = marker.landmark().getZ() - marker.offset().getZ();
            int best = 0;
            double most = -2;
            for (int heading = 0; heading < 8; heading++) {
                double[] way = MirrorHeadings.headingVector(heading);
                double along = (way[0] * dx + way[1] * dz) / Math.hypot(dx, dz);
                if (along > most) { most = along; best = heading; }
            }
            assertEquals(marker.answer(), best, marker.toString());
            assertTrue(most > Math.cos(Math.toRadians(15)), marker + " is hard to tell from the eighth beside it");
        }
    }

    @Test void bothDoorsAreShut() throws Exception {
        var seals = archive().entrySet().stream().filter(e -> e.getValue().startsWith("agartha:vael_seal[")).toList();
        var gate = seals.stream().filter(e -> e.getValue().equals("agartha:vael_seal[hint=" + SkyArchive.GATE + ",puzzle=sights]")).toList();
        var lid = seals.stream().filter(e -> e.getValue().equals("agartha:vael_seal[hint=" + SkyArchive.LID + ",puzzle=sights]")).toList();
        assertEquals(seals.size(), gate.size() + lid.size());
        assertEquals(4, gate.size());
        assertTrue(lid.size() > 8, lid.toString());
        assertTrue(lid.stream().allMatch(e -> e.getKey().getY() == 238), "the lid lies level with the lawn");
    }

    /** What the archive replaced is known for every cell, and the castle's tiles hold the archive. */
    @Test void tilesHoldTheArchive() throws Exception {
        var archive = archive();
        assertEquals(archive.keySet(), template("under_sky_archive", SkyArchive.CORNER).keySet());
        var tiles = new HashMap<BlockPos, String>();
        for (var tile : archive.keySet().stream().map(p -> new BlockPos(p.getX() >> 4, 0, p.getZ() >> 4)).collect(Collectors.toSet()))
            tiles.putAll(template("tile_" + tile.getX() + "_" + tile.getZ(), tile.multiply(16)));
        archive.forEach((pos, state) -> assertEquals(state, tiles.getOrDefault(pos, "minecraft:air[]"), pos.toString()));
        for (var cache : SkyCastle.CACHES) assertFalse(archive.containsKey(cache.offset()), cache.name());
    }

    @Test void everyLineHasItsWords() throws Exception {
        try (var in = new java.io.InputStreamReader(SkyArchiveTest.class.getResourceAsStream("/assets/agartha/lang/en_us.json"), java.nio.charset.StandardCharsets.UTF_8)) {
            var lang = com.google.gson.JsonParser.parseReader(in).getAsJsonObject();
            for (int i = 0; i < 5; i++) assertTrue(lang.has("message.agartha.sky_archive.court." + i));
            for (int i = 0; i < 3; i++) assertTrue(lang.has("message.agartha.sky_archive.song." + i));
            for (int i = 0; i < 2; i++) assertTrue(lang.has("message.agartha.seal.sights." + i));
        }
    }
}

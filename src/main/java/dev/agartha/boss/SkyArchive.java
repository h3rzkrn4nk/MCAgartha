package dev.agartha.boss;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.agartha.Agartha;
import dev.agartha.boss.SkyCastle.Castle;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.vril.Spells;
import dev.agartha.world.puzzle.PuzzleDoors;
import dev.agartha.world.puzzle.SealBlock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;

/**
 * The Sky Archive under the terrace of the Castle in the Sky, and the court on the lone pillar that opens it. Three
 * {@link SightingMarkerBlock}s stand there; once each points where the court's tablet says, both of the archive's doors
 * open: the lid in the terrace and the gate in the ring garden's storehouse. Between them the archive is a short way up
 * and down. As with the temples' doors nothing is stored: a door is open exactly when its seals are gone.
 *
 * <p>The stone in the archive's middle carries a fragment of the Sun-Song and teaches each player one relic glyph, once.
 *
 * <p>generate_sky_archive.py builds all of it into the castle's tiles. Castles generated before it get it when someone
 * comes near ({@link #mend}), unless players have built where it goes.
 */
public final class SkyArchive {
    /** One marker, from the castle's corner: where it stands, its answer (eighths clockwise from south) and what lies that way. */
    record Marker(BlockPos offset, int answer, BlockPos landmark) {}

    static final Identifier TEMPLATE = SkyCastle.TILES.withSuffix("/sky_archive"), UNDER = SkyCastle.TILES.withSuffix("/under_sky_archive");
    /** The templates' corner, from the castle's (generate_sky_archive.py CORNER). */
    static final BlockPos CORNER = new BlockPos(112, 209, 286);
    /** Copper to the great tree in the north, amethyst to the cistern's dome in the northeast, quartz to the open sky in the south. */
    static final List<Marker> MARKERS = List.of(
            new Marker(new BlockPos(124, 242, 348), 4, new BlockPos(122, 240, 240)),
            new Marker(new BlockPos(130, 242, 348), 5, new BlockPos(158, 240, 309)),
            new Marker(new BlockPos(127, 242, 350), 0, new BlockPos(127, 242, 500)));
    static final BlockPos COURT_TABLET = new BlockPos(127, 241, 347), SONG_TABLET = new BlockPos(125, 211, 299);
    /** Seal hints: which door it is. */
    static final int GATE = 0, LID = 1;
    /** The hall's floor, for finding who is near. */
    static final BlockPos HALL = new BlockPos(125, 210, 299);
    static final int MEND_RANGE = 96;
    /** Set (through death too) on a player whom the Sun-Song stone has taught. */
    static final String TAUGHT_TAG = "agartha_sky_archive_lesson";
    private static final int COURT_LINES = 5, SONG_LINES = 3, SIGHT_STEPS = 14;
    /** Castles looked at since the server started: whole, mended, or built over by players. */
    private static final Set<Castle> SEEN = new HashSet<>();

    private SkyArchive() {}

    // ---- The markers ----

    /** Turns a marker an eighth, shows where it now looks, and opens the archive once all three are right. */
    static void turn(ServerPlayer player, BlockPos pos, BlockState state) {
        ServerLevel level = player.level();
        int heading = Math.floorMod(state.getValue(SightingMarkerBlock.HEADING) + (player.isShiftKeyDown() ? -1 : 1), 8);
        level.setBlock(pos, state.setValue(SightingMarkerBlock.HEADING, heading), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.COPPER_TRAPDOOR_OPEN, SoundSource.BLOCKS, .7F, 1.3F);
        double[] way = MirrorHeadings.headingVector(heading);
        for (int i = 1; i <= SIGHT_STEPS; i++)
            level.sendParticles(ParticleTypes.WAX_ON, pos.getX() + .5 + way[0] * i * .75, pos.getY() + .6,
                    pos.getZ() + .5 + way[1] * i * .75, 1, 0, 0, 0, 0);
        SkyCastle.castleAt(level, pos).filter(castle -> marker(castle, pos).isPresent() && aligned(castle))
                .ifPresent(castle -> open(castle, pos));
    }

    private static Optional<Marker> marker(Castle castle, BlockPos pos) {
        return MARKERS.stream().filter(m -> castle.origin().offset(m.offset()).equals(pos)).findFirst();
    }

    /** Whether all three markers point where they should. */
    static boolean aligned(Castle castle) {
        return MARKERS.stream().allMatch(m -> {
            BlockState state = castle.level().getBlockState(castle.origin().offset(m.offset()));
            return state.hasProperty(SightingMarkerBlock.HEADING) && state.getValue(SightingMarkerBlock.HEADING) == m.answer();
        });
    }

    /** The seals of both doors that still stand. */
    static List<BlockPos> seals(Castle castle) {
        List<BlockPos> out = new ArrayList<>();
        GaleFight.blocks(castle.level(), TEMPLATE).forEach((offset, state) -> {
            BlockPos pos = castle.origin().offset(CORNER).offset(offset);
            if (state.getBlock() instanceof SealBlock && castle.level().getBlockState(pos).is(state.getBlock())) out.add(pos);
        });
        return out;
    }

    private static void open(Castle castle, BlockPos source) {
        List<BlockPos> seals = seals(castle);
        if (seals.isEmpty()) return;
        PuzzleDoors.open(castle.level(), seals, source);
        castle.level().playSound(null, source, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 1F, .8F);
        for (ServerPlayer near : castle.level().players())
            if (near.blockPosition().closerThan(source, 24)) near.sendSystemMessage(Component.translatable("message.agartha.sky_archive.opened"));
    }

    // ---- The tablets ----

    static void read(ServerPlayer player, int page) {
        String key = page == SurveyTabletBlock.SONG ? "song" : "court";
        for (int line = 0; line < (page == SurveyTabletBlock.SONG ? SONG_LINES : COURT_LINES); line++)
            player.sendSystemMessage(Component.translatable("message.agartha.sky_archive." + key + "." + line).withStyle(ChatFormatting.ITALIC));
        if (page == SurveyTabletBlock.SONG) learn(player);
    }

    /** The stone's lesson, once for each player. Someone it can't teach yet may come back. */
    private static void learn(ServerPlayer player) {
        CompoundTag kept = player.getPersistentData().getCompoundOrEmpty(Player.PERSISTED_NBT_TAG);
        if (kept.getBooleanOr(TAUGHT_TAG, false)) {
            player.sendOverlayMessage(Component.translatable("message.agartha.sky_archive.known"));
            return;
        }
        if (Spells.learnRelic(player) == null) return;
        kept.putBoolean(TAUGHT_TAG, true);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
    }

    // ---- Castles from before the archive ----

    /** What stands in one chunk of the archive's place. */
    enum Found { ARCHIVE, BEFORE, BUILT_OVER }

    static void forget() { SEEN.clear(); }

    /** Builds the archive in a castle generated without it (or half without it), once, when a player comes near.
     *  If anything in its place is no longer as the castle made it, all of it is left alone. */
    static void mend(Castle castle, BlockPos near) {
        BlockPos hall = castle.origin().offset(HALL);
        if (!hall.closerThan(near, MEND_RANGE) || SEEN.contains(castle)) return;
        ServerLevel level = castle.level();
        var archive = columns(castle, TEMPLATE);
        if (archive.keySet().stream().anyMatch(chunk -> !level.isLoaded(new BlockPos(chunk.getX() * 16, hall.getY(), chunk.getZ() * 16)))) return;
        SEEN.add(castle);
        List<BlockPos> before = new ArrayList<>();
        for (var entry : survey(castle).entrySet()) {
            if (entry.getValue() == Found.BUILT_OVER) {
                Agartha.LOGGER.info("The castle at {} gets no Sky Archive: something was built in its place", castle.origin().toShortString());
                return;
            }
            if (entry.getValue() == Found.BEFORE) before.add(entry.getKey());
        }
        if (!before.isEmpty()) build(castle, before);
    }

    /** A template's cells in the world, by chunk (x and z of the key). */
    private static Map<BlockPos, Map<BlockPos, BlockState>> columns(Castle castle, Identifier template) {
        BlockPos corner = castle.origin().offset(CORNER);
        Map<BlockPos, Map<BlockPos, BlockState>> out = new LinkedHashMap<>();
        GaleFight.blocks(castle.level(), template).forEach((offset, state) -> {
            BlockPos pos = corner.offset(offset);
            out.computeIfAbsent(new BlockPos(pos.getX() >> 4, 0, pos.getZ() >> 4), c -> new HashMap<>()).put(pos, state);
        });
        return out;
    }

    static Map<BlockPos, Found> survey(Castle castle) {
        var archive = columns(castle, TEMPLATE);
        var under = columns(castle, UNDER);
        Map<BlockPos, Found> out = new LinkedHashMap<>();
        archive.forEach((chunk, cells) -> {
            int there = 0, before = 0;
            for (var cell : cells.entrySet()) {
                BlockState now = castle.level().getBlockState(cell.getKey());
                if (now.is(cell.getValue().getBlock())) there++;
                if (untouched(under.get(chunk).get(cell.getKey()), now)) before++;
            }
            out.put(chunk, before == cells.size() ? Found.BEFORE : there * 2 > cells.size() ? Found.ARCHIVE : Found.BUILT_OVER);
        });
        return out;
    }

    /** Whether a cell is still as the castle made it: the same block, or turf and plants that grew or withered. */
    static boolean untouched(BlockState was, BlockState now) {
        return now.is(was.getBlock()) || natural(was) && natural(now);
    }

    private static boolean natural(BlockState state) {
        return state.isAir() || state.is(BlockTags.DIRT) || state.is(BlockTags.LEAVES) || state.is(BlockTags.FLOWERS)
                || state.is(BlockTags.REPLACEABLE);
    }

    static void build(Castle castle, List<BlockPos> chunks) {
        ServerLevel level = castle.level();
        BlockPos at = castle.origin().offset(CORNER);
        level.getServer().getStructureManager().get(TEMPLATE).ifPresent(template -> {
            for (BlockPos chunk : chunks) {
                // Known shape: fences and walls are already joined in the template, and the lawn around must not react.
                var settings = new StructurePlaceSettings().setKnownShape(true).setBoundingBox(new BoundingBox(chunk.getX() * 16, level.getMinY(),
                        chunk.getZ() * 16, chunk.getX() * 16 + 15, level.getMaxY(), chunk.getZ() * 16 + 15));
                template.placeInWorld(level, at, at, settings, level.getRandom(),
                        Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
            }
        });
    }

    static boolean standing(Castle castle) {
        return castle.level().getBlockState(castle.origin().offset(SONG_TABLET)).is(AgarthaBlocks.SURVEY_TABLET.get());
    }

    // ---- Validation ----

    /** Places in the castle, from its corner: the court's middle, the storehouse, the path outside it, the lawn by the lid. */
    private static final BlockPos COURT = new BlockPos(127, 241, 346), STORE = new BlockPos(125, 211, 319),
            GARDEN = new BlockPos(130, 210, 320), LAWN = new BlockPos(120, 239, 307);

    /** Checks a generated castle's archive: whole, stocked, lit and shut; the markers open both doors and nothing less
     *  than all three does; the way through it; the lesson; and that a castle without it gets it unless built over. */
    public static JsonObject validate(Castle castle, JsonArray problems) {
        JsonObject out = new JsonObject();
        ServerLevel level = castle.level();
        BlockPos origin = castle.origin();
        for (int x = 96; x <= 175; x += 16) for (int z = 224; z <= 375; z += 16) level.getChunk(origin.offset(x, 0, z));
        out.addProperty("cells", GaleFight.blocks(level, TEMPLATE).size());
        out.addProperty("found", survey(castle).values().toString());
        int wrong = wrong(castle);
        out.addProperty("cells_wrong", wrong);
        if (wrong > 0) problems.add("sky archive: " + wrong + " cells are not as built");
        stock(castle, out, problems);

        // Shut: nobody gets from the hall to the lawn or the garden.
        Set<BlockPos> hall = walk(castle, HALL.offset(2, 0, 3));
        out.addProperty("hall_places", hall.size());
        if (hall.size() < 300) problems.add("sky archive: only " + hall.size() + " places to stand in the hall");
        if (hall.contains(origin.offset(STORE)) || hall.contains(origin.offset(LAWN))) problems.add("sky archive: open before its puzzle is solved");
        int dark = 0, minLight = 15;
        var darkAt = new StringBuilder();
        for (BlockPos pos : hall) {
            int light = level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, pos);
            minLight = Math.min(minLight, light);
            if (light == 0 && dark++ < 30) darkAt.append(pos.subtract(origin).toShortString()).append(' ').append(level.getBlockState(pos).getBlock().getDescriptionId()).append("; ");
        }
        out.addProperty("min_block_light", minLight);
        if (dark > 0) problems.add("sky archive: monsters can spawn at " + dark + " places in the hall: " + darkAt);
        Set<BlockPos> court = walk(castle, COURT);
        if (!court.contains(origin.offset(LAWN))) problems.add("sky archive: the court can't be reached from the terrace's lawn on foot");

        // The markers, by hand, one after the other.
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
        int all = seals(castle).size();
        out.addProperty("seals", all);
        if (all == 0) problems.add("sky archive: no seals");
        int turns = 0;
        for (Marker marker : MARKERS) {
            BlockPos pos = origin.offset(marker.offset());
            if (seals(castle).size() != all) problems.add("sky archive: opened before all three markers were right");
            BlockState state = level.getBlockState(pos);
            if (!state.hasProperty(SightingMarkerBlock.HEADING)) { problems.add("sky archive: no marker at " + pos.toShortString()); return out; }
            if (state.getValue(SightingMarkerBlock.HEADING) == marker.answer()) problems.add("sky archive: the marker at " + pos.toShortString() + " starts out right");
            for (int i = 0; i < 8 && level.getBlockState(pos).getValue(SightingMarkerBlock.HEADING) != marker.answer(); i++, turns++)
                level.getBlockState(pos).useWithoutItem(level, player, new net.minecraft.world.phys.BlockHitResult(pos.getCenter(), net.minecraft.core.Direction.UP, pos, false));
        }
        out.addProperty("turns", turns);
        int left = seals(castle).size();
        if (left > 0) problems.add("sky archive: " + left + " seals still stand with all markers right");

        // Open: up from the storehouse to the lawn and back down, and out of the storehouse.
        Set<BlockPos> up = walk(castle, STORE);
        out.addProperty("walked_from_storehouse", up.size());
        if (!up.contains(origin.offset(HALL.offset(2, 0, 3)))) problems.add("sky archive: the gate does not lead into the hall");
        if (!up.contains(origin.offset(LAWN))) problems.add("sky archive: the ramp does not lead up to the terrace");
        if (!up.contains(origin.offset(GARDEN))) problems.add("sky archive: the storehouse does not lead out into the ring garden");
        if (!up.contains(origin.offset(COURT))) problems.add("sky archive: no way from the storehouse to the court");
        if (!walk(castle, LAWN).contains(origin.offset(STORE))) problems.add("sky archive: the ramp does not lead down to the storehouse");

        lesson(player, out, problems);
        retrofit(castle, out, problems);
        return out;
    }

    /** Cells whose block is not the template's (turf and plants may have changed). */
    private static int wrong(Castle castle) {
        BlockPos corner = castle.origin().offset(CORNER);
        int[] wrong = {0};
        GaleFight.blocks(castle.level(), TEMPLATE).forEach((offset, state) -> {
            if (!untouched(state, castle.level().getBlockState(corner.offset(offset)))) wrong[0]++;
        });
        return wrong[0];
    }

    private static void stock(Castle castle, JsonObject out, JsonArray problems) {
        ServerLevel level = castle.level();
        BlockPos corner = castle.origin().offset(CORNER);
        Map<String, Integer> tables = new java.util.TreeMap<>();
        for (BlockPos offset : GaleFight.blocks(level, TEMPLATE).keySet()) {
            BlockPos pos = corner.offset(offset);
            if (!(level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity chest)
                    || chest.getLootTable() == null) continue;
            String name = chest.getLootTable().identifier().getPath().replace("chests/castle_in_the_sky/", "");
            if (tables.merge(name, 1, Integer::sum) > 1) continue;
            var items = level.getServer().reloadableRegistries().getLootTable(chest.getLootTable())
                    .getRandomItems(new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                            .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, pos.getCenter())
                            .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST));
            out.addProperty("loot_" + name, items.stream().map(i -> i.getCount() + " " + i.getHoverName().getString()).toList().toString());
            if (items.isEmpty()) problems.add("sky archive: the loot table " + name + " gives nothing");
            if (name.equals("archive_chart") && items.stream().noneMatch(i -> i.is(net.minecraft.world.item.Items.FILLED_MAP)
                    && i.has(net.minecraft.core.component.DataComponents.MAP_ID))) problems.add("sky archive: no leyline chart in its chest");
        }
        out.addProperty("containers", tables.toString());
        if (!tables.keySet().equals(Set.of("archive_chart", "archive", "storehouse"))) problems.add("sky archive: containers " + tables);
        BlockPos desk = castle.origin().offset(125, 210, 289);
        if (!(level.getBlockEntity(desk) instanceof net.minecraft.world.level.block.entity.LecternBlockEntity lectern) || !lectern.hasBook())
            problems.add("sky archive: no survey on the desk");
    }

    /** Everywhere a body gets to on foot, one block up at a time and three down, within the south half of the castle. */
    private static Set<BlockPos> walk(Castle castle, BlockPos from) {
        ServerLevel level = castle.level();
        BlockPos origin = castle.origin();
        var bounds = new BoundingBox(origin.getX() + 96, origin.getY() + 205, origin.getZ() + 240, origin.getX() + 175, origin.getY() + 255, origin.getZ() + 375);
        var queue = new java.util.ArrayDeque<BlockPos>();
        Set<BlockPos> seen = new HashSet<>();
        BlockPos start = origin.offset(from);
        queue.add(start);
        seen.add(start);
        while (!queue.isEmpty()) {
            BlockPos at = queue.poll();
            for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                for (int dy : new int[]{0, 1, -1, -2, -3}) {
                    BlockPos next = at.relative(dir).above(dy);
                    if (!bounds.isInside(next) || !foothold(level, next)) continue;
                    if (dy == 1 && !clear(level, at.above(2))) continue;
                    if (seen.add(next)) queue.add(next);
                    break;
                }
            }
        }
        return seen;
    }

    /** As SkyCastle.standable, but also in a cell half filled by a slab, where people stand on the ramp. */
    private static boolean foothold(ServerLevel level, BlockPos feet) {
        if (SkyCastle.standable(level, feet)) return true;
        var shape = level.getBlockState(feet).getCollisionShape(level, feet);
        return !shape.isEmpty() && shape.max(net.minecraft.core.Direction.Axis.Y) <= .5 && clear(level, feet.above()) && clear(level, feet.above(2));
    }

    private static boolean clear(ServerLevel level, BlockPos pos) { return SkyCastle.passable(level, pos); }

    /** The Sun-Song stone teaches one relic glyph, once, and nothing before a Path is awake. */
    private static void lesson(ServerPlayer player, JsonObject out, JsonArray problems) {
        CompoundTag kept = player.getPersistentData().getCompoundOrEmpty(Player.PERSISTED_NBT_TAG);
        kept.remove(TAUGHT_TAG);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
        var data = Spells.data(player);
        int before = data.glyphs().size();
        if (!data.awakened(dev.agartha.vril.VrilPath.NONE)) {
            read(player, SurveyTabletBlock.SONG);
            if (Spells.data(player).glyphs().size() != before || kept.getBooleanOr(TAUGHT_TAG, false)) problems.add("sky archive: the stone teaches someone without a Path");
            Spells.awaken(player, dev.agartha.vril.VrilPath.SEEKER);
        }
        before = Spells.data(player).glyphs().size();
        read(player, SurveyTabletBlock.SONG);
        int once = Spells.data(player).glyphs().size() - before;
        read(player, SurveyTabletBlock.SONG);
        int twice = Spells.data(player).glyphs().size() - before;
        out.addProperty("glyphs_first_reading", once);
        out.addProperty("glyphs_after_second", twice);
        if (once != 1 || twice != 1) problems.add("sky archive: the stone taught " + once + " glyphs, then " + (twice - once) + " more");
    }

    /** Puts back what the castle had before the archive, and checks that the archive comes back, but not over what players built. */
    private static void retrofit(Castle castle, JsonObject out, JsonArray problems) {
        ServerLevel level = castle.level();
        BlockPos corner = castle.origin().offset(CORNER), hall = castle.origin().offset(HALL), mine = castle.origin().offset(120, 209, 300);
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;
        GaleFight.blocks(level, UNDER).forEach((offset, state) -> level.setBlock(corner.offset(offset), state, flags));
        out.addProperty("found_without_it", survey(castle).values().toString());
        BlockState grass = level.getBlockState(mine);
        level.setBlock(mine, net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState(), flags);
        forget();
        mend(castle, hall);
        if (standing(castle) || !level.getBlockState(mine).is(net.minecraft.world.level.block.Blocks.OAK_PLANKS)) problems.add("sky archive: it was built over a player's blocks");
        level.setBlock(mine, grass, flags);
        forget();
        long start = System.nanoTime();
        mend(castle, hall);
        out.addProperty("mend_ms", (System.nanoTime() - start) / 1_000_000);
        int wrong = wrong(castle);
        out.addProperty("cells_wrong_after_mending", wrong);
        if (wrong > 0) problems.add("sky archive: a castle without it gets it with " + wrong + " cells wrong");
        if (aligned(castle)) problems.add("sky archive: it comes back already solved");
        JsonObject again = new JsonObject();
        stock(castle, again, problems);
        out.addProperty("containers_after_mending", again.get("containers").getAsString());
        forget();
    }
}

package dev.agartha.boss;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import dev.agartha.Agartha;
import dev.agartha.boss.SkyCastle.Castle;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.Container;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CommandBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.jetbrains.annotations.Nullable;

/**
 * The opened interior of the Castle in the Sky: the doors, stairs, bridges, furniture, lamps and loot that
 * generate_sky_interior.py adds to the halls the castle was built with. New castles have it in their tiles. This class
 * brings it to castles generated before it, chunk by chunk as players come near ({@link #mend}).
 *
 * <p>The changes are thousands of small ones all over the castle, so each cell is judged alone: one that is still as the
 * castle made it gets what belongs there, and anything players changed stays theirs. A chest gets its loot only while it is
 * empty. Each chunk is looked at once and then remembered, so nothing taken or torn down comes back.
 */
public final class SkyInterior {
    static final ResourceLocation TEMPLATE = SkyCastle.TILES.withSuffix("/interior"), UNDER = SkyCastle.TILES.withSuffix("/under_interior");
    /** How many chunks round a player are looked at. */
    static final int REACH = 5;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    /** One changed place, from the castle's corner: what the castle had there before, what it has now, and its loot. */
    record Cell(BlockPos offset, BlockState was, BlockState now, @Nullable ResourceKey<LootTable> loot) {}

    /** The cells by chunk of the castle. Read when first needed, dropped when the server stops. */
    private static @Nullable Map<ChunkPos, List<Cell>> cells;

    private SkyInterior() {}

    static void forget() { cells = null; }

    private static Map<ChunkPos, List<Cell>> cells(ServerLevel level) {
        if (cells != null) return cells;
        Map<BlockPos, BlockState> before = GaleFight.blocks(level, UNDER);
        Map<BlockPos, ResourceKey<LootTable>> loot = loot(level);
        Map<ChunkPos, List<Cell>> out = new HashMap<>();
        GaleFight.blocks(level, TEMPLATE).forEach((offset, now) -> {
            BlockState was = before.get(offset);
            if (was != null) out.computeIfAbsent(new ChunkPos(offset), c -> new ArrayList<>()).add(new Cell(offset, was, now, loot.get(offset)));
        });
        return cells = out;
    }

    /** The loot tables of the template's chests and barrels, by their place. */
    private static Map<BlockPos, ResourceKey<LootTable>> loot(ServerLevel level) {
        var file = level.getServer().getResourceManager().getResource(TEMPLATE.withPath(path -> "structure/" + path + ".nbt"));
        Map<BlockPos, ResourceKey<LootTable>> out = new HashMap<>();
        if (file.isEmpty()) return out;
        try (var input = file.get().open()) {
            for (var entry : NbtIo.readCompressed(input, NbtAccounter.unlimitedHeap()).getList("blocks", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
                var block = (CompoundTag) entry;
                String table = block.getCompound("nbt").getString("LootTable");
                if (table.isEmpty()) continue;
                var pos = block.getList("pos", net.minecraft.nbt.Tag.TAG_INT);
                out.put(new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2)),
                        ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.parse(table)));
            }
        } catch (java.io.IOException e) {
            Agartha.LOGGER.error("The castle's interior can't be read", e);
        }
        return out;
    }

    // ---- Castles from before it ----

    /** Which chunks have been looked at, saved with the dimension. */
    static final class Looked extends SavedData {
        private static final Codec<Looked> CODEC = Codec.LONG.listOf().fieldOf("chunks")
                .xmap(Looked::new, looked -> List.copyOf(looked.chunks)).codec();
        private static final SavedData.Factory<Looked> FACTORY = new SavedData.Factory<>(Looked::new,
                (tag, registries) -> CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag).result().orElseGet(Looked::new), null);
        private final Set<Long> chunks = new HashSet<>();

        private Looked() {}

        private Looked(List<Long> chunks) { this.chunks.addAll(chunks); }

        static Looked of(ServerLevel level) { return level.getDataStorage().computeIfAbsent(FACTORY, "agartha_sky_interiors"); }

        boolean at(ChunkPos chunk) { return chunks.contains(chunk.toLong()); }

        @Override
        public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
            CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, this).result().ifPresent(saved -> tag.merge((CompoundTag) saved));
            return tag;
        }

        void add(ChunkPos chunk) { if (chunks.add(chunk.toLong())) setDirty(); }
    }

    /** Opens the castle's rooms in the chunks round a place that are loaded and have not been looked at yet. */
    static void mend(Castle castle, BlockPos near) {
        ServerLevel level = castle.level();
        Looked looked = Looked.of(level);
        ChunkPos corner = new ChunkPos(castle.origin()), here = new ChunkPos(near);
        for (int x = here.x - REACH; x <= here.x + REACH; x++) {
            for (int z = here.z - REACH; z <= here.z + REACH; z++) {
                ChunkPos chunk = new ChunkPos(x, z);
                List<Cell> inside = cells(level).get(new ChunkPos(x - corner.x, z - corner.z));
                if (inside == null || looked.at(chunk) || !level.hasChunk(x, z)) continue;
                looked.add(chunk);
                if (!built(castle, inside)) inside.forEach(cell -> open(castle, cell));
            }
        }
    }

    /** Whether a chunk was generated with the interior: more of its cells hold what is new than what was there before. */
    private static boolean built(Castle castle, Collection<Cell> chunk) {
        int now = 0, before = 0;
        for (Cell cell : chunk) {
            if (cell.now().is(cell.was().getBlock())) continue;
            BlockState there = castle.level().getBlockState(castle.origin().offset(cell.offset()));
            if (there.is(cell.now().getBlock())) now++;
            else if (there.is(cell.was().getBlock())) before++;
        }
        return now > before;
    }

    private static void open(Castle castle, Cell cell) {
        ServerLevel level = castle.level();
        BlockPos pos = castle.origin().offset(cell.offset());
        if (!SkyArchive.untouched(cell.was(), level.getBlockState(pos))) return;
        if (level.getBlockEntity(pos) instanceof Container box
                && (box instanceof RandomizableContainer random && random.getLootTable() != null || !box.isEmpty())) return;
        level.setBlock(pos, cell.now(), FLAGS);
        if (cell.loot() != null && level.getBlockEntity(pos) instanceof RandomizableContainer box) box.setLootTable(cell.loot(), level.getRandom().nextLong());
    }

    // ---- Validation ----

    /** A place in the castle that has to be walked to, from its corner, and whether its lamps have to reach the floor round it. */
    private record Room(String name, int x, int y, int z, boolean lit) {
        /** How far round the middle is looked at: no further than the walls of the small rooms. */
        int reach() { return name.endsWith("anchor house") || name.endsWith("north room") || name.endsWith("gatehouse") ? 3 : 6; }
    }

    private static final BlockPos NAVE = new BlockPos(147, 158, 200);
    private static final List<Room> ROOMS = List.of(
            new Room("nave", 147, 158, 200, true), new Room("west gallery", 131, 169, 225, true), new Room("east gallery", 163, 169, 225, true),
            new Room("crypt", 147, 159, 308, true), new Room("bowl", 147, 144, 245, true), new Room("lounge", 147, 143, 190, true),
            new Room("lounge loft", 147, 152, 190, true), new Room("north room", 147, 143, 150, true),
            new Room("lower maze", 101, 143, 285, false), new Room("west maze", 101, 158, 285, false), new Room("east maze", 201, 158, 252, false),
            new Room("upper west maze", 113, 167, 276, false), new Room("upper east maze", 175, 167, 217, false),
            new Room("west loft", 106, 176, 254, false), new Room("east loft", 183, 176, 232, false),
            new Room("west gatehouse", 54, 167, 245, true), new Room("east gatehouse", 241, 167, 245, true), new Room("south gatehouse", 147, 167, 339, true),
            new Room("grass hall", 147, 117, 200, true), new Room("dome", 199, 105, 262, true), new Room("undercroft", 147, 111, 160, true),
            new Room("light well", 147, 48, 235, true), new Room("great tree's hall", 147, 85, 300, true), new Room("long corridors", 187, 90, 270, true),
            new Room("vaults", 54, 203, 225, false), new Room("great hall", 150, 210, 195, true), new Room("byre", 78, 210, 270, true),
            new Room("workshop", 164, 210, 287, true), new Room("granary", 123, 210, 202, true), new Room("kitchen", 90, 210, 225, true),
            new Room("herb loft", 150, 233, 199, true), new Room("watch loft", 180, 230, 253, true), new Room("reading loft", 174, 236, 268, true),
            new Room("under the hill", 109, 210, 308, true), new Room("greenhouse", 141, 242, 204, true), new Room("rotunda", 143, 242, 290, true),
            new Room("west anchor house", 8, 117, 245, true), new Room("north anchor house", 145, 117, 106, true));
    /** Chests that lie this far east are on the airship, which only flyers reach. */
    private static final int AIRSHIP = 293;

    /** Checks a generated castle: every cell as built, no command block left, every room and chest reached on foot from the
     *  nave and back, lamps where they belong, loot in every table; and that a castle without all this gets it, but for
     *  what players have changed. */
    public static JsonObject validate(Castle castle, JsonArray problems) {
        JsonObject out = new JsonObject();
        ServerLevel level = castle.level();
        ChunkPos corner = new ChunkPos(castle.origin());
        for (int x = 0; x < SkyCastle.SIZE_X; x += 16) for (int z = 0; z < SkyCastle.SIZE_Z; z += 16) level.getChunk(corner.x + x / 16, corner.z + z / 16);
        List<Cell> all = cells(level).values().stream().flatMap(List::stream).toList();
        out.addProperty("cells", all.size());
        if (all.isEmpty()) { problems.add("sky interior: no cells"); return out; }
        int wrong = wrong(castle, all);
        out.addProperty("cells_wrong", wrong);
        if (wrong > 0) problems.add("sky interior: " + wrong + " cells are not as built");
        stock(castle, all, out, problems);
        ways(castle, all, out, problems);
        retrofit(castle, all, out, problems);
        return out;
    }

    private static int wrong(Castle castle, Collection<Cell> all) {
        int wrong = 0;
        for (Cell cell : all) if (!SkyArchive.untouched(cell.now(), castle.level().getBlockState(castle.origin().offset(cell.offset())))) wrong++;
        return wrong;
    }

    private static @Nullable ResourceKey<LootTable> table(Castle castle, Cell cell) {
        return castle.level().getBlockEntity(castle.origin().offset(cell.offset())) instanceof RandomizableContainer box ? box.getLootTable() : null;
    }

    private static void stock(Castle castle, Collection<Cell> all, JsonObject out, JsonArray problems) {
        ServerLevel level = castle.level();
        Map<String, Integer> tables = new TreeMap<>();
        int bare = 0;
        for (Cell cell : all) {
            if (cell.loot() == null) continue;
            if (!cell.loot().equals(table(castle, cell))) bare++;
            tables.merge(cell.loot().location().getPath().replace("chests/castle_in_the_sky/", ""), 1, Integer::sum);
        }
        out.addProperty("containers", tables.values().stream().mapToInt(i -> i).sum());
        out.addProperty("containers_without_loot", bare);
        if (bare > 0) problems.add("sky interior: " + bare + " chests and barrels have no loot table");
        JsonObject loot = new JsonObject();
        tables.forEach((name, count) -> {
            var found = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE,
                    ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "chests/castle_in_the_sky/" + name)));
            var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, castle.origin().getCenter()).create(LootContextParamSets.CHEST);
            int empty = 0;
            Map<String, Integer> items = new TreeMap<>();
            for (int i = 0; i < 100; i++) {
                var rolled = found.getRandomItems(params);
                if (rolled.isEmpty()) empty++;
                rolled.forEach(stack -> items.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath(), stack.getCount(), Integer::sum));
            }
            loot.addProperty(name, count + " here; 100 of them: " + empty + " empty, " + items);
            if (items.isEmpty()) problems.add("sky interior: the loot table " + name + " gives nothing");
        });
        out.add("loot_tables", loot);
    }

    private static void ways(Castle castle, Collection<Cell> all, JsonObject out, JsonArray problems) {
        ServerLevel level = castle.level();
        BlockPos origin = castle.origin();
        Set<BlockPos> walked = walk(castle, origin.offset(NAVE));
        out.addProperty("places_walked", walked.size());
        JsonObject rooms = new JsonObject();
        for (Room room : ROOMS) {
            BlockPos middle = origin.offset(room.x(), room.y(), room.z());
            int places = 0, dark = 0;
            for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-room.reach(), -1, -room.reach()), middle.offset(room.reach(), 1, room.reach()))) {
                if (!walked.contains(pos) || room.lit() && level.canSeeSky(pos)) continue;
                places++;
                if (level.getBrightness(LightLayer.BLOCK, pos) == 0) dark++;
            }
            rooms.addProperty(room.name(), places + " places, " + dark + " dark");
            if (places < 8) problems.add("sky interior: no way from the nave to the " + room.name());
            if (room.lit() && dark * 10 > places) problems.add("sky interior: the " + room.name() + " is dark at " + dark + " of " + places + " places");
        }
        out.add("rooms", rooms);
        List<String> lost = new ArrayList<>();
        int flown = 0;
        for (Cell cell : all) {
            if (cell.loot() == null) continue;
            BlockPos box = origin.offset(cell.offset());
            boolean near = false;
            for (BlockPos pos : BlockPos.betweenClosed(box.offset(-2, -2, -2), box.offset(2, 1, 2))) near |= walked.contains(pos);
            if (near) continue;
            if (cell.offset().getX() >= AIRSHIP) flown++;
            else lost.add(cell.offset().toShortString());
        }
        out.addProperty("chests_on_the_airship", flown);
        out.addProperty("chests_out_of_reach", lost.size());
        if (!lost.isEmpty()) problems.add("sky interior: " + lost.size() + " chests can't be walked to: " + lost.subList(0, Math.min(12, lost.size())));
        int commands = 0;
        for (BlockPos pos : BlockPos.betweenClosed(origin, origin.offset(AIRSHIP, SkyCastle.SIZE_Y - 1, SkyCastle.SIZE_Z - 1)))
            if (level.getBlockState(pos).getBlock() instanceof CommandBlock) commands++;
        out.addProperty("command_blocks", commands);
        if (commands > 0) problems.add("sky interior: " + commands + " command blocks are left");
    }

    /** Everywhere a body gets to and back from without breaking or placing anything: steps of one block, ladders, vines and water. */
    private static Set<BlockPos> walk(Castle castle, BlockPos start) {
        ServerLevel level = castle.level();
        var box = castle.box();
        Set<BlockPos> seen = new HashSet<>();
        var queue = new ArrayDeque<BlockPos>();
        seen.add(start);
        queue.add(start);
        while (!queue.isEmpty()) {
            BlockPos at = queue.poll();
            for (Direction way : Direction.values()) {
                BlockPos next = at.relative(way);
                if (way.getAxis().isVertical()) {
                    if ((climbs(level, at) || climbs(level, next)) && box.isInside(next) && fits(level, next) && seen.add(next)) queue.add(next);
                    continue;
                }
                for (int up = 1; up >= -1; up--) {
                    BlockPos to = next.above(up);
                    if (seen.contains(to) || !box.isInside(to) || !fits(level, to)) continue;
                    if (up != 0 && !free(level, up > 0 ? at.above(2) : to.above(2))) continue;
                    if (!stands(level, to)) continue;
                    seen.add(to);
                    queue.add(to);
                }
            }
        }
        return seen;
    }

    private static boolean stands(ServerLevel level, BlockPos feet) {
        return climbs(level, feet) || climbs(level, feet.below()) || low(level, feet)
                || !level.getBlockState(feet.below()).getCollisionShape(level, feet.below()).isEmpty();
    }

    /** Room for a body, standing in a cell that may be half filled by a slab, a carpet or a step. */
    private static boolean fits(ServerLevel level, BlockPos feet) {
        return (free(level, feet) || low(level, feet)) && free(level, feet.above());
    }

    private static boolean low(ServerLevel level, BlockPos pos) {
        var shape = level.getBlockState(pos).getCollisionShape(level, pos);
        return !shape.isEmpty() && shape.max(Direction.Axis.Y) <= .5;
    }

    private static boolean free(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return SkyCastle.passable(level, pos) || state.is(BlockTags.CLIMBABLE) || state.getBlock() instanceof TrapDoorBlock && !state.is(Blocks.IRON_TRAPDOOR);
    }

    private static boolean climbs(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.is(BlockTags.CLIMBABLE) || state.is(Blocks.WATER)
                || state.getBlock() instanceof TrapDoorBlock && level.getBlockState(pos.below()).is(BlockTags.CLIMBABLE);   // an open hatch over its ladder
    }

    /** Puts back what the castle had before, changes a few things as players would, and checks that the rest is opened, once. */
    private static void retrofit(Castle castle, List<Cell> all, JsonObject out, JsonArray problems) {
        ServerLevel level = castle.level();
        BlockPos origin = castle.origin();
        for (Cell cell : all) {
            BlockPos pos = origin.offset(cell.offset());
            if (level.getBlockEntity(pos) instanceof RandomizableContainer box) box.setLootTable(null);
            level.setBlock(pos, cell.was(), FLAGS);
        }
        // Players' own: a plank wall where a door will be, and a chest of theirs with something in it.
        BlockPos wall = all.stream().filter(c -> c.now().isAir() && !c.was().isAir() && c.was().getFluidState().isEmpty()).findFirst().map(c -> origin.offset(c.offset())).orElseThrow();
        level.setBlock(wall, Blocks.OAK_PLANKS.defaultBlockState(), FLAGS);
        Cell store = all.stream().filter(c -> c.loot() != null && c.was().is(Blocks.CHEST)).findFirst().orElseThrow();
        if (level.getBlockEntity(origin.offset(store.offset())) instanceof Container box) box.setItem(0, new ItemStack(Items.DIAMOND, 3));
        Looked looked = Looked.of(level);
        Set<Long> before = Set.copyOf(looked.chunks);
        looked.chunks.clear();
        long start = System.nanoTime(), longest = 0;
        for (int x = 0; x < SkyCastle.SIZE_X; x += 64) for (int z = 0; z < SkyCastle.SIZE_Z; z += 64) {
            long one = System.nanoTime();
            mend(castle, origin.offset(x + 32, 150, z + 32));
            longest = Math.max(longest, System.nanoTime() - one);
        }
        out.addProperty("mend_ms", (System.nanoTime() - start) / 1_000_000);
        out.addProperty("mend_longest_ms", longest / 1_000_000);
        out.addProperty("chunks_mended", looked.chunks.size());
        int wrong = wrong(castle, all);
        out.addProperty("cells_wrong_after_mending", wrong);
        if (wrong != 1 || !level.getBlockState(wall).is(Blocks.OAK_PLANKS)) problems.add("sky interior: after mending " + wrong + " cells differ, not only the players' wall");
        long bare = all.stream().filter(c -> c.loot() != null && !c.loot().equals(table(castle, c))).count();
        if (bare != 1 || !(level.getBlockEntity(origin.offset(store.offset())) instanceof Container box) || box.getItem(0).getCount() != 3)
            problems.add("sky interior: after mending " + bare + " chests have no loot, not only the players' own");
        // What is taken stays taken.
        Cell taken = all.stream().filter(c -> c.loot() != null && c != store).findFirst().orElseThrow();
        if (level.getBlockEntity(origin.offset(taken.offset())) instanceof RandomizableContainer box) box.setLootTable(null);
        mend(castle, origin.offset(taken.offset()));
        if (table(castle, taken) != null) problems.add("sky interior: a looted chest fills again");
        looked.chunks.clear();
        looked.chunks.addAll(before);
    }
}

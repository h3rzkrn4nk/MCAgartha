package dev.agartha.boss;

import dev.agartha.registry.AgarthaSounds;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.agartha.entity.HollowKing;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.registry.AgarthaItems;
import dev.agartha.registry.AgarthaMagic;
import dev.agartha.registry.AgarthaVrilItems;
import dev.agartha.vril.Glyph;
import dev.agartha.vril.RelicTabletItem;
import dev.agartha.vril.Spells;
import dev.agartha.vril.VrilData;
import dev.agartha.vril.VrilPath;
import dev.agartha.vril.VrilRegistries;
import dev.agartha.world.puzzle.PuzzleDoors;
import dev.agartha.world.puzzle.SealBlock;
import dev.agartha.world.structure.AgarthaStructures;
import dev.agartha.world.structure.HollowedWarrenStructure;
import dev.agartha.world.structure.WarrenModulePiece;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The Hollowed Warren's throne hall and its {@link HollowKingFight}. The King sits on his throne until he
 * is beaten. A player who walks into the hall wakes the King and Hollowed seals close its passages. When the King falls, the hall opens, the seals on
 * the return shaft crumble (the doorway in the hall and the cap at the surface) and the King leaves
 * Hollowbone and a relic tablet for each player's Path. An open return shaft records the victory, and
 * lava pours down the hall's pillars. In Peaceful the King does not rise: the way out opens without a fight.
 */
public final class HollowThrone {
    public static final String VICTORY_EVENT = "hollow_king_victory";
    /** How far inside the hall's walls a player must be to wake the King (so no one stands in a doorway). */
    static final int WAKE_DEPTH = 3;
    static final int SHARDS = 4;

    private HollowThrone() {}

    /** One throne hall: the room, and the return shaft that cuts into its corner. */
    public record Throne(ServerLevel level, ChunkPos start, WarrenModulePiece room, HollowedWarrenStructure.@Nullable Shaft shaft) {
        BlockPos at(BlockPos local) { return room.at(local.getX(), local.getY(), local.getZ()); }
        BoundingBox box() { return room.getBoundingBox(); }
        @Nullable BoundingBox shaftBox() { return shaft == null ? null : shaft.getBoundingBox(); }
        BlockPos centre() { return at(new BlockPos(14, 1, 18)); }
    }

    private record Key(ServerLevel level, ChunkPos start) {}

    private static final class Fight {
        final Throne throne;
        final HollowKingFight fight;
        Fight(Throne throne) {
            this.throne = throne;
            this.fight = new HollowKingFight(throne.level(), throne::at, throne.box(), throne.shaftBox(),
                    seatedKings(throne).stream().findFirst().orElse(null));
        }
    }

    private static final Map<Key, Fight> ACTIVE = new LinkedHashMap<>();

    public static void register() {
        NeoForge.EVENT_BUS.addListener(HollowThrone::onPlayerTick);
        // The King is never loaded back: the hall seats him anew whenever someone comes near.
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, event -> {
            if (event.loadedFromDisk() && event.getEntity() instanceof HollowKing) event.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class, event -> {
            if (event.getEntity().getTags().contains(HollowKingFight.SEATED_TAG)) event.setCanceled(true);
        });
        ThroneSeat.register();
        ThroneRegalia.register();
        ThroneCinematic.register();
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> {
            if (ACTIVE.isEmpty()) return;
            for (var entry : List.copyOf(ACTIVE.entrySet())) {
                if (entry.getKey().level().getServer() != event.getServer()) continue;
                Fight f = entry.getValue();
                String result = f.fight.tick();
                if (result.isEmpty()) continue;
                ACTIVE.remove(entry.getKey());
                finish(f, result.equals("success"));
            }
        });
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, event -> {
            for (var entry : List.copyOf(ACTIVE.entrySet())) {
                if (entry.getKey().level().getServer() != event.getServer()) continue;
                ACTIVE.remove(entry.getKey());
                finish(entry.getValue(), false);
            }
        });
    }

    // ---- Finding the hall ----

    /** The throne halls of the Warrens whose starts reach this chunk. */
    public static List<Throne> thronesAt(ServerLevel level, ChunkPos chunk) {
        List<Throne> out = new ArrayList<>();
        for (StructureStart start : level.structureManager().startsForStructure(chunk,
                structure -> structure.type() == AgarthaStructures.HOLLOWED_WARREN.get())) {
            WarrenModulePiece room = null;
            HollowedWarrenStructure.Shaft shaft = null;
            for (var piece : start.getPieces()) {
                if (piece instanceof WarrenModulePiece module && module.module().equals("throne")) room = module;
                if (piece instanceof HollowedWarrenStructure.Shaft s && s.throneReturn()) shaft = s;
            }
            if (room != null) out.add(new Throne(level, start.getChunkPos(), room, shaft));
        }
        return out;
    }

    static Optional<Throne> throneAround(ServerLevel level, BlockPos pos) {
        return thronesAt(level, new ChunkPos(pos)).stream().filter(t -> t.box().isInside(pos)).findFirst();
    }

    /** Whether a position is deep enough in the hall to wake the King. */
    static boolean deepInside(Throne throne, BlockPos pos) {
        BoundingBox box = throne.box();
        if (throne.shaftBox() != null && throne.shaftBox().isInside(pos)) return false;
        return pos.getX() >= box.minX() + WAKE_DEPTH && pos.getX() <= box.maxX() - WAKE_DEPTH
                && pos.getZ() >= box.minZ() + WAKE_DEPTH && pos.getZ() <= box.maxZ() - WAKE_DEPTH
                && pos.getY() >= box.minY() + 1 && pos.getY() <= box.minY() + 12;
    }

    // ---- The hall's doorways ----

    /** Every block of the openings the Warren may cut in the hall's walls (3 wide, 4 high, one per side). */
    static List<BlockPos> doorways(Throne throne) {
        BoundingBox box = throne.box();
        BlockPos centre = new BlockPos(box.getCenter().getX(), box.minY(), box.getCenter().getZ());
        List<BlockPos> out = new ArrayList<>();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos face = centre.relative(side, box.getXSpan() / 2);
            Direction across = side.getClockWise();
            for (int offset = -1; offset <= 1; offset++)
                for (int y = 1; y <= 4; y++) out.add(face.relative(across, offset).above(y));
        }
        return out;
    }

    private static BlockState seal() {
        return AgarthaBlocks.HOLLOWED_SEAL.get().defaultBlockState()
                .setValue(SealBlock.PUZZLE, SealBlock.Puzzle.TRIAL).setValue(SealBlock.HINT, 1);
    }

    /** Seals the hall's open doorways; false (and nothing placed) if someone stands in one. */
    static boolean closeHall(Throne throne) {
        ServerLevel level = throne.level();
        List<BlockPos> open = doorways(throne).stream().filter(p -> level.getBlockState(p).isAir()).toList();
        for (BlockPos pos : open)
            if (!level.getEntitiesOfClass(LivingEntity.class, new AABB(pos)).isEmpty()) return false;
        for (BlockPos pos : open) level.setBlock(pos, seal(), Block.UPDATE_ALL);
        if (!open.isEmpty()) level.playSound(null, open.getFirst(), AgarthaSounds.cue("block.hollow_throne.seal"), SoundSource.HOSTILE, 1.5F, 1F);
        return true;
    }

    /** Takes the fight's seals out of the hall's doorways. The Warren never puts a seal there. */
    static int openHall(Throne throne) {
        int opened = 0;
        for (BlockPos pos : doorways(throne))
            if (throne.level().getBlockState(pos).is(AgarthaBlocks.HOLLOWED_SEAL.get())) {
                throne.level().setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                opened++;
            }
        return opened;
    }

    // ---- The way out (the return shaft) ----

    /** The return shaft's doorway into the hall (3 x 3), as the Warren generates it. */
    static List<BlockPos> shaftDoorway(HollowedWarrenStructure.Shaft shaft) {
        int bottom = shaft.getBoundingBox().minY();
        List<BlockPos> out = new ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) for (int y = bottom; y <= bottom + 2; y++) out.add(shaft.at(dx, y, -3));
        return out;
    }

    /** The cap over the shaft's top (its 3 x 3 opening and the ladder). */
    static List<BlockPos> shaftCap(HollowedWarrenStructure.Shaft shaft) {
        int y = shaft.getBoundingBox().maxY() - 3;
        List<BlockPos> out = new ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) out.add(shaft.at(dx, y, dz));
        out.add(shaft.ladderFoot().atY(y));
        return out;
    }

    /** The King is beaten here: the way out of the hall stands open. */
    public static boolean won(Throne throne) {
        if (throne.shaftBox() == null) return false;
        return shaftDoorway(throne.shaft()).stream().noneMatch(p -> throne.level().getBlockState(p).is(AgarthaBlocks.HOLLOWED_SEAL.get()));
    }

    // ---- The lava pillars ----

    /** The mouths of the lava pillars, high between the ribs (template x, y), one of each in every row. */
    private static final int[][] LAVA_MOUTHS = {{5, 18}, {9, 20}, {19, 20}, {23, 18}};
    private static final int[] LAVA_ROWS = {5, 13, 19, 24};

    /** Not the one the return shaft was dug through, if any: lava there would flood the way out. */
    static List<BlockPos> lavaMouths(Throne throne) {
        BlockPos center = throne.shaft() == null ? null : throne.shaft().at(0, 0, 0);
        List<BlockPos> out = new ArrayList<>();
        for (int[] mouth : LAVA_MOUTHS) for (int z : LAVA_ROWS) {
            BlockPos pos = throne.at(new BlockPos(mouth[0], mouth[1], z));
            // The box also holds the approach, up to its doorway: only the shaft itself replaces a pillar.
            if (center == null || Math.abs(pos.getX() - center.getX()) > 3
                    || Math.abs(pos.getZ() - center.getZ()) > 3) out.add(pos);
        }
        return out;
    }

    /** Gaps in the rim of the basin under a mouth: the path to the return shaft cuts one or more of its steps. */
    private static List<Direction> basinGaps(Throne throne, BlockPos basin) {
        return Direction.Plane.HORIZONTAL.stream().filter(side -> throne.level().getBlockState(basin.relative(side)).isAir()).toList();
    }

    /** The lowest block of the pillar under a mouth. */
    private static BlockPos basin(Throne throne, BlockPos mouth) {
        BlockPos pos = mouth;
        while (pos.getY() > throne.box().minY() + 1) {
            BlockState below = throne.level().getBlockState(pos.below());
            if (!below.isAir() && !below.is(Blocks.LAVA)) break;
            pos = pos.below();
        }
        return pos;
    }

    /** One lava source at each mouth; it falls into the basin below by itself. Any gap in a basin is closed first. */
    private static void pourLava(Throne throne) {
        ServerLevel level = throne.level();
        for (BlockPos mouth : lavaMouths(throne)) {
            if (!level.getBlockState(mouth).isAir()) continue;
            BlockPos basin = basin(throne, mouth);
            for (Direction gap : basinGaps(throne, basin))
                level.setBlock(basin.relative(gap), AgarthaBlocks.HOLLOWED_STONE_BRICK_STAIRS.get().defaultBlockState()
                        .setValue(StairBlock.FACING, gap.getOpposite()), Block.UPDATE_ALL);
            level.setBlock(mouth, Blocks.LAVA.defaultBlockState(), Block.UPDATE_ALL);
        }
        level.playSound(null, throne.centre(), AgarthaSounds.cue("block.hollow_throne.basin"), SoundSource.BLOCKS, 3F, 1F);
    }

    /** Takes the lava out again: the King still sits here. Halls generated by older versions came with it running. */
    private static void drainLava(Throne throne) {
        ServerLevel level = throne.level();
        for (BlockPos mouth : lavaMouths(throne)) {
            if (!level.getBlockState(mouth).is(Blocks.LAVA)) continue;
            for (BlockPos pos = mouth; pos.getY() > throne.box().minY(); pos = pos.below())
                if (level.getBlockState(pos).is(Blocks.LAVA)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    static void openWay(Throne throne) {
        pourLava(throne);
        if (throne.shaftBox() == null) return;
        ServerLevel level = throne.level();
        List<BlockPos> seals = new ArrayList<>();
        for (BlockPos pos : shaftDoorway(throne.shaft())) if (level.getBlockState(pos).is(AgarthaBlocks.HOLLOWED_SEAL.get())) seals.add(pos);
        PuzzleDoors.open(level, seals, throne.centre());
        seals.clear();
        for (BlockPos pos : shaftCap(throne.shaft())) if (level.getBlockState(pos).is(AgarthaBlocks.HOLLOWED_SEAL.get())) seals.add(pos);
        PuzzleDoors.open(level, seals, throne.centre());
    }

    /** Puts the way out back as generated (sealed): for the reset command and validation. */
    static void resealWay(Throne throne) {
        drainLava(throne);
        if (throne.shaftBox() == null) return;
        for (BlockPos pos : shaftDoorway(throne.shaft())) throne.level().setBlock(pos, seal(), Block.UPDATE_ALL);
        for (BlockPos pos : shaftCap(throne.shaft())) throne.level().setBlock(pos, seal(), Block.UPDATE_ALL);
        // The ladder runs through the cap: a seal holds the top rung's place, as at generation.
    }

    // ---- The King on his throne ----

    /** How near the hall someone must come for the King to be on his throne: well before they can see it. */
    private static final int SEAT_RANGE = 48;

    static List<HollowKing> seatedKings(Throne throne) {
        return throne.level().getEntitiesOfClass(HollowKing.class, AABB.of(throne.box()),
                king -> king.isAlive() && king.getTags().contains(HollowKingFight.SEATED_TAG));
    }

    /** Keeps one King on the throne until he is beaten, and none after. Not for a hall whose fight is running. */
    private static void seatKing(Throne throne) {
        List<HollowKing> kings = seatedKings(throne);
        boolean waits = !won(throne) && !ThroneCinematic.playing(throne);
        for (int i = waits ? 1 : 0; i < kings.size(); i++) kings.get(i).discard();
        if (!waits) return;
        if (!kings.isEmpty()) HollowKingFight.place(kings.getFirst(), throne::at);
        else if (throne.level().isLoaded(throne.at(ThroneSeat.SEAT))) {
            clearFloor(throne);
            HollowKing king = HollowKingFight.seat(throne.level(), throne::at);
            if (king != null) throne.level().addFreshEntity(king);
        }
    }

    private static void clearFloor(Throne throne) {
        BoundingBox box = throne.box();
        ServerLevel level = throne.level();
        int y = box.minY() + 1;
        for (BlockPos pos : BlockPos.betweenClosed(box.minX()+1, y, box.minZ()+1, box.maxX()-1, y, box.maxZ()-1)) {
            if (!level.isLoaded(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.is(AgarthaBlocks.GLOW_FUNGI.get()) || state.is(AgarthaVrilItems.HOLLOWBONE_LANTERN.get()))
                level.removeBlock(pos, false);
        }
    }

    // ---- The fight ----

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0) return;
        ServerLevel level = player.serverLevel();
        for (Throne throne : thronesAt(level, player.chunkPosition())) {
            Key key = new Key(level, throne.start());
            if (ACTIVE.containsKey(key)) continue;
            if (!throne.box().inflatedBy(SEAT_RANGE).isInside(player.blockPosition())) continue;
            seatKing(throne);
            if (player.isSpectator() || !throne.box().inflatedBy(8).isInside(player.blockPosition())) continue;
            // Anything a lost server session left behind must not block the next visit.
            openHall(throne);
            HollowKingFight.restore(level, throne::at);
            if (!won(throne)) drainLava(throne);
            if (!deepInside(throne, player.blockPosition())) continue;
            // He is dead, though the way out only opens at the third bell.
            if (ThroneCinematic.playing(throne)) continue;
            if (won(throne)) {
                ThroneSeat.sweep(throne);
                ThroneRegalia.ensure(throne);
                if (dev.agartha.quest.Quests.enabled() && player.isShiftKeyDown() && player.onGround()
                        && player.blockPosition().closerThan(throne.at(new BlockPos(14, 6, 7)), 2.5)
                        && dev.agartha.quest.AdventureEvents.wearsRegalia(player)
                        && dev.agartha.quest.Quests.awaitingEvent(player, "seventh_vigil")) {
                    dev.agartha.quest.QuestEvents.fire(player, "seventh_vigil");
                    level.playSound(null, player.blockPosition(), AgarthaSounds.cue("block.hollow_throne.bell"), SoundSource.BLOCKS, 1F, 1F);
                }
                continue;
            }
            begin(throne);
            return;
        }
    }

    /** Wakes the King: seals the hall and starts the fight. In Peaceful the King yields at once. */
    private static boolean begin(Throne throne) {
        ServerLevel level = throne.level();
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            List<ServerPlayer> present = level.players().stream().filter(p -> throne.box().isInside(p.blockPosition())).toList();
            openWay(throne);
            seatKing(throne);
            ThroneRegalia.offer(throne, true);
            for (ServerPlayer p : present) {
                p.sendSystemMessage(Component.translatable("message.agartha.hollow_king.yielded"));
                dev.agartha.quest.QuestEvents.fire(p, VICTORY_EVENT);
                BossRewards.grant(p, BossRewards.Boss.HOLLOW_KING);
            }
            return true;
        }
        if (!closeHall(throne)) return false;
        clearFloor(throne);
        Fight f = new Fight(throne);
        if (!f.fight.start()) {
            openHall(throne);
            return false;
        }
        ACTIVE.put(new Key(level, throne.start()), f);
        return true;
    }

    private static void finish(Fight f, boolean victory) {
        List<ServerPlayer> present = f.fight.victors();
        f.fight.end(victory);
        openHall(f.throne);
        if (!victory) {
            seatKing(f.throne);
            f.throne.level().players().stream().filter(p -> f.throne.box().inflatedBy(4).isInside(p.blockPosition()))
                    .forEach(p -> p.sendSystemMessage(Component.translatable("message.agartha.hollow_king.reset")));
            return;
        }
        ServerLevel level = f.throne.level();
        BlockPos spot = f.fight.rewardSpot();
        drop(level, spot, new ItemStack(AgarthaMagic.HOLLOWBONE_SHARD.get(), SHARDS + present.size()));
        // The regalia no longer drop: they come to rest on the throne in the cinematic, to be taken up or left.
        ThroneRegalia.offer(f.throne, false);
        for (ServerPlayer p : present) {
            drop(level, spot, relic(level, Spells.data(p)));
            dev.agartha.quest.QuestEvents.fire(p, "the_king_is_dead");
            dev.agartha.quest.QuestEvents.fire(p, VICTORY_EVENT);
            BossRewards.grant(p, BossRewards.Boss.HOLLOW_KING);
        }
        // The cinematic opens the way out at its third bell. Should it not play, the way still opens.
        List<ServerPlayer> watchers = present.stream().filter(p -> f.throne.box().inflatedBy(4).isInside(p.blockPosition())).toList();
        if (watchers.isEmpty()) {
            openWay(f.throne);
            ThroneRegalia.ensure(f.throne);
        } else {
            ThroneCinematic.play(f.throne, watchers, spot);
        }

    }

    private static void drop(ServerLevel level, BlockPos at, ItemStack stack) {
        drop(level, at, stack, null);
    }

    static boolean inheritsRegalia(VrilData paths) {
        return paths.active(VrilPath.HOLLOW);
    }

    private static void drop(ServerLevel level, BlockPos at, ItemStack stack, @Nullable ServerPlayer recipient) {
        ItemEntity item = new ItemEntity(level, at.getX() + .5, at.getY() + .5, at.getZ() + .5, stack);
        if (recipient != null) item.setTarget(recipient.getUUID());
        item.setDefaultPickUpDelay();
        level.addFreshEntity(item);
    }

    /** A relic tablet for a glyph of the player's primary Path they have not learned (any relic glyph if none). */
    static ItemStack relic(ServerLevel level, VrilData data) {
        Map<ResourceLocation, Glyph> glyphs = new HashMap<>();
        level.registryAccess().lookupOrThrow(VrilRegistries.GLYPH).listElements()
                .forEach(holder -> glyphs.put(holder.key().location(), holder.value()));
        ResourceLocation choice = relicFor(glyphs, data.glyphs(), data.primary());
        ResourceLocation any = choice != null ? choice : relicFor(glyphs, data.glyphs(), null);
        return any == null ? new ItemStack(AgarthaMagic.RELIC_TABLET.get()) : RelicTabletItem.of(AgarthaMagic.RELIC_TABLET.get(), any);
    }

    /** The first (by id) unlearned relic glyph of {@code path}, or of any path when {@code path} is null. */
    static @Nullable ResourceLocation relicFor(Map<ResourceLocation, Glyph> glyphs, java.util.Set<ResourceLocation> learned, @Nullable VrilPath path) {
        return glyphs.entrySet().stream()
                .filter(e -> e.getValue().learnedFrom() == Glyph.Source.RELIC && !learned.contains(e.getKey()))
                .filter(e -> path == null || e.getValue().path() == path)
                .map(Map.Entry::getKey).sorted().findFirst().orElse(null);
    }

    // ---- Validation ----

    /** Wakes the King in a generated hall, walks it through every phase, wins, and checks the hall is put back. */
    public static JsonObject validate(ServerLevel level, Throne throne, JsonArray problems) {
        JsonObject out = new JsonObject();
        var difficulty = level.getDifficulty();
        if (difficulty == Difficulty.PEACEFUL) level.getServer().setDifficulty(Difficulty.NORMAL, true);
        try {
            int open = (int) doorways(throne).stream().filter(p -> level.getBlockState(p).isAir()).count();
            out.addProperty("open_doorway_blocks", open);
            if (open < 12) problems.add("hollow king: the hall has no open passage (" + open + " doorway blocks)");
            if (won(throne)) problems.add("hollow king: the way out is open before the fight");
            if (lavaMouths(throne).stream().anyMatch(p -> !level.getBlockState(p).isAir()))
                problems.add("hollow king: the lava pillars are not empty before the fight");
            BlockPos lantern = throne.centre(), fungi = throne.at(new BlockPos(14, 1, 19));
            level.setBlock(lantern, AgarthaVrilItems.HOLLOWBONE_LANTERN.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(fungi, AgarthaBlocks.GLOW_FUNGI.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            seatKing(throne);
            seatKing(throne);
            boolean clear = level.isEmptyBlock(lantern) && level.isEmptyBlock(fungi);
            out.addProperty("floor_cleared", clear);
            if (!clear) problems.add("hollow king: floor decorations remain in the nave");
            List<HollowKing> waiting = seatedKings(throne);
            out.addProperty("seated_kings", waiting.size());
            if (waiting.size() != 1) problems.add("hollow king: " + waiting.size() + " Kings on the throne before the fight");
            if (!begin(throne)) { problems.add("hollow king: the fight did not start"); return out; }
            Fight f = ACTIVE.remove(new Key(level, throne.start()));
            int sealed = (int) doorways(throne).stream().filter(p -> level.getBlockState(p).is(AgarthaBlocks.HOLLOWED_SEAL.get())).count();
            out.addProperty("sealed_doorway_blocks", sealed);
            if (sealed != open) problems.add("hollow king: sealed " + sealed + " of " + open + " doorway blocks");
            boolean inside = f != null && throne.box().isInside(f.fight.boss().blockPosition());
            if (!inside) problems.add("hollow king: the King is not on its throne");
            if (f != null && !waiting.contains(f.fight.boss())) problems.add("hollow king: another King fights than the one who sat there");
            List<String> phases = new ArrayList<>();
            if (f != null) {
                for (String phase : HollowKingFight.PHASES) {
                    f.fight.jump(phase, HollowKingFight.phaseHealth(phase));
                    phases.add(f.fight.phase());
                    if (!throne.box().isInside(f.fight.boss().blockPosition())) problems.add("hollow king: the King left the hall in " + phase);
                }
                boolean free = dev.agartha.world.structure.MegastructureFatigue.freeToFight(level, throne.centre());
                out.addProperty("free_to_fight", free);
                if (!free) problems.add("hollow king: the fighters are slowed, or can break the hall");
                f.fight.boss().setHealth(0);
                f.fight.boss().die(level.damageSources().generic());
                finish(f, "success".equals(f.fight.tick()));
            }
            out.addProperty("phases", phases.toString());
            int left = (int) doorways(throne).stream().filter(p -> level.getBlockState(p).is(AgarthaBlocks.HOLLOWED_SEAL.get())).count();
            if (left != 0) problems.add("hollow king: " + left + " doorway seals stayed after the fight");
            boolean way = won(throne);
            out.addProperty("way_out_opened", way);
            if (!way) problems.add("hollow king: victory did not open the way out");
            long lava = lavaMouths(throne).stream().filter(p -> level.getFluidState(p).isSource()).count();
            out.addProperty("lava_pillars", lava);
            for (BlockPos mouth : lavaMouths(throne))
                if (!basinGaps(throne, basin(throne, mouth)).isEmpty()) problems.add("hollow king: lava can run out of the basin under " + mouth.toShortString());
            if (lava != lavaMouths(throne).size()) problems.add("hollow king: victory lit " + lava + " of " + lavaMouths(throne).size() + " lava pillars");
            if (throne.shaftBox() != null && shaftCap(throne.shaft()).stream().anyMatch(p -> level.getBlockState(p).is(AgarthaBlocks.HOLLOWED_SEAL.get())))
                problems.add("hollow king: victory left the surface cap sealed");
            int resting = ThroneRegalia.resting(throne).size();
            out.addProperty("regalia_resting", resting);
            if (resting != 2) problems.add("hollow king: " + resting + " of 2 regalia rest on the throne after the fight");
            // Back as generated, for the checks that follow.
            resealWay(throne);
            ThroneRegalia.reset(throne);
            level.getEntitiesOfClass(ItemEntity.class, new AABB(throne.box().minX(), throne.box().minY(), throne.box().minZ(),
                    throne.box().maxX() + 1, throne.box().maxY() + 1, throne.box().maxZ() + 1)).forEach(ItemEntity::discard);
        } finally {
            if (difficulty == Difficulty.PEACEFUL) level.getServer().setDifficulty(difficulty, true);
        }
        return out;
    }

    // ---- Operator controls (/agartha boss hollow_king) ----

    private static @Nullable Fight fightAt(ServerPlayer player) {
        for (Fight f : ACTIVE.values())
            if (f.throne.level() == player.level() && f.throne.box().inflatedBy(6).isInside(player.blockPosition())) return f;
        return null;
    }

    private static Optional<Throne> throneNear(ServerPlayer player) {
        return thronesAt(player.serverLevel(), player.chunkPosition()).stream()
                .min(java.util.Comparator.comparingDouble(t -> t.centre().distSqr(player.blockPosition())));
    }

    public static String debugStart(ServerPlayer player) {
        Optional<Throne> found = throneNear(player);
        if (found.isEmpty()) return "Stand in a Hollowed Warren first (/locate structure agartha:hollowed_warren).";
        Throne throne = found.get();
        Fight old = ACTIVE.remove(new Key(player.serverLevel(), throne.start()));
        if (old != null) finish(old, false);
        resealWay(throne);
        if (!deepInside(throne, player.blockPosition())) {
            BlockPos in = throne.at(new BlockPos(14, 1, 24));
            player.teleportTo(player.serverLevel(), in.getX() + .5, in.getY(), in.getZ() + .5, java.util.Set.of(), player.getYRot(), 0);
        }
        if (player.level().getDifficulty() == Difficulty.PEACEFUL) return "The Hollow King only fights outside Peaceful.";
        return begin(throne) ? "The Hollow King wakes." : "Could not seal the hall: clear its doorways.";
    }

    public static String debugPhase(ServerPlayer player, String phase) {
        Fight f = fightAt(player);
        if (f == null) return "No Hollow King fight here.";
        f.fight.jump(phase, HollowKingFight.phaseHealth(phase));
        return "The Hollow King jumps to " + phase + ".";
    }

    public static String debugStop(ServerPlayer player) {
        for (var entry : List.copyOf(ACTIVE.entrySet()))
            if (entry.getValue().throne.level() == player.level() && entry.getValue().throne.box().inflatedBy(6).isInside(player.blockPosition())) {
                ACTIVE.remove(entry.getKey());
                finish(entry.getValue(), false);
                return "Hollow King fight stopped.";
            }
        return "No Hollow King fight here.";
    }

    public static String debugReset(ServerPlayer player) {
        Optional<Throne> found = throneNear(player);
        if (found.isEmpty()) return "Stand in a Hollowed Warren first.";
        debugStop(player);
        resealWay(found.get());
        ThroneRegalia.reset(found.get());
        // The caller's own choice is undone too, so it can be made again.
        player.removeTag(ThroneRegalia.CLAIMED);
        player.removeTag(ThroneRegalia.REFUSED);
        return "The way out is sealed again and your regalia choice is undone: the Hollow King will rise for the next visitor.";
    }

    public static String status(ServerPlayer player) {
        Fight f = fightAt(player);
        if (f != null) return "Hollow King: " + f.fight.phase() + ", " + Math.round(f.fight.boss().getHealth()) + "/"
                + Math.round(f.fight.boss().getMaxHealth()) + ", " + f.fight.participants().size() + " in the hall.";
        Optional<Throne> found = throneNear(player);
        if (found.isEmpty()) return "No Hollowed Warren here.";
        return won(found.get()) ? "The Hollow King has fallen here." : "The Hollow King waits on its throne.";
    }
}

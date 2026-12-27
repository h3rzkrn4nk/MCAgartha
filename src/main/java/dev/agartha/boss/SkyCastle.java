package dev.agartha.boss;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.agartha.Agartha;
import dev.agartha.quest.QuestEvents;
import dev.agartha.quest.Quests;
import dev.agartha.registry.AgarthaItems;
import dev.agartha.world.structure.TileTemplatePiece;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The Castle in the Sky and its {@link GaleFight}. The Broken Ring is part of the castle: a lit observation
 * ring floating between its main body and eastern wing, bridged to the copper walkway at castle height 162
 * ({@link #RING_OFFSET}), and to a terrace on the castle's eastern rim by a second bridge. The Gale is called with the
 * Windcaller Chime: its three parts lie in sealed chests at three places in the castle ({@link #CACHES}), and the
 * chime, crafted from them, is hung in the empty frame at the ring's heart. Everyone on the ring fights it. Victory gives each player the sky verse (the quest event
 * {@value #VICTORY_EVENT}, which completes <i>The Unsung Gale</i> and its {@code sky_verse} flag for
 * <i>Mend</i>) and Aether Silk. Once the fight is over, the ring mends what the Eye broke.
 */
public final class SkyCastle {
    public static final String VICTORY_EVENT = "unsung_gale_victory";
    /** Set on a player who has beaten the Gale: it does not rise for them again. */
    public static final String WON_TAG = "agartha_gale_victory";
    static final ResourceKey<Structure> CASTLE = ResourceKey.create(Registries.STRUCTURE,
            ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "castle_in_the_sky"));
    static final ResourceLocation TILES = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "castle_in_the_sky");
    static final ResourceLocation SKY_CHART = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "the_sky_chart");
    /** The castle's size (castle_in_the_sky.json). */
    static final int SIZE_X = 388, SIZE_Y = 304, SIZE_Z = 389;
    /** The ring's centre floor block, from the castle's corner (generate_gale_ring.py CENTRE). */
    static final BlockPos RING_OFFSET = new BlockPos(281, 162, 173);
    static final int RETURN_DELAY = 100, MEND_CHECK = 100;
    /** The three chests with the chime's parts, from the castle's corner: the airship's top deck, the castle's
     *  upper garden and the stone courtyard low on its east side (generate_gale_ring.py CACHES). Each has a lantern beside it. */
    static final List<Cache> CACHES = List.of(
            new Cache(new BlockPos(339, 160, 101), "deck"),
            new Cache(new BlockPos(135, 210, 165), "garden"),
            new Cache(new BlockPos(265, 117, 191), "courtyard"));
    public record Cache(BlockPos offset, String name) {
        public ResourceKey<net.minecraft.world.level.storage.loot.LootTable> loot() {
            return ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "chests/castle_in_the_sky/" + name));
        }
    }
    static final int SILK = 4;

    private SkyCastle() {}

    /** One castle: its lowest north-west corner. */
    public record Castle(ServerLevel level, BlockPos origin) {
        public BoundingBox box() {
            return new BoundingBox(origin.getX(), origin.getY(), origin.getZ(),
                    origin.getX() + SIZE_X - 1, origin.getY() + SIZE_Y - 1, origin.getZ() + SIZE_Z - 1);
        }

        /** The floor block at the middle of the Broken Ring. */
        public BlockPos ring() { return origin.offset(RING_OFFSET); }

        /** The chime frame, on the ring's heart. */
        public BlockPos stand() { return ring().above(); }
    }

    /** Whether someone stands on (or just over) the Broken Ring around {@code ring}. */
    static boolean onRing(BlockPos ring, Vec3 pos) {
        double dy = pos.y - (ring.getY() + 1);
        return Math.hypot(pos.x - ring.getX() - .5, pos.z - ring.getZ() - .5) <= GaleFight.RING + 1 && dy > -2 && dy < 6;
    }

    private static final class Fight {
        final Castle castle;
        final GaleFight fight;
        int closing = -1;
        Fight(Castle castle) {
            this.castle = castle;
            this.fight = new GaleFight(castle.level(), castle.ring());
        }
    }

    private static final Map<Castle, Fight> ACTIVE = new LinkedHashMap<>();

    public static void register() {
        NeoForge.EVENT_BUS.addListener(SkyCastle::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> {
            if (ACTIVE.isEmpty()) return;
            for (var entry : List.copyOf(ACTIVE.entrySet())) {
                if (entry.getKey().level().getServer() != event.getServer()) continue;
                Fight f = entry.getValue();
                if (f.closing >= 0) {
                    if (f.closing-- == 0) { ACTIVE.remove(entry.getKey()); close(f); }
                    continue;
                }
                String result = f.fight.tick();
                if (result.isEmpty()) continue;
                boolean victory = result.equals("success");
                List<ServerPlayer> present = List.copyOf(f.fight.participants());
                f.fight.end(victory);
                if (victory) {
                    reward(f.castle.level(), present);
                    f.closing = RETURN_DELAY;
                } else {
                    ACTIVE.remove(entry.getKey());
                    close(f);
                }
            }
        });
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, event -> {
            for (var entry : List.copyOf(ACTIVE.entrySet())) {
                if (entry.getKey().level().getServer() != event.getServer()) continue;
                ACTIVE.remove(entry.getKey());
                if (entry.getValue().closing < 0) entry.getValue().fight.end(false);
                close(entry.getValue());
            }
        });
    }

    // ---- Finding the castle ----

    public static Optional<Castle> castleAt(ServerLevel level, BlockPos pos) {
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(CASTLE);
        if (structure == null) return Optional.empty();
        for (StructureStart start : level.structureManager().startsForStructure(new ChunkPos(pos), s -> s == structure)) {
            if (start.getPieces().isEmpty() || !(start.getPieces().getFirst() instanceof TileTemplatePiece tile) || !tile.ofSite(TILES)) continue;
            BlockPos origin = tile.siteOrigin();
            if (origin != null) return Optional.of(new Castle(level, origin));
        }
        return Optional.empty();
    }

    static boolean inside(Castle castle, BlockPos pos) {
        return castle.box().inflatedBy(2).isInside(pos);
    }

    /** Whether the player may call the Gale: The Sky Chart done (or quests off), and not beaten it yet. */
    static boolean ready(ServerPlayer player) {
        if (player.getPersistentData().getBoolean(WON_TAG)) return false;
        return !Quests.enabled() || Quests.log(player).done.containsKey(SKY_CHART);
    }

    // ---- The call ----

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()) return;
        if (player.tickCount % MEND_CHECK == 0) mendOld(player);
    }

    /** Hanging the Windcaller Chime in the frame calls the Gale. The chime stays in the frame. */
    static void hang(ServerPlayer player, BlockPos pos, ItemStack chime) {
        Optional<Castle> found = castleAt(player.serverLevel(), pos);
        if (found.isEmpty() || !found.get().stand().equals(pos)) {
            player.displayClientMessage(Component.translatable("message.agartha.gale.not_here"), true);
            return;
        }
        if (!ready(player)) {
            player.displayClientMessage(Component.translatable(player.getPersistentData().getBoolean(WON_TAG)
                    ? "message.agartha.gale.already_won" : "message.agartha.gale.not_yet"), true);
            return;
        }
        if (ACTIVE.containsKey(found.get())) return;
        chime.consume(1, player);
        player.serverLevel().setBlock(pos, player.serverLevel().getBlockState(pos).setValue(ChimeStandBlock.HUNG, true), net.minecraft.world.level.block.Block.UPDATE_ALL);
        player.serverLevel().playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.5F, .7F);
        player.sendSystemMessage(Component.translatable("message.agartha.gale.chime_hung").withStyle(net.minecraft.ChatFormatting.ITALIC));
        call(found.get(), player);
    }

    /** Using the frame by hand: with the chime hung, calls the Gale again (sneaking takes the chime down);
     *  empty, a hint at where its parts are. */
    static void ring(ServerPlayer player, BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        Optional<Castle> found = castleAt(player.serverLevel(), pos);
        boolean hung = state.getValue(ChimeStandBlock.HUNG);
        if (!hung) {
            player.displayClientMessage(Component.translatable("message.agartha.gale.frame_empty"), true);
            return;
        }
        if (found.isPresent() && ACTIVE.containsKey(found.get())) return;
        if (player.isShiftKeyDown()) {
            player.serverLevel().setBlock(pos, state.setValue(ChimeStandBlock.HUNG, false), net.minecraft.world.level.block.Block.UPDATE_ALL);
            player.getInventory().placeItemBackInInventory(new ItemStack(AgarthaItems.WINDCALLER_CHIME.get()));
            return;
        }
        if (found.isEmpty() || !found.get().stand().equals(pos)) return;
        if (!ready(player)) {
            player.displayClientMessage(Component.translatable(player.getPersistentData().getBoolean(WON_TAG)
                    ? "message.agartha.gale.already_won" : "message.agartha.gale.not_yet"), true);
            return;
        }
        player.serverLevel().playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.5F, .7F);
        call(found.get(), player);
    }

    private static void call(Castle castle, ServerPlayer player) {
        ServerLevel level = castle.level();
        player.displayClientMessage(Component.translatable("message.agartha.gale.stirs"), true);
        level.playSound(null, castle.ring(), SoundEvents.ELYTRA_FLYING, SoundSource.HOSTILE, 1F, .6F);
        level.sendParticles(ParticleTypes.CLOUD, castle.ring().getX() + .5, castle.ring().getY() + 2, castle.ring().getZ() + .5, 40, 4, 1, 4, .08);
        begin(castle, player);
    }

    /** A castle generated before the Broken Ring was part of it gets the ring when someone comes near. */
    private static void mendOld(ServerPlayer player) {
        Optional<Castle> found = castleAt(player.serverLevel(), player.blockPosition());
        if (found.isEmpty() || ACTIVE.containsKey(found.get())) return;
        BlockPos ring = found.get().ring();
        if (!ring.closerThan(player.blockPosition(), 96) || GaleFight.standing(player.serverLevel(), ring)) return;
        if (!player.serverLevel().isAreaLoaded(ring, GaleFight.RING + 8)) return;
        GaleFight.build(player.serverLevel(), ring);
        // Its chests too. This happens once (the ring stands afterwards). A chunk not generated yet gets its chest
        // from the castle tiles as it generates, and placeCache then leaves it alone.
        for (Cache cache : CACHES) placeCache(player.serverLevel(), found.get().origin().offset(cache.offset()), cache);
    }

    /** A chest with one of the chime's parts (its loot table), and a lantern beside it. */
    static void placeCache(ServerLevel level, BlockPos at, Cache cache) {
        if (!level.getBlockState(at).isAir()) return;
        level.setBlock(at, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL);
        if (level.getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest)
            chest.setLootTable(cache.loot(), at.asLong());
        if (level.getBlockState(at.east()).isAir())
            level.setBlock(at.east(), net.minecraft.world.level.block.Blocks.LANTERN.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL);
    }

    /** Calls the Gale over the Broken Ring: everyone on the ring fights it. */
    static boolean begin(Castle castle, ServerPlayer caller) {
        ServerLevel level = castle.level();
        BlockPos ring = castle.ring();
        List<ServerPlayer> party = new ArrayList<>();
        for (ServerPlayer p : level.players())
            if (!p.isSpectator() && onRing(ring, p.position())) party.add(p);
        if (!party.contains(caller)) party.add(caller);
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            // The Gale does not fight in Peaceful: the wind gives up the verse.
            for (ServerPlayer p : party) p.sendSystemMessage(Component.translatable("message.agartha.gale.yielded"));
            reward(level, party);
            return true;
        }
        GaleFight.build(level, ring);
        Fight f = new Fight(castle);
        if (!f.fight.start()) {
            close(f);
            return false;
        }
        ACTIVE.put(castle, f);
        level.playSound(null, ring, SoundEvents.ELYTRA_FLYING, SoundSource.HOSTILE, 2F, .5F);
        return true;
    }

    /** The fight is over: the ring mends what the Eye crumbled. */
    private static void close(Fight f) {
        GaleFight.build(f.castle.level(), f.castle.ring());
    }

    private static void reward(ServerLevel level, List<ServerPlayer> present) {
        for (ServerPlayer p : present) {
            p.getPersistentData().putBoolean(WON_TAG, true);
            p.sendSystemMessage(Component.translatable("message.agartha.gale.won"));
            p.sendSystemMessage(Component.translatable("message.agartha.gale.verse").withStyle(net.minecraft.ChatFormatting.ITALIC));
            p.getInventory().placeItemBackInInventory(new ItemStack(AgarthaItems.AETHER_SILK.get(), SILK));
            QuestEvents.fire(p, VICTORY_EVENT);
            BossRewards.grant(p, BossRewards.Boss.GALE);
            level.playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1F, 1F);
        }
    }

    // ---- Validation ----

    /** Checks the Broken Ring of a generated castle: built whole with it, reachable on foot from the castle, lit
     *  everywhere, the fight through every phase, and the ring mended after it. */
    public static JsonObject validate(ServerLevel level, BlockPos origin, JsonArray problems) {
        JsonObject out = new JsonObject();
        Castle castle = new Castle(level, origin);
        BlockPos ring = castle.ring();
        out.addProperty("ring", ring.toShortString());
        int missing = GaleFight.missing(level, ring);
        out.addProperty("ring_missing_blocks", missing);
        if (missing != 0) problems.add("gale: the Broken Ring generated with " + missing + " blocks missing");
        if (!GaleFight.standing(level, ring)) problems.add("gale: no lantern heart at the ring's centre");
        if (!level.getBlockState(castle.stand()).is(dev.agartha.registry.AgarthaBlocks.GALE_CHIME_STAND.get()))
            problems.add("gale: no chime frame on the ring's heart");
        List<BlockPos> chests = new ArrayList<>();
        JsonObject caches = new JsonObject();
        for (Cache cache : CACHES) {
            BlockPos at = origin.offset(cache.offset());
            chests.add(at);
            var be = level.getBlockEntity(at);
            String loot = be instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity c && c.getLootTable() != null
                    ? c.getLootTable().location().toString() : "none";
            caches.addProperty(cache.name(), at.toShortString() + " " + level.getBlockState(at).getBlock().getDescriptionId() + " " + loot);
            if (!level.getBlockState(at).is(net.minecraft.world.level.block.Blocks.CHEST)) problems.add("gale: no chest at the " + cache.name() + " " + at.toShortString());
            else if (!loot.equals(cache.loot().location().toString())) problems.add("gale: the " + cache.name() + " chest has loot " + loot);
            var table = level.getServer().reloadableRegistries().getLootTable(cache.loot());
            var items = table.getRandomItems(new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, at.getCenter())
                    .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST));
            if (items.stream().noneMatch(i -> i.is(part(cache)))) problems.add("gale: the " + cache.name() + " loot has no chime part");
        }
        out.add("chests", caches);
        reach(level, ring, chests, out, problems);
        var difficulty = level.getDifficulty();
        if (difficulty == Difficulty.PEACEFUL) level.getServer().setDifficulty(Difficulty.NORMAL, true);
        try {
            Fight f = new Fight(castle);
            if (!f.fight.start()) { problems.add("gale: the fight did not start"); close(f); return out; }
            List<String> phases = new ArrayList<>();
            for (String phase : GaleFight.PHASES) {
                f.fight.jump(phase, GaleFight.phaseHealth(phase));
                phases.add(f.fight.phase());
            }
            out.addProperty("phases", phases.toString());
            // The Eye's crumbling, by hand: the rim band down to the inner ring.
            for (BlockPos pos : BlockPos.betweenClosed(ring.offset(-GaleFight.RING, -1, -GaleFight.RING), ring.offset(GaleFight.RING, GaleFight.BREAK_HEIGHT, GaleFight.RING))) {
                double r = Math.hypot(pos.getX() - ring.getX(), pos.getZ() - ring.getZ());
                if (r > GaleFight.MIN_RING + .5 && r <= GaleFight.RING + .5) level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            }
            out.addProperty("crumbled_blocks", GaleFight.missing(level, ring));
            f.fight.boss().setHealth(0);
            f.fight.boss().die(level.damageSources().generic());
            if (!"success".equals(f.fight.tick())) problems.add("gale: the fight did not end in victory");
            f.fight.end(true);
            close(f);
            int left = GaleFight.missing(level, ring);
            out.addProperty("missing_after_fight", left);
            if (left != 0) problems.add("gale: the ring did not mend after the fight (" + left + " blocks missing)");
        } finally {
            if (difficulty == Difficulty.PEACEFUL) level.getServer().setDifficulty(difficulty, true);
        }
        return out;
    }

    /** Walks from the ring's heart (no breaking, steps up one, drops of up to three) and checks it leads into
     *  the castle, and that every place to stand on the ring and its bridge has block light. */
    private static net.minecraft.world.item.Item part(Cache cache) {
        return switch (cache.name()) {
            case "deck" -> AgarthaItems.STORMGLASS_BELL.get();
            case "garden" -> AgarthaItems.CLOUDSILK_CORD.get();
            default -> AgarthaItems.SKYIRON_CLAPPER.get();
        };
    }

    private static void reach(ServerLevel level, BlockPos ring, List<BlockPos> chests, JsonObject out, JsonArray problems) {
        // The ring's light sources (bulbs, lanterns, the heart), for the light each place to stand gets from them.
        List<BlockPos> lamps = new ArrayList<>();
        List<Integer> glow = new ArrayList<>();
        int reachR = GaleFight.RING + 12;
        for (BlockPos pos : BlockPos.betweenClosed(ring.offset(-reachR, -17, -reachR), ring.offset(reachR, 17, reachR))) {
            int emit = level.getBlockState(pos).getLightEmission(level, pos);
            if (emit > 0) { lamps.add(pos.immutable()); glow.add(emit); }
        }
        java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
        java.util.Set<BlockPos> seen = new java.util.HashSet<>();
        BlockPos start = ring.above().east(2);
        queue.add(start);
        seen.add(start);
        int castleCells = 0, ringCells = 0, dark = 0, minLight = 15;
        BoundingBox castle = castleAt(level, ring).map(Castle::box).orElse(new BoundingBox(ring).inflatedBy(400));
        while (!queue.isEmpty() && seen.size() < 600_000) {
            BlockPos at = queue.poll();
            double r = Math.hypot(at.getX() - ring.getX(), at.getZ() - ring.getZ());
            if (r <= GaleFight.RING + 4) {
                ringCells++;
                int light = 0;
                for (int i = 0; i < lamps.size(); i++) light = Math.max(light, glow.get(i) - lamps.get(i).distManhattan(at));
                minLight = Math.min(minLight, light);
                if (light < 4) dark++;
            } else if (r > GaleFight.RING + 8) castleCells++;
            for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                for (int dy : new int[]{0, 1, -1, -2, -3}) {
                    BlockPos next = at.relative(dir).above(dy);
                    if (seen.contains(next) || !castle.isInside(next) || !standable(level, next)) continue;
                    if (dy == 1 && !level.getBlockState(at.above(2)).getCollisionShape(level, at.above(2)).isEmpty()) continue;
                    seen.add(next);
                    queue.add(next);
                    break;
                }
            }
        }
        // The deck chest (on the airship) is reached on foot from the ring. The castle's own terraces can't be walked
        // to from outside (players fly to the castle), so its two chests stand in the open: a place to stand beside
        // each, under open sky, where a flyer lands.
        JsonObject reached = new JsonObject();
        for (int i = 0; i < chests.size(); i++) {
            BlockPos chest = chests.get(i);
            boolean walked = false, landable = false;
            for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                BlockPos side = chest.relative(dir);
                for (int dy = -1; dy <= 1 && !walked; dy++) walked = seen.contains(side.above(dy));
                if (standable(level, side) && level.canSeeSky(side)) landable = true;
            }
            reached.addProperty(CACHES.get(i).name(), walked ? "on foot" : landable ? "open sky" : "no");
            if (i == 0 && !walked) problems.add("gale: the deck chest at " + chest.toShortString() + " can't be reached on foot from the ring");
            if (!walked && !landable) problems.add("gale: the chest at " + chest.toShortString() + " is neither walkable from the ring nor open to the sky");
        }
        out.add("chests_reached", reached);
        out.addProperty("cells_walked", seen.size());
        out.addProperty("ring_cells", ringCells);
        out.addProperty("castle_cells_reached", castleCells);
        out.addProperty("min_block_light", minLight);
        if (!standable(level, start)) problems.add("gale: nowhere to stand at the ring's heart");
        if (castleCells < 500) problems.add("gale: the ring does not lead into the castle on foot (" + castleCells + " castle places reached)");
        out.addProperty("light_sources", lamps.size());
        if (dark > 0) problems.add("gale: " + dark + " places on the ring or its bridge are lit below 4");
    }

    private static boolean standable(ServerLevel level, BlockPos feet) {
        BlockPos below = feet.below();
        return !level.getBlockState(below).getCollisionShape(level, below).isEmpty()
                && passable(level, feet) && passable(level, feet.above());
    }

    /** Free to walk through: empty, or a door or gate a player opens. Climbing is left out (a stricter walk). */
    private static boolean passable(ServerLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return state.getCollisionShape(level, pos).isEmpty() || state.getBlock() instanceof net.minecraft.world.level.block.DoorBlock
                || state.getBlock() instanceof net.minecraft.world.level.block.FenceGateBlock;
    }

    // ---- Operator controls (/agartha boss gale) ----

    private static @Nullable Fight fightNear(ServerPlayer player) {
        for (Fight f : ACTIVE.values()) {
            if (f.castle.level() != player.serverLevel()) continue;
            if (inside(f.castle, player.blockPosition()) || f.fight.participants().contains(player)
                    || player.blockPosition().closerThan(f.castle.ring(), 40)) return f;
        }
        return null;
    }

    public static String debugStart(ServerPlayer player) {
        Optional<Castle> found = castleAt(player.serverLevel(), player.blockPosition());
        if (found.isEmpty()) return "Stand in a Castle in the Sky first (/locate structure agartha:castle_in_the_sky).";
        Fight old = ACTIVE.remove(found.get());
        if (old != null) { if (old.closing < 0) old.fight.end(false); close(old); }
        if (player.serverLevel().getDifficulty() == Difficulty.PEACEFUL) return "The Gale only fights outside Peaceful.";
        BlockPos ring = found.get().ring();
        if (!onRing(ring, player.position())) {
            GaleFight.build(player.serverLevel(), ring);
            player.teleportTo(player.serverLevel(), ring.getX() + 4.5, ring.getY() + 1, ring.getZ() + .5, Set.of(), player.getYRot(), 0);
        }
        return begin(found.get(), player) ? "The Unsung Gale rises over " + found.get().ring().toShortString() + "." : "The Gale did not rise.";
    }

    public static String debugPhase(ServerPlayer player, String phase) {
        Fight f = fightNear(player);
        if (f == null || f.closing >= 0) return "No Gale fight here.";
        f.fight.jump(phase, GaleFight.phaseHealth(phase));
        return "The Gale jumps to " + phase + ".";
    }

    public static String debugStop(ServerPlayer player) {
        Fight f = fightNear(player);
        if (f == null) return "No Gale fight here.";
        ACTIVE.values().remove(f);
        if (f.closing < 0) f.fight.end(false);
        close(f);
        return "Gale fight stopped; the ring mends.";
    }

    public static String debugReset(ServerPlayer player) {
        player.getPersistentData().remove(WON_TAG);
        return "The Gale will rise for you again.";
    }

    public static String status(ServerPlayer player) {
        Fight f = fightNear(player);
        if (f != null && f.closing < 0 && f.fight.boss() != null)
            return "Unsung Gale: " + f.fight.phase() + ", " + Math.round(f.fight.boss().getHealth()) + "/" + Math.round(f.fight.boss().getMaxHealth())
                    + ", ring radius " + f.fight.edge() + ", " + f.fight.participants().size() + " on the ring.";
        boolean won = player.getPersistentData().getBoolean(WON_TAG);
        if (won) return "You have beaten the Unsung Gale.";
        StringBuilder chests = new StringBuilder();
        castleAt(player.serverLevel(), player.blockPosition()).ifPresent(castle -> {
            for (Cache cache : CACHES) chests.append(" ").append(cache.name()).append(" ").append(castle.origin().offset(cache.offset()).toShortString()).append(";");
        });
        return (ready(player) ? "Hang the Windcaller Chime in the frame on the Broken Ring (castle " + RING_OFFSET.toShortString() + ") to call the Gale."
                : "The Gale waits for The Sky Chart.") + (chests.isEmpty() ? "" : " Chests:" + chests);
    }
}

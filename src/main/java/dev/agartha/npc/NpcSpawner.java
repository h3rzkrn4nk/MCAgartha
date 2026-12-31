package dev.agartha.npc;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.agartha.Agartha;
import dev.agartha.registry.AgarthaEntities;
import dev.agartha.vril.Faction;
import dev.agartha.vril.ShrineType;
import dev.agartha.world.structure.FactionHubs;
import dev.agartha.world.structure.VaelSettlement;
import dev.agartha.world.structure.WarrenModulePiece;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import javax.annotation.Nullable;

/**
 * Moves people into structures as players come near them, once per structure and saved with the
 * level, so camps and hubs that already exist in a world are peopled too. The named voices are
 * different: each has a saved home at their faction's hub and returns to it whenever they are
 * missing. Elder Ilsa has one in every other Keeper Sanctum as well. Also remembers which players have traded with the Wayfarers today.
 */
public final class NpcSpawner extends SavedData {
    private static final int CHECK_INTERVAL = 100;
    /** How far (chunks) from a player a structure is noticed. */
    private static final int CHUNK_RADIUS = 4;
    /** How far (blocks) from the structure's middle residents may be placed. */
    private static final int SPREAD = 16;
    /** Failed searches after which a structure is left empty. */
    private static final int GIVE_UP = 5;
    /** How far someone at a post, such as a market stall, strays from it. */
    private static final int POST_RANGE = 1;
    /** How far from home a named voice may be and still count as there. */
    private static final double PRESENT_RANGE = 48.0;
    private static final ResourceLocation EXPEDITION_CAMP_MAW = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "expedition_camp_maw");
    private static final ResourceLocation EXPEDITION = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "expedition");
    private static final ResourceLocation MAGNUS = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "magnus");

    private static final Codec<NpcSpawner> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.listOf().optionalFieldOf("peopled", List.of()).forGetter(s -> List.copyOf(s.peopled)),
            Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("traded", Map.of()).forGetter(s -> s.traded),
            Codec.unboundedMap(ResourceLocation.CODEC, BlockPos.CODEC).optionalFieldOf("hub_homes", Map.of())
                    .forGetter(s -> s.hubHomes),
            Codec.STRING.listOf().optionalFieldOf("byrd_placed", List.of()).forGetter(s -> List.copyOf(s.byrdPlaced)),
            Codec.STRING.listOf().optionalFieldOf("magnus_placed", List.of()).forGetter(s -> List.copyOf(s.magnusPlaced)),
            Codec.unboundedMap(Codec.STRING, SiteHome.CODEC).optionalFieldOf("site_homes", Map.of())
                    .forGetter(s -> s.siteHomes)
    ).apply(i, NpcSpawner::new));
    private static final SavedData.Factory<NpcSpawner> FACTORY = new SavedData.Factory<>(NpcSpawner::new, NpcSpawner::load);

    /** A named voice's home at a site other than their faction's hub. */
    private record SiteHome(ResourceLocation profile, BlockPos pos) {
        static final Codec<SiteHome> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("profile").forGetter(SiteHome::profile),
                BlockPos.CODEC.fieldOf("pos").forGetter(SiteHome::pos)
        ).apply(i, SiteHome::new));
    }

    private final Set<String> peopled;
    private final Map<String, Long> traded;
    private final Map<ResourceLocation, BlockPos> hubHomes;
    private final Set<String> byrdPlaced;
    private final Set<String> magnusPlaced;
    /** By site and profile. */
    private final Map<String, SiteHome> siteHomes;
    private final Map<String, Integer> failures = new HashMap<>();
    /** Structures with hub residents that turned out not to be the hub (this session). */
    private final Set<String> notHubs = new java.util.HashSet<>();

    private NpcSpawner() {
        this(List.of(), Map.of(), Map.of(), List.of(), List.of(), Map.of());
    }

    private NpcSpawner(List<String> peopled, Map<String, Long> traded, Map<ResourceLocation, BlockPos> hubHomes,
            List<String> byrdPlaced, List<String> magnusPlaced, Map<String, SiteHome> siteHomes) {
        this.peopled = new java.util.HashSet<>(peopled);
        this.traded = new HashMap<>(traded);
        this.hubHomes = new HashMap<>(hubHomes);
        this.byrdPlaced = new java.util.HashSet<>(byrdPlaced);
        this.magnusPlaced = new java.util.HashSet<>(magnusPlaced);
        this.siteHomes = new HashMap<>(siteHomes);
    }

    public static NpcSpawner get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, "agartha_npc_residents");
    }

    private static NpcSpawner load(CompoundTag tag, HolderLookup.Provider registries) {
        return CODEC.parse(NbtOps.INSTANCE, tag.get("data")).result().orElseGet(NpcSpawner::new);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CODEC.encodeStart(NbtOps.INSTANCE, this).result().ifPresent(data -> tag.put("data", data));
        return tag;
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(LevelTickEvent.Post.class, event -> {
            if (event.getLevel() instanceof ServerLevel level && level.getGameTime() % CHECK_INTERVAL == 37) {
                Set<BlockPos> settlements = new java.util.HashSet<>();
                for (ServerPlayer player : level.players()) lookAround(level, player.chunkPosition(), settlements);
                if (!level.players().isEmpty()) get(level).bringHome(level);
            }
        });
    }

    /** Whether this is the first trade {@code player} makes on {@code day}; remembers it. */
    boolean firstTradeOfDay(UUID player, long day) {
        Long last = traded.put(player.toString(), day);
        setDirty();
        return last == null || last != day;
    }

    /** Peoples every known structure referenced by the loaded chunks around {@code center}. */
    public static void lookAround(ServerLevel level, ChunkPos center) {
        lookAround(level, center, new java.util.HashSet<>());
    }

    private static void lookAround(ServerLevel level, ChunkPos center, Set<BlockPos> settlements) {
        Map<Structure, NpcResidents> homes = homes(level);
        if (homes.isEmpty()) return;
        NpcSpawner data = get(level);
        for (int dx = -CHUNK_RADIUS; dx <= CHUNK_RADIUS; dx++) {
            for (int dz = -CHUNK_RADIUS; dz <= CHUNK_RADIUS; dz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(center.x + dx, center.z + dz);
                if (chunk == null) continue;
                for (Map.Entry<Structure, LongSet> reference : chunk.getAllReferences().entrySet()) {
                    NpcResidents residents = homes.get(reference.getKey());
                    if (residents == null) continue;
                    level.structureManager().fillStartsForStructure(reference.getKey(), reference.getValue(),
                            start -> {
                                data.settleHub(level, residents, start);
                                data.settleSite(level, residents, start);
                                data.people(level, residents, start);
                                // Multiple chunks and players can all reference the same start.
                                if (start.isValid() && start.getPieces().getFirst() instanceof PoolElementStructurePiece piece) {
                                    var site = VaelSettlement.find(residents.structure());
                                    if (site != null && settlements.add(site.center(piece)))
                                        HamletRaids.consider(level, site, piece);
                                }
                            });
                }
            }
        }
    }

    private static Map<Structure, NpcResidents> homes(ServerLevel level) {
        var structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        Map<Structure, NpcResidents> homes = new HashMap<>();
        level.registryAccess().registry(NpcRegistries.RESIDENTS).ifPresent(registry -> registry.stream()
                .forEach(r -> structures.getOptional(r.structure()).ifPresent(s -> homes.put(s, r))));
        return homes;
    }

    /**
     * A resident, the block they are to stand in and how far they stray from it; a {@code hub}
     * resident keeps that block as a permanent home.
     */
    public record Placement(ResourceLocation profile, BlockPos pos, boolean hub, int range, java.util.Optional<String> name) {
    }

    /** Gives the named voices of {@code start} their homes, if it is their faction's hub. */
    private void settleHub(ServerLevel level, NpcResidents residents, StructureStart start) {
        if (!start.isValid() || residents.residents().stream()
                .noneMatch(r -> r.hub() && !hubHomes.containsKey(r.profile()))) return;
        String key = residents.structure() + "@" + start.getChunkPos().toLong();
        if (notHubs.contains(key)) return;
        if (hubArrival(level, residents, start) == null) {
            notHubs.add(key);
            return;
        }
        List<Placement> plan = plan(level, residents, start, true);
        if (plan == null) return;
        for (Placement placement : plan) {
            if (placement.hub() && hubHomes.putIfAbsent(placement.profile(), placement.pos()) == null) setDirty();
        }
    }

    /** Gives the voices who live at every site their home at {@code start}, unless it is the hub, where they have one. */
    private void settleSite(ServerLevel level, NpcResidents residents, StructureStart start) {
        if (!start.isValid()) return;
        for (NpcResidents.Resident resident : residents.residents()) {
            if (!resident.everySite()) continue;
            String key = residents.structure() + "@" + start.getChunkPos().toLong() + "/" + resident.profile();
            BlockPos hub = hubHomes.get(resident.profile());
            if (siteHomes.containsKey(key) || hub != null && start.getBoundingBox().isInside(hub)) continue;
            // Until the hub itself is settled, wait to learn whether this is it.
            if (hub == null && !notHubs.contains(residents.structure() + "@" + start.getChunkPos().toLong())) continue;
            BlockPos home = siteHome(level, start, true);
            if (home == null) continue;
            siteHomes.put(key, new SiteHome(resident.profile(), home));
            setDirty();
        }
    }

    /**
     * Where a named voice stands at {@code start}: near the middle of its ground floor, as at the hub. Null if there is no room
     * or while the area isn't loaded (or, with {@code ticking}, isn't ticking its entities).
     */
    public static @Nullable BlockPos siteHome(ServerLevel level, StructureStart start, boolean ticking) {
        BlockPos middle = FactionHubs.floorCentre(start);
        if (ticking && (!level.areEntitiesLoaded(ChunkPos.asLong(middle)) || !level.isPositionEntityTicking(middle))) return null;
        List<BlockPos> spots = spots(level, start.getPieces().stream().map(StructurePiece::getBoundingBox).toList(), middle, true);
        if (spots == null || spots.isEmpty()) return null;
        return spots.stream().min(java.util.Comparator.<BlockPos>comparingDouble(spot -> Math.abs(spot.distSqr(middle) - 9))
                .thenComparing(java.util.Comparator.naturalOrder())).orElseThrow();
    }

    /** Moves a named voice's home to {@code pos} and places them there (debug command). */
    public static void moveHome(ServerLevel level, ResourceLocation profile, BlockPos pos) {
        NpcSpawner data = get(level);
        BlockPos old = data.hubHomes.get(profile);
        if (old != null) {
            level.getEntitiesOfClass(VaelNpc.class, new net.minecraft.world.phys.AABB(old).inflate(PRESENT_RANGE),
                    npc -> profile.equals(npc.profile())).forEach(VaelNpc::discard);
        }
        data.hubHomes.put(profile, pos.immutable());
        data.setDirty();
        spawn(level, profile, pos.immutable(), VaelNpc.HOME_RADIUS);
    }

    /** Puts back any named voice who is missing from a home that is loaded. */
    private void bringHome(ServerLevel level) {
        hubHomes.forEach((profile, home) -> bringHome(level, profile, home));
        siteHomes.values().forEach(site -> bringHome(level, site.profile(), site.pos()));
    }

    private static void bringHome(ServerLevel level, ResourceLocation profile, BlockPos home) {
        if (!level.areEntitiesLoaded(ChunkPos.asLong(home)) || !level.isPositionEntityTicking(home)) return;
        boolean present = !level.getEntitiesOfClass(VaelNpc.class,
                new net.minecraft.world.phys.AABB(home).inflate(PRESENT_RANGE),
                npc -> profile.equals(npc.profile())).isEmpty();
        if (!present) spawn(level, profile, home, VaelNpc.HOME_RADIUS);
    }

    private void people(ServerLevel level, NpcResidents residents, StructureStart start) {
        if (!start.isValid()) return;
        String key = residents.structure() + "@" + start.getChunkPos().toLong();
        if (peopled.contains(key)) {
            if (residents.structure().equals(EXPEDITION_CAMP_MAW)) {
                ensureCampResident(level, residents, start, key, EXPEDITION, "Byrd", byrdPlaced);
                ensureCampResident(level, residents, start, key, MAGNUS, "Magnus", magnusPlaced);
            }
            return;
        }
        List<Placement> plan = plan(level, residents, start, true);
        if (plan == null) return; // part of the area isn't loaded yet
        if (plan.isEmpty() && !residents.modules().isEmpty() && boxes(residents, start).isEmpty()) {
            done(key); // a warren without any of the rooms people live in
            return;
        }
        if (plan.isEmpty()) {
            if (failures.merge(key, 1, Integer::sum) >= GIVE_UP) {
                Agartha.LOGGER.warn("No room for residents of {} at chunk {}", residents.structure(), start.getChunkPos());
                done(key);
            }
            return;
        }
        for (Placement placement : plan) {
            if (!placement.hub() && spawn(level, placement.profile(), placement.pos(), placement.range(), placement.name())) {
                if (placement.name().filter("Byrd"::equals).isPresent()) {
                    byrdPlaced.add(key);
                    setDirty();
                }
                if (placement.profile().equals(MAGNUS)) {
                    magnusPlaced.add(key);
                    setDirty();
                }
            }
        }
        done(key);
    }

    /** Give camps peopled by older versions their named residents once. */
    private void ensureCampResident(ServerLevel level, NpcResidents residents, StructureStart start, String key,
            ResourceLocation profile, String name, Set<String> placed) {
        if (placed.contains(key)) return;
        BlockPos middle = start.getBoundingBox().getCenter();
        if (!level.areEntitiesLoaded(ChunkPos.asLong(middle)) || !level.isPositionEntityTicking(middle)) return;
        boolean present = !level.getEntitiesOfClass(VaelNpc.class,
                new net.minecraft.world.phys.AABB(middle).inflate(24),
                npc -> npc.profile().equals(profile) && npc.getCustomName() != null
                        && npc.getCustomName().getString().equals(name)).isEmpty();
        if (present) {
            placed.add(key);
            setDirty();
            return;
        }
        List<Placement> plan = plan(level, residents, start, true);
        if (plan == null) return;
        for (Placement placement : plan) {
            if (placement.profile().equals(profile) && placement.name().filter(name::equals).isPresent()
                    && spawn(level, placement.profile(), placement.pos(), placement.range(), placement.name())) {
                placed.add(key);
                setDirty();
                return;
            }
        }
    }

    /**
     * Where the residents of {@code start} would stand: empty if there is no room, null while the
     * area isn't loaded (or, with {@code ticking}, isn't ticking its entities).
     */
    public static @Nullable List<Placement> plan(ServerLevel level, NpcResidents residents, StructureStart start,
            boolean ticking) {
        List<BoundingBox> boxes = boxes(residents, start);
        BlockPos hub = hubArrival(level, residents, start);
        // The first Warrens had their refuge built in, with no rooms to name.
        if (boxes.isEmpty() && hub != null) boxes = start.getPieces().stream().map(StructurePiece::getBoundingBox).toList();
        if (boxes.isEmpty()) return new ArrayList<>();
        String key = residents.structure() + "@" + start.getChunkPos().toLong();
        RandomSource random = RandomSource.create(level.getSeed() ^ start.getChunkPos().toLong() ^ key.hashCode());
        BlockPos middle = hub != null ? hub : middle(boxes);
        if (ticking && (!level.areEntitiesLoaded(ChunkPos.asLong(middle)) || !level.isPositionEntityTicking(middle))) {
            return null;
        }
        List<BlockPos> spots = spots(level, boxes, middle, hub != null);
        if (spots == null) return null;
        List<Placement> plan = new ArrayList<>();
        if (spots.isEmpty()) return plan;
        List<BlockPos> taken = new ArrayList<>();
        for (NpcResidents.Resident resident : residents.residents()) {
            if (resident.hub() && hub == null) continue;
            if (!resident.posts().isEmpty()) {
                if (!(start.getPieces().getFirst() instanceof PoolElementStructurePiece piece)) continue;
                for (BlockPos post : resident.posts()) {
                    BlockPos at = piece.getPosition().offset(
                            StructureTemplate.transform(post, Mirror.NONE, piece.getRotation(), BlockPos.ZERO));
                    if (level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4) == null) return null;
                    if (!standable(level, at)) continue; // built over
                    taken.add(at);
                    plan.add(new Placement(resident.profile(), at, resident.hub(), POST_RANGE, resident.name()));
                }
                continue;
            }
            int count = resident.min() + random.nextInt(Math.max(0, resident.max() - resident.min()) + 1);
            for (int i = 0; i < count; i++) {
                BlockPos spot = pick(spots, taken, random);
                if (spot == null) break;
                taken.add(spot);
                plan.add(new Placement(resident.profile(), spot, resident.hub(), VaelNpc.HOME_RADIUS, resident.name()));
            }
        }
        return plan;
    }

    private void done(String key) {
        peopled.add(key);
        failures.remove(key);
        setDirty();
    }

    private static List<BoundingBox> boxes(NpcResidents residents, StructureStart start) {
        List<BoundingBox> boxes = new ArrayList<>();
        for (StructurePiece piece : start.getPieces()) {
            if (residents.modules().isEmpty()
                    || piece instanceof WarrenModulePiece room && residents.modules().contains(room.module())) {
                boxes.add(piece.getBoundingBox());
            }
        }
        return boxes;
    }

    /** The passage arrival inside {@code start}, if it is the home of a hub resident; else null. */
    private static @Nullable BlockPos hubArrival(ServerLevel level, NpcResidents residents, StructureStart start) {
        for (NpcResidents.Resident resident : residents.residents()) {
            if (!resident.hub()) continue;
            Faction faction = NpcRegistries.profile(level, resident.profile()).flatMap(NpcProfile::faction).orElse(null);
            if (faction == null) continue;
            for (ShrineType shrine : ShrineType.values()) {
                if (shrine.faction() != faction) continue;
                BlockPos arrival = FactionHubs.arrival(level, shrine);
                if (arrival != null && start.getBoundingBox().isInside(arrival)) return arrival;
            }
        }
        return null;
    }

    /** The centre of the largest piece's floor plan: the middle of a camp, hall or village square. */
    private static BlockPos middle(List<BoundingBox> boxes) {
        BoundingBox largest = boxes.getFirst();
        for (BoundingBox box : boxes) {
            if ((long) box.getXSpan() * box.getZSpan() > (long) largest.getXSpan() * largest.getZSpan()) largest = box;
        }
        return largest.getCenter();
    }

    /**
     * Places to stand within {@link #SPREAD} of {@code middle}. At a hub they are level with the
     * passage arrival; elsewhere they are on whichever height has the most floor. Null while a
     * chunk of the area is missing.
     */
    private static @Nullable List<BlockPos> spots(ServerLevel level, List<BoundingBox> boxes, BlockPos middle,
            boolean hub) {
        int reach = hub ? 8 : SPREAD;
        Map<Integer, List<BlockPos>> byHeight = new HashMap<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = middle.getX() - reach; x <= middle.getX() + reach; x++) {
            for (int z = middle.getZ() - reach; z <= middle.getZ() + reach; z++) {
                for (BoundingBox box : boxes) {
                    if (x < box.minX() || x > box.maxX() || z < box.minZ() || z > box.maxZ()) continue;
                    if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) return null;
                    int low = hub ? middle.getY() - 1 : box.minY() + 1;
                    int high = hub ? middle.getY() + 1 : box.maxY();
                    for (int y = low; y <= high; y++) {
                        if (standable(level, pos.set(x, y, z))) {
                            byHeight.computeIfAbsent(y, k -> new ArrayList<>()).add(pos.immutable());
                        }
                    }
                }
            }
        }
        if (byHeight.isEmpty()) return new ArrayList<>();
        int ground = byHeight.entrySet().stream()
                .max(java.util.Comparator.<Map.Entry<Integer, List<BlockPos>>>comparingInt(e -> e.getValue().size())
                        .thenComparing(e -> -e.getKey()))
                .orElseThrow().getKey();
        List<BlockPos> spots = new ArrayList<>();
        for (int y = ground - 1; y <= ground + 1; y++) spots.addAll(byHeight.getOrDefault(y, List.of()));
        return spots;
    }

    static boolean standable(ServerLevel level, BlockPos feet) {
        BlockPos below = feet.below();
        BlockState floor = level.getBlockState(below);
        if (!floor.isFaceSturdy(level, below, Direction.UP) || floor.is(BlockTags.LEAVES) || floor.is(Blocks.MAGMA_BLOCK)) {
            return false;
        }
        for (BlockPos at : new BlockPos[] {feet, feet.above()}) {
            BlockState state = level.getBlockState(at);
            if (!state.getFluidState().isEmpty() || !state.getCollisionShape(level, at).isEmpty()) return false;
        }
        return true;
    }

    /** A spot a few blocks from everyone already placed. */
    private static @Nullable BlockPos pick(List<BlockPos> spots, List<BlockPos> taken, RandomSource random) {
        for (int attempt = 0; attempt < 64; attempt++) {
            BlockPos spot = spots.get(random.nextInt(spots.size()));
            if (taken.stream().allMatch(other -> other.distSqr(spot) >= 9)) return spot;
        }
        return null;
    }

    public static boolean spawn(ServerLevel level, ResourceLocation profile, BlockPos home, int range) {
        return spawn(level, profile, home, range, java.util.Optional.empty());
    }

    public static boolean spawn(ServerLevel level, ResourceLocation profile, BlockPos home, int range,
            java.util.Optional<String> name) {
        VaelNpc npc = AgarthaEntities.VAEL_NPC.get().create(level);
        if (npc == null) return false;
        npc.moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, level.getRandom().nextFloat() * 360F, 0F);
        npc.setProfile(profile, name.orElse(null));
        npc.restrictTo(home, range);
        return level.addFreshEntity(npc);
    }
}

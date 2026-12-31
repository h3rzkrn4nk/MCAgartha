package dev.agartha.validation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.agartha.Agartha;
import dev.agartha.entity.dinosaur.Dinosaur;
import dev.agartha.entity.dinosaur.DinosaurKind;
import dev.agartha.entity.dinosaur.DinosaurSpawning;
import dev.agartha.registry.AgarthaDinosaurs;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Makes each dinosaur walk or swim, strike and hunt, then looks for places to stand in the biomes it is listed
 * in. {@code agartha.validate.dinosaur_budget} seconds (default 45, 0 for none) go to the biomes. Disposable worlds only.
 */
final class DinosaurValidation {
    private static final int HALF = 15, DEPTH = 9;
    private static final int TRAVEL_TICKS = 400;

    private DinosaurValidation() {
    }

    static JsonObject run(ServerLevel level) {
        JsonObject report = new JsonObject();
        JsonArray problems = new JsonArray();
        BlockPos land = new BlockPos(8, level.getMaxY() - 60, 8), sea = land.offset(64, 0, 0);
        arena(level, land, false);
        arena(level, sea, true);
        JsonObject kinds = new JsonObject();
        for (DinosaurKind kind : DinosaurKind.values()) {
            JsonObject out = new JsonObject();
            var loot = ResourceKey.create(Registries.LOOT_TABLE, EntityType.getKey(AgarthaDinosaurs.type(kind)).withPrefix("entities/"));
            if (level.getServer().reloadableRegistries().getLootTable(loot) == LootTable.EMPTY) problems.add("no loot table " + loot.identifier());
            if (kind.realm != DinosaurKind.Realm.WATER) travel(level, kind, land, false, out, problems);
            if (kind.realm != DinosaurKind.Realm.LAND) travel(level, kind, sea, true, out, problems);
            if (kind.manner == DinosaurKind.Manner.HUNTER) hunt(level, kind, kind.realm == DinosaurKind.Realm.WATER ? sea : land, out, problems);
            kinds.add(kind.id(), out);
        }
        report.add("kinds", kinds);
        herd(level, land, report, problems);
        avoidance(level, land, report, problems);
        long budget = Long.getLong("agartha.validate.dinosaur_budget", 45L);
        if (budget > 0) report.add("habitats", habitats(level, budget, problems));
        report.add("problems", problems);
        Agartha.LOGGER.info("[DinosaurValidation] problems: {}", problems);
        return report;
    }

    /** A walled floor, or a walled tank. */
    private static void arena(ServerLevel level, BlockPos centre, boolean water) {
        for (BlockPos at : BlockPos.betweenClosed(centre.offset(-HALF - 1, -1, -HALF - 1), centre.offset(HALF + 1, DEPTH, HALF + 1))) {
            boolean wall = Math.abs(at.getX() - centre.getX()) > HALF || Math.abs(at.getZ() - centre.getZ()) > HALF;
            var state = wall || at.getY() < centre.getY() ? Blocks.STONE : water && at.getY() < centre.getY() + DEPTH ? Blocks.WATER : Blocks.AIR;
            level.setBlock(at, state.defaultBlockState(), 2);
        }
    }

    private static Dinosaur put(ServerLevel level, DinosaurKind kind, double x, double y, double z) {
        Dinosaur made = AgarthaDinosaurs.type(kind).create(level, EntitySpawnReason.COMMAND);
        made.snapTo(x, y, z, 0F, 0F);
        level.addFreshEntity(made);
        return made;
    }

    /** Entities tick only near players; this does what the level would. */
    private static void tick(ServerLevel level, Entity... entities) {
        // Goals time themselves by the world, which stands still until the server is up.
        level.getServer().getWorldData().overworldData().setGameTime(level.getGameTime() + 1);
        for (Entity entity : entities) {
            if (entity.isRemoved()) continue;
            entity.setOldPosAndRot();
            entity.tickCount++;
            entity.tick();
        }
    }

    private static void travel(ServerLevel level, DinosaurKind kind, BlockPos centre, boolean water, JsonObject out, JsonArray problems) {
        String how = water ? "swim" : "walk";
        double y = centre.getY() + (water ? 3 : 0);
        Dinosaur dinosaur = put(level, kind, centre.getX() - 9.5, y, centre.getZ() + 0.5);
        double goalX = centre.getX() + 9.5, goalZ = centre.getZ() + 0.5;
        double fastest = 0;
        int ticks = 0;
        while (ticks < TRAVEL_TICKS && Mth.square(dinosaur.getX() - goalX) + Mth.square(dinosaur.getZ() - goalZ) > 9) {
            if (ticks % 20 == 0) dinosaur.getNavigation().moveTo(goalX, y, goalZ, 1.0);
            tick(level, dinosaur);
            fastest = Math.max(fastest, Math.hypot(dinosaur.getX() - dinosaur.xo, dinosaur.getZ() - dinosaur.zo));
            ticks++;
        }
        out.addProperty(how + "_ticks", ticks);
        out.addProperty(how + "_speed", Math.round(fastest * 1000) / 1000.0);
        if (ticks >= TRAVEL_TICKS) problems.add(kind.id() + " never got across (" + how + "), stopped at " + dinosaur.position());
        if (dinosaur.getHealth() < dinosaur.getMaxHealth()) problems.add(kind.id() + " was hurt just by going to " + how);
        // Left alone it wanders, or stands, but stays in the arena and well.
        for (int i = 0; i < 200; i++) tick(level, dinosaur);
        if (!dinosaur.isAlive() || dinosaur.getY() < centre.getY() - 0.5) problems.add(kind.id() + " came to grief on its own");
        dinosaur.discard();
    }

    private static void hunt(ServerLevel level, DinosaurKind kind, BlockPos centre, JsonObject out, JsonArray problems) {
        DinosaurKind quarry = java.util.Arrays.stream(DinosaurKind.values()).filter(kind::hunts)
                .filter(other -> other.realm != DinosaurKind.Realm.SHORE).max(Comparator.comparingInt(other -> other.size)).orElse(null);
        if (quarry == null) {
            problems.add(kind.id() + " has nothing to hunt");
            return;
        }
        double y = centre.getY() + (kind.realm == DinosaurKind.Realm.WATER ? 3 : 0);
        Dinosaur hunter = put(level, kind, centre.getX() - 7, y, centre.getZ() + 0.5);
        Dinosaur prey = put(level, quarry, centre.getX() + 6, y, centre.getZ() + 0.5);
        hunter.setTarget(prey);
        int ticks = 0;
        while (ticks < 600 && prey.getHealth() >= prey.getMaxHealth()) {
            if (hunter.getTarget() == null) hunter.setTarget(prey);
            tick(level, hunter, prey);
            ticks++;
        }
        out.addProperty("first_blood_ticks", ticks);
        out.addProperty("prey", quarry.id());
        if (ticks >= 600) problems.add(kind.id() + " never landed a blow on " + quarry.id());
        hunter.discard();
        prey.discard();
    }

    /** A passing hunter should move a sheep away without attacking or scattering the whole field. */
    private static void avoidance(ServerLevel level, BlockPos centre, JsonObject report, JsonArray problems) {
        Dinosaur hunter = put(level, DinosaurKind.VELOCIRAPTOR, centre.getX(), centre.getY(), centre.getZ());
        hunter.setNoAi(true);
        var sheep = EntityType.SHEEP.create(level, EntitySpawnReason.COMMAND);
        sheep.snapTo(centre.getX() + 4, centre.getY(), centre.getZ(), 0, 0);
        level.addFreshEntity(sheep);
        double farthest = 0;
        for (int i = 0; i < 80; i++) {
            tick(level, sheep);
            farthest = Math.max(farthest, sheep.distanceTo(hunter));
        }
        report.addProperty("sheep_distance", farthest);
        if (farthest < 5.5) problems.add("sheep did not give the hunter room");
        hunter.discard();
        sheep.discard();
    }

    /** Hurt one triceratops: its own kind answers, a stegosaurus beside it does not. */
    private static void herd(ServerLevel level, BlockPos centre, JsonObject report, JsonArray problems) {
        Dinosaur hurt = put(level, DinosaurKind.TRICERATOPS, centre.getX() - 6, centre.getY(), centre.getZ() - 5);
        Dinosaur friend = put(level, DinosaurKind.TRICERATOPS, centre.getX() - 6, centre.getY(), centre.getZ() + 1);
        Dinosaur stranger = put(level, DinosaurKind.STEGOSAURUS, centre.getX() - 6, centre.getY(), centre.getZ() + 7);
        Dinosaur attacker = put(level, DinosaurKind.VELOCIRAPTOR, centre.getX() + 6, centre.getY(), centre.getZ());
        for (int i = 0; i < 5; i++) tick(level, hurt, friend, stranger);
        hurt.hurtServer(level, level.damageSources().mobAttack(attacker), 2.0F);
        for (int i = 0; i < 10; i++) tick(level, hurt, friend, stranger);
        String targets = (hurt.getTarget() == attacker) + "," + (friend.getTarget() == attacker) + "," + (stranger.getTarget() == attacker);
        report.addProperty("herd_answers", targets);
        if (!targets.equals("true,true,false")) problems.add("herd defence: " + targets);
        for (Dinosaur each : List.of(hurt, friend, stranger, attacker)) each.discard();
    }

    /**
     * Generates one chunk in each home biome, likeliest first, and counts the columns where a kind would fit.
     * The regions of {@link DinosaurSpawning#isHome} are left out, being chance.
     */
    private static JsonObject habitats(ServerLevel level, long budget, JsonArray problems) {
        record Home(DinosaurKind kind, Holder.Reference<Biome> biome, int weight) {}
        var homes = new ArrayList<Home>();
        level.registryAccess().lookupOrThrow(Registries.BIOME).listElements().forEach(biome -> {
            for (MobCategory category : new MobCategory[] {MobCategory.CREATURE, MobCategory.WATER_CREATURE}) {
                for (var entry : biome.value().getMobSettings().getMobs(category).unwrap()) {
                    if (!(EntityType.getKey(entry.value().type()).getNamespace().equals(Agartha.MOD_ID))) continue;
                    for (DinosaurKind kind : DinosaurKind.values()) {
                        if (AgarthaDinosaurs.type(kind) == entry.value().type()) homes.add(new Home(kind, biome, entry.weight()));
                    }
                }
            }
        });
        homes.sort(Comparator.comparingInt((Home home) -> -home.weight()).thenComparing(home -> home.kind()));
        Map<DinosaurKind, Integer> found = new EnumMap<>(DinosaurKind.class);
        for (DinosaurKind kind : DinosaurKind.values()) {
            if (homes.stream().noneMatch(home -> home.kind() == kind)) problems.add(kind.id() + " is in no biome's list");
        }
        // First every kind once, then further biomes while time lasts.
        var order = new ArrayList<Home>();
        for (DinosaurKind kind : DinosaurKind.values()) homes.stream().filter(home -> home.kind() == kind).findFirst().ifPresent(order::add);
        homes.stream().filter(home -> !order.contains(home)).forEach(order::add);
        long deadline = System.nanoTime() + budget * 1_000_000_000L;
        var seen = new java.util.HashSet<Holder.Reference<Biome>>();
        JsonObject out = new JsonObject();
        for (Home home : order) {
            if (!seen.add(home.biome())) continue;
            if (System.nanoTime() > deadline) break;
            String name = home.biome().key().identifier().getPath();
            var at = level.findClosestBiome3d(biome -> biome.is(home.biome().key()), new BlockPos(0, 140, 0), 12000, 64, 64);
            if (at == null) {
                out.addProperty(name, "not found");
                continue;
            }
            int chunkX = at.getFirst().getX() >> 4, chunkZ = at.getFirst().getZ() >> 4;
            level.getChunk(chunkX, chunkZ);
            JsonObject here = new JsonObject();
            for (Home other : homes) {
                if (other.biome() != home.biome()) continue;
                int fits = fits(level, other.kind(), chunkX, chunkZ);
                here.addProperty(other.kind().id(), fits);
                found.merge(other.kind(), fits, Integer::sum);
            }
            out.add(name, here);
        }
        for (DinosaurKind kind : DinosaurKind.values()) {
            if (found.getOrDefault(kind, 0) == 0) problems.add(kind.id() + " found nowhere to stand in the biomes sampled");
        }
        return out;
    }

    /** No dinosaur may appear on something that floats, wherever there is room for one; on the land round about they still may. */
    static JsonObject floating(ServerLevel level, int minX, int minY, int minZ, int maxX, int maxZ, JsonArray problems) {
        JsonObject out = new JsonObject();
        EntityType<Dinosaur> type = AgarthaDinosaurs.type(DinosaurKind.VELOCIRAPTOR);
        int room = 0, up = 0, ground = 0, land = 0;
        for (int x = minX; x <= maxX; x += 3) {
            for (int z = minZ; z <= maxZ; z += 3) {
                BlockPos pos = new BlockPos(x, level.getHeight(SpawnPlacements.getHeightmapType(type), x, z), z);
                if (!SpawnPlacements.isSpawnPositionOk(type, level, pos) || !DinosaurSpawning.fits(DinosaurKind.VELOCIRAPTOR, level, pos)) continue;
                boolean allowed = DinosaurSpawning.onLand(level, pos);
                if (pos.getY() >= minY) {
                    room++;
                    if (allowed) up++;
                } else {
                    ground++;
                    if (allowed) land++;
                }
            }
        }
        out.addProperty("room_on_it", room);
        out.addProperty("allowed_on_it", up);
        out.addProperty("room_on_land", ground);
        out.addProperty("allowed_on_land", land);
        if (room == 0 || up > 0) problems.add("dinosaurs may appear at " + up + " of " + room + " places on a floating structure");
        if (land * 10 < ground * 9) problems.add("dinosaurs may appear at only " + land + " of " + ground + " places on the land under it");
        return out;
    }

    /** Of 64 columns in the chunk, how many would take one (for the sea kinds, at some depth). */
    private static int fits(ServerLevel level, DinosaurKind kind, int chunkX, int chunkZ) {
        EntityType<Dinosaur> type = AgarthaDinosaurs.type(kind);
        int count = 0;
        for (int i = 0; i < 64; i++) {
            int x = (chunkX << 4) + (i & 7) * 2 + 1, z = (chunkZ << 4) + (i >> 3) * 2 + 1;
            int y = level.getHeight(SpawnPlacements.getHeightmapType(type), x, z);
            int top = kind.realm == DinosaurKind.Realm.WATER ? level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) : y;
            for (; y <= top; y++) {
                BlockPos pos = new BlockPos(x, y, z);
                if (kind.realm == DinosaurKind.Realm.WATER && !level.getFluidState(pos).is(FluidTags.WATER)) continue;
                if (SpawnPlacements.isSpawnPositionOk(type, level, pos) && DinosaurSpawning.fits(kind, level, pos)
                        && level.noCollision(type.getSpawnAABB(x + 0.5, y, z + 0.5))) {
                    count++;
                    break;
                }
            }
        }
        return count;
    }
}
